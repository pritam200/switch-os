"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useCallback, useEffect, useRef, useState } from "react";
import { api } from "@/lib/api/client";
import { useLoad } from "@/lib/use-session";
import type { PlanSchedule, ScheduleDay, ScheduleTask } from "@/lib/types";
import { Bar, Button, Card, EmptyState, Loading, Notice, PageHeader } from "@/components/ui";
import { DIFF_COLOR, STATUS_DOT, formatDay } from "@/components/practice";

const SLOT: Record<string, { label: string; chip: string; bar: string }> = {
  learn: { label: "Learn", chip: "bg-violet/10 text-violet", bar: "bg-violet" },
  practice: { label: "Practise", chip: "bg-mint/10 text-mint", bar: "bg-mint" },
  revise: { label: "Revise", chip: "bg-gold/10 text-gold", bar: "bg-gold" },
  check: { label: "Checkpoint", chip: "bg-flame/10 text-flame", bar: "bg-flame" },
};

function weekday(date?: string) {
  return date ? new Date(`${date}T00:00:00`).toLocaleDateString("en-IN", { weekday: "short" }) : "";
}

function TaskLine({ t, past }: { t: ScheduleTask; past: boolean }) {
  const slot = SLOT[t.slot ?? "learn"] ?? SLOT.learn;
  const done = t.status === "done";
  const missed = !done && past && t.status !== "skipped";
  return (
    <div className={`rounded-lg px-3 py-2 ${done ? "opacity-55" : ""} ${missed ? "bg-flame/5 ring-1 ring-flame/35" : ""}`}>
      <div className="flex items-center gap-2 text-xs">
        <span className={`rounded-full px-2 py-0.5 font-semibold ${slot.chip}`}>{slot.label}</span>
        <span className="text-ink-3">{t.minutes} min</span>
        {done && <span className="font-medium text-mint">✓ done</span>}
        {missed && <span className="font-medium text-flame">missed</span>}
        {t.status === "skipped" && <span className="text-ink-3">skipped</span>}
      </div>
      <Link href={t.slot === "check" ? `/checkpoint/${t.topicSlug}` : `/topics/${t.topicSlug}`}
        className={`mt-0.5 block text-sm font-medium text-ink hover:text-violet ${done ? "line-through" : ""}`}>
        {t.topicTitle || t.topicSlug}
      </Link>
      {t.focus && <p className="mt-0.5 line-clamp-2 text-xs text-ink-3">{t.focus}</p>}
      {(t.items ?? []).length > 0 && (
        <ul className="mt-1 space-y-0.5">
          {(t.items ?? []).map((r) => (
            <li key={r.item?.key} className="flex items-center gap-2 text-xs text-ink-2">
              <span className={`h-1.5 w-1.5 shrink-0 rounded-full ${r.progress?.status ? STATUS_DOT[r.progress.status] : "bg-ink/20"}`} />
              <span className="truncate">{r.item?.title}</span>
              <span className={`shrink-0 capitalize ${DIFF_COLOR[r.item?.difficulty ?? ""] ?? ""}`}>{r.item?.difficulty}</span>
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}

function DayCard({ d }: { d: ScheduleDay }) {
  const tasks = d.tasks ?? [];
  const done = tasks.filter((t) => t.status === "done").length;
  return (
    <div id={d.today ? "today" : undefined}
      className={`flex flex-col gap-1 rounded-xl p-3 ring-1 ${d.today ? "bg-violet/[0.04] ring-2 ring-violet shadow-md shadow-violet/10" : "bg-surface-2/75 ring-line/80"}`}>
      <div className="flex items-baseline justify-between px-1">
        <p className="text-sm font-semibold text-ink">
          {d.today ? <span className="text-violet">Today</span> : weekday(d.date)} <span className="font-normal text-ink-3">{formatDay(d.date)}</span>
        </p>
        <p className="text-xs text-ink-3">Day {d.dayNo} · {d.minutes} min{done ? ` · ${done}/${tasks.length}` : ""}</p>
      </div>
      {tasks.map((t) => <TaskLine key={t.id} t={t} past={!!d.past} />)}
    </div>
  );
}

export default function PlanPage() {
  const router = useRouter();
  const [plan, setPlan] = useState<PlanSchedule | null>(null);
  const [open, setOpen] = useState<Record<number, boolean>>({});
  const [blocked, setBlocked] = useState(false);
  const scrolled = useRef(false);

  const load = useCallback(async () => {
    const { data, response } = await api.GET("/api/v1/plan/schedule");
    if (response.status === 404) {
      router.replace("/onboarding");
      return;
    }
    if (!data) return;
    setPlan(data);
    if (!scrolled.current) {
      const current = (data.weeks ?? []).find((w) => (w.days ?? []).some((d) => d.today || !d.past)) ?? data.weeks?.[0];
      const no = current?.weekNo ?? 1;
      setOpen((o) => ({ ...o, [no]: true, [no + 1]: true }));
    }
  }, [router]);
  useLoad(load);

  useEffect(() => {
    if (!plan || scrolled.current) return;
    scrolled.current = true;
    setTimeout(() => document.getElementById("today")?.scrollIntoView({ behavior: "smooth", block: "center" }), 150);
  }, [plan]);

  async function catchUp() {
    const { response } = await api.POST("/api/v1/plan/reschedule", { body: {} });
    if (response.status === 402) setBlocked(true);
    scrolled.current = false;
    await load();
  }

  if (!plan) return <Loading />;
  const weeks = plan.weeks ?? [];
  if (weeks.length === 0) {
    return <EmptyState title="Your schedule is empty"><p>Rebuild it from <a href="/journey" className="font-medium text-violet underline">Journey</a>, or edit your answers in <a href="/onboarding" className="font-medium text-violet underline">onboarding</a>.</p></EmptyState>;
  }
  const total = plan.totalTasks ?? 0;
  const pct = total ? ((plan.doneTasks ?? 0) / total) * 100 : 0;

  return (
    <div className="flex flex-col gap-6">
      <PageHeader icon="plan" art="climb" title="My plan"
        subtitle={`${weeks.length} weeks · ${formatDay(plan.start)} to ${formatDay(plan.end)} · every task, in order. Click a topic to open its questions.`}>
        <div className="max-w-md">
          <p className="mb-1.5 text-sm font-semibold text-ink">{plan.doneTasks} of {total} tasks done</p>
          <Bar value={pct} color="bg-gradient-to-r from-mint to-lime" />
        </div>
      </PageHeader>
      {blocked && <Notice tone="warn">Your trial has ended. <Link href="/billing" className="font-semibold text-flame underline">Subscribe</Link> to re-plan.</Notice>}
      {(plan.missedTasks ?? 0) > 0 && (
        <Notice tone="warn">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <span>{plan.missedTasks} past tasks are not done. Re-plan and we&apos;ll fit them into the coming days, nothing gets lost.</span>
            <Button variant="ghost" onClick={catchUp}>Re-plan around them</Button>
          </div>
        </Notice>
      )}

      <ol className="relative flex flex-col gap-3 border-l border-line pl-6">
        {weeks.map((w) => {
          const days = w.days ?? [];
          const isCurrent = days.some((d) => d.today);
          const isPast = days.every((d) => d.past);
          const weekPct = w.minutes ? ((w.minutesDone ?? 0) / w.minutes) * 100 : 0;
          const expanded = open[w.weekNo ?? 0];
          return (
            <li key={w.weekNo} className="relative">
              <span className={`absolute -left-[31px] top-5 h-3.5 w-3.5 rounded-full ring-4 ring-canvas ${isCurrent ? "bg-violet" : isPast ? (weekPct >= 99 ? "bg-mint" : "bg-flame") : "bg-ink/20"}`} />
              <Card tone="sky" className={`!p-0 ${isCurrent ? "ring-violet/40" : ""}`}>
                <button onClick={() => setOpen({ ...open, [w.weekNo ?? 0]: !expanded })} className="flex w-full flex-wrap items-center gap-4 p-5 text-left">
                  <div className="min-w-0 flex-1">
                    <p className="text-xs font-medium uppercase tracking-wide text-ink-3">
                      Week {w.weekNo} · {formatDay(w.start)}{isCurrent && <span className="ml-2 rounded-full bg-gradient-to-r from-violet to-cobalt px-2 py-0.5 text-[10px] font-bold text-white">YOU ARE HERE</span>}
                    </p>
                    {(w.topics ?? []).length === 0 ? (
                      <p className="mt-0.5 text-lg font-semibold text-ink">{w.headline}</p>
                    ) : (
                      <ol className="mt-1.5 flex flex-col gap-1">
                        {(w.topics ?? []).map((t, i) => (
                          <li key={t.slug} className="flex min-w-0 items-baseline gap-2">
                            <span className="w-4 shrink-0 text-right text-xs text-ink-3">{i + 1}</span>
                            <span className="truncate font-semibold text-ink">{t.title}</span>
                            {t.unit && <span className="shrink-0 text-[10px] font-semibold uppercase tracking-wide text-violet">{t.unit}</span>}
                          </li>
                        ))}
                      </ol>
                    )}
                  </div>
                  <div className="flex items-center gap-4">
                    <div className="w-32">
                      <p className="mb-1 text-right text-xs text-ink-3">{Math.round((w.minutes ?? 0) / 6) / 10} h</p>
                      <Bar value={weekPct} color={isPast && weekPct < 99 ? "bg-flame" : "bg-mint"} />
                    </div>
                    <span className="text-ink-3">{expanded ? "▾" : "▸"}</span>
                  </div>
                </button>
                {expanded && (
                  <div className="grid gap-3 border-t border-line p-4 sm:grid-cols-2 lg:grid-cols-3">
                    {days.map((d) => <DayCard key={d.date} d={d} />)}
                  </div>
                )}
              </Card>
            </li>
          );
        })}
      </ol>
    </div>
  );
}
