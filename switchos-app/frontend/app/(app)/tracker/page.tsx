"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useCallback, useMemo, useState } from "react";
import { api } from "@/lib/api/client";
import { useLoad } from "@/lib/use-session";
import type { Tracker } from "@/lib/types";
import { Icon } from "@/components/icons";
import { Bar, Card, Loading, Notice, PageHeader, StatTile } from "@/components/ui";
import { KIND_LABEL, QuestionRow } from "@/components/practice";

function iso(d: Date) {
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`;
}

function Heatmap({ days }: { days: { date?: string; count?: number }[] }) {
  const counts = useMemo(() => new Map(days.map((d) => [d.date ?? "", d.count ?? 0])), [days]);
  const today = new Date();
  const start = new Date(today);
  start.setDate(start.getDate() - 7 * 26 + 1);
  start.setDate(start.getDate() - start.getDay());
  const weeks: Date[][] = [];
  for (let d = new Date(start); d <= today; ) {
    const week: Date[] = [];
    for (let i = 0; i < 7; i++) {
      week.push(new Date(d));
      d.setDate(d.getDate() + 1);
    }
    weeks.push(week);
  }
  const shade = (n: number) => (n === 0 ? "bg-ink/[0.06]" : n < 3 ? "bg-mint/35" : n < 6 ? "bg-mint/65" : "bg-mint");
  return (
    <div className="flex gap-[3px] overflow-x-auto pb-1">
      {weeks.map((w, i) => (
        <div key={i} className="flex flex-col gap-[3px]">
          {w.map((d) => {
            const n = counts.get(iso(d)) ?? 0;
            return d > today
              ? <span key={iso(d)} className="h-3 w-3" />
              : <span key={iso(d)} title={`${iso(d)}: ${n} marked`} className={`h-3 w-3 rounded-[3px] ${shade(n)}`} />;
          })}
        </div>
      ))}
    </div>
  );
}

export default function TrackerPage() {
  const router = useRouter();
  const [t, setT] = useState<Tracker | null>(null);
  const [blocked, setBlocked] = useState(false);

  const load = useCallback(async () => {
    const { data, response } = await api.GET("/api/v1/tracker");
    if (response.status === 404) {
      router.replace("/onboarding");
      return;
    }
    if (data) setT(data);
  }, [router]);
  useLoad(load);

  if (!t) return <Loading />;
  const done = (t.solved ?? 0) + (t.mastered ?? 0);
  const total = t.total ?? 0;
  const due = t.due ?? [];
  const units = new Map<string, NonNullable<Tracker["topics"]>>();
  (t.topics ?? []).forEach((tp) => {
    const u = tp.unit ?? "Other";
    units.set(u, [...(units.get(u) ?? []), tp]);
  });

  return (
    <div className="flex flex-col gap-6">
      <PageHeader icon="tracker" art="climb" title="Tracker" subtitle="Every question and problem in your plan, and where you stand on each." />
      {blocked && <Notice tone="warn">Your trial has ended. <Link href="/billing" className="font-semibold text-flame underline">Subscribe</Link> to keep tracking.</Notice>}

      <div className="grid grid-cols-2 gap-3 sm:grid-cols-4">
        <StatTile tone="mint" icon={<Icon name="check" className="h-5 w-5" />} value={`${done}/${total}`} label="questions done" />
        <StatTile tone="gold" icon={<Icon name="star" className="h-5 w-5" />} value={t.revise ?? 0} label="marked revise" />
        <StatTile tone="flame" icon={<Icon name="flame" className="h-5 w-5" />} value={due.length} label="due for revision today" />
        <StatTile tone="sky" icon={<Icon name="clock" className="h-5 w-5" />} value={`${Math.round((t.minutesSpent ?? 0) / 6) / 10} h`} label="practised" hint={`${t.activeDays ?? 0} active days`} />
      </div>

      <div className="grid gap-6 xl:grid-cols-[1fr_320px]">
        <Card tone="mint" className="flex flex-col gap-3">
          <div className="flex items-baseline justify-between">
            <h2 className="font-semibold text-ink">Last 6 months</h2>
            <span className="flex items-center gap-1 text-xs font-semibold text-flame"><Icon name="flame" className="h-4 w-4" /> {t.stats?.streakDays ?? 0}-day streak</span>
          </div>
          <Heatmap days={t.heatmap ?? []} />
        </Card>
        <Card tone="gold" className="flex flex-col gap-3">
          <h2 className="font-semibold text-ink">Solved by difficulty</h2>
          {(t.solvedByDifficulty ?? []).map((d) => (
            <div key={d.key} className="flex items-center gap-3 text-sm">
              <span className="w-16 capitalize text-ink-2">{d.key}</span>
              <div className="flex-1"><Bar value={done ? ((d.count ?? 0) / done) * 100 : 0} color={d.key === "easy" ? "bg-mint" : d.key === "hard" ? "bg-flame" : "bg-gold"} /></div>
              <span className="w-8 text-right font-medium text-ink">{d.count}</span>
            </div>
          ))}
          <p className="text-xs text-ink-3">
            {t.problemsSolved ?? 0} coding problems · {t.questionsSolved ?? 0} interview questions
            {(t.solvedByKind ?? []).length > 0 && ` · most: ${KIND_LABEL[t.solvedByKind![0].key ?? ""] ?? t.solvedByKind![0].key}`}
          </p>
        </Card>
      </div>

      {due.length > 0 && (
        <Card tone="flame" className="flex flex-col gap-3">
          <h2 className="font-semibold text-ink">Revise today <span className="text-sm font-normal text-ink-3">· spaced revision brings these back at 3, 7, 21 and 45 days</span></h2>
          {due.map((d) => (
            <QuestionRow key={d.item?.key} item={d.item!} progress={d.progress} compact onBlocked={() => setBlocked(true)} onChange={() => load()} />
          ))}
        </Card>
      )}

      <Card tone="sky" className="flex flex-col gap-5">
        <h2 className="font-semibold text-ink">By topic</h2>
        {[...units.entries()].map(([unit, topics]) => (
          <div key={unit}>
            <p className="mb-2 text-xs font-semibold uppercase tracking-wide text-ink-3">{unit}</p>
            <div className="grid gap-2 sm:grid-cols-2">
              {topics.map((tp) => {
                const pct = tp.total ? ((tp.solved ?? 0) / tp.total) * 100 : 0;
                return (
                  <Link key={tp.slug} href={`/topics/${tp.slug}`} className="rounded-xl bg-surface-2/75 p-3 ring-1 ring-line/80 transition hover:bg-surface hover:ring-violet">
                    <div className="flex items-baseline justify-between gap-2">
                      <p className="truncate text-sm font-medium text-ink">{tp.title}</p>
                      <p className="shrink-0 text-xs text-ink-3">{tp.solved}/{tp.total}</p>
                    </div>
                    <div className="mt-2"><Bar value={pct} color={pct >= 100 ? "bg-gradient-to-r from-mint to-lime" : "bg-gradient-to-r from-sky to-violet"} /></div>
                    {((tp.revise ?? 0) > 0 || (tp.dueCount ?? 0) > 0) && (
                      <p className="mt-1 text-xs font-medium text-gold">
                        {tp.revise ? `${tp.revise} to revise` : ""}{tp.revise && tp.dueCount ? " · " : ""}{tp.dueCount ? `${tp.dueCount} due` : ""}
                      </p>
                    )}
                  </Link>
                );
              })}
            </div>
          </div>
        ))}
      </Card>
    </div>
  );
}
