"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useCallback, useState } from "react";
import { useLoad } from "@/lib/use-session";
import { api } from "@/lib/api/client";
import type { TaskView, Today, TodayPractice } from "@/lib/types";
import { QuestionRow } from "@/components/practice";
import { Bar, Button, Card, Loading, Notice, ProgressRing } from "@/components/ui";

const SLOT_STYLE: Record<string, { label: string; color: string; icon: string }> = {
  revise: { label: "Revise", color: "bg-gold/15 text-gold", icon: "↺" },
  learn: { label: "Learn", color: "bg-violet/20 text-violet", icon: "◆" },
  practice: { label: "Practice", color: "bg-mint/15 text-mint", icon: "⚡" },
  check: { label: "Checkpoint", color: "bg-flame/15 text-flame", icon: "✓" },
};

export default function TodayPage() {
  const router = useRouter();
  const [today, setToday] = useState<Today | null>(null);
  const [blocked, setBlocked] = useState(false);
  const [busy, setBusy] = useState<number | null>(null);
  const [celebrate, setCelebrate] = useState<string | null>(null);
  const [practice, setPractice] = useState<TodayPractice | null>(null);

  const load = useCallback(async () => {
    const plan = await api.GET("/api/v1/plan");
    if (plan.response.status === 404) {
      router.replace("/onboarding");
      return;
    }
    const [{ data }, extra] = await Promise.all([api.GET("/api/v1/today"), api.GET("/api/v1/today/practice")]);
    if (data) setToday(data);
    if (extra.data) setPractice(extra.data);
  }, [router]);

  useLoad(load);

  async function act(task: TaskView, action: "complete" | "undo" | "skip") {
    if (task.id == null) return;
    setBusy(task.id);
    const opts = { params: { path: { id: task.id } }, body: {} };
    const result =
      action === "complete"
        ? await api.POST("/api/v1/tasks/{id}/complete", opts)
        : action === "undo"
          ? await api.POST("/api/v1/tasks/{id}/undo", opts)
          : await api.POST("/api/v1/tasks/{id}/skip", opts);
    setBusy(null);
    if (result.response.status === 402) {
      setBlocked(true);
      return;
    }
    if (action === "complete" && result.data && typeof result.data === "object" && "streakDays" in result.data) {
      const streak = result.data.streakDays ?? 0;
      setCelebrate(`+${task.xp ?? 0} XP${streak ? ` · ${streak}-day streak 🔥` : ""}`);
      setTimeout(() => setCelebrate(null), 2200);
    }
    await load();
  }

  async function replanWeek() {
    const { response } = await api.POST("/api/v1/plan/reschedule", { body: {} });
    if (response.status === 402) {
      setBlocked(true);
      return;
    }
    if (response.ok) {
      setCelebrate("Re-planned. Missed work is spread over the coming days and your finish date is updated.");
      setTimeout(() => setCelebrate(null), 3500);
    }
    await load();
  }

  if (!today) return <Loading />;
  const stats = today.stats;
  const planned = today.minutesPlanned ?? 0;
  const done = today.minutesDone ?? 0;
  const pct = planned ? (done / planned) * 100 : 0;
  const tasks = today.tasks ?? [];

  return (
    <div className="grid gap-6 lg:grid-cols-[1fr_300px]">
      <section className="flex min-w-0 flex-col gap-4">
        <div className="flex items-end justify-between">
          <div>
            <p className="text-sm text-white/50">
              {new Date(`${today.date}T00:00:00`).toLocaleDateString("en-IN", { weekday: "long", day: "numeric", month: "long" })}
            </p>
            <h1 className="text-3xl font-bold">Today&apos;s plan</h1>
          </div>
          <p className="text-sm text-white/60">{done} / {planned} min</p>
        </div>
        {blocked && (
          <Notice tone="warn">
            Your trial has ended. <Link href="/billing" className="font-semibold underline">Subscribe for ₹199/month</Link> to keep going.
          </Notice>
        )}
        {celebrate && <Notice tone="ok">{celebrate}</Notice>}
        {(practice?.missedTasks ?? 0) > 0 && (
          <Card className="flex flex-wrap items-center justify-between gap-3 ring-flame/30">
            <p className="text-sm">
              <b>{practice?.missedTasks} task{practice?.missedTasks === 1 ? "" : "s"} overdue</b>
              <span className="text-white/60"> from earlier days. Re-plan to fit them into the coming days.</span>
            </p>
            <Button onClick={replanWeek}>Re-plan now</Button>
          </Card>
        )}
        {tasks.length === 0 && (
          <Card>
            <p className="text-lg font-semibold">Nothing scheduled today.</p>
            <p className="mt-1 text-white/60">A rest day or a switch day you marked. See what&apos;s coming on <Link href="/plan" className="underline">My plan</Link>.</p>
          </Card>
        )}
        {(practice?.due ?? []).length > 0 && (
          <Card className="flex flex-col gap-2 ring-gold/30">
            <div className="flex items-baseline justify-between">
              <h2 className="font-semibold"><span className="text-gold">↺</span> Due for revision · {practice?.due?.length}</h2>
              <Link href="/tracker" className="text-xs text-white/50 hover:text-white">Tracker →</Link>
            </div>
            <p className="text-xs text-white/50">Questions you solved earlier. Answer from memory; mark Solved if you still have it.</p>
            {(practice?.due ?? []).slice(0, 5).map((d) => (
              <QuestionRow key={d.item?.key} item={d.item!} progress={d.progress} compact onBlocked={() => setBlocked(true)} />
            ))}
          </Card>
        )}
        {tasks.map((t) => {
          const style = SLOT_STYLE[t.slot ?? "learn"] ?? SLOT_STYLE.learn;
          const isDone = t.status === "done";
          const skipped = t.status === "skipped";
          return (
            <Card key={t.id} className={`flex flex-col gap-3 transition ${isDone ? "opacity-60" : ""}`}>
              <div className="flex min-w-0 items-center gap-4">
              <button
                onClick={() => act(t, isDone ? "undo" : "complete")}
                disabled={busy === t.id}
                aria-label={isDone ? "Mark not done" : "Mark done"}
                className={`flex h-11 w-11 shrink-0 items-center justify-center rounded-full text-lg ring-2 transition ${isDone ? "bg-mint text-night ring-mint" : "ring-white/20 hover:ring-violet"}`}
              >
                {isDone ? "✓" : style.icon}
              </button>
              <div className="min-w-0 flex-1">
                <div className="flex flex-wrap items-center gap-2 text-xs">
                  <span className={`rounded-full px-2 py-0.5 font-semibold ${style.color}`}>{style.label}</span>
                  <span className="text-white/50">{t.windowLabel} · {t.minutes} min · +{t.xp} XP</span>
                  {t.sprint && <span className="rounded-full bg-flame/20 px-2 py-0.5 font-semibold text-flame">Sprint</span>}
                </div>
                <Link
                  href={t.slot === "check" ? `/checkpoint/${t.topicSlug}` : `/topics/${t.topicSlug}`}
                  className={`mt-1 block truncate text-lg font-semibold hover:text-violet ${isDone ? "line-through" : ""}`}
                >
                  {t.topicTitle || t.topicSlug}
                </Link>
              </div>
              {!isDone && !skipped && (
                <button onClick={() => act(t, "skip")} className="text-xs text-white/40 hover:text-white">Skip</button>
              )}
              {skipped && <span className="text-xs text-white/40">Skipped</span>}
              </div>
              {!isDone && (practice?.tasks?.[String(t.id)] ?? []).length > 0 && (
                <div className="flex flex-col gap-2 sm:pl-[60px]">
                  <p className="text-xs text-white/40">Work through these, mark each one, then tick the task:</p>
                  {(practice?.tasks?.[String(t.id)] ?? []).map((r) => (
                    <QuestionRow key={r.item?.key} item={r.item!} progress={r.progress} note={r.note} compact onBlocked={() => setBlocked(true)} />
                  ))}
                </div>
              )}
            </Card>
          );
        })}
      </section>
      <aside className="flex min-w-0 flex-col gap-4">
        <Card className="flex flex-col items-center gap-3">
          <ProgressRing value={pct} size={120} label="today" />
          <p className="text-sm text-white/60">{pct >= 100 ? "Done for today. Nice work." : "Finish today to keep your streak."}</p>
        </Card>
        {stats && (
          <Card className="flex flex-col gap-3">
            <div className="flex items-center justify-between">
              <span className="text-3xl">🔥</span>
              <div className="text-right">
                <p className="text-2xl font-bold text-flame">{stats.streakDays} days</p>
                <p className="text-xs text-white/50">Longest {stats.longestStreak}</p>
              </div>
            </div>
            <div>
              <div className="mb-1 flex justify-between text-sm">
                <span className="font-semibold">Lv {stats.level} · {stats.levelName}</span>
                <span className="text-white/50">{stats.xp} XP</span>
              </div>
              <Bar value={((stats.xpIntoLevel ?? 0) / (stats.xpPerLevel || 1)) * 100} color="bg-gold" />
            </div>
            {(stats.badges ?? []).length > 0 && (
              <div className="flex flex-wrap gap-1.5">
                {(stats.badges ?? []).map((b) => (
                  <span key={b} className="rounded-full bg-white/5 px-2 py-1 text-xs">🏅 {b}</span>
                ))}
              </div>
            )}
          </Card>
        )}
        <Button variant="ghost" onClick={replanWeek}>Fell behind? Re-plan my week</Button>
      </aside>
    </div>
  );
}
