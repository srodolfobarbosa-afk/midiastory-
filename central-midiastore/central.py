#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
Central Midiastore — programinha que roda no PC do Rodolfo.

O que ele faz, em loop:
  1. Lê a fila (fila-midiastore.csv).
  2. Pega os próximos itens pendentes do Facebook que têm comment_id.
  3. Confere se o comentário ainda está sem resposta (reply_count = 0).
  4. Posta a resposta pronta (da pasta textos/) via Meta Graph API,
     usando o token que está no arquivo .env local.
  5. Marca na fila que enviou, anota em vistos.md e estado.md.
  6. Dorme (padrão 15 minutos) e repete.

Limites que ele respeita sozinho:
  - Facebook: no máximo 5 envios por hora e 25 por dia.
  - Se a API devolver HTTP 403 ou 429, para o canal no dia e não repete.
  - Nunca envia itens CR-* nem FB-027 (precisam do aval do Rodolfo).
  - Item sem comment_id é pulado.

Segurança:
  - O token NUNCA fica neste código. Ele é lido do arquivo .env,
    que fica só no PC e está no .gitignore (não vai para o GitHub).

Uso:
  python central.py --dry-run     -> só mostra o que faria, não posta nada
  python central.py               -> roda de verdade, em loop
  python central.py --uma-rodada  -> roda uma rodada e sai
  python central.py --intervalo 15 -> minutos entre rodadas (padrão 15)

