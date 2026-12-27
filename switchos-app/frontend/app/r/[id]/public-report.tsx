"use client";

import Link from "next/link";
import { useParams } from "next/navigation";
import { useEffect, useState } from "react";
import { api } from "@/lib/api/client";
import type { components } from "@/lib/api/schema";
import { Wordmark } from "@/components/brand";
import { Bar, Card, Loading, ProgressRing } from "@/components/ui";

type PublicReport = components["schemas"]["PublicSkillReport"];

export function PublicReport() {
  const { id } = useParams<{ id: string }>();
  const [report, setReport] = useState<PublicReport | null>(null);
  const [missing, setMissing] = useState(false);

  useEffect(() => {
    api.GET("/api/v1/public/skill-reports/{id}", { params: { path: { id } } }).then(({ data }) => {
      if (data) setReport(data);
      else setMissing(true);
    });
  }, [id]);

  return (
    <main className="mx-auto flex w-full max-w-xl flex-1 flex-col gap-6 px-4 py-12">
      <Link href="/"><Wordmark /></Link>
      {missing && <p className="text-ink-2">This report is private or no longer shared.</p>}
      {!missing && !report && <Loading />}
      {report && (
        <Card className="flex flex-col gap-5">
          <div className="flex items-center gap-4">
            <ProgressRing value={report.readinessPercent ?? 0} size={110} label="start" />
            <div>
              <p className="text-sm text-ink-3">Starting point, switching to</p>
              <p className="text-2xl font-bold text-ink">{report.trackName}</p>
            </div>
          </div>
          {(report.gaps ?? []).map((g) => (
            <div key={g.slug}>
              <div className="mb-1 flex justify-between text-xs"><span className="font-medium text-ink">{g.name}</span><span className="text-ink-3">{g.current}/{g.target}</span></div>
              <Bar value={((g.current ?? 0) / Math.max(1, g.target ?? 1)) * 100} />
            </div>
          ))}
          <Link href="/sign-in" className="rounded-xl bg-gradient-to-r from-violet to-cobalt px-4 py-3 text-center font-semibold text-white shadow-md shadow-violet/25 transition hover:brightness-110">Get your own skill report, free</Link>
        </Card>
      )}
    </main>
  );
}
