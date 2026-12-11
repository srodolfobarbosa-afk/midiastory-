#!/usr/bin/env python3
"""Despachante único da Central de Atendimento Midiastore.

Lê a fila (fila-midiastore.csv), aplica os bloqueios do dia e os orçamentos
por canal, e entrega ao executor um PACOTE FECHADO (lote JSON + MD) com os
próximos itens por prioridade. O executor NÃO pesquisa de novo: ele lê o
pacote, lê o texto pronto apontado, re-lê o comentário exato, envia e marca.

Uso:
    python3 despachante.py               # gera o lote executável agora
    python3 despachante.py --amanha      # gera o lote do reset (06 dez)
    python3 despachante.py --estado      # só imprime os contadores

Saída: callcenter/lote-AAAA-MM-DD-HHMM.json e .md
Regras (de fila-midiastore-SOP.md):
  - Facebook: máx. 25/dia, 1 a cada 5-10 min, máx. 5/hora.
  - Threads: máx. 20/dia, 1 a cada 10 min, texto <= 500 caracteres.
  - Instagram: só reply a comentário nas contas do Rodolfo (máx. 40/dia);
    comentário top-level em post de terceiros NÃO tem canal via CLI.
  - Fórum: máx. 15/dia por fórum, 1 a cada 5-10 min, sem link direto na 1ª.
  - 403/429 num canal = canal parado no dia, sem repetir.
  - Itens CR-* (criadores) e FB-027 (decisão pendente) NUNCA entram no lote
    sem aval do Rodolfo.
"""
import csv
import json
import re
import sys
from collections import Counter
from datetime import datetime
from pathlib import Path

BASE = Path(__file__).resolve().parent.parent  # hidden_files/
FILA = BASE / "fila-midiastore.csv"
VISTOS = BASE / "midiastore-ajuda-vistos.md"
OUTDIR = Path(__file__).resolve().parent

# Bloqueios ativos — editar aqui quando um canal bloquear/liberar.
# Formato: canal -> (bloqueado?, motivo, libera_em)
BLOQUEIOS = {
    "facebook": (False, "reset confirmado 2026-12-06 12:02 — FB-001 enviado, reply 1475562330783472", ""),
    "threads": (True, "HTTP 429 limite diário desde 2026-12-05 ~07:47", "2026-12-06 (reset diário)"),
    "instagram": (False, "", ""),
    "samsung": (True, "sessão Samsung deslogada no navegador desde ~09:39 (ativa 09:26-09:29; reply redireciona para login)", "após login/restauração da sessão no navegador"),
    "xiaomi": (True, "sem sessão Mi no navegador — nenhuma conta logada", "após login no navegador"),
    "xda": (True, "sem sessão XDA no navegador — nenhuma conta logada", "após login no navegador"),
    "quora": (True, "sem sessão Quora no navegador — nenhuma conta logada", "após login no navegador"),
    "google": (False, "", ""),
}

ORCAMENTO = {  # por dia, por canal
    "facebook": 25,
    "threads": 20,
    "instagram": 40,
    "samsung": 15,
    "xiaomi": 15,
    "xda": 15,
    "quora": 15,
    "google": 15,
}

# Itens que nunca entram no lote automático
NUNCA = {"CR-001", "CR-002", "CR-003", "CR-004", "CR-005", "CR-006", "CR-007", "FB-027"}


def carregar_fila():
    with open(FILA, newline="", encoding="utf-8") as f:
        return list(csv.DictReader(f))


def ids_respondidos(rows):
    """IDs de comentários que JÁ receberam resposta nossa.

    Fonte 1: fila com status=enviado.
    Fonte 2: vistos.md, padrão '<comment_id> → <reply_id>' (só linhas com
    seta = resposta publicada). NÃO usar busca por substring em vistos.md:
    o arquivo mistura 'já respondidos' com 'candidatos vistos (não
    respondidos)' e o ID de um pendente aparece lá como candidato.
    """
    ids = {r["comment_id"] for r in rows if r["status"] == "enviado" and r["comment_id"]}
    if VISTOS.exists():
        txt = VISTOS.read_text(encoding="utf-8", errors="ignore")
        ids |= set(re.findall(r"(\d{10,})\s*→\s*\d+", txt))
    return ids


def montar_lote(amanha=False):
    rows = carregar_fila()
    respondidos = ids_respondidos(rows)
    lote, aguardando, sem_canal, pulados = [], [], [], []
    for r in rows:
        rid = r["id"]
        if r["status"] not in ("pendente", "pronto"):
            continue
        if rid in NUNCA or rid.startswith("CR-"):
            pulados.append((rid, "aguarda aval do Rodolfo (criador ou decisão pendente)"))
            continue
        plat = r["plataforma"]
        bloqueado, motivo, libera = BLOQUEIOS.get(plat, (False, "", ""))
        if bloqueado and not amanha:
            aguardando.append((rid, plat, motivo, libera))
            continue
        if r["canal"] == "desbloqueio" and plat == "instagram":
            sem_canal.append((rid, "Instagram não cria comentário top-level em post de terceiros via CLI — só via navegador"))
            continue
        if plat == "instagram" and rid.startswith("IG-"):
            sem_canal.append((rid, "Instagram top-level em post de terceiros (prefixo IG-) — sem canal via CLI, só via navegador"))
            continue
        if r["comment_id"] in respondidos:
            pulados.append((rid, "comment_id já recebeu resposta nossa — não responder 2 vezes"))
            continue
        lote.append(r)
    # Prioridade 1 primeiro; dentro dela, menos tentativas primeiro.
    lote.sort(key=lambda r: (int(r["prioridade"] or "3"), int(r["tentativas"] or "0")))
    # Aplica orçamento por canal
    contagem = Counter()
    final = []
    for r in lote:
        plat = r["plataforma"]
        limite = ORCAMENTO.get(plat, 5)
        if contagem[plat] >= limite:
            aguardando.append((r["id"], plat, f"orçamento do dia cheio ({limite}/dia)", "próximo dia"))
            continue
        contagem[plat] += 1
        final.append(r)
    return final, aguardando, sem_canal, pulados


