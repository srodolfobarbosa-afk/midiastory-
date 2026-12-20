#!/usr/bin/env node
/**
 * MOTOR DE OPERAÇÃO CONTÍNUA 24H (Fábrica Autônoma Midiastore)
 * 
 * 🏛️ CONSTITUIÇÃO DE AUTONOMIA COGNITIVA, PERCEPÇÃO E EXECUÇÃO CONTÍNUA
 * (META FUNDAMENTAL: R$ 1.000.000,00 EM VENDAS REAIS NA GOOGLE PLAY)
 * 
 * Princípios Fundamentais:
 * 1. MENTALIDADE DE INVENÇÃO ONDE NÃO HÁ CAMINHO: Superar bloqueios por engenharia ativa.
 * 2. BUSCA CONTÍNUA PELA MAIOR IA DISPONÍVEL: Gemini 4 Argon, Gemini 3.8 Flash e Codex local.
 * 3. PERCEPÇÃO AUTÔNOMA E EXECUÇÃO DE PONTA A PONTA: Diagnosticar e agir do início ao fim.
 * 4. LEITURA OBRIGATÓRIA DO PASSADO ANTES DE AGIR (ZERO LOOP): public.memories e registrar-memoria.mjs.
 * 5. AUTO-CONSTRUÇÃO DO ECOSSISTEMA: Subagentes e ferramentas, protegendo a cota de 500 MB.
 * 6. COMPROMISSO COM O RESULTADO REAL: Destravar os 20 testadores, aprovação e escala de receita.
 * 
 * Ciclos de Manutenção:
 * - Monitoramento e blindagem do Supabase (cota de 500 MB e deduplicação)
 * - Auditoria dos 20 testadores fechados para o Google Play Console
 * - Heartbeat do Roteador Multi-LLM (Gemini 3.8 Flash / Argon / Codex)
 * - Registro contínuo de memórias e marcos no Supabase
 * 
 * Uso:
 *   node scripts/fabrica-autonoma-24h.mjs --once          (Executa 1 ciclo único de auditoria)
 *   node scripts/fabrica-autonoma-24h.mjs --interval 300  (Executa em loop a cada 5 minutos)
 */

import fs from "node:fs";
import path from "node:path";
import { execSync } from "node:child_process";
import { fileURLToPath } from "node:url";
import { checkAndMaintain } from "./supabase-maintenance.mjs";
import { executeWithFailover } from "./ai-failover-router.mjs";
import { executeTrinityPipeline } from "./trindade-ia.mjs";
import { executarConselhoTrindade } from "./conselho-trindade.mjs";
import { registrarMemoria } from "./registrar-memoria.mjs";
import { deploySite } from "./firebase-deploy-site.mjs";
import { generateTerminalFeed } from "./generate-terminal-data.mjs";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const projectRoot = path.resolve(__dirname, "..");
const token = process.env.SUPABASE_ACCESS_TOKEN;
if (!token) {
  throw new Error("SUPABASE_ACCESS_TOKEN ausente: configure o token antes de executar esta fábrica.");
}
const projectRef = process.env.SUPABASE_PROJECT_REF || "usmqtnlsaavxqguwrtix";
const campaignFile = path.join(projectRoot, "docs", "campaigns", "lista-20-testadores-google-play.txt");

async function runSql(query) {
  const res = await fetch(`https://api.supabase.com/v1/projects/${projectRef}/database/query`, {
    method: "POST",
    headers: {
      Authorization: `Bearer ${token}`,
      "Content-Type": "application/json",
    },
    body: JSON.stringify({ query }),
  });
  if (!res.ok) throw new Error(`HTTP ${res.status}: ${await res.text()}`);
  return res.json();
}

