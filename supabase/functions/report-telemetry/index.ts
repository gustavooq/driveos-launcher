// Supabase Edge Function: report-telemetry
// Receives opt-in anonymous hardware metrics (model, RAM, CPU, resolution, Android version).
// Zero personal data, zero location.
// Deploy: supabase functions deploy report-telemetry --no-verify-jwt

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
    const body = await req.json();
    const deviceHash = typeof body.device_hash === "string" ? body.device_hash.trim() : "";
    if (!deviceHash || deviceHash.length < 8) {
      return new Response(JSON.stringify({ ok: false, message: "device_hash inválido" }), {
        status: 400,
        headers: { ...corsHeaders, "Content-Type": "application/json" },
      });
    }

    const supabaseUrl = Deno.env.get("SUPABASE_URL")!;
    const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!;
    const supabase = createClient(supabaseUrl, serviceRoleKey);

    const { error } = await supabase.from("device_telemetry").upsert(
      {
        device_hash: deviceHash,
        manufacturer: String(body.manufacturer ?? "").slice(0, 64),
        model: String(body.model ?? "").slice(0, 64),
        android_version: String(body.android_version ?? "").slice(0, 32),
        sdk_int: Number(body.sdk_int ?? 0) || null,
        total_ram_mb: Number(body.total_ram_mb ?? 0) || null,
        cpu_cores: Number(body.cpu_cores ?? 0) || null,
        cpu_abi: String(body.cpu_abi ?? "").slice(0, 32),
        screen_width_px: Number(body.screen_width_px ?? 0) || null,
        screen_height_px: Number(body.screen_height_px ?? 0) || null,
        screen_density_dpi: Number(body.screen_density_dpi ?? 0) || null,
        app_version: String(body.app_version ?? "").slice(0, 32),
        updated_at: new Date().toISOString(),
      },
      { onConflict: "device_hash" }
    );

    if (error) {
      return new Response(JSON.stringify({ ok: false, message: error.message }), {
        status: 500,
        headers: { ...corsHeaders, "Content-Type": "application/json" },
      });
    }

    return new Response(JSON.stringify({ ok: true }), {
      status: 200,
      headers: { ...corsHeaders, "Content-Type": "application/json" },
    });
  } catch (err) {
    return new Response(JSON.stringify({ ok: false, message: String(err) }), {
      status: 400,
      headers: { ...corsHeaders, "Content-Type": "application/json" },
    });
  }
});