Só usa a biblioteca padrão do Python. Não precisa instalar nada.
"""

import argparse
import csv
import json
import os
import re
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
from datetime import datetime, timedelta
from pathlib import Path

# Pasta onde este arquivo está (a fila e os textos ficam junto dele)
BASE = Path(__file__).resolve().parent
FILA = BASE / "fila-midiastore.csv"
TEXTOS = BASE / "textos"
VISTOS = BASE / "vistos.md"
ESTADO_MD = BASE / "estado.md"
ESTADO_JSON = BASE / "central-estado.json"  # guarda horários de envio e bloqueios

# Orçamentos do Facebook (não furar: furar = risco de bloqueio da conta)
MAX_POR_HORA = 5
MAX_POR_DIA = 25

# Itens que NUNCA saem sem o aval do Rodolfo
NUNCA_SEM_AVAL = {"FB-027"}


# --------------------------------------------------------------------------
# Configuração (.env local, só no PC)
# --------------------------------------------------------------------------
def ler_env():
    """Lê o arquivo .env (chave=valor por linha) e devolve um dicionário."""
    env = {}
    caminho = BASE / ".env"
    if caminho.exists():
        for linha in caminho.read_text(encoding="utf-8").splitlines():
            linha = linha.strip()
            if linha and not linha.startswith("#") and "=" in linha:
                chave, valor = linha.split("=", 1)
                env[chave.strip()] = valor.strip()
    # Variável de ambiente do sistema também vale (tem prioridade)
    for chave in ("META_ACCESS_TOKEN", "META_GRAPH_VERSION"):
        if os.environ.get(chave):
            env[chave] = os.environ[chave]
    return env


# --------------------------------------------------------------------------
# Estado (horários dos envios + bloqueio do dia)
# --------------------------------------------------------------------------
def ler_estado():
    if ESTADO_JSON.exists():
        try:
            return json.loads(ESTADO_JSON.read_text(encoding="utf-8"))
        except Exception:
            pass
    return {"envios": [], "facebook_bloqueado_ate": None}


def salvar_estado(estado):
    ESTADO_JSON.write_text(json.dumps(estado, ensure_ascii=False, indent=2),
                           encoding="utf-8")


def quantos_envios(estado, horas):
    """Quantos envios foram feitos nas últimas X horas."""
    limite = datetime.now() - timedelta(hours=horas)
    total = 0
    for quando in estado["envios"]:
        try:
            if datetime.fromisoformat(quando) >= limite:
                total += 1
        except ValueError:
            continue
    return total


def canal_bloqueado(estado):
    ate = estado.get("facebook_bloqueado_ate")
    if not ate:
        return False
    try:
        return datetime.now() < datetime.fromisoformat(ate)
    except ValueError:
        return False


# --------------------------------------------------------------------------
# Fila e textos prontos
# --------------------------------------------------------------------------
def ler_fila():
    with open(FILA, newline="", encoding="utf-8") as f:
        leitor = csv.DictReader(f)
        campos = leitor.fieldnames
        linhas = list(leitor)
    return campos, linhas


def salvar_fila(campos, linhas):
    with open(FILA, "w", newline="", encoding="utf-8") as f:
        escritor = csv.DictWriter(f, fieldnames=campos)
        escritor.writeheader()
        escritor.writerows(linhas)


def proximos_itens(linhas, quantos):
    """Próximos pendentes do Facebook com comment_id, na ordem da fila."""
    escolhidos = []
    for linha in linhas:
        if len(escolhidos) >= quantos:
            break
        if linha["status"] != "pendente":
            continue
        if (linha.get("plataforma") or "").lower() != "facebook":
            continue
        if not (linha.get("comment_id") or "").strip():
            continue  # sem comment_id verificado: pula (regra dos UN-*)
        if linha["id"].startswith("CR-") or linha["id"] in NUNCA_SEM_AVAL:
            continue  # precisa do aval do Rodolfo
        if not texto_do_item(linha):
            continue  # sem texto pronto no pacote: pula, não trava a fila
        escolhidos.append(linha)
    return escolhidos


def texto_do_item(item):
    """
    Acha o texto pronto do item na pasta textos/.
    Formato dos arquivos: uma seção '## FB-068' e o texto em linhas
    começando com '> ' depois de 'Texto pronto:'.
    Devolve o texto ou None se não achar.
    """
    nome = (item.get("texto_pronto_em") or "").strip()
    if not nome:
        return None
    caminho = TEXTOS / nome
    if not caminho.exists():
        return None
    conteudo = caminho.read_text(encoding="utf-8")
    # Recorta a seção do item (de '## ID' até o próximo '## ' ou o fim)
    padrao = re.compile(r"^##\s+" + re.escape(item["id"]) + r"\b(.*?)(?=^##\s|\Z)",
                        re.MULTILINE | re.DOTALL)
    achado = padrao.search(conteudo)
    if not achado:
        return None
    secao = achado.group(1)
    # Junta as linhas de citação ('> ...') — é o texto da resposta
    partes = []
    for linha in secao.splitlines():
        linha = linha.strip()
        if linha.startswith(">"):
            partes.append(linha.lstrip(">").strip())
    texto = " ".join(p for p in partes if p).strip()
    return texto or None


# --------------------------------------------------------------------------
# Meta Graph API
# --------------------------------------------------------------------------
class ErroAPI(Exception):
    def __init__(self, codigo, mensagem):
        super().__init__(mensagem)
        self.codigo = codigo
        self.mensagem = mensagem


def chamar_api(metodo, caminho, token, versao, dados=None):
    """Chama a Graph API e devolve o JSON. Erro vira ErroAPI com o código HTTP."""
    url = f"https://graph.facebook.com/{versao}/{caminho}"
    if metodo == "GET":
        params = dict(dados or {})
        params["access_token"] = token
        url = url + "?" + urllib.parse.urlencode(params)
        pedido = urllib.request.Request(url, method="GET")
    else:
        corpo = dict(dados or {})
        corpo["access_token"] = token
        pedido = urllib.request.Request(
            url,
            data=urllib.parse.urlencode(corpo).encode("utf-8"),
            method="POST",
        )
    try:
        with urllib.request.urlopen(pedido, timeout=30) as resposta:
            return json.loads(resposta.read().decode("utf-8"))
    except urllib.error.HTTPError as e:
        detalhe = e.read().decode("utf-8", "replace")[:500]
        raise ErroAPI(e.code, detalhe)
    except urllib.error.URLError as e:
        raise ErroAPI(0, str(e))


def contar_respostas(comment_id, token, versao):
    """Quantas respostas o comentário já tem (reply_count)."""
    dados = chamar_api("GET", f"{comment_id}/comments", token, versao,
                       {"summary": "true", "limit": "0"})
    return int(dados.get("summary", {}).get("total_count", 0))


def postar_resposta(comment_id, texto, token, versao):
    """Posta a resposta no comentário. Devolve o reply_id."""
    dados = chamar_api("POST", f"{comment_id}/comments", token, versao,
                       {"message": texto})
    return dados.get("id")


# --------------------------------------------------------------------------
# Anotações (vistos.md e estado.md)
# --------------------------------------------------------------------------
def anotar(caminho, linha):
    with open(caminho, "a", encoding="utf-8") as f:
        f.write(linha + "\n")


def agora_txt():
    return datetime.now().strftime("%Y-%m-%d %H:%M")


# --------------------------------------------------------------------------
# Uma rodada
# --------------------------------------------------------------------------
def rodada(dry_run=False):
    estado = ler_estado()
    campos, linhas = ler_fila()

    if canal_bloqueado(estado):
        print(f"[{agora_txt()}] Facebook bloqueado até "
              f"{estado['facebook_bloqueado_ate']} (403/429 anterior). Nada a fazer.")
        return

    # Quanto ainda pode enviar nesta hora / neste dia
    pode_hora = MAX_POR_HORA - quantos_envios(estado, 1)
    pode_dia = MAX_POR_DIA - quantos_envios(estado, 24)
    pode = min(pode_hora, pode_dia)
    print(f"[{agora_txt()}] Orçamento Facebook: pode enviar {max(pode, 0)} agora "
          f"({quantos_envios(estado, 1)}/{MAX_POR_HORA} na hora, "
          f"{quantos_envios(estado, 24)}/{MAX_POR_DIA} no dia).")
    if pode <= 0:
        print("Orçamento cheio. Aguardando a próxima janela.")
        return

    itens = proximos_itens(linhas, pode)
    if not itens:
        print("Nenhum item pendente executável na fila.")
        return

    env = ler_env()
    token = env.get("META_ACCESS_TOKEN", "")
    versao = env.get("META_GRAPH_VERSION", "v21.0")
    if not dry_run and not token:
        print("ERRO: META_ACCESS_TOKEN não encontrado no .env. "
              "Crie o .env a partir do .env.example (ver INSTALACAO.md).")
        return

    for item in itens:
        texto = texto_do_item(item)
        if not texto:
            print(f"- {item['id']}: texto pronto não encontrado em "
                  f"textos/{item.get('texto_pronto_em')}. Pulando.")
            continue

        if dry_run:
            print(f"- [dry-run] enviaria {item['id']} ({item.get('idioma')}) "
                  f"no comentário {item['comment_id']}: {texto[:90]}...")
            continue

        # 1) Confere se ainda está sem resposta (nunca responder duas vezes)
        try:
            ja_tem = contar_respostas(item["comment_id"], token, versao)
        except ErroAPI as e:
            print(f"- {item['id']}: erro ao verificar o comentário "
                  f"(HTTP {e.codigo}). Pulando nesta rodada.")
            if e.codigo in (403, 429):
                bloquear_canal(estado)
                break
            continue
        if ja_tem > 0:
            print(f"- {item['id']}: comentário já tem {ja_tem} resposta(s). "
                  "Não vou responder de novo.")
            continue

        # 2) Posta a resposta (com no máximo 1 nova tentativa após readback)
        reply_id = None
        for tentativa in (1, 2):
            try:
                reply_id = postar_resposta(item["comment_id"], texto, token, versao)
                break
            except ErroAPI as e:
                print(f"- {item['id']}: erro ao postar (HTTP {e.codigo}, "
                      f"tentativa {tentativa}): {e.mensagem[:200]}")
                if e.codigo in (403, 429):
                    bloquear_canal(estado)
                    reply_id = None
                    break
                # Erro incerto: relê antes de tentar de novo (pode ter postado)
                try:
                    if contar_respostas(item["comment_id"], token, versao) > 0:
                        print(f"- {item['id']}: readback confirmou que postou.")
                        reply_id = "confirmado-readback"
                        break
                except ErroAPI:
                    pass
                if tentativa == 2:
                    print(f"- {item['id']}: não postou. Fica pendente na fila.")
        if canal_bloqueado(estado):
            salvar_estado(estado)
            break
        if not reply_id:
            continue

        # 3) Marca na fila, anota em vistos.md e estado.md
        item["status"] = "enviado"
        item["tentativas"] = str(int(item.get("tentativas") or 0) + 1)
        nota = f"enviado {agora_txt()} via central.py, reply_id {reply_id}"
        item["observacao"] = (item["observacao"] + " | " if item.get("observacao")
                              else "") + nota
        salvar_fila(campos, linhas)
        anotar(VISTOS, f"- {agora_txt()} {item['id']} "
                       f"{item['comment_id']} → {reply_id}")
        anotar(ESTADO_MD, f"- {agora_txt()} {item['id']} ({item.get('idioma')}) "
                          f"enviado, reply_id {reply_id}")
        estado["envios"].append(datetime.now().isoformat(timespec="seconds"))
        salvar_estado(estado)
        print(f"- {item['id']} ({item.get('idioma')}) ENVIADO, reply_id {reply_id}")


def bloquear_canal(estado):
    """HTTP 403/429: para o Facebook até o fim do dia, sem repetir."""
    fim_do_dia = datetime.now().replace(hour=23, minute=59, second=59)
    estado["facebook_bloqueado_ate"] = fim_do_dia.isoformat(timespec="seconds")
    salvar_estado(estado)
    anotar(ESTADO_MD, f"- {agora_txt()} Facebook devolveu 403/429: "
                      "canal parado até o fim do dia.")
    print("Facebook devolveu 403/429: canal parado até o fim do dia.")


# --------------------------------------------------------------------------
# Programa principal
# --------------------------------------------------------------------------
def main():
    parser = argparse.ArgumentParser(description="Central Midiastore")
    parser.add_argument("--dry-run", action="store_true",
                        help="só mostra o que faria, sem postar nada")
    parser.add_argument("--uma-rodada", action="store_true",
                        help="roda uma rodada e sai (sem loop)")
    parser.add_argument("--intervalo", type=int, default=15,
                        help="minutos entre rodadas no loop (padrão: 15)")
    args = parser.parse_args()

    if args.dry_run or args.uma_rodada:
        rodada(dry_run=args.dry_run)
        return

    print(f"Central Midiastore rodando. Rodada a cada {args.intervalo} min. "
          "Ctrl+C para parar.")
    while True:
        try:
            rodada(dry_run=False)
        except KeyboardInterrupt:
            print("\nParado pelo usuário.")
            sys.exit(0)
        except Exception as e:  # nunca deixa o loop morrer por um erro bobo
            print(f"[{agora_txt()}] Erro inesperado na rodada: {e}")
        time.sleep(args.intervalo * 60)


if __name__ == "__main__":
    main()
