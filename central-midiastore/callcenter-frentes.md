# Central de Atendimento Midiastore — 20 frentes fixas

Versão 1 — 2026-12-05. Cada frente tem busca, idioma e canal definidos.
A frente NÃO pesquisa o dia inteiro: ela repõe a fila 1 vez por dia, de manhã
(ver `fila-midiastore-SOP.md` §5). No resto do dia, o trabalho é executar o
lote do despachante (`despachante.py`), não re-pesquisar.

Regras de todas as frentes: ajuda real primeiro, tom junto ("poxa, eu li seu
comentário, você tá precisando de uma ajuda, o Midiastore resolve o seu
problema"), na língua da pessoa. Facebook = link clicável do Play
(https://play.google.com/store/apps/details?id=com.rdf112.midiastore).
Instagram = "pesquisa Midiastore no Google Play" / "link na bio" (link não
fica clicável). Threads = máx. 500 caracteres. Fórum = nome do app, sem link
direto na 1ª resposta. iPhone = ajuda pura, nunca empurrar o app (Android
only). Desbloqueio de senha/conta/PIN = ajuda pura, nunca prometer desbloqueio,
nunca pedir senha/OTP/PIN.

## Frentes por idioma (busca + resposta em Facebook/Instagram/Threads)

| # | Frente | Idioma | Onde buscar | Arquivo-base |
|---|--------|--------|-------------|--------------|
| 1 | PT | português | Instagram, Facebook, Threads | callcenter-frente-pt-2026-12-05.md |
| 2 | EN | inglês | Facebook, Instagram, Threads | callcenter-frente-en-2026-12-05.md |
| 3 | ES | espanhol | Facebook, Threads, Instagram | callcenter-frente-es-2026-12-05.md |
| 4 | FR | francês | Facebook (Christophine IA, Laurisse Digital) | callcenter-frente-fr-de-it-2026-12-05.md |
| 5 | DE | alemão | Instagram (The Handyman), Facebook | callcenter-frente-fr-de-it-2026-12-05.md |
| 6 | IT | italiano | Instagram (InsiDealer) | callcenter-frente-fr-de-it-2026-12-05.md |
| 7 | HI | hindi/Hinglish | Facebook Reels | callcenter-frente-hi-id-ar-2026-12-05.md |
| 8 | ID | indonésio | Instagram, Facebook, Threads | callcenter-frente-hi-id-ar-2026-12-05.md |
| 9 | AR | árabe | Facebook Reels | callcenter-frente-hi-id-ar-2026-12-05.md |
| 10 | RU | russo | Instagram, Facebook | callcenter-frente-ru-tr-vi-2026-12-05.md |
| 11 | TR | turco | Facebook Reels | callcenter-frente-ru-tr-vi-2026-12-05.md |
| 12 | VI | vietnamita | Facebook Reels | callcenter-frente-ru-tr-vi-2026-12-05.md |
| 13 | TH | tailandês | Facebook Reels | callcenter-frente-th-ja-2026-12-05.md |
| 14 | JA | japonês | Instagram, Threads | callcenter-frente-th-ja-2026-12-05.md |

Palavras de busca por idioma (exemplos): PT "memória cheia / celular travando /
liberar espaço"; EN "phone storage full / slow phone"; ES "memoria llena /
celular lento"; FR "mémoire saturée / mémoire pleine"; DE "Speicher voll /
Handy langsam"; IT "memoria piena"; HI "phone storage full / WhatsApp bhar
gaya"; ID "memori HP penuh"; AR "الذاكرة ممتلئة"; RU "память заполнена";
TR "depolama dolu"; VI "bộ nhớ đầy"; TH "หน่วยความจำเต็ม"; JA "ストレージがいっぱい".

## Frentes por canal (fóruns, grupos, criadores, contas próprias)

| # | Frente | Canal | Como funciona |
|---|--------|-------|---------------|
| 15 | Fóruns Samsung | Samsung Members BR/LATAM | Navegador, sessão RodolfoBarbosa (srodolfobarbosa@gmail.com). Máx. 15/dia. Textos prontos em `forum-respostas-prontas-2026-12-05.md`. |
| 16 | Fóruns Xiaomi | Xiaomi Community (c.mi.com) | Precisa de conta Mi grátis. Público central do Midiastore (Redmi). Sem link na 1ª. |
| 17 | Fóruns Motorola | Lenovo/Motorola Community, XDA, Quora | XDA e Quora precisam de conta grátis. Verificar se o tópico está aberto (alguns estão read-only/locked). |
| 18 | Grupos Facebook | Xiaomi Fãs BR (189 mil membros, aberto), Moto E7, Samsung Technical (fechado — Rodolfo precisa entrar), Android Help (fechado, sem propaganda) | Responder dentro do grupo, como Rodolfo Barbosa. Grupo fechado = sem acesso até ele entrar. |
| 19 | Criadores | Christophine IA (6.300 comentários), Oga Sunny (710), Excel Tv (5.300), TecnoBram (200), Jancarloodc (480), Cristian Ridzer, The Handyman | Contato 1º por comentário público no Reel-alvo, DM só se responder ou Rodolfo aprovar. NUNCA sem aval do Rodolfo, nunca prometer pagamento. Lista em `midiastore-criadores-contato-2026-12-05.md`. |
| 20 | Contas próprias | @aconteceunobr, @noticias_do_bem_, @rodolfo_thalhes, Facebook perfil Rodolfo Barbosa, Página CRBnotícias (1242723582252912) | Checar comentários novos sem resposta a cada rodada (leitura via CLI, barata). Responder na hora quando houver. CRBnotícias: post agendado 2026-12-05 19h (scheduled_post_id 122149214763381667) — checar os comentários dele depois que publicar. |

## O que cada frente entrega na reposição (1x/dia)
Máx. 5 itens novos por frente, só quem: (a) tem pergunta direta sem resposta,
(b) não está em `vistos.md` nem na fila, (c) tem canal viável ou está marcado
`sem-canal`. Cada item entra na fila com: id, canal, plataforma, idioma, URL,
comment_id, problema, ponteiro do texto pronto, prioridade. Nada de entrar na
fila: criador de dica/anúncio, desabafo sem pergunta, comentário violento.
