"use client";

import { useEffect, useState } from "react";
import { api } from "@/lib/api/client";
import type { ReferralSummary } from "@/lib/types";
import { Button, Card, Loading } from "@/components/ui";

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
      <h1 className="text-3xl font-bold">Invite friends who are switching too</h1>
      <Card className="flex flex-col gap-4">
        <p className="text-sm text-white/60">Your link</p>
        <div className="flex gap-2">
          <input readOnly value={link} className="flex-1 rounded-lg bg-night px-3 py-2 text-sm ring-1 ring-white/10" />
          <Button onClick={copy}>{copied ? "Copied" : "Copy"}</Button>
        </div>
        <a href={`https://wa.me/?text=${encodeURIComponent(share)}`} target="_blank" rel="noopener noreferrer"
          className="w-fit rounded-xl bg-mint px-4 py-2.5 text-sm font-semibold text-night hover:bg-mint/90">
          Share on WhatsApp
        </a>
      </Card>
      <div className="grid grid-cols-3 gap-3 text-center">
        <Card><p className="text-3xl font-bold">{summary.signedUp}</p><p className="text-xs text-white/50">signed up</p></Card>
        <Card><p className="text-3xl font-bold text-mint">{summary.subscribed}</p><p className="text-xs text-white/50">subscribed</p></Card>
        <Card><p className="text-3xl font-bold text-gold">{summary.rewarded}</p><p className="text-xs text-white/50">rewarded</p></Card>
      </div>
      <p className="text-xs text-white/40">We count everyone who joins with your link. Referral rewards will be announced during the beta.</p>
    </div>
  );
}
