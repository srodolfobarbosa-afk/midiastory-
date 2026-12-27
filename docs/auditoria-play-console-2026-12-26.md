# Auditoria Play Console e crescimento — 2026-12-26

Escopo somente leitura. `git status` mostrou `main...origin/main` sem alterações locais. Não rodei build/testes. O contexto Supabase caiu no fallback local por falta de token. Também não executei `goal-growth-engine.mjs`: ele grava outro documento e abre um edit na Play Developer API, fora da única escrita autorizada.

## 1. Top 5 gargalos e hipóteses

| Prioridade | Fato observado | Hipótese / limite |
|---|---|---|
| 1 — conversão da ficha | `scripts/play-update-store-listings.mjs:179-220` descrevia o app como “Studio” e anunciava editor/ferramentas. O mapa de idiomas não continha Indonésio; a primeira publicação confirmou que a Play API aceita `id`, mas rejeita `id-ID`. | A cópia foi alinhada ao limpador e agora inclui Indonésio em `id`. O efeito em conversão precisa ser medido na Play; não atribuir os 13% à copy sem separar impressão, visitante e aquisição. |
| 2 — métrica confundida com aquisição | O identificador informado é `ACTIVE_USERS_ALL_UNIQUE_PER_INTERVAL`. | Esse nome representa usuários ativos únicos por intervalo; não comprova instalações novas. Os números informados de 6–22/dia não podem ser classificados como downloads até exportar Aquisição. |
| 3 — compatibilidade potencial | `app/build.gradle.kts:58-64` define `minSdk=29` e restringe ABI a `arm64-v8a`. | Android anterior ao 10 e aparelhos somente 32-bit podem ficar fora do alcance. O impacto em BR/ID depende do catálogo de dispositivos e da distribuição real; não está provado. |
| 4 — alcance vs. conversão sem separação | Não há export de impressões, visitantes, aquisições, origem ou taxa de conversão no material consultado. | Ainda não dá para saber se falta tráfego/visibilidade ou se a ficha recebe visitas e converte pouco. Não atribuir o problema ao código antes dessa separação. |
| 5 — retenção/estabilidade sem prova | Não encontrei integração Crashlytics/Sentry no build e fontes pesquisados. Play Android vitals continua sendo a fonte necessária para crashes/ANRs. | Falhas na primeira abertura ou desinstalações podem reduzir crescimento, mas não há evidência local de que estejam ocorrendo. |

## 2. Releases, compatibilidade e Billing

- **3.0.0:** `docs/CONTINUATION_HANDOFF.md:609-638` registra `versionCode=36`, CI e QA descritos em dezembro. Isso não comprova publicação ou aquisição na Play Console.
- **3.0.1:** o histórico Git contém os commits `a3160ac` e `abd2dc7` de 11/12, e `app/build.gradle.kts` nesses commits registra `versionCode=37`, `versionName=3.0.1`. Não há tag `v3.0.1` nem prova local de publicação/track no Console.
- **3.1.0:** `app/build.gradle.kts:60-64` contém `versionCode=38`, `versionName=3.1.0`, `arm64-v8a`; a tag Git `v3.1.0` aponta para release vc 38 em 12/12/2026. Isso confirma fonte/tag, não métricas nem estado atual do Console.
- **Permissões/países:** Manifesto declara permissões granulares de mídia e acesso visual selecionado; microfone está como hardware opcional. Não encontrei bloqueio por país no código inspecionado. Disponibilidade BR/ID e exclusões por dispositivo são configuração/relatório do Console.
- **Billing:** dependência `billing-ktx:9.2.1` (`app/build.gradle.kts:154`); IDs mensal, anual e lifetime em `ProScreen.kt:50-63`; o gateway chama `verify-play-purchase` (`AndroidPlayBillingGateway.kt:345-388`). Código não prova que os produtos, preços e ofertas estejam ativos e disponíveis na Play Console. Billing afeta receita Pro após instalação; não é explicação comprovada para aquisição baixa.

## 3. Divergências críticas

1. O script de ficha mantém posicionamento e promessas de Studio que conflitam com a direção aprovada do produto; também não fornece locale indonésio, embora existam recursos e assets `values-in`/`store-screenshots/id`.
2. A documentação-base não acompanhava as releases: `docs/INDICE_MESTRE.md` ainda aponta baseline v2.8.2 (24/11) e o handoff local termina em v3.0.0 (09/12). Nesta branch, `CHANGELOG.md` agora registra v3.1.0/vc38 (tag) e v3.0.1/vc37 (commits de fonte); isso não prova publicação na Play Console.
3. Fonte, tag e handoff não substituem a confirmação das tracks e dos números de Aquisição no Console.

## 4. Próximos 3 PRs mínimos

