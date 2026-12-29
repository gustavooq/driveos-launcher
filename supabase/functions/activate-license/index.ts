// Supabase Edge Function: activate-license
// Deploy: supabase functions deploy activate-license --no-verify-jwt

import { createClient } from "https://esm.sh/@supabase/supabase-js@2";

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
  "Content-Type": "application/json; charset=utf-8",
};

function jsonResponse(status: number, body: Record<string, unknown>) {
  return new Response(JSON.stringify(body), { status, headers: corsHeaders });
}

Deno.serve(async (req) => {
  if (req.method === "OPTIONS") {
    return new Response("ok", { headers: corsHeaders });
  }
  if (req.method !== "POST") {
    return jsonResponse(405, { ok: false, error: "Método não permitido." });
  }

  let payload: { key?: string; deviceId?: string };
  try {
    payload = await req.json();
  } catch {
    return jsonResponse(400, { ok: false, error: "Requisição inválida." });
  }

  const rawKey = (payload.key ?? "").trim();
  const deviceId = (payload.deviceId ?? "").trim();
  if (!rawKey || !deviceId) {
    return jsonResponse(400, { ok: false, error: "Chave e identificador do aparelho são obrigatórios." });
  }

  const supabaseUrl = Deno.env.get("SUPABASE_URL") ?? "";
  const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY") ?? "";
  const supabase = createClient(supabaseUrl, serviceRoleKey);

  // Lookup license (case-insensitive)
  const { data: license, error: lookupError } = await supabase
    .from("licenses")
    .select("id, tier, max_devices, active")
    .ilike("license_key", rawKey)
    .maybeSingle();

  if (lookupError) {
    return jsonResponse(500, { ok: false, error: "Erro interno ao consultar licença." });
  }
  if (!license) {
    return jsonResponse(404, { ok: false, error: "Chave inválida. Verifique o código digitado." });
  }
  if (!license.active) {
    return jsonResponse(403, { ok: false, error: "Esta licença foi desativada ou revogada." });
  }

  // Check existing activations for this license
  const { data: activations, error: actError } = await supabase
    .from("license_activations")
    .select("id, device_id, activated_at")
    .eq("license_id", license.id);

  if (actError) {
    return jsonResponse(500, { ok: false, error: "Erro interno ao verificar ativações." });
  }

  const existing = (activations ?? []).find((a) => a.device_id === deviceId);
  const nowIso = new Date().toISOString();

  if (existing) {
    await supabase
      .from("license_activations")
      .update({ last_seen_at: nowIso })
      .eq("id", existing.id);

    return jsonResponse(200, {
      ok: true,
      tier: license.tier === "PRO_MASTER" ? "PRO_MASTER" : "PRO",
      activatedAtEpochMs: Date.parse(existing.activated_at) || Date.now(),
    });
  }

  if ((activations ?? []).length >= license.max_devices) {
    return jsonResponse(403, {
      ok: false,
      error: `Limite de ${license.max_devices} aparelho(s) atingido para esta licença.`,
    });
  }

  const { error: insertError } = await supabase.from("license_activations").insert({
    license_id: license.id,
    device_id: deviceId,
    activated_at: nowIso,
    last_seen_at: nowIso,
  });

  if (insertError) {
    return jsonResponse(500, { ok: false, error: "Não foi possível registrar este aparelho." });
  }

  return jsonResponse(200, {
    ok: true,
    tier: license.tier === "PRO_MASTER" ? "PRO_MASTER" : "PRO",
    activatedAtEpochMs: Date.now(),
  });
});
