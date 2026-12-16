// AM STUDIO - Secure Server-Side Payment & Global Payout Edge Function (Supabase Deno)
// Supports Stripe Connect (Sandbox/Live), PayPal Payouts (Sandbox/Live), and Pakistan Merchant Gateways (JazzCash / Easypaisa).
// NEVER stores PINs, MPINs, passwords, or OTPs. Fails explicitly with 503 if provider secrets are unconfigured.

import { serve } from "https://deno.land/std@0.224.0/http/server.ts";

interface GatewayResult {
  ok: boolean;
  statusCode: number;
  gatewayReference?: string;
  error?: string;
}

async function processStripeConnectTransfer(amountUsd: number, destinationAccountId: string): Promise<GatewayResult> {
  const stripeSecret = Deno.env.get("STRIPE_SECRET_KEY") ?? "";
  if (!stripeSecret) {
    return { ok: false, statusCode: 503, error: "STRIPE_SECRET_KEY is not configured in Supabase Edge Secrets." };
  }
  const cents = Math.round(amountUsd * 100);
  const form = new URLSearchParams({
    amount: String(cents),
    currency: "usd",
    destination: destinationAccountId,
    description: "AM STUDIO Creator Payout",
  });
  const res = await fetch("https://api.stripe.com/v1/transfers", {
    method: "POST",
    headers: {
      Authorization: `Bearer ${stripeSecret}`,
      "Content-Type": "application/x-www-form-urlencoded",
    },
    body: form.toString(),
  });
  const json = await res.json().catch(() => ({}));
  if (!res.ok) {
    return { ok: false, statusCode: 502, error: json?.error?.message ?? "Stripe transfer failed" };
  }
  return { ok: true, statusCode: 200, gatewayReference: String(json.id ?? "") };
}

async function processPayPalPayout(amountUsd: number, recipientEmail: string, payoutId: string): Promise<GatewayResult> {
  const clientId = Deno.env.get("PAYPAL_CLIENT_ID") ?? "";
  const secret = Deno.env.get("PAYPAL_SECRET") ?? "";
  const apiBase = Deno.env.get("PAYPAL_API_BASE") ?? "https://api-m.sandbox.paypal.com";
  if (!clientId || !secret) {
    return { ok: false, statusCode: 503, error: "PAYPAL_CLIENT_ID and PAYPAL_SECRET are not configured in Edge Secrets." };
  }
  const tokenRes = await fetch(`${apiBase}/v1/oauth2/token`, {
    method: "POST",
    headers: {
      Authorization: `Basic ${btoa(`${clientId}:${secret}`)}`,
      "Content-Type": "application/x-www-form-urlencoded",
    },
    body: "grant_type=client_credentials",
  });
  const tokenJson = await tokenRes.json().catch(() => ({}));
  if (!tokenRes.ok || !tokenJson.access_token) {
    return { ok: false, statusCode: 502, error: "PayPal OAuth token request failed." };
  }

  const payoutRes = await fetch(`${apiBase}/v1/payments/payouts`, {
    method: "POST",
    headers: {
      Authorization: `Bearer ${tokenJson.access_token}`,
      "Content-Type": "application/json",
    },
    body: JSON.stringify({
      sender_batch_header: {
        sender_batch_id: `amstudio_${payoutId}_${Date.now()}`,
        email_subject: "AM STUDIO Creator Payout",
      },
      items: [
        {
          recipient_type: "EMAIL",
          amount: { value: amountUsd.toFixed(2), currency: "USD" },
          receiver: recipientEmail,
          sender_item_id: payoutId,
        },
      ],
    }),
  });
  const payoutJson = await payoutRes.json().catch(() => ({}));
  if (!payoutRes.ok) {
    return { ok: false, statusCode: 502, error: payoutJson?.message ?? "PayPal Payouts API failed" };
  }
  return { ok: true, statusCode: 200, gatewayReference: String(payoutJson?.batch_header?.payout_batch_id ?? "") };
}

function checkPakistanMerchantGateway(railType: string): GatewayResult {
  if (railType === "JAZZCASH") {
    const merchantId = Deno.env.get("JAZZCASH_MERCHANT_ID") ?? "";
    const salt = Deno.env.get("JAZZCASH_INTEGRITY_SALT") ?? "";
    if (!merchantId || !salt) {
      return {
        ok: false,
        statusCode: 503,
        error: "JazzCash merchant credentials (JAZZCASH_MERCHANT_ID / JAZZCASH_INTEGRITY_SALT) are pending configuration in Edge Secrets.",
      };
    }
    return { ok: false, statusCode: 503, error: "JazzCash disbursement endpoint URL must be configured for production/sandbox settlement." };
  }
  if (railType === "EASYPAISA") {
    const storeId = Deno.env.get("EASYPAISA_STORE_ID") ?? "";
    const hashKey = Deno.env.get("EASYPAISA_HASH_KEY") ?? "";
    if (!storeId || !hashKey) {
      return {
        ok: false,
        statusCode: 503,
        error: "Easypaisa merchant credentials (EASYPAISA_STORE_ID / EASYPAISA_HASH_KEY) are pending configuration in Edge Secrets.",
      };
    }
    return { ok: false, statusCode: 503, error: "Easypaisa disbursement endpoint URL must be configured for production/sandbox settlement." };
  }
  return {
    ok: false,
    statusCode: 503,
    error: "Bank transfer rail requires verified settlement partner credentials before automated payout.",
  };
}

