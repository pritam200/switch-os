"use client";

import { useCallback, useState } from "react";
import { api } from "@/lib/api/client";
import type { SubscriptionState } from "@/lib/types";
import { problemMessage, useLoad } from "@/lib/use-session";
import { Button, Card, Loading, Notice, PageHeader } from "@/components/ui";

type RazorpayOptions = {
  key: string;
  subscription_id: string;
  name: string;
  description: string;
  theme: { color: string };
  handler: () => void;
  modal: { ondismiss: () => void };
};

declare global {
  interface Window {
    Razorpay?: new (options: RazorpayOptions) => { open: () => void };
  }
}

function loadCheckout(): Promise<boolean> {
  if (window.Razorpay) return Promise.resolve(true);
  return new Promise((resolve) => {
    const s = document.createElement("script");
    s.src = "https://checkout.razorpay.com/v1/checkout.js";
    s.onload = () => resolve(true);
    s.onerror = () => resolve(false);
    document.body.appendChild(s);
  });
}

function fmt(date?: string) {
  return date ? new Date(date).toLocaleDateString("en-IN", { day: "numeric", month: "short", year: "numeric" }) : "";
}

export default function BillingPage() {
  const [state, setState] = useState<SubscriptionState | null>(null);
  const [message, setMessage] = useState<{ tone: "ok" | "error" | "info"; text: string } | null>(null);
  const [busy, setBusy] = useState(false);

  const load = useCallback(async () => {
    const { data } = await api.GET("/api/v1/billing");
    if (data) setState(data);
    return data;
  }, []);

  useLoad(load);

  async function waitForActivation() {
    setMessage({ tone: "info", text: "Confirming your payment with Razorpay…" });
    for (let i = 0; i < 20; i++) {
      const s = await load();
      if (s?.status === "active") {
        setMessage({ tone: "ok", text: "You're subscribed. Your founding price is locked for 12 months." });
        return;
      }
      await new Promise((r) => setTimeout(r, 3000));
    }
    setMessage({ tone: "info", text: "Payment received. Activation can take a minute; refresh this page shortly." });
  }

  async function subscribe(plan: "monthly" | "annual") {
    setBusy(true);
    setMessage(null);
    const { data, error } = await api.POST("/api/v1/billing/subscribe", { body: { plan } });
    if (!data?.subscriptionId || !data.keyId) {
      setBusy(false);
      setMessage({ tone: "error", text: problemMessage(error) });
      return;
    }
    const ok = await loadCheckout();
    if (!ok || !window.Razorpay) {
      setBusy(false);
      if (data.shortUrl) window.location.href = data.shortUrl;
      else setMessage({ tone: "error", text: "Couldn't load the payment window. Check your connection and try again." });
      return;
    }
    new window.Razorpay({
      key: data.keyId,
      subscription_id: data.subscriptionId,
      name: "SwitchOS",
      description: plan === "annual" ? "Founding member, yearly" : "Founding member, monthly",
      theme: { color: "#4f46e5" },
      handler: () => {
        setBusy(false);
        waitForActivation();
      },
      modal: { ondismiss: () => setBusy(false) },
    }).open();
  }

  async function cancel() {
    if (!window.confirm("Cancel your subscription? You keep access until the end of the period you've paid for, and you won't be charged again.")) return;
    setBusy(true);
    const { data, error } = await api.POST("/api/v1/billing/cancel", { body: {} });
    setBusy(false);
    if (data) {
      setState(data);
      setMessage({ tone: "ok", text: "Cancelled. You won't be charged again." });
    } else {
      setMessage({ tone: "error", text: problemMessage(error, "Couldn't cancel. Try again.") });
    }
  }

  if (!state) return <Loading />;
  const active = state.status === "active";
  const trialOver = state.status === "trialing" && !state.hasAccess;
  const cancelled = state.status === "cancelled";

  return (
    <div className="mx-auto flex max-w-3xl flex-col gap-6">
      <PageHeader icon="billing" art="celebrate" title="Plan & billing" subtitle="One plan, everything included. Cancel any time." />
      {message && <Notice tone={message.tone}>{message.text}</Notice>}
      <Card tone="gold" className="flex flex-col gap-1">
        <p className="text-sm text-ink-3">Current status</p>
        <p className="text-xl font-bold capitalize text-ink">{trialOver ? "Trial ended" : state.status?.replace("_", " ")}</p>
        {state.status === "trialing" && !trialOver && <p className="text-ink-2">Free trial until {fmt(state.trialEndsAt)}. No card needed.</p>}
        {trialOver && <p className="text-flame">Your free trial ended on {fmt(state.trialEndsAt)}. Your plan and progress are saved: subscribe to pick up where you left off.</p>}
        {cancelled && (
          <p className="text-ink-2">
            {state.hasAccess && state.currentPeriodEnd ? <>Cancelled. You keep access until {fmt(state.currentPeriodEnd)} and won&apos;t be charged again.</> : <>Cancelled. Subscribe again any time; your progress is saved.</>}
          </p>
        )}
        {active && state.currentPeriodEnd && <p className="text-ink-2">Renews on {fmt(state.currentPeriodEnd)}.</p>}
        {state.foundingPriceLockUntil && <p className="font-medium text-mint">Founding price locked until {fmt(state.foundingPriceLockUntil)}.</p>}
        {state.status === "past_due" && <p className="text-flame">Your last payment didn&apos;t go through. Razorpay will retry; update your payment method there.</p>}
        {(active || state.status === "past_due") && (
          <button onClick={cancel} disabled={busy} className="mt-3 w-fit text-sm text-ink-3 underline hover:text-flame disabled:opacity-50">
            Cancel subscription
          </button>
        )}
      </Card>
      {!active && (
        <div className="grid gap-4 sm:grid-cols-2">
          <Card tone="violet" className="flex flex-col gap-3 ring-2 ring-violet">
            <span className="w-fit rounded-full bg-violet/10 px-2.5 py-0.5 text-xs font-semibold text-violet">Founding price</span>
            <p className="text-3xl font-extrabold text-ink">₹199<span className="text-base font-normal text-ink-3">/month</span></p>
            <p className="text-sm text-ink-2">Locked for your first 12 months. Cancel any time.</p>
            <Button onClick={() => subscribe("monthly")} disabled={busy}>Subscribe monthly</Button>
          </Card>
          <Card tone="gold" className="flex flex-col gap-3">
            <span className="w-fit rounded-full bg-gold/10 px-2.5 py-0.5 text-xs font-semibold text-gold">2 months free</span>
            <p className="text-3xl font-extrabold text-ink">₹1,999<span className="text-base font-normal text-ink-3">/year</span></p>
            <p className="text-sm text-ink-2">One payment for the year.</p>
            <Button variant="ghost" onClick={() => subscribe("annual")} disabled={busy}>Subscribe yearly</Button>
          </Card>
        </div>
      )}
      <p className="text-xs text-ink-3">Payments are handled by Razorpay. SwitchOS never sees or stores your card or bank details.</p>
    </div>
  );
}
