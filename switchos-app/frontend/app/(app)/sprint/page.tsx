"use client";

import Link from "next/link";
import { useCallback, useEffect, useState } from "react";
import { api } from "@/lib/api/client";
import type { CompanyView, Sprint } from "@/lib/types";
import { problemMessage, useLoad } from "@/lib/use-session";
import { Button, Card, Loading, Notice } from "@/components/ui";

export default function SprintPage() {
  const [sprint, setSprint] = useState<Sprint | null | undefined>(undefined);
  const [companies, setCompanies] = useState<CompanyView[]>([]);
  const [company, setCompany] = useState("");
  const [days, setDays] = useState<3 | 7 | 14>(7);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    const { data } = await api.GET("/api/v1/sprints/active");
    setSprint(data ?? null);
  }, []);

  useLoad(load);
  useEffect(() => {
    api.GET("/api/v1/companies").then(({ data }) => data && setCompanies(data));
  }, []);

  async function start() {
    setError(null);
    const { data, error } = await api.POST("/api/v1/sprints", { body: { company, days } });
    if (data) setSprint(data);
    else setError(problemMessage(error));
  }

  async function end() {
    await api.DELETE("/api/v1/sprints/active");
    load();
  }

  if (sprint === undefined) return <Loading />;

  return (
    <div className="mx-auto flex max-w-2xl flex-col gap-6">
      <div>
        <h1 className="text-3xl font-bold">Interview sprint</h1>
        <p className="text-white/60">Got an interview coming up? Switch your next few days to what that company asks most.</p>
      </div>
      {error && <Notice tone="error">{error}</Notice>}
      {sprint ? (
        <Card className="flex flex-col gap-3 ring-2 ring-flame/50">
          <p className="text-sm text-flame">Sprint running</p>
          <p className="text-2xl font-bold">{sprint.companyName}</p>
          <p className="text-white/70">{sprint.days} days · {sprint.startDate} → {sprint.endDate}</p>
          {(sprint.sourceCount ?? 0) > 0 && <p className="text-xs text-white/50">Based on {sprint.sourceCount} verified interview reports.</p>}
          <div className="flex flex-wrap gap-2">
            {(sprint.focusTopics ?? []).map((t) => <span key={t} className="rounded-full bg-white/5 px-3 py-1 text-sm">{t}</span>)}
          </div>
          <div className="flex gap-2 pt-2">
            <Link href="/today" className="rounded-xl bg-violet px-4 py-2.5 text-sm font-semibold">Go to today</Link>
            <Button variant="ghost" onClick={end}>End sprint</Button>
          </div>
        </Card>
      ) : companies.length === 0 ? (
        <Card>
          <p className="font-semibold">Company sprints are coming soon.</p>
          <p className="mt-1 text-sm text-white/60">
            We only build a sprint from verified interview reports, and we don&apos;t have enough yet. You can help by{" "}
            <Link href="/settings#stories" className="text-violet hover:underline">sharing your interview experience</Link>.
          </p>
        </Card>
      ) : (
        <Card className="flex flex-col gap-4">
          <label className="flex flex-col gap-1 text-sm">Company
            <select value={company} onChange={(e) => setCompany(e.target.value)} className="rounded-lg bg-night px-3 py-2 ring-1 ring-white/10">
              <option value="">Pick a company</option>
              {companies.map((c) => <option key={c.slug} value={c.slug}>{c.name} ({c.sourceCount} reports)</option>)}
            </select>
          </label>
          <div className="flex gap-2">
            {([3, 7, 14] as const).map((d) => (
              <button key={d} onClick={() => setDays(d)} className={`rounded-lg px-4 py-2 text-sm ring-1 ${days === d ? "bg-violet/25 ring-violet" : "ring-white/10"}`}>{d} days</button>
            ))}
          </div>
          <Button onClick={start} disabled={!company}>Start sprint</Button>
        </Card>
      )}
    </div>
  );
}
