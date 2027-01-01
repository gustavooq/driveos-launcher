// Supabase Edge Function: activate-license
// Deploy: supabase functions deploy activate-license --no-verify-jwt
//
// Licença com prazo: duration_days null = permanente.
// Na primeira ativação, expires_at = agora + duration_days.
// Depois de expires_at, a ativação/revalidação é recusada.

import { createClient } from "https://esm.sh/@supabase/supabase-js@2";

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
  "Content-Type": "application/json; charset=utf-8",
};

function jsonResponse(status: number, body: Record<string, unknown>) {
  return new Response(JSON.stringify(body), { status, headers: corsHeaders });
}

const DAY_MS = 24 * 60 * 60 * 1000;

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
    .select("id, tier, max_devices, active, duration_days, expires_at")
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

  const nowMs = Date.now();
  const nowIso = new Date(nowMs).toISOString();
  let expiresAtMs: number | null = license.expires_at
    ? Date.parse(license.expires_at)
    : null;
  if (expiresAtMs !== null && Number.isNaN(expiresAtMs)) expiresAtMs = null;

  // Já expirou: recusa antes de consumir vaga de aparelho.
  if (expiresAtMs !== null && nowMs >= expiresAtMs) {
    return jsonResponse(403, {
      ok: false,
      error: "Seu período de teste do DriveOS PRO terminou. Fale com a gente no WhatsApp para continuar com o PRO.",
      expiresAtEpochMs: expiresAtMs,
    });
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
  const isFirstActivation = (activations ?? []).length === 0;

  if (!existing) {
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
  } else {
    await supabase
      .from("license_activations")
      .update({ last_seen_at: nowIso })
      .eq("id", existing.id);
  }

  // Primeira ativação de licença com prazo: o relógio dos 30 dias começa agora.
  // O update só grava se expires_at ainda estiver null (evita corrida entre
  // dois aparelhos ativando ao mesmo tempo reiniciarem o prazo).
  if (license.duration_days && expiresAtMs === null) {
    // Normal: primeira ativação. Se a licença já tinha ativação anterior a esta
    // atualização (expires_at ainda null), conta da ativação mais antiga.
    const earliestMs = (activations ?? [])
      .map((a) => Date.parse(a.activated_at))
      .filter((ms) => !Number.isNaN(ms))
      .sort((a, b) => a - b)[0];
    const baseMs = isFirstActivation ? nowMs : (earliestMs ?? nowMs);
    const candidateMs = baseMs + license.duration_days * DAY_MS;
    if (nowMs >= candidateMs) {
      return jsonResponse(403, {
        ok: false,
        error: "Seu período de teste do DriveOS PRO terminou. Fale com a gente no WhatsApp para continuar com o PRO.",
        expiresAtEpochMs: candidateMs,
      });
    }
    const { data: updated, error: updateError } = await supabase
      .from("licenses")
      .update({ expires_at: new Date(candidateMs).toISOString() })
      .eq("id", license.id)
      .is("expires_at", null)
      .select("expires_at")
      .maybeSingle();

    if (updateError) {
      return jsonResponse(500, { ok: false, error: "Não foi possível iniciar o período de teste." });
    }
    if (updated?.expires_at) {
      expiresAtMs = Date.parse(updated.expires_at);
    } else {
      // Outro aparelho gravou primeiro: relê o valor que vale.
      const { data: reread } = await supabase
        .from("licenses")
        .select("expires_at")
        .eq("id", license.id)
        .maybeSingle();
      expiresAtMs = reread?.expires_at ? Date.parse(reread.expires_at) : candidateMs;
    }
  }

  return jsonResponse(200, {
    ok: true,
    tier: license.tier === "PRO_MASTER" ? "PRO_MASTER" : "PRO",
    activatedAtEpochMs: existing
      ? Date.parse(existing.activated_at) || nowMs
      : nowMs,
    // null = permanente. O app guarda essa data e volta para Free ao passar dela,
    // mesmo offline.
    expiresAtEpochMs: expiresAtMs,
    durationDays: license.duration_days ?? null,
  });
});
