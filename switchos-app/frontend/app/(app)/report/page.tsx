"use client";

import { useEffect, useState } from "react";
import { api } from "@/lib/api/client";
import type { SkillReportView } from "@/lib/types";
import { Button, Card, Loading, Notice } from "@/components/ui";
import { SkillReportCard } from "@/components/skill-report-card";

export default function ReportPage() {
  const [view, setView] = useState<SkillReportView | null>(null);
  const [missing, setMissing] = useState(false);
  const [copied, setCopied] = useState(false);

  useEffect(() => {
    api.GET("/api/v1/skill-report").then(({ data, response }) => {
      if (data) setView(data);
      else if (response.status === 404) setMissing(true);
    });
  }, []);

  async function toggleShare() {
    if (!view) return;
    const { data } = await api.POST("/api/v1/skill-report/share", { body: { shared: !view.shared } });
    if (data) setView(data);
  }

  async function copy() {
    await navigator.clipboard.writeText(`${window.location.origin}/r/${view?.id}`);
    setCopied(true);
    setTimeout(() => setCopied(false), 1500);
  }

  if (missing) return <Notice>Finish onboarding to get your skill report.</Notice>;
  if (!view?.report) return <Loading />;

  return (
    <div className="grid gap-6 lg:grid-cols-[1fr_300px]">
      <SkillReportCard report={view.report} />
      <Card className="flex h-fit flex-col gap-3">
        <h2 className="font-semibold">Share your report</h2>
        <p className="text-sm text-white/60">A public link shows your role, readiness and gaps. It never shows your name or email.</p>
        <Button variant={view.shared ? "ghost" : "primary"} onClick={toggleShare}>{view.shared ? "Stop sharing" : "Create public link"}</Button>
        {view.shared && <Button variant="ghost" onClick={copy}>{copied ? "Copied" : "Copy link"}</Button>}
      </Card>
    </div>
  );
}
