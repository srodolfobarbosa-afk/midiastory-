#!/usr/bin/env node

const token = process.env.SUPABASE_ACCESS_TOKEN;
const projectRef = process.env.SUPABASE_PROJECT_REF || "usmqtnlsaavxqguwrtix";

if (!token) {
  throw new Error("SUPABASE_ACCESS_TOKEN ausente: configure o token antes de executar o relatório diário.");
}

const query = `
SELECT jsonb_build_object(
  'generated_at', to_char(now(), 'YYYY-MM-DD"T"HH24:MI:SS"Z"'),
  'cta_clicks', COALESCE((SELECT cta_clicks FROM get_prelaunch_stats()), 0),
  'visits', COALESCE((SELECT visits_24h FROM get_prelaunch_stats()), 0),
  'play_purchases', CASE WHEN to_regclass('public.play_purchases') IS NULL THEN NULL ELSE (SELECT count(*) FROM public.play_purchases) END,
  'product_events', CASE WHEN to_regclass('public.product_events') IS NULL THEN NULL ELSE (SELECT count(*) FROM public.product_events) END
) AS report;
`;

const response = await fetch(`https://api.supabase.com/v1/projects/${projectRef}/database/query`, {
  method: "POST",
  headers: {
    Authorization: `Bearer ${token}`,
    "Content-Type": "application/json",
  },
  body: JSON.stringify({ query }),
});

const body = await response.text();
if (!response.ok) {
  throw new Error(`Supabase cohort query falhou (${response.status}): ${body}`);
}

const rows = JSON.parse(body);
console.log(JSON.stringify(rows[0]?.report ?? rows, null, 2));