1. **Alinhar a ficha de loja:** remover claims de Studio/editor e adicionar copy `id` coerente com recursos realmente lançados. Aceite: título, descrição curta/longa e locale passam validação estática; prévia do diff não anuncia recurso ausente; publicação remota fica fora do PR.
2. **Fechar a lacuna de compatibilidade:** usar relatório de dispositivos antes de ampliar ABI. Se houver aparelhos relevantes excluídos e as dependências nativas suportarem, incluir o ABI apropriado. Aceite: AAB lista os ABIs acordados, catálogo mostra cobertura esperada e instalação/inferência são verificadas nos ABIs incluídos.
3. **Adicionar gate de consistência de release:** validar em CI `versionName/versionCode`, notas da release, ABIs e locales presentes na fonte de metadata. Aceite: o gate falha quando a documentação ou listing source não representa a versão/capacidades do app.

## 5. Exports do Play Console necessários

1. **Aquisição da ficha (CSV):** 28/11–25/12, granularidade diária; país e idioma da ficha, origem/canal, impressões, visitantes, aquisições/instaladores e taxa de conversão. Separar 7 dias antes/depois de cada release, se o relatório permitir.
2. **Android vitals (CSV/relatórios):** crashes e ANRs, taxa e usuários afetados, por `versionCode`, país, modelo do dispositivo e versão Android, no mesmo período e com recortes dos lançamentos.
3. **Retenção/desinstalações (CSV):** novos instaladores separados de ativos únicos; retenção por coorte (D1/D7/D28, conforme disponível), desinstalações e perdas por país e versão.
4. **Para validar ABI/minSdk:** catálogo de dispositivos suportados/não suportados com motivo, ABI e versão Android.

**Conclusão:** há uma falha concreta na fonte de metadata da ficha e uma restrição concreta de compatibilidade; o efeito de ambas nas instalações ainda é hipótese. Os exports de Aquisição, Vitals e Retenção são necessários para ordenar as correções por impacto financeiro.

## Follow-up de correção local — 2026-12-26

- O histórico Git confirma `v3.0.1` em `a3160ac`/`abd2dc7` com vc37; a tag `v3.1.0` confirma vc38. Nenhum dos dois dados confirma publicação/track no Console.
- Foi encontrada uma segunda fonte ASO, `scripts/play-aso-15-idiomas.mjs`, com claims antigos de `<7 MB`, cache, fotos parecidas/IA e compressor. Ela agora é a fonte canônica de 15 locales, incluindo `id` (Indonésio); `play-update-store-listings.mjs` reutiliza o mesmo mapa. A copy descreve somente uso de armazenamento, arquivos grandes, duplicatas SHA-256, revisão/consentimento Android e análise local.
- Os dois scripts agora fazem prévia local sem credenciais, rede ou escrita. Atualizar a ficha requer `--commit`; o script de 15 idiomas separa a leitura de reviews e a escrita da fila. Não executei os scripts nem publiquei metadata.
- Adicionei `scripts/verify-release-metadata.mjs` e `.github/workflows/store-metadata-contract.yml`. O gate local passou: Gradle/changelog 3.1.0 (vc38), ABI `arm64-v8a`, locales `pt-BR`, `en-US`, `id`, sem claims Studio/editor/cache/tamanho não verificado. Sintaxe JavaScript verificada; Gradle/testes não executados.
- Não ampliei ABIs: o AAR LiteRT-LM 0.20.1 não está em cache local e ainda faltam dados do catálogo de dispositivos. O campo `language` da Android Publisher API usa tags BCP-47 ([documentação oficial de listings](https://developers.google.com/android-publisher/api-ref/rest/v3/edits.listings)).
- A ficha ao vivo continua sem validação. Antes de usar `--commit`, comparar os textos com a listing atual e revisar os exports de Aquisição, Vitals e Retenção listados acima.
- O registro de memória Supabase não foi salvo porque `SUPABASE_ACCESS_TOKEN` não está disponível; o resumo foi acrescentado à timeline local.

## Atualização 2026-12-27 — dados de conversão e bloqueio de locale

- O proprietário informou 13% de conversão e estes pontos do gráfico: navegação no Play 21 impressões em 01/12, 154 em 19/12 e 88 em 24/12; “Pagas e diretas” 144 em 22/12, 104 em 23/12 e 5 em 24/12. Faltam registros exibidos em 30/11 e 25/12. Sem CSV, não há contagem de visitantes, cliques ou aquisições para fechar o funil.
- O Play atualizou os relatórios de Store listing em julho de 2026: CTR é visitantes que clicaram Install/Open/Pre-register; a métrica legada “Store listing conversion rate” é visitantes que instalaram. Os 13% precisam ser comparados com a mediana e quartis do peer set antes de serem chamados de baixos.
- A primeira tentativa real de publicar a ficha falhou com HTTP 400 porque a API rejeitou `id-ID`; o script apagou o edit sem publicar alterações. Corrigi para `id`, idioma indonésio aceito pela Play, e acrescentei uma allowlist estática. A segunda tentativa confirmou `editCommitted: true` e atualizou os 15 locales no [run 52066748186](https://github.com/srodolfobarbosa-afk/midiastory-/actions/runs/52066748186).
- A Play define “Paid and direct” como aquisições provenientes de anúncio, referral ou busca de marca. Confirme o título exato do gráfico: essa categoria por si só não prova que os picos de impressões vieram de Google Ads.
