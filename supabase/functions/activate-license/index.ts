// Supabase Edge Function: activate-license
// Validates license keys (lifetime or fixed-expiration promotional campaign) bound to device_id.
// Deploy: supabase functions deploy activate-license --no-verify-jwt

import { createClient } from "https://esm.sh/@supabase/supabase-js@2";

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
};

Deno.serve(async (req) => {
  if (req.method === "OPTIONS") {
    return new Response("ok", { headers: corsHeaders });
  }

  try {
    const { key, device_id, device_model } = await req.json();
    const trimmedKey = typeof key === "string" ? key.trim() : "";
    const trimmedDevice = typeof device_id === "string" ? device_id.trim() : "";

    if (!trimmedKey || !trimmedDevice) {
      return jsonResponse(400, {
        valid: false,
        message: "Chave de licença ou identificador do aparelho ausente.",
      });
    }

    const supabaseUrl = Deno.env.get("SUPABASE_URL")!;
    const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!;
    const supabase = createClient(supabaseUrl, serviceRoleKey);

    const { data: license, error: licError } = await supabase
      .from("licenses")
      .select("id, code, plan, is_active, max_devices, expires_at")
      .eq("code", trimmedKey)
      .maybeSingle();

    if (licError || !license) {
      return jsonResponse(200, {
        valid: false,
        message: "Chave não encontrada. Verifique se digitou corretamente.",
      });
    }

    if (!license.is_active) {
      return jsonResponse(200, {
        valid: false,
        message: "Esta licença foi desativada. Fale com o suporte.",
      });
    }

    let expiresAtMs: number | null = null;
    if (license.expires_at) {
      expiresAtMs = new Date(license.expires_at).getTime();
      if (Number.isFinite(expiresAtMs) && expiresAtMs < Date.now()) {
        return jsonResponse(200, {
          valid: false,
          message: "Esta licença promocional expirou.",
        });
      }
    }

    const { data: existingActivations, error: actErr } = await supabase
      .from("license_activations")
      .select("id, device_id")
      .eq("license_id", license.id);

    if (actErr) {
      return jsonResponse(500, {
        valid: false,
        message: "Erro interno ao verificar ativações.",
      });
    }

    const alreadyActivated = (existingActivations ?? []).find(
      (a: { device_id: string }) => a.device_id === trimmedDevice
    );

    if (alreadyActivated) {
      await supabase
        .from("license_activations")
        .update({ last_seen_at: new Date().toISOString(), device_model: device_model ?? null })
        .eq("id", alreadyActivated.id);

      return jsonResponse(200, {
        valid: true,
        plan: license.plan ?? "PRO",
        expires_at_ms: expiresAtMs,
        message: expiresAtMs
          ? "Licença promocional PRO ativa neste aparelho!"
          : "Licença PRO revalidada com sucesso!",
      });
    }

    if ((existingActivations ?? []).length >= (license.max_devices ?? 2)) {
      return jsonResponse(200, {
        valid: false,
        message: "Limite de aparelhos desta licença atingido. Fale com o suporte.",
      });
    }

    const { error: insertErr } = await supabase.from("license_activations").insert({
      license_id: license.id,
      device_id: trimmedDevice,
      device_model: device_model ?? null,
    });

    if (insertErr) {
      return jsonResponse(500, {
        valid: false,
        message: "Não foi possível registrar este aparelho.",
      });
    }

    return jsonResponse(200, {
      valid: true,
      plan: license.plan ?? "PRO",
      expires_at_ms: expiresAtMs,
      message: expiresAtMs
        ? "Licença promocional PRO ativada com sucesso!"
        : "Licença PRO ativada com sucesso!",
    });
  } catch (err) {
    return jsonResponse(400, {
      valid: false,
      message: `Requisição inválida: ${String(err)}`,
    });
  }
});

function jsonResponse(status: number, body: Record<string, unknown>) {
  return new Response(JSON.stringify(body), {
    status,
    headers: { ...corsHeaders, "Content-Type": "application/json" },
  });
}
