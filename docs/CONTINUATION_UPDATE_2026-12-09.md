# Snapshot de continuidade — Midiastore v3.0.0 — 2026-12-09

## Estado confirmado

- Branch `feat/v3.0.0-cerebro-offline`, HEAD `cee64c9`.
- GitHub Actions [run 48270508270](https://github.com/srodolfobarbosa-afk/midiastory-/actions/runs/48270508270) está verde no SHA atual: auditoria de governança, testes de domínio/app, compilação Kotlin, APK Debug, APK Release assinado, AAB assinado e gate de tamanho.
- Release AAB: `20.761.802` bytes (`19,80 MiB`), abaixo do limite de `26 MiB`. Release APK: `32.058.019` bytes. Downloads em `C:\Users\rodolfo\Downloads\midiastore-v3.0.0-ci\run-48270508270\`.
- SHA-256 do APK `3752696df1bc61410e7ccdddafcff20f50597cf59707b27a4207231dc8262409`; o valor coincide com `app-release.apk.sha256` do CI.
- Auditoria Node local: 435 chaves em cada um dos 15 catálogos, paridade aprovada e zero texto visível `MediaStore`; `git diff --check` aprovado. Gradle não foi executado localmente.

## Correções no ciclo de CI

- Commit de produto `0bd107c`; correções em `10042a6` e `cee64c9` alinharam Glance 1.1.1 e LiteRT-LM 0.20.1 às APIs realmente publicadas.
- LiteRT-LM 0.20.1 não expõe `finishReason` em cada mensagem do stream. Para evitar o corte do contexto, Maria estima o orçamento antes da geração via `getTokenCount()`, recria a conversa com margem, limita saída a 384 tokens e entrada a 1.200 caracteres.

## Pendências de QA físico

- `adb devices -l` retornou lista vazia; instalação no novo Motorola, inspeção visual e validação de logcat/crashes não foram feitas.
- `apksigner` local também não executou porque não há JDK no PATH. Não desinstalar a versão existente. Com o aparelho conectado/autorizado, confirmar pacote e assinatura e tentar `adb install -r` apenas quando compatível.

## Limites conhecidos e preservação

- Share Sheet executa OCR local e guarda texto extraído como registro protegido no índice FTS5; a imagem original não é copiada para o armazenamento privado.
- Monitor semanal avisa por armazenamento acima de 85% ou mais de 1,5 GB de vídeos recentes; não calcula duplicatas por hash em background.
- Preservar `.firebase/`, a alteração preexistente em `docs/MOTOR_CRESCIMENTO_META.md` e a tag `v2.8.2-carbon-baseline`.
