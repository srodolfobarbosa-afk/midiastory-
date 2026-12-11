# Central Midiastore

Central que encontra pessoas com o celular cheio ou travando e responde com
ajuda real + o aplicativo **Midiastore** como solução, na língua da pessoa,
para ela baixar o app no Google Play:
https://play.google.com/store/apps/details?id=com.rdf112.midiastore

Funciona: comentando e ajudando de verdade, as instalações do Midiastore
subiram e passaram a vir também de fora do Brasil.

## O que tem neste pacote

| Arquivo | Para que serve |
|---|---|
| `AGENTS.md` | As regras completas do processo. **O agente (Antigravity/Codex/Gemini) lê isto primeiro.** |
| `central.py` | O programinha que posta as respostas do Facebook em loop, respeitando os limites (5/hora, 25/dia). Só biblioteca padrão do Python. |
| `despachante.py` | Lê a fila, aplica bloqueios e orçamentos, gera o lote executável do momento. |
| `fila-midiastore.csv` | A fila de pessoas para responder (status, comment_id, texto pronto, tentativas). |
| `fila-midiastore-SOP.md` | Manual de regras da fila. |
| `callcenter-frentes.md` | As 20 frentes fixas para repor a fila 1x por dia. |
| `textos/` | Textos prontos por idioma, um arquivo por frente; cada item da fila aponta o seu. |
| `INSTALACAO.md` | Passo a passo para ligar no Windows. |
| `.env.example` | Modelo do arquivo de segredos (o `.env` de verdade nunca vai para o GitHub). |

Durante o uso, o `central.py` cria e atualiza: `vistos.md` (quem já foi
respondido), `estado.md` (diário dos envios) e `central-estado.json`
(horários de envio e bloqueio do dia).

## Pré-requisitos

- **Python 3.10 ou mais novo** (só biblioteca padrão, nada para instalar).
- **Token da Meta Graph API** (`META_ACCESS_TOKEN`) no arquivo `.env` local,
  com permissão para comentar. Sem token, o `central.py` não posta —
  ele avisa e para. O token nunca fica no código nem no GitHub.
- A fila e os textos desta pasta (já vêm no pacote).

## Como rodar

```bash
# 1) Teste sem postar nada (mostra o que faria):
python central.py --dry-run

# 2) Uma rodada de verdade e sai:
python central.py --uma-rodada

# 3) Loop contínuo, rodada a cada 15 minutos (padrão):
python central.py

# Intervalo diferente, se quiser:
python central.py --intervalo 15
```

O programa respeita sozinho: máx. 5 envios/hora e 25/dia no Facebook,
confere se o comentário ainda está sem resposta antes de postar, para o
canal no dia se a API devolver 403/429, e marca tudo na fila depois de
enviar. As regras completas estão no `AGENTS.md`.