serve(async (req: Request) => {
  if (req.method !== "POST") {
    return new Response(JSON.stringify({ error: "Method not allowed" }), { status: 405, headers: { "Content-Type": "application/json" } });
  }

  const supabaseUrl = Deno.env.get("SUPABASE_URL") ?? "";
  const supabaseAnonKey = Deno.env.get("SUPABASE_ANON_KEY") ?? "";
  const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY") ?? "";
  if (!supabaseUrl || !supabaseAnonKey || !serviceRoleKey) {
    return new Response(JSON.stringify({ error: "Supabase service environment incomplete" }), {
      status: 503,
      headers: { "Content-Type": "application/json" },
    });
  }

  const authHeader = req.headers.get("Authorization") ?? "";
  if (!authHeader.startsWith("Bearer ")) {
    return new Response(JSON.stringify({ error: "Unauthorized" }), { status: 401, headers: { "Content-Type": "application/json" } });
  }

  const userRes = await fetch(`${supabaseUrl}/auth/v1/user`, {
    headers: { Authorization: authHeader, apikey: supabaseAnonKey },
  });
  if (!userRes.ok) {
    return new Response(JSON.stringify({ error: "Invalid user token" }), { status: 401, headers: { "Content-Type": "application/json" } });
  }
  const userJson = await userRes.json();
  const actorId = String(userJson.id ?? "");

  const body = await req.json().catch(() => ({}));
  const action = String(body.action ?? "");

  // Reject any prohibited sensitive payment credential fields
  if ("pin" in body || "mpin" in body || "otp" in body || "password" in body || "cvv" in body) {
    return new Response(JSON.stringify({ error: "Sensitive payment credentials (PIN/OTP/CVV) are strictly prohibited." }), {
      status: 400,
      headers: { "Content-Type": "application/json" },
    });
  }

  // Verify admin role server-side for payouts & refunds
  const profileRes = await fetch(`${supabaseUrl}/rest/v1/profiles?id=eq.${encodeURIComponent(actorId)}&select=role`, {
    headers: { Authorization: `Bearer ${serviceRoleKey}`, apikey: serviceRoleKey },
  });
  const profileRows = profileRes.ok ? await profileRes.json() : [];
  const actorRole = String(profileRows?.[0]?.role ?? "CREATOR");

  if (action === "process_withdrawal") {
    if (actorRole !== "ADMIN") {
      return new Response(JSON.stringify({ error: "Admin authorization required" }), { status: 403, headers: { "Content-Type": "application/json" } });
    }
    const withdrawalId = String(body.withdrawal_id ?? "").trim();
    if (!withdrawalId) {
      return new Response(JSON.stringify({ error: "withdrawal_id is required" }), { status: 400, headers: { "Content-Type": "application/json" } });
    }
    const wRes = await fetch(
      `${supabaseUrl}/rest/v1/withdrawal_requests?id=eq.${encodeURIComponent(withdrawalId)}&select=*,payout_methods(*)`,
      { headers: { Authorization: `Bearer ${serviceRoleKey}`, apikey: serviceRoleKey } },
    );
    const wRows = wRes.ok ? await wRes.json() : [];
    const reqRow = wRows?.[0];
    if (!reqRow || !reqRow.payout_methods) {
      return new Response(JSON.stringify({ error: "Withdrawal request not found" }), { status: 404, headers: { "Content-Type": "application/json" } });
    }

    const rail = String(reqRow.payout_methods.rail_type);
    const dest = String(reqRow.payout_methods.masked_destination);
    const amountUsd = Number(reqRow.amount_usd ?? 0);

    let result: GatewayResult;
    if (rail === "STRIPE_CONNECT") {
      result = await processStripeConnectTransfer(amountUsd, dest);
    } else if (rail === "PAYPAL") {
      result = await processPayPalPayout(amountUsd, dest, withdrawalId);
    } else {
      result = checkPakistanMerchantGateway(rail);
    }

    const nextStatus = result.ok ? "PAID" : "FAILED";
    await fetch(`${supabaseUrl}/rest/v1/withdrawal_requests?id=eq.${encodeURIComponent(withdrawalId)}`, {
      method: "PATCH",
      headers: {
        Authorization: `Bearer ${serviceRoleKey}`,
        apikey: serviceRoleKey,
        "Content-Type": "application/json",
      },
      body: JSON.stringify({
        status: nextStatus,
        gateway_reference: result.gatewayReference ?? null,
        failure_reason: result.error ?? null,
        reviewed_by: actorId,
        updated_at: new Date().toISOString(),
      }),
    });

    return new Response(JSON.stringify(result), {
      status: result.statusCode,
      headers: { "Content-Type": "application/json" },
    });
  }

  return new Response(JSON.stringify({ error: "Unsupported payment action" }), {
    status: 400,
    headers: { "Content-Type": "application/json" },
  });
});
