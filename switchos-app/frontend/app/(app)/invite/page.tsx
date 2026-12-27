"use client";

import { useEffect, useState } from "react";
import { api } from "@/lib/api/client";
import type { ReferralSummary } from "@/lib/types";
import { Button, Card, Loading, PageHeader } from "@/components/ui";

export default function InvitePage() {
  const [summary, setSummary] = useState<ReferralSummary | null>(null);
  const [copied, setCopied] = useState(false);

  useEffect(() => {
    api.GET("/api/v1/referrals").then(({ data }) => data && setSummary(data));
  }, []);

  if (!summary) return <Loading />;
  const link = typeof window === "undefined" ? "" : `${window.location.origin}/sign-in?ref=${summary.code}`;
  const share = `I'm using SwitchOS to plan my job switch. It tells you exactly what to study each night. Try it free: ${link}`;

  async function copy() {
    await navigator.clipboard.writeText(link);
    setCopied(true);
    setTimeout(() => setCopied(false), 1500);
  }

  return (
    <div className="mx-auto flex max-w-2xl flex-col gap-6">
      <PageHeader icon="invite" art="celebrate" title="Invite friends who are switching too" subtitle="Preparing is easier when someone is doing it with you." />
      <Card tone="pink" className="flex flex-col gap-4">
        <p className="text-sm font-medium text-ink-2">Your link</p>
        <div className="flex gap-2">
          <input readOnly value={link} className="flex-1 rounded-lg bg-surface-2 px-3 py-2 text-sm text-ink ring-1 ring-line" />
          <Button onClick={copy}>{copied ? "Copied" : "Copy"}</Button>
        </div>
        <a href={`https://wa.me/?text=${encodeURIComponent(share)}`} target="_blank" rel="noopener noreferrer"
          className="w-fit rounded-xl bg-mint px-4 py-2.5 text-sm font-semibold text-white shadow-sm hover:brightness-110">
          Share on WhatsApp
        </a>
      </Card>
      <div className="grid grid-cols-3 gap-3 text-center">
        <Card tone="sky"><p className="text-3xl font-bold text-ink">{summary.signedUp}</p><p className="text-xs text-ink-3">signed up</p></Card>
        <Card tone="mint"><p className="text-3xl font-bold text-mint">{summary.subscribed}</p><p className="text-xs text-ink-3">subscribed</p></Card>
        <Card tone="gold"><p className="text-3xl font-bold text-gold">{summary.rewarded}</p><p className="text-xs text-ink-3">rewarded</p></Card>
      </div>
      <p className="text-xs text-ink-3">We count everyone who joins with your link. Referral rewards will be announced during the beta.</p>
    </div>
  );
}