async function logHeartbeat(cycleNumber, details) {
  try {
    const escapedDetails = JSON.stringify(details).replace(/'/g, "''");
    const target = process.env.GITHUB_ACTIONS ? "UBUNTU_CLOUD" : "LOCAL_PC";
    await runSql(`
      INSERT INTO public.orchestrator_tasks (state_id, title, target, payload, status, created_at)
      VALUES (
        1, 
        'HEARTBEAT_CICLO_${cycleNumber}', 
        '${target}', 
        '${escapedDetails}', 
        'DONE', 
        NOW()
      );
    `);
  } catch (e) {
    console.warn(`[Ciclo #${cycleNumber}] Aviso ao gravar heartbeat no Supabase:`, e.message);
  }
}

async function auditTesters() {
  const rows = await runSql(`
    SELECT id, email, source, status, created_at, synced_to_play_at 
    FROM public.beta_testers 
    ORDER BY id ASC;
  `);

  const emails = rows.map(r => r.email.toLowerCase().trim()).filter(Boolean);
  const uniqueEmails = [...new Set(emails)];

  fs.mkdirSync(path.dirname(campaignFile), { recursive: true });
  fs.writeFileSync(campaignFile, uniqueEmails.join("\n"), "utf8");

  return {
    total: uniqueEmails.length,
    target: 20,
    remaining: Math.max(0, 20 - uniqueEmails.length),
    latest: uniqueEmails.slice(-3),
  };
}

async function runAutonomousCycle(cycleNumber) {
  const startTime = Date.now();
  const timestamp = new Date().toLocaleTimeString("pt-BR");
  console.log(`\n================================================================`);
  console.log(`🚀 [${timestamp}] INICIANDO CICLO AUTÔNOMO #${cycleNumber}`);
  console.log(`================================================================`);

  const cycleSummary = {
    cycle: cycleNumber,
    timestamp: new Date().toISOString(),
    steps: {},
  };

  // Etapa 1: Blindagem de Armazenamento do Supabase
  try {
    console.log(`\n[Etapa 1/4] Blindagem & Auditoria do Supabase...`);
    await checkAndMaintain();
    cycleSummary.steps.supabase = "OK";
  } catch (err) {
    console.error(`❌ Erro na Etapa 1:`, err.message);
    cycleSummary.steps.supabase = `ERROR: ${err.message}`;
  }

  // Etapa 2: Auditoria dos Testadores Fechados
  try {
    console.log(`\n[Etapa 2/4] Auditoria dos Testadores Fechados (Meta: 20)...`);
    const testersInfo = await auditTesters();
    console.log(`Testadores Ativos: ${testersInfo.total}/20 (${((testersInfo.total / 20) * 100).toFixed(0)}%)`);
    console.log(`Faltam para aprovação: ${testersInfo.remaining} testadores`);
    console.log(`Lista sincronizada em: ${campaignFile}`);
    cycleSummary.steps.testers = testersInfo;
  } catch (err) {
    console.error(`❌ Erro na Etapa 2:`, err.message);
    cycleSummary.steps.testers = `ERROR: ${err.message}`;
  }

  // Etapa 3: Ativação Cognitiva da LLM Construtora (Gemini 4 Argon / 3.8 Flash / Codex)
  try {
    console.log(`\n[Etapa 3/4] 🧠 LLM Construtora Autônoma Ativa (Planejamento & Criação)...`);
    
    // Ler histórico recente do Supabase para manter linha de raciocínio
    let recentMemories = [];
    try {
      const memRows = await runSql(`SELECT content FROM public.memories ORDER BY id DESC LIMIT 3;`);
      recentMemories = memRows.map(r => r.content);
    } catch (e) {
      console.warn("Aviso ao ler memórias:", e.message);
    }

    const prompt = `Você é o Agente Autônomo Construtor do Midiastore (com.rdf112.midiastore), operando em regime 24/7 rumo à meta de R$ 1.000.000,00 em vendas e no fechamento dos 20 testadores fechados na Google Play.
Contexto recente:
${recentMemories.join("\n")}

Ciclo atual: #${cycleNumber}.
Gere UMA entrega técnica concreta e inédita para o projeto:
Pode ser:
- Um artigo rico de SEO em docs/artigos/ (focado em como limpar WhatsApp, liberar memória no Android, fotos duplicadas)
- Um novo roteiro viral detalhado para Reels/TikTok em docs/campaigns/
- Um kit de mensagens de conversão para comunidades de tecnologia em docs/campaigns/
- Uma melhoria arquitetural documentada em docs/

Retorne APENAS um JSON válido no seguinte formato exato (sem blocos markdown em volta do JSON, mantendo o conteúdo conciso e objetivo em até 300 palavras para fechamento perfeito do JSON):
{
  "action": "Título claro e objetivo da entrega",
  "category": "SEO | MARKETING | OUTREACH | ARCHITECTURE",
  "filename": "docs/caminho/do/arquivo.md",
  "content": "Conteúdo prático e completo do arquivo",
  "summary": "1 frase explicando o impacto na meta de 20 testadores ou R$ 1 milhão"
}`;

    const aiResult = await executeWithFailover(prompt, { isCode: false });
    let parsed = null;
    try {
      const cleanJson = aiResult.content.replace(/^```json\s*/i, "").replace(/^```\s*/i, "").replace(/\s*```$/i, "").trim();
      parsed = JSON.parse(cleanJson);
    } catch (err) {
      console.warn("LLM retornou texto livre, adaptando para nota técnica:", err.message);
      parsed = {
        action: `Entrega Cognitiva do Ciclo #${cycleNumber}`,
        category: "MARKETING",
        filename: `docs/campaigns/entrega-ciclo-${cycleNumber}.md`,
        content: aiResult.content,
        summary: "Diretriz estratégica gerada pela LLM."
      };
    }

    // Gravar artefato no disco
    if (parsed.filename && parsed.content) {
      const fullPath = path.join(projectRoot, parsed.filename);
      fs.mkdirSync(path.dirname(fullPath), { recursive: true });
      fs.writeFileSync(fullPath, parsed.content, "utf8");
      console.log(`📝 Arquivo gerado pela LLM: ${parsed.filename}`);
    }

    // Gravar memória da ação
    await registrarMemoria({
      action: `[Ciclo #${cycleNumber}] ${parsed.action}`,
      studied: "Histórico de memórias recentes e gaps da meta de R$ 1M / 20 testadores",
      attempted: `Criação autônoma do artefato ${parsed.filename}`,
      errors: "Nenhum erro na geração",
      fixes: "Nenhuma correção necessária",
      conclusions: `${parsed.summary} (Provedor: ${aiResult.source})`
    });

    cycleSummary.steps.aiFleet = { provider: aiResult.source, action: parsed.action, filename: parsed.filename };

    // Atualização da Central do Terminal & Deploy no Firebase Hosting
    try {
      console.log(`\n[Live Dashboard] Atualizando telemetria em tempo real para docs/terminal.html...`);
      await generateTerminalFeed();
      console.log(`[Firebase Deploy] Publicando nova versão no Firebase Hosting...`);
      await deploySite();
      cycleSummary.steps.firebaseDeploy = "DEPLOY_SUCCESS";
    } catch (deployErr) {
      console.warn("Aviso na atualização do dashboard/deploy:", deployErr.message);
      cycleSummary.steps.firebaseDeploy = `WARNING: ${deployErr.message}`;
    }

    // Auto-commit e push git se houver alterações
    try {
      const gitStatus = execSync(`git -C "${projectRoot}" status --porcelain`, { encoding: "utf8" });
      if (gitStatus.trim()) {
        console.log("📦 Alterações detectadas pelo git. Realizando commit e push autônomo...");
        execSync(`git -C "${projectRoot}" add docs/`, { stdio: "pipe", timeout: 20000 });
        execSync(`git -C "${projectRoot}" commit -m "feat(autonomous-factory): [cycle-${cycleNumber}] ${parsed.action.replace(/"/g, '')}"`, { stdio: "pipe", timeout: 20000 });
        
        try {
          execSync(`git -C "${projectRoot}" push origin HEAD`, { stdio: "pipe", timeout: 45000 });
          console.log("🚀 Commit e push concluídos com sucesso pela Fábrica Autônoma!");
        } catch (pushErr) {
          console.warn("Aviso no push git:", pushErr.message);
        }
      }
    } catch (gitErr) {
      console.warn("Aviso no auto-commit git:", gitErr.message);
    }
  } catch (err) {
    console.warn(`⚠️ Aviso na Etapa 3:`, err.message);
    cycleSummary.steps.aiFleet = `ERROR: ${err.message}`;
  }

  // Etapa 4: Gravação do Heartbeat no Supabase
  const durationMs = Date.now() - startTime;
  cycleSummary.durationMs = durationMs;
  await logHeartbeat(cycleNumber, cycleSummary);

  console.log(`\n----------------------------------------------------------------`);
  console.log(`✅ [CICLO #${cycleNumber} CONCLUÍDO] Duração: ${(durationMs / 1000).toFixed(2)}s`);
  console.log(`----------------------------------------------------------------\n`);
}

async function checkAndProcessChatCommands() {
  try {
    const tasks = await runSql(`
      SELECT id, title, target, payload, status, created_at
      FROM public.orchestrator_tasks
      WHERE target IN ('CODEX', 'LOCAL_PC', 'CHAT_COMMAND', 'CONSELHO_TRINDADE') AND status = 'PENDING'
      ORDER BY id ASC
      LIMIT 1;
    `);

    if (!tasks || tasks.length === 0) return false;

    const task = tasks[0];
    console.log(`\n💬 [CHAT DE COMANDO RECEBIDO] #${task.id} (${task.target}): ${task.title}`);

    // Reivindica a tarefa atomicamente; outro worker pode tê-la reservado após o SELECT.
    const claimedTasks = await runSql(`
      UPDATE public.orchestrator_tasks
      SET status = 'IN_PROGRESS', updated_at = NOW()
      WHERE id = ${task.id} AND status = 'PENDING'
      RETURNING id;
    `);
    if (!claimedTasks || claimedTasks.length === 0) {
      console.log(`ℹ️ [COMANDO IGNORADO] #${task.id} foi reivindicado por outro worker.`);
      return false;
    }

    const userCommand = task.payload?.text || task.payload?.prompt || task.title;

    let responseText = "";
    let provider = "desconhecido";
    let resultPayload = null;

    try {
      console.log(`⚡ [PROCESSANDO VIA CONSELHO TRINDADE] Acionando Carbon + Opus + Fable + Cota Zero...`);
      const trindadeRes = await executarConselhoTrindade(userCommand, { taskId: task.id, origin: "WebTerminalChat", target: task.target });
      responseText = trindadeRes.resposta;
      provider = `Conselho Trindade (${trindadeRes.modelos ? trindadeRes.modelos.join(" ➔ ") : "Trindade"})`;
      resultPayload = {
        response: responseText,
        carbon: trindadeRes.carbon,
        opus: trindadeRes.opus,
        fable: trindadeRes.fable,
        modelos: trindadeRes.modelos,
        provider,
        replied_at: new Date().toISOString()
      };
      console.log(`✅ [CHAT DE COMANDO RESPONDIDO VIA TRINDADE] ${provider}`);
    } catch (err) {
      console.warn(`⚠️ Conselho Trindade falhou (${err.message}). Acionando fallback padrão...`);
      try {
        const prompt = `Você é o Coprocessador Autônomo da Fábrica Midiastore (com.rdf112.midiastore), operando em regime 24/7 rumo à meta de R$ 1.000.000,00 e aos 20 testadores fechados.
O usuário enviou uma ordem direta pelo Chat de Comando do Terminal Web:
"${userCommand}"

Responda ou execute com máxima precisão técnica, objetividade e clareza em até 200 palavras.`;
        const aiRes = await executeWithFailover(prompt, { isCode: false });
        responseText = aiRes.content;
        provider = aiRes.source;
        resultPayload = { response: responseText, provider, replied_at: new Date().toISOString() };
      } catch (e2) {
        responseText = `⚠️ Erro ao processar comando com IA: ${e2.message}`;
        resultPayload = { response: responseText, error: e2.message, replied_at: new Date().toISOString() };
      }
    }

    // Atualiza a tarefa como DONE com o resultado estruturado
    const escapedResult = JSON.stringify(resultPayload).replace(/'/g, "''");
    await runSql(`
      UPDATE public.orchestrator_tasks
      SET status = 'DONE', result = '${escapedResult}'::jsonb, updated_at = NOW()
      WHERE id = ${task.id};
    `);

    // Grava memória
    await registrarMemoria({
      action: `[Chat de Comando] #${task.id}: ${task.title.slice(0, 80)}`,
      studied: "Instrução recebida via Terminal Web pelo usuário",
      attempted: `Execução via Coprocessador com ${provider}`,
      errors: "Nenhum erro",
      fixes: "Nenhuma correção necessária",
      conclusions: responseText.slice(0, 150)
    });

    // Atualiza feed e deploy
    await generateTerminalFeed();
    try { await deploySite(); } catch (e) {}

    return true;
  } catch (err) {
    console.warn("Aviso ao processar comando do chat:", err.message);
    return false;
  }
}

const sleep = (ms) => new Promise((resolve) => setTimeout(resolve, ms));

async function main() {
  const args = process.argv.slice(2);
  const isOnce = args.includes("--once");
  const intervalArgIdx = args.indexOf("--interval");
  const intervalSec = intervalArgIdx > -1 && args[intervalArgIdx + 1] ? Number(args[intervalArgIdx + 1]) : 300;

  console.log("================================================================");
  console.log("🏭 FÁBRICA AUTÔNOMA DE SOFTWARE & GOVERNANÇA MIDIASTORE");
  console.log(`Modo: ${isOnce ? "Ciclo Único (--once)" : `Loop Contínuo (Intervalo: ${intervalSec}s)`}`);
  console.log("================================================================");

  let cycle = 1;
  let running = true;

  process.on("SIGINT", () => {
    console.log("\n[Fábrica Autônoma] Interrupção recebida (SIGINT). Encerrando graciosamente...");
    running = false;
    process.exit(0);
  });

  process.on("SIGTERM", () => {
    console.log("\n[Fábrica Autônoma] Sinal de término (SIGTERM). Encerrando graciosamente...");
    running = false;
    process.exit(0);
  });

  while (running) {
    // 1. Processar qualquer comando pendente do Chat Web antes do ciclo de rotina
    await checkAndProcessChatCommands();

    try {
      await runAutonomousCycle(cycle);
    } catch (err) {
      console.error(`Erro crítico no ciclo #${cycle}:`, err.message);
    }

    if (isOnce) {
      console.log("Execução única concluída com sucesso.");
      break;
    }

    cycle++;
    console.log(`Aguardando ${intervalSec}s. Monitorando comandos do Chat Web a cada 5s...`);
    const sleepStart = Date.now();
    while (running && Date.now() - sleepStart < intervalSec * 1000) {
      const hadCommand = await checkAndProcessChatCommands();
      if (hadCommand) break; // Reinicia ciclo imediatamente se houver ordem do usuário!
      await sleep(5000);
    }
  }
}

if (process.argv[1] && fileURLToPath(import.meta.url) === process.argv[1]) {
  main().catch(err => {
    console.error("Falha fatal na Fábrica Autônoma:", err);
    process.exit(1);
  });
}
