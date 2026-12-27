"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useCallback, useState } from "react";
import { useLoad } from "@/lib/use-session";
import { api } from "@/lib/api/client";
import type { TaskView, Today, TodayPractice } from "@/lib/types";
import { QuestionRow } from "@/components/practice";
import { BadgeShelf, badgeName } from "@/components/badges";
import { Art } from "@/components/brand";
import { Celebration, RewardToast } from "@/components/celebration";
import { Icon } from "@/components/icons";
import { Bar, Button, Card, Chip, EmptyState, Loading, Notice, ProgressRing, StatTile, TONE_HEX, type Tone } from "@/components/ui";

const SLOT_STYLE: Record<string, { label: string; tone: Tone; icon: string }> = {
  revise: { label: "Revise", tone: "gold", icon: "revise" },
  learn: { label: "Learn", tone: "violet", icon: "book" },
  practice: { label: "Practice", tone: "mint", icon: "code" },
  check: { label: "Checkpoint", tone: "flame", icon: "quiz" },
};

function greeting(hour: number) {
  return hour < 12 ? "Good morning" : hour < 17 ? "Good afternoon" : "Good evening";
}

export default function TodayPage() {
  const router = useRouter();
  const [today, setToday] = useState<Today | null>(null);
  const [blocked, setBlocked] = useState(false);
  const [busy, setBusy] = useState<number | null>(null);
  const [toast, setToast] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [moment, setMoment] = useState<{ title: string; text: string; xp: number } | null>(null);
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
      const xp = task.xp ?? 0;
      const list = today?.tasks ?? [];
      const dayDone = list.every((t) => t.id === task.id || t.status === "done");
      const before = today?.stats?.badges ?? [];
      const fresh = (result.data.badges ?? []).filter((b) => !before.includes(b));
      if (dayDone) {
        const badge = fresh.length ? ` New badge: ${fresh.map(badgeName).join(", ")}.` : "";
        setMoment({ title: "Day complete!", text: `Every task done.${streak ? ` You're on a ${streak}-day streak.` : ""}${badge}`, xp });
      } else if (fresh.length) {
        setMoment({ title: "New badge!", text: `You earned “${fresh.map(badgeName).join("”, “")}”.`, xp });
      } else {
        setToast(`+${xp} XP${streak ? ` · ${streak}-day streak` : ""}`);
        setTimeout(() => setToast(null), 2200);
      }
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
      setNotice("Re-planned. Missed work is spread over the coming days and your finish date is updated.");
      setTimeout(() => setNotice(null), 3500);
    }
    await load();
  }

  if (!today) return <Loading />;
  const stats = today.stats;
  const planned = today.minutesPlanned ?? 0;
  const done = today.minutesDone ?? 0;
  const pct = planned ? (done / planned) * 100 : 0;
  const tasks = today.tasks ?? [];
  const doneCount = tasks.filter((t) => t.status === "done").length;
  const hour = new Date().getHours();
  const next = tasks.find((t) => t.status !== "done" && t.status !== "skipped");
  const allDone = tasks.length > 0 && doneCount === tasks.length;
  const taskHref = (t: TaskView) => (t.slot === "check" ? `/checkpoint/${t.topicSlug}` : `/topics/${t.topicSlug}`);

  return (
    <div className="grid gap-6 xl:grid-cols-[1fr_300px]">
      <section className="flex min-w-0 flex-col gap-4">
        <div className="hero-panel relative overflow-hidden rounded-3xl p-6 ring-1 ring-line/90 sm:p-7">
          <div className="relative flex items-center gap-4">
            <div className="min-w-0 flex-1">
              <p className="text-sm font-medium text-ink-3">
                {new Date(`${today.date}T00:00:00`).toLocaleDateString("en-IN", { weekday: "long", day: "numeric", month: "long" })}
              </p>
              <h1 className="mt-1 text-3xl font-extrabold text-ink sm:text-4xl">{greeting(hour)}</h1>
              <p className="mt-2 text-ink-2">
                {tasks.length === 0 ? "Nothing scheduled. Enjoy the break."
                  : allDone ? "All done for today. Great work!"
                  : `${tasks.length - doneCount} task${tasks.length - doneCount === 1 ? "" : "s"} left · ${Math.max(0, planned - done)} min. ${stats?.activeToday ? "Your streak is safe for today." : stats?.streakDays ? "Finish one to keep your streak going." : "Finish one to start a streak."}`}
              </p>
              {tasks.length > 0 && <div className="mt-4 max-w-md"><Bar value={pct} color="bg-gradient-to-r from-violet via-cobalt to-mint" /></div>}
              {next && (
                <Link href={taskHref(next)} className="mt-5 inline-flex max-w-full items-center gap-2 rounded-xl bg-gradient-to-r from-violet to-cobalt px-5 py-3 font-bold text-white shadow-md shadow-violet/25 transition hover:brightness-110 active:translate-y-px">
                  <span className="truncate">{doneCount ? "Continue" : "Start"}: {next.topicTitle || next.topicSlug}</span>
                  <Icon name="arrow" className="h-5 w-5 shrink-0" />
                </Link>
              )}
            </div>
            <Art name={allDone ? "celebrate" : tasks.length === 0 ? "rest" : "climb"} decorative className="-my-3 hidden h-52 w-52 shrink-0 sm:block" />
          </div>
        </div>
        <div className="grid grid-cols-2 gap-3 sm:grid-cols-4">
          <StatTile tone="violet" icon={<Icon name="clock" className="h-5 w-5" />} value={`${done}/${planned}`} label="minutes today" />
          <StatTile tone="flame" icon={<Icon name="flame" className="h-5 w-5" />} value={stats?.streakDays ?? 0} label="day streak" hint={`Longest ${stats?.longestStreak ?? 0}`} />
          <StatTile tone="gold" icon={<Icon name="star" className="h-5 w-5" />} value={stats?.xp ?? 0} label="XP earned" hint={`Lv ${stats?.level ?? 1} · ${stats?.levelName ?? ""}`} />
          <StatTile tone="mint" icon={<Icon name="check" className="h-5 w-5" />} value={`${doneCount}/${tasks.length}`} label="tasks done" />
        </div>
        {blocked && (
          <Notice tone="warn">
            Your trial has ended. <Link href="/billing" className="font-semibold text-flame underline">Subscribe for ₹199/month</Link> to keep going.
          </Notice>
        )}
        {notice && <Notice tone="ok">{notice}</Notice>}
        {(practice?.missedTasks ?? 0) > 0 && (
          <Card tone="flame" className="flex flex-wrap items-center justify-between gap-3">
            <p className="text-sm text-ink">
              <b>{practice?.missedTasks} task{practice?.missedTasks === 1 ? "" : "s"} overdue</b>
              <span className="text-ink-2"> from earlier days. Re-plan to fit them into the coming days.</span>
            </p>
            <Button onClick={replanWeek}>Re-plan now</Button>
          </Card>
        )}
        {tasks.length === 0 && (
          <EmptyState title="Nothing scheduled today">
            A rest day or a switch day you marked. See what&apos;s coming on <Link href="/plan" className="font-medium text-violet underline">My plan</Link>.
          </EmptyState>
        )}
        {(practice?.due ?? []).length > 0 && (
          <Card tone="gold" className="flex flex-col gap-2">
            <div className="flex items-baseline justify-between">
              <h2 className="flex items-center gap-2 font-semibold text-ink"><Icon name="revise" className="h-4 w-4 text-gold" /> Due for revision · {practice?.due?.length}</h2>
              <Link href="/tracker" className="text-xs font-medium text-ink-3 hover:text-violet">Tracker →</Link>
            </div>
            <p className="text-xs text-ink-3">Questions you solved earlier. Answer from memory; mark Solved if you still have it.</p>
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
            <Card key={t.id} tone={style.tone} className={`flex flex-col gap-3 transition ${isDone ? "opacity-65" : t.id === next?.id ? "ring-2 !ring-violet/35" : ""}`}>
              <div className="flex min-w-0 items-center gap-4">
              <button
                onClick={() => act(t, isDone ? "undo" : "complete")}
                disabled={busy === t.id}
                aria-label={isDone ? "Mark not done" : "Mark done"}
                className={`flex h-11 w-11 shrink-0 items-center justify-center rounded-2xl ring-2 transition hover:scale-105 active:scale-95 disabled:opacity-50 ${isDone ? "bg-mint text-white ring-mint" : "ring-line"}`}
                style={isDone ? undefined : { background: `${TONE_HEX[style.tone][0]}16`, color: TONE_HEX[style.tone][0] }}
              >
                <Icon name={isDone ? "check" : style.icon} className="h-5 w-5" />
              </button>
              <div className="min-w-0 flex-1">
                <div className="flex flex-wrap items-center gap-2 text-xs">
                  <Chip tone={style.tone}>{style.label}</Chip>
                  <span className="text-ink-3">{t.windowLabel} · {t.minutes} min · +{t.xp} XP</span>
                  {t.id === next?.id && <span className="rounded-full bg-violet px-2.5 py-0.5 font-bold text-white">Up next</span>}
                  {t.sprint && <Chip tone="flame">Sprint</Chip>}
                </div>
                <Link
                  href={taskHref(t)}
                  className={`mt-1 line-clamp-2 block text-lg font-semibold leading-snug text-ink transition hover:text-violet ${isDone ? "line-through" : ""}`}
                >
                  {t.topicTitle || t.topicSlug}
                </Link>
              </div>
              {!isDone && !skipped && (
                <button onClick={() => act(t, "skip")} className="text-xs font-medium text-ink-3 hover:text-ink">Skip</button>
              )}
              {skipped && <span className="text-xs text-ink-3">Skipped</span>}
              </div>
              {!isDone && (practice?.tasks?.[String(t.id)] ?? []).length > 0 && (
                <div className="flex flex-col gap-2 sm:pl-[60px]">
                  <p className="text-xs text-ink-3">Work through these, mark each one, then tick the task:</p>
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
        <Card tone="violet" className="hidden flex-col items-center gap-3 xl:flex">
          <ProgressRing value={pct} size={132} label="today" />
          <p className="text-center text-sm text-ink-2">{pct >= 100 ? "Done for today. Nice work." : stats?.streakDays ? "Finish today's tasks to fill the ring." : "Your first task starts a streak."}</p>
        </Card>
        {stats && (
          <Card tone="gold" className="flex flex-col gap-3">
            <div className="flex items-baseline justify-between text-sm">
              <span className="font-semibold text-ink">Level {stats.level} · {stats.levelName}</span>
              <span className="text-ink-3">{stats.xpIntoLevel ?? 0}/{stats.xpPerLevel ?? 0} XP</span>
            </div>
            <Bar value={((stats.xpIntoLevel ?? 0) / (stats.xpPerLevel || 1)) * 100} color="bg-gradient-to-r from-gold to-flame" />
            <BadgeShelf stats={stats} />
          </Card>
        )}
        <Card tone="sky" className="flex flex-col gap-2">
          <p className="text-sm font-semibold text-ink">Quick links</p>
          {[["/plan", "plan", "See the full plan"], ["/tracker", "tracker", "Track every question"], ["/notes", "notes", "Read my notes"]].map(([href, icon, label]) => (
            <Link key={href} href={href} className="flex items-center gap-2 rounded-lg px-2 py-1.5 text-sm font-medium text-ink-2 transition hover:bg-surface-2 hover:text-ink">
              <Icon name={icon} className="h-4 w-4 text-sky" /> {label}
            </Link>
          ))}
        </Card>
        <Button variant="ghost" onClick={replanWeek}>Fell behind? Re-plan my week</Button>
      </aside>
      <RewardToast>{toast}</RewardToast>
      {moment && <Celebration title={moment.title} text={moment.text} xp={moment.xp} onClose={() => setMoment(null)} />}
    </div>
  );
}
