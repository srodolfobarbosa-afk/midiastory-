# SOP — Executor da fila Midiastore (lote, sem re-pesquisa)

Versão 1 — 2026-12-05. Para o subagente executor (1 por dia por canal). Nunca publicar nada fora desta rotina sem aval do Rodolfo.

## 0. Princípio
Pesquisar 1 vez → fila → enviar em lote. Quem executa NÃO pesquisa de novo: lê a fila, envia, marca. A pesquisa só volta 1 vez por dia, de manhã, para repor a fila.

## 1. Arquivos
- Fila: `~/workspace/goals/instagram-and-facebook-cross-posting-for-aconteceunobr/hidden_files/fila-midiastore.csv`
- Já respondidos (dedupe): `.../hidden_files/midiastore-ajuda-vistos.md`
- Textos prontos: coluna `texto_pronto_em` da fila aponta o relatório (em `.../hidden_files/` ou `~/workspace/instagram/repost/`).
- Plano: `~/workspace/your_files/automacao-larga-escala-midiastore.md`

## 2. Orçamento do dia (não passar — é o que evita o ban)
- Facebook (perfil Rodolfo Barbosa): máx. 25/dia, 1 a cada 5–10 min, máx. 5/hora.
- Threads (@rodolfo_thalhes): máx. 20/dia, 1 a cada 10 min.
- Instagram (resposta a comentário nas 3 contas): máx. 40/dia.
- Fórum (por fórum): máx. 15/dia, 1 a cada 5–10 min.
- Se qualquer envio voltar HTTP 403 ou 429: parar o canal no dia, marcar o item `bloqueado`, não repetir. Voltar no dia seguinte.

## 3. Passo a passo do lote
1. Abrir a fila e filtrar `status=pendente`, ordenar por `prioridade` (1 primeiro).
2. Conferir dedupe: o `comment_id` está em `midiastore-ajuda-vistos.md` ou já tem status `enviado` na fila? Se sim, pular (não responder 2 vezes).
3. Para cada item, até o orçamento do canal: re-ler o comentário exato no post (a pessoa pode já ter sido ajudada por outro; o post pode ter sido apagado — bebê e "Ache o Erro" foram apagados pelo Rodolfo).
4. Pegar o texto pronto no arquivo da coluna `texto_pronto_em`, adaptar ao comentário exato, na língua da pessoa, tom junto ("poxa, eu li seu comentário..."), ajuda real primeiro, Midiastore só se fizer sentido (celular cheio/travando; iPhone = ajuda pura; desbloqueio de senha/conta = ajuda pura, nunca prometer desbloqueio, nunca pedir senha/OTP/PIN).
5. Canal de envio:
   - Facebook: `facebook-cli post comments add --post-id <id> --text <texto> [--parent-comment-id <id>]` — link clicável do Play.
   - Instagram: `instagram-cli comment-reply` nas contas do Rodolfo — "pesquisa Midiastore no Google Play" / "link na bio" (link não fica clicável). Instagram NÃO cria comentário top-level em post de terceiros via CLI — itens marcados `SEM CANAL` ficam pendentes até decisão do Rodolfo.
   - Threads: via @rodolfo_thalhes, máx. 500 caracteres.
   - Fórum: navegador com a sessão salva (Samsung: perfil RodolfoBarbosa). Sem link direto na 1ª resposta — só o nome do app + "pesquisa Midiastore no Google Play".
6. Depois de cada envio: marcar na fila `status=enviado`, `tentativas+1`, anotar o ID/link da resposta na coluna `observacao`; anotar em `midiastore-ajuda-vistos.md`.
7. Itens com `DECISAO PENDENTE` (ex.: FB-027 VeryNiceGirl, comentário top-level) NÃO enviar sem aval do Rodolfo. Itens `criadores` (CR-*) NÃO contatar sem aval do Rodolfo e sem promessa de pagamento.

## 4. Fim do lote
- Salvar relatório do dia em `.../hidden_files/midiastore-ajuda-AAAA-MM-DD-lote.md`: quantos enviados por canal, quem, IDs/links, quantos bloqueados e por quê.
- Reportar no chat principal só se houver envio novo (regra do cron).
- Nunca apagar linha da fila: status é `pendente`, `enviado`, `bloqueado`, `pulado` ou `sem-canal`.

## 5. Reposição da fila (1 vez por dia, de manhã)
- Subagente de busca (separado do executor): várias buscas, 14 idiomas, Facebook/Instagram/Threads/Google/fóruns.
- Só entra na fila quem: (a) tem pergunta direta sem resposta, (b) não está em `vistos.md` nem na fila, (c) tem canal viável ou está marcado `sem-canal`.
- Não entrar na fila: criador de dica/anúncio, desabafo sem pergunta, comentário violento, iPhone com push de Midiastore (entra como ajuda pura, sem app).
