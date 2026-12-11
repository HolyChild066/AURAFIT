// Supabase Edge Function: Secure Gemini Workout Generation Proxy
// Deploy: supabase functions deploy generate-workout
// Secret: supabase secrets set GEMINI_API_KEY=your_key_here

import { createClient } from "https://esm.sh/@supabase/supabase-js@2";

const DAILY_LIMIT = 15;

Deno.serve(async (req: Request) => {
  if (req.method === "OPTIONS") {
    return new Response("ok", {
      headers: {
        "Access-Control-Allow-Origin": "*",
        "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
      },
    });
  }

  try {
    const authHeader = req.headers.get("Authorization");
    if (!authHeader) {
      return jsonResponse({ error: "Missing Authorization header" }, 401);
    }

    const supabaseUrl = Deno.env.get("SUPABASE_URL")!;
    const supabaseAnonKey = Deno.env.get("SUPABASE_ANON_KEY")!;
    const geminiApiKey = Deno.env.get("GEMINI_API_KEY");
    if (!geminiApiKey) {
      return jsonResponse({ error: "Server GEMINI_API_KEY is not configured" }, 500);
    }

    const supabase = createClient(supabaseUrl, supabaseAnonKey, {
      global: { headers: { Authorization: authHeader } },
    });
    const { data: { user }, error: authError } = await supabase.auth.getUser();
    if (authError || !user) {
      return jsonResponse({ error: "Unauthorized" }, 401);
    }

    // Per-user 24h rate limit
    const since = new Date(Date.now() - 24 * 60 * 60 * 1000).toISOString();
    const { count } = await supabase
      .from("ai_generation_usage")
      .select("*", { count: "exact", head: true })
      .eq("user_id", user.id)
      .gte("created_at", since);

    if ((count ?? 0) >= DAILY_LIMIT) {
      return jsonResponse({ error: "Daily AI generation limit reached. Try again tomorrow or use Offline Smart Mode." }, 429);
    }

    const body = await req.json();
    const model = typeof body.model === "string" && body.model.length > 0 ? body.model : "gemini-2.5-flash";
    const geminiUrl = `https://generativelanguage.googleapis.com/v1beta/models/${model}:generateContent`;

    const upstream = await fetch(geminiUrl, {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        "x-goog-api-key": geminiApiKey,
      },
      body: JSON.stringify(body.payload),
    });

    const upstreamText = await upstream.text();
    if (!upstream.ok) {
      return new Response(upstreamText, {
        status: upstream.status,
        headers: { "Content-Type": "application/json" },
      });
    }

    // Log successful generation for rate limiting
    await supabase.from("ai_generation_usage").insert({ user_id: user.id });

    return new Response(upstreamText, {
      status: 200,
      headers: { "Content-Type": "application/json" },
    });
  } catch (err) {
    return jsonResponse({ error: String(err) }, 500);
  }
});

function jsonResponse(obj: unknown, status: number): Response {
  return new Response(JSON.stringify(obj), {
    status,
    headers: { "Content-Type": "application/json" },
  });
}
