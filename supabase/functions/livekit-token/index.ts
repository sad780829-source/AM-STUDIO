// AM STUDIO - LiveKit Server-Side Token Minting Edge Function (Supabase Deno)
// Secrets required in Supabase Edge Function Secrets:
//   SUPABASE_URL, SUPABASE_ANON_KEY, SUPABASE_SERVICE_ROLE_KEY,
//   LIVEKIT_URL, LIVEKIT_API_KEY, LIVEKIT_API_SECRET

import { serve } from "https://deno.land/std@0.224.0/http/server.ts";

function base64UrlEncode(input: Uint8Array | string): string {
  const bytes = typeof input === "string" ? new TextEncoder().encode(input) : input;
  let binary = "";
  for (let i = 0; i < bytes.length; i++) binary += String.fromCharCode(bytes[i]);
  return btoa(binary).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}

async function signLiveKitJwt(
  apiKey: string,
  apiSecret: string,
  identity: string,
  displayName: string,
  roomName: string,
  canPublish: boolean,
): Promise<string> {
  const nowSec = Math.floor(Date.now() / 1000);
  const header = base64UrlEncode(JSON.stringify({ alg: "HS256", typ: "JWT" }));
  const payload = base64UrlEncode(
    JSON.stringify({
      iss: apiKey,
      sub: identity,
      name: displayName,
      nbf: nowSec - 5,
      exp: nowSec + 3600,
      video: {
        room: roomName,
        roomJoin: true,
        canPublish,
        canPublishData: true,
        canSubscribe: true,
      },
    }),
  );
  const signingInput = `${header}.${payload}`;
  const key = await crypto.subtle.importKey(
    "raw",
    new TextEncoder().encode(apiSecret),
    { name: "HMAC", hash: "SHA-256" },
    false,
    ["sign"],
  );
  const sig = await crypto.subtle.sign("HMAC", key, new TextEncoder().encode(signingInput));
  return `${signingInput}.${base64UrlEncode(new Uint8Array(sig))}`;
}

serve(async (req: Request) => {
  if (req.method !== "POST") {
    return new Response(JSON.stringify({ error: "Method not allowed" }), {
      status: 405,
      headers: { "Content-Type": "application/json" },
    });
  }

  const supabaseUrl = Deno.env.get("SUPABASE_URL") ?? "";
  const supabaseAnonKey = Deno.env.get("SUPABASE_ANON_KEY") ?? "";
  const livekitUrl = Deno.env.get("LIVEKIT_URL") ?? "";
  const livekitApiKey = Deno.env.get("LIVEKIT_API_KEY") ?? "";
  const livekitApiSecret = Deno.env.get("LIVEKIT_API_SECRET") ?? "";

  if (!supabaseUrl || !supabaseAnonKey || !livekitUrl || !livekitApiKey || !livekitApiSecret) {
    return new Response(
      JSON.stringify({
        error: "LiveKit server credentials are not configured yet.",
        requiredSecrets: ["LIVEKIT_URL", "LIVEKIT_API_KEY", "LIVEKIT_API_SECRET"],
      }),
      { status: 503, headers: { "Content-Type": "application/json" } },
    );
  }

  const authHeader = req.headers.get("Authorization") ?? "";
  if (!authHeader.startsWith("Bearer ")) {
    return new Response(JSON.stringify({ error: "Missing Bearer token" }), {
      status: 401,
      headers: { "Content-Type": "application/json" },
    });
  }

  const userRes = await fetch(`${supabaseUrl}/auth/v1/user`, {
    headers: { Authorization: authHeader, apikey: supabaseAnonKey },
  });
  if (!userRes.ok) {
    return new Response(JSON.stringify({ error: "Invalid session token" }), {
      status: 401,
      headers: { "Content-Type": "application/json" },
    });
  }
  const userJson = await userRes.json();
  const userId = String(userJson.id ?? "");
  if (!userId) {
    return new Response(JSON.stringify({ error: "Authenticated user ID missing" }), {
      status: 401,
      headers: { "Content-Type": "application/json" },
    });
  }

  const body = await req.json().catch(() => ({}));
  const streamId = String(body.stream_id ?? "").trim();
  const roomName = String(body.room_name ?? "").trim();
  if (!streamId || !roomName) {
    return new Response(JSON.stringify({ error: "stream_id and room_name are required" }), {
      status: 400,
      headers: { "Content-Type": "application/json" },
    });
  }

  // Enforce RLS check using caller's own Bearer JWT
  const streamRes = await fetch(
    `${supabaseUrl}/rest/v1/live_streams?id=eq.${encodeURIComponent(streamId)}&select=id,host_id,room_name,status`,
    { headers: { Authorization: authHeader, apikey: supabaseAnonKey } },
  );
  const streams = streamRes.ok ? await streamRes.json() : [];
  if (!Array.isArray(streams) || streams.length === 0) {
    return new Response(JSON.stringify({ error: "Stream not found or viewer is banned" }), {
      status: 403,
      headers: { "Content-Type": "application/json" },
    });
  }
  const streamRow = streams[0];
  if (streamRow.room_name !== roomName) {
    return new Response(JSON.stringify({ error: "Room name mismatch" }), {
      status: 403,
      headers: { "Content-Type": "application/json" },
    });
  }

  const isHost = streamRow.host_id === userId;
  const displayName = String(userJson.user_metadata?.display_name ?? userJson.email ?? "Creator");
  const token = await signLiveKitJwt(livekitApiKey, livekitApiSecret, userId, displayName, roomName, isHost);

  return new Response(
    JSON.stringify({
      token,
      livekit_url: livekitUrl,
      room_name: roomName,
      role: isHost ? "host" : "viewer",
    }),
    { status: 200, headers: { "Content-Type": "application/json" } },
  );
});
