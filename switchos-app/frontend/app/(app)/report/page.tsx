"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import { api } from "@/lib/api/client";
import type { AreaReport, LiveReport, SkillReportView } from "@/lib/types";
import { Bar, Button, Card, Loading, Notice, ProgressRing } from "@/components/ui";
import { PACE, RATING_LABELS, SkillReportCard, formatDate } from "@/components/skill-report-card";

function Stat({ value, label, sub }: { value: string; label: string; sub?: string }) {
  return (
    <div className="rounded-xl bg-night p-4">
      <p className="text-2xl font-bold">{value}</p>
      <p className="text-xs text-white/50">{label}</p>
      {sub && <p className="mt-1 text-xs text-white/40">{sub}</p>}
    </div>
  );
}

function AreaRow({ a }: { a: AreaReport }) {
  const color = (a.score ?? 0) >= 70 ? "bg-mint" : (a.score ?? 0) >= 35 ? "bg-violet" : "bg-flame";
  return (
    <div className="flex flex-col gap-2 rounded-xl bg-night p-4">
      <div className="flex flex-wrap items-baseline justify-between gap-2">
        <p className="font-semibold">{a.name}</p>
        <p className="text-sm font-bold">{a.score}%</p>
      </div>
      <Bar value={a.score ?? 0} color={color} />
      <div className="flex flex-wrap gap-x-4 gap-y-1 text-xs text-white/60">
        <span>Topics {a.topicsDone}/{a.topicsTotal}</span>
        <span>Questions {a.questionsSolved}/{a.questionsTotal}</span>
        {(a.checkpointsTotal ?? 0) > 0 && <span>Checkpoints {a.checkpointsPassed}/{a.checkpointsTotal}</span>}
        <span>{a.hoursDone}/{a.hoursTotal} h</span>
        {(a.questionsRevise ?? 0) > 0 && <span className="text-gold">{a.questionsRevise} to revise</span>}
      </div>
      <div className="flex flex-wrap items-center justify-between gap-2 text-xs">
        <span className="text-white/40">Started at: {RATING_LABELS[a.startLevel ?? 0]} · target {RATING_LABELS[a.targetLevel ?? 4]}</span>
        {a.nextTopicSlug && (
          <Link href={`/topics/${a.nextTopicSlug}`} className="text-violet hover:underline">Next: {a.nextTopicTitle} →</Link>
        )}
      </div>
    </div>
  );
}

export default function ReportPage() {
  const [live, setLive] = useState<LiveReport | null>(null);
  const [view, setView] = useState<SkillReportView | null>(null);
  const [missing, setMissing] = useState(false);
  const [copied, setCopied] = useState(false);
  const [how, setHow] = useState(false);
  const [showStart, setShowStart] = useState(false);

  useEffect(() => {
    api.GET("/api/v1/report").then(({ data, response }) => {
      if (data) setLive(data);
      else if (response.status === 404) setMissing(true);
    });
    api.GET("/api/v1/skill-report").then(({ data }) => {
      if (data) setView(data);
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
  if (!live) return <Loading />;

  const pace = PACE[(live.paceStatus ?? "no_deadline") as keyof typeof PACE] ?? PACE.no_deadline;
  const areas = (live.areas ?? []).slice();
  const behindPace = (live.doneHoursPerWeek ?? 0) < (live.plannedHoursPerWeek ?? 0) * 0.8;

  return (
    <div className="grid gap-6 lg:grid-cols-[1fr_300px]">
      <section className="flex min-w-0 flex-col gap-6">
        <Card className="flex flex-col gap-5">
          <div className="flex flex-wrap items-center gap-5">
            <ProgressRing value={live.readinessPercent ?? 0} size={120} label="ready" />
            <div className="min-w-0 flex-1">
              <p className="text-sm text-white/50">{live.trackName}</p>
              <p className="text-2xl font-bold">You&apos;re {live.readinessPercent}% through your prep</p>
              <p className="text-sm text-white/60">
                Finish date <b className="text-white">{formatDate(live.finishDate)}</b>
                {live.deadline ? <> · target {formatDate(live.deadline)}</> : null} · {live.weeksLeft} weeks left
              </p>
              <span className={`mt-2 inline-block rounded-full px-2 py-0.5 text-xs font-semibold ${pace.bg} ${pace.color}`}>{pace.label}</span>
              <button onClick={() => setHow(!how)} className="ml-3 text-xs text-white/50 underline hover:text-white">How is this worked out?</button>
            </div>
          </div>
          {how && (
            <p className="rounded-xl bg-night p-4 text-sm text-white/70">
              Each skill area scores half from study hours completed, 30% from questions marked Solved or Mastered, and 20% from checkpoints
              passed. A topic counts as done when 90% of its hours are done or you pass its checkpoint. Your overall % is the areas weighted by
              their hours. Your self-rating only sets where you start and how many hours each topic gets. It never adds to this score.
            </p>
          )}
          <div className="grid grid-cols-2 gap-2 sm:grid-cols-4">
            <Stat value={`${live.topicsDone}/${live.topicsTotal}`} label="topics done" />
            <Stat value={`${live.questionsSolved}/${live.questionsTotal}`} label="questions solved" />
            <Stat value={`${live.checkpointsPassed}/${live.checkpointsTotal}`} label="checkpoints passed" />
            <Stat value={`${live.doneHoursPerWeek} h`} label="per week lately" sub={`plan: ${live.plannedHoursPerWeek} h`} />
          </div>
          {behindPace && (live.hoursDone ?? 0) > 0 && (
            <Notice tone="warn">You&apos;re studying less than your plan&apos;s {live.plannedHoursPerWeek} h a week. Your finish date moves later if this continues.</Notice>
          )}
        </Card>

        {(live.focus ?? []).length > 0 && (
          <Card className="flex flex-col gap-2">
            <h2 className="font-semibold">Focus next</h2>
            {(live.focus ?? []).map((f) => <p key={f} className="text-sm text-white/70">• {f}</p>)}
          </Card>
        )}

        <Card className="flex flex-col gap-3">
          <h2 className="font-semibold">Skill areas</h2>
          {areas.map((a) => <AreaRow key={a.slug} a={a} />)}
        </Card>

        {view?.report && (
          <div className="flex flex-col gap-3">
            <button onClick={() => setShowStart(!showStart)} className="self-start text-sm text-white/60 hover:text-white">
              {showStart ? "▾" : "▸"} Your starting point from onboarding
            </button>
            {showStart && <SkillReportCard report={view.report} />}
          </div>
        )}
      </section>

      <aside className="flex min-w-0 flex-col gap-4">
        <Card className="flex h-fit flex-col gap-3">
          <h2 className="font-semibold">Share your report</h2>
          <p className="text-sm text-white/60">A public link shows your role, starting point and gaps. It never shows your name or email.</p>
          <Button variant={view?.shared ? "ghost" : "primary"} onClick={toggleShare}>{view?.shared ? "Stop sharing" : "Create public link"}</Button>
          {view?.shared && <Button variant="ghost" onClick={copy}>{copied ? "Copied" : "Copy link"}</Button>}
        </Card>
        <Card className="flex h-fit flex-col gap-2 text-sm">
          <h2 className="font-semibold">Wrong answers in onboarding?</h2>
          <p className="text-white/60">Change your ratings, hours or target date. Your plan and finish date update, and your progress is kept.</p>
          <Link href="/onboarding" className="text-violet hover:underline">Edit my answers →</Link>
        </Card>
      </aside>
    </div>
  );
}
