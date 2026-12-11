# Instalação no Windows — Central Midiastore

Passo a passo curto para o Rodolfo / Antigravity ligarem a central no PC.

## 1. Baixar o pacote

No terminal (PowerShell ou CMD), na pasta onde quer deixar a central:

```bat
git clone <url-do-repositorio>
cd central-github
```

(Se o pacote já estiver no PC, é só abrir a pasta dele.)

## 2. Conferir o Python

```bat
python --version
```

Precisa ser 3.10 ou mais novo. Não precisa instalar nenhuma biblioteca:
o `central.py` usa só a biblioteca padrão.

## 3. Criar o arquivo `.env` com o token

Copie o modelo e preencha com o token que **já está no `.env` local do PC**
(o mesmo `META_ACCESS_TOKEN` usado nas integrações da Meta):

```bat
copy .env.example .env
notepad .env
```

No Bloco de Notas, troque o valor de `META_ACCESS_TOKEN` pelo token de
verdade e salve. **Nunca** cole esse token em código, commit ou chat —
o `.gitignore` já impede o `.env` de ir para o GitHub.

## 4. Testar sem postar nada

```bat
python central.py --dry-run
```

Isso só mostra quais respostas sairiam, sem postar. Confira se os itens e
os textos fazem sentido.

## 5. Rodar de verdade

Uma rodada só, para validar o token:

```bat
python central.py --uma-rodada
```

Se sair resposta e a fila marcar `enviado`, está funcionando. Aí rode o
loop contínuo (rodada a cada 15 minutos, respeitando 5/hora e 25/dia):

```bat
python central.py
```

Para parar: `Ctrl+C`. Para deixar rodando sozinho todo dia, o Antigravity
pode agendar esse comando no Agendador de Tarefas do Windows.

## Se der erro

- **"META_ACCESS_TOKEN não encontrado"** → o `.env` não foi criado ou está
  sem o token (passo 3).
- **HTTP 403/429** → a Meta limitou o canal; o programa para o Facebook até
  o fim do dia sozinho. Não force reenvio.
- **Erro de permissão do token** → o token pode ter expirado (vale ~60 dias)
  ou não ter permissão de comentar. Gere um token novo no painel da Meta,
  atualize o `.env` e teste de novo com `--uma-rodada`.
- Antes de qualquer push para o GitHub, confira que o `.env` **não** está
  na lista de arquivos (`git status`).