def salvar_lote(final, aguardando, sem_canal, pulados, amanha=False):
    agora = datetime.now().strftime("%Y-%m-%d-%H%M")
    tag = "amanha-reset" if amanha else "agora"
    dados = {
        "gerado_em": agora,
        "modo": tag,
        "total_no_lote": len(final),
        "por_canal": dict(Counter(r["plataforma"] for r in final)),
        "itens": [
            {
                "id": r["id"], "canal": r["canal"], "plataforma": r["plataforma"],
                "idioma": r["idioma"], "url_post": r["url_post"],
                "comment_id": r["comment_id"], "pessoa_problema": r["pessoa_problema"],
                "texto_pronto_em": r["texto_pronto_em"],
                "tentativas": r["tentativas"], "prioridade": r["prioridade"],
                "observacao": r["observacao"],
            }
            for r in final
        ],
        "aguardando_bloqueio_ou_orcamento": [
            {"id": i, "plataforma": p, "motivo": m, "libera": l} for i, p, m, l in aguardando
        ],
        "sem_canal_cli": [{"id": i, "motivo": m} for i, m in sem_canal],
        "pulados": [{"id": i, "motivo": m} for i, m in pulados],
    }
    pj = OUTDIR / f"lote-{agora}-{tag}.json"
    pj.write_text(json.dumps(dados, ensure_ascii=False, indent=2), encoding="utf-8")
    linhas = [f"# Lote {tag} — gerado {agora}", "",
               f"Total no lote: **{len(final)}** | Por canal: {dict(Counter(r['plataforma'] for r in final))}", "",
               "## Executor: para cada item, nesta ordem",
               "1. Re-ler o comentário exato no post (a pessoa pode já ter sido ajudada; o post pode ter sido apagado).",
               "2. Ler o texto pronto no arquivo da coluna `texto_pronto_em` e adaptar ao comentário exato, na língua da pessoa, tom junto.",
               "3. Enviar pelo canal indicado (Facebook = link clicável; Instagram = 'pesquisa Midiastore no Google Play'; Threads = máx. 500 caracteres; fórum = sem link direto na 1ª resposta, só o nome do app).",
               "4. Marcar na fila `status=enviado`, `tentativas+1`, anotar o ID/link da resposta; anotar em `midiastore-ajuda-vistos.md`.",
               "5. Se der HTTP 403/429: parar o canal no dia, marcar o item `bloqueado`, não repetir.", ""]
    for r in final:
        linhas.append(f"### {r['id']} — {r['plataforma']} / {r['idioma']} / prioridade {r['prioridade']}")
        linhas.append(f"- Post: {r['url_post'] or '(sem URL — ver arquivo do texto pronto)'}")
        linhas.append(f"- Comentário: {r['comment_id'] or '(ler no post)'} — {r['pessoa_problema']}")
        linhas.append(f"- Texto pronto em: `{r['texto_pronto_em']}`")
        linhas.append(f"- Tentativas: {r['tentativas']} | Obs: {r['observacao']}")
        linhas.append("")
    linhas.append(f"## Aguardando ({len(aguardando)}): bloqueio ou orçamento cheio — NÃO enviar agora")
    for i, p, m, l in aguardando:
        linhas.append(f"- {i} ({p}): {m} — libera: {l}")
    linhas.append("")
    linhas.append(f"## Sem canal via CLI ({len(sem_canal)}): só via navegador, com aval")
    for i, m in sem_canal:
        linhas.append(f"- {i}: {m}")
    linhas.append("")
    linhas.append(f"## Pulados ({len(pulados)})")
    for i, m in pulados:
        linhas.append(f"- {i}: {m}")
    pm = OUTDIR / f"lote-{agora}-{tag}.md"
    pm.write_text("\n".join(linhas), encoding="utf-8")
    return pj, pm, dados


def main():
    amanha = "--amanha" in sys.argv
    rows = carregar_fila()
    if "--estado" in sys.argv:
        print("total", len(rows))
        print("status", dict(Counter(r["status"] for r in rows)))
        print("pendente por plataforma", dict(Counter(r["plataforma"] for r in rows if r["status"] in ("pendente", "pronto"))))
        print("bloqueios", {k: v for k, v in BLOQUEIOS.items() if v[0]})
        return
    final, aguardando, sem_canal, pulados = montar_lote(amanha=amanha)
    pj, pm, dados = salvar_lote(final, aguardando, sem_canal, pulados, amanha=amanha)
    print(f"lote: {len(final)} itens -> {pj.name} / {pm.name}")
    print("por canal:", dict(Counter(r["plataforma"] for r in final)))
    print(f"aguardando: {len(aguardando)} | sem canal: {len(sem_canal)} | pulados: {len(pulados)}")


if __name__ == "__main__":
    main()
