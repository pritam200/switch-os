"use client";

import { useCallback, useState } from "react";
import { useLoad } from "@/lib/use-session";
import { api } from "@/lib/api/client";
import type { components } from "@/lib/api/schema";
import { Button, Card, Loading, Notice } from "@/components/ui";

type S = components["schemas"];

export default function AdminPage() {
  const [stats, setStats] = useState<Record<string, unknown> | null>(null);
  const [reports, setReports] = useState<S["InterviewReport"][]>([]);
  const [stories, setStories] = useState<S["OfferStory"][]>([]);
  const [releases, setReleases] = useState<S["Release"][]>([]);
  const [forbidden, setForbidden] = useState(false);

  const load = useCallback(async () => {
    const s = await api.GET("/api/v1/admin/stats");
    if (s.response.status === 403) {
      setForbidden(true);
      return;
    }
    setStats((s.data as Record<string, unknown>) ?? null);
    const [r, o, rel] = await Promise.all([
      api.GET("/api/v1/admin/interview-reports"),
      api.GET("/api/v1/admin/offer-stories"),
      api.GET("/api/v1/admin/releases"),
    ]);
    setReports(r.data ?? []);
    setStories(o.data ?? []);
    setReleases(rel.data ?? []);
  }, []);

  useLoad(load);

  async function moderate(id: string, status: "approved" | "rejected") {
    await api.POST("/api/v1/admin/interview-reports/{id}/moderate", { params: { path: { id } }, body: { status } });
    load();
  }

  async function approve(id: string, approved: boolean) {
    await api.POST("/api/v1/admin/offer-stories/{id}/approve", { params: { path: { id } }, body: { approved } });
    load();
  }

  if (forbidden) return <Notice tone="error">Admins only.</Notice>;
  if (!stats) return <Loading />;
  const waitlist = (stats.waitlistByTrack ?? {}) as Record<string, number>;
  const tiles = ["users", "signupsLast7Days", "trialing", "active", "pastDue", "tasksDoneLast7Days"] as const;

  return (
    <div className="flex flex-col gap-6">
      <h1 className="text-3xl font-bold">Admin</h1>
      <div className="grid grid-cols-2 gap-3 sm:grid-cols-3 lg:grid-cols-6">
        {tiles.map((k) => (
          <Card key={k}>
            <p className="text-2xl font-bold">{String(stats[k] ?? 0)}</p>
            <p className="text-xs text-white/50">{k.replace(/([A-Z])/g, " $1").toLowerCase()}</p>
          </Card>
        ))}
      </div>
      <Card className="flex flex-col gap-2">
        <h2 className="font-semibold">Waitlist by role</h2>
        {Object.keys(waitlist).length === 0 && <p className="text-sm text-white/50">Nobody yet.</p>}
        {Object.entries(waitlist).map(([track, n]) => (
          <p key={track} className="flex justify-between text-sm"><span>{track}</span><span>{n}</span></p>
        ))}
      </Card>
      <Card className="flex flex-col gap-3">
        <h2 className="font-semibold">Interview reports to review ({reports.length})</h2>
        {reports.map((r) => (
          <div key={r.id} className="rounded-xl bg-night p-3 text-sm">
            <p className="font-semibold">{r.company} · {r.role} <span className="text-white/40">{r.createdAt}</span></p>
            <p className="text-white/70">{r.rounds}</p>
            <p className="text-white/50">{(r.topics ?? []).join(", ")}</p>
            <div className="mt-2 flex gap-2">
              <Button onClick={() => moderate(r.id ?? "", "approved")}>Approve</Button>
              <Button variant="ghost" onClick={() => moderate(r.id ?? "", "rejected")}>Reject</Button>
            </div>
          </div>
        ))}
      </Card>
      <Card className="flex flex-col gap-3">
        <h2 className="font-semibold">Offer stories to review ({stories.length})</h2>
        {stories.map((s) => (
          <div key={s.id} className="rounded-xl bg-night p-3 text-sm">
            <p className="text-white/50">{s.companyType} · {s.consentLevel} · {s.createdAt}</p>
            <p className="mt-1 whitespace-pre-wrap">{s.body}</p>
            <div className="mt-2 flex gap-2">
              <Button onClick={() => approve(s.id ?? "", true)}>Publish</Button>
              <Button variant="ghost" onClick={() => approve(s.id ?? "", false)}>Delete</Button>
            </div>
          </div>
        ))}
      </Card>
      <Card className="flex flex-col gap-2">
        <h2 className="font-semibold">Content releases</h2>
        {releases.map((r) => (
          <p key={r.id} className="flex justify-between font-mono text-xs">
            <span>#{r.id} {r.gitCommit?.slice(0, 10)} · {r.status}</span><span className="text-white/50">{r.publishedAt}</span>
          </p>
        ))}
      </Card>
    </div>
  );
}
