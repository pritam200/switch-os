"use client";

import { useRouter } from "next/navigation";
import { useEffect, useMemo, useState } from "react";
import { api } from "@/lib/api/client";
import type { OnboardingInput, SkillReport, TrackView } from "@/lib/types";
import { problemMessage } from "@/lib/use-session";
import { Bar, Button, Card, Notice, ProgressRing } from "@/components/ui";
import { SkillReportCard } from "@/components/skill-report-card";

const DAYS = ["MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY", "SUNDAY"] as const;
const WEEKDAYS = DAYS.slice(0, 5);
const WEEKEND = DAYS.slice(5);
const STEPS = ["Role", "You", "Skills", "Schedule", "Job post"];
function isoDate(daysAhead: number) {
  const d = new Date();
  d.setDate(d.getDate() + daysAhead);
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`;
}

const RATING_LABELS = ["Never touched", "Heard of it", "Basics", "Comfortable", "Strong", "Could teach it"];

type Draft = {
  track: string;
  years: number;
  companyType: "service" | "product" | "gcc" | "startup";
  deadline: string;
  ratings: Record<string, number>;
  mode: "windows" | "shift";
  weekdayStart: string;
  weekdayMinutes: number;
  weekendStart: string;
  weekendMinutes: number;
  wake: string;
  shiftStart: string;
  catchUpDay: string;
  jdText: string;
};

const INITIAL: Draft = {
  track: "",
  years: 3,
  companyType: "service",
  deadline: "",
  ratings: {},
  mode: "windows",
  weekdayStart: "20:30",
  weekdayMinutes: 60,
  weekendStart: "10:00",
  weekendMinutes: 120,
  wake: "13:00",
  shiftStart: "21:00",
  catchUpDay: "SUNDAY",
  jdText: "",
};

function weeklyHours(d: Draft): number {
  if (d.mode === "shift") {
    const [wh, wm] = d.wake.split(":").map(Number);
    const [sh, sm] = d.shiftStart.split(":").map(Number);
    let mins = sh * 60 + sm - 120 - (wh * 60 + wm + 60);
    if (mins < 0) mins += 24 * 60;
    return Math.min(60, Math.max(1, Math.round(((mins * 7) / 60) * 10) / 10));
  }
  return Math.round(((d.weekdayMinutes * 5 + d.weekendMinutes * 2) / 60) * 10) / 10;
}

function scheduleFrom(schedule: OnboardingInput["schedule"] | undefined, d: Draft): Partial<Draft> {
  if (!schedule) return {};
  const windows = schedule.windows ?? [];
  const weekday = windows.find((w) => WEEKDAYS.includes(w.day as (typeof WEEKDAYS)[number]));
  const weekend = windows.find((w) => WEEKEND.includes(w.day as (typeof WEEKEND)[number]));
  return {
    mode: schedule.mode === "shift" ? "shift" : "windows",
    weekdayStart: weekday?.start?.slice(0, 5) ?? d.weekdayStart,
    weekdayMinutes: weekday ? weekday.minutes ?? d.weekdayMinutes : schedule.mode === "windows" ? 0 : d.weekdayMinutes,
    weekendStart: weekend?.start?.slice(0, 5) ?? d.weekendStart,
    weekendMinutes: weekend ? weekend.minutes ?? d.weekendMinutes : schedule.mode === "windows" ? 0 : d.weekendMinutes,
    wake: schedule.wake?.slice(0, 5) ?? d.wake,
    shiftStart: schedule.shiftStart?.slice(0, 5) ?? d.shiftStart,
    catchUpDay: schedule.catchUpDay ?? d.catchUpDay,
  };
}

function toInput(d: Draft): OnboardingInput {
  const windows =
    d.mode === "windows"
      ? [
          ...WEEKDAYS.filter(() => d.weekdayMinutes > 0).map((day) => ({ day, label: "Evening", start: d.weekdayStart, minutes: d.weekdayMinutes })),
          ...WEEKEND.filter(() => d.weekendMinutes > 0).map((day) => ({ day, label: "Weekend", start: d.weekendStart, minutes: d.weekendMinutes })),
        ]
      : [];
  return {
    track: d.track,
    years: d.years,
    variant: d.companyType === "service" ? "service" : "product",
    companyType: d.companyType,
    weeklyHours: weeklyHours(d),
    deadline: d.deadline || undefined,
    ratings: d.ratings,
    jdText: d.jdText || undefined,
    schedule: {
      mode: d.mode,
      windows,
      wake: d.mode === "shift" ? d.wake : undefined,
      shiftStart: d.mode === "shift" ? d.shiftStart : undefined,
      switchDays: [],
      catchUpDay: d.catchUpDay,
    },
  };
}

export default function OnboardingPage() {
  const router = useRouter();
  const [step, setStep] = useState(0);
  const [tracks, setTracks] = useState<TrackView[]>([]);
  const [draft, setDraft] = useState<Draft>(INITIAL);
  const [competencies, setCompetencies] = useState<{ slug: string; name: string }[]>([]);
  const [preview, setPreview] = useState<SkillReport | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);
  const [waitlistTrack, setWaitlistTrack] = useState("");
  const [waitlisted, setWaitlisted] = useState(false);

  const set = <K extends keyof Draft>(key: K, value: Draft[K]) => setDraft((d) => ({ ...d, [key]: value }));
  const input = useMemo(() => toInput(draft), [draft]);

  useEffect(() => {
    api.GET("/api/v1/tracks").then(({ data }) => data && setTracks(data));
    api.GET("/api/v1/onboarding").then(({ data }) => {
      if (!data) return;
      setDraft((d) => ({
        ...d,
        track: data.track ?? d.track,
        years: data.years ?? d.years,
        companyType: (data.companyType as Draft["companyType"]) ?? d.companyType,
        deadline: data.deadline ?? "",
        ratings: (data.ratings as Record<string, number>) ?? {},
        jdText: data.jdText ?? "",
        ...scheduleFrom(data.schedule, d),
      }));
    });
  }, []);

  useEffect(() => {
    if (!draft.track) return;
    api.POST("/api/v1/preview", { body: { ...toInput({ ...INITIAL, track: draft.track }), ratings: {} } }).then(({ data }) => {
      if (data?.gaps) setCompetencies(data.gaps.map((g) => ({ slug: g.slug ?? "", name: g.name ?? "" })));
    });
  }, [draft.track]);

  useEffect(() => {
    if (step < 2 || !draft.track) return;
    const handle = setTimeout(() => {
      api.POST("/api/v1/preview", { body: input }).then(({ data, error }) => {
        if (data) {
          setPreview(data);
          setError(null);
        } else if (error) setError(problemMessage(error));
      });
    }, 350);
    return () => clearTimeout(handle);
  }, [input, step, draft.track]);

  async function finish() {
    setSaving(true);
    setError(null);
    const { response, error } = await api.PUT("/api/v1/onboarding", { body: input });
    setSaving(false);
    if (response.ok) router.replace("/today");
    else if (response.status === 402) router.push("/billing");
    else setError(problemMessage(error));
  }

  async function joinWaitlist() {
    const me = await api.GET("/api/v1/me");
    if (!me.data?.email || !waitlistTrack.trim()) return;
    await api.POST("/api/v1/waitlist", { body: { email: me.data.email, track: waitlistTrack.trim().toLowerCase().replace(/\s+/g, "-").slice(0, 64) } });
    setWaitlisted(true);
  }

  const canNext = [Boolean(draft.track), true, true, weeklyHours(draft) >= 1, true][step];
  const ready = tracks.filter((t) => t.status === "complete" || t.status === "early_access" || t.status === "draft");

  return (
    <div className="grid gap-6 lg:grid-cols-[1fr_340px]">
      <Card className="flex flex-col gap-6">
        <div>
          <div className="mb-2 flex justify-between text-xs text-white/50">
            {STEPS.map((s, i) => (
              <span key={s} className={i <= step ? "text-white" : ""}>{s}</span>
            ))}
          </div>
          <Bar value={((step + 1) / STEPS.length) * 100} />
        </div>

        {step === 0 && (
          <div className="flex flex-col gap-4">
            <h1 className="text-2xl font-bold">Which job are you switching to?</h1>
            <div className="grid gap-3 sm:grid-cols-2">
              {ready.map((t) => (
                <button key={t.slug} onClick={() => set("track", t.slug ?? "")}
                  className={`rounded-xl p-4 text-left ring-2 transition ${draft.track === t.slug ? "bg-violet/20 ring-violet" : "bg-night ring-white/5 hover:ring-white/20"}`}>
                  <p className="font-semibold">{t.name}</p>
                  <p className="text-xs text-white/50">{t.status === "complete" ? "Full roadmap" : "Early access"}</p>
                </button>
              ))}
            </div>
            <div className="rounded-xl bg-night p-4 text-sm">
              <p className="font-semibold">Role not listed?</p>
              <p className="text-white/60">We add a new role when enough people ask. Tell us yours.</p>
              {waitlisted ? (
                <p className="mt-2 text-mint">You&apos;re on the list. We&apos;ll email you when it opens.</p>
              ) : (
                <div className="mt-2 flex gap-2">
                  <input value={waitlistTrack} onChange={(e) => setWaitlistTrack(e.target.value)} placeholder="e.g. Data engineer"
                    className="flex-1 rounded-lg bg-night-2 px-3 py-2 outline-none ring-1 ring-white/10 focus:ring-violet" />
                  <Button variant="ghost" onClick={joinWaitlist}>Notify me</Button>
                </div>
              )}
            </div>
          </div>
        )}

        {step === 1 && (
          <div className="flex flex-col gap-5">
            <h1 className="text-2xl font-bold">A bit about you</h1>
            <label className="flex flex-col gap-2">
              <span className="text-sm text-white/70">Years of work experience: <b className="text-white">{draft.years}</b></span>
              <input type="range" min={0} max={20} value={draft.years} onChange={(e) => set("years", Number(e.target.value))} className="accent-violet" />
            </label>
            <div className="flex flex-col gap-2">
              <span className="text-sm text-white/70">What kind of company are you aiming for?</span>
              <div className="grid grid-cols-2 gap-2 sm:grid-cols-4">
                {(["service", "product", "gcc", "startup"] as const).map((c) => (
                  <button key={c} onClick={() => set("companyType", c)}
                    className={`rounded-lg px-3 py-2 text-sm capitalize ring-1 ${draft.companyType === c ? "bg-violet/25 ring-violet" : "ring-white/10"}`}>
                    {c === "gcc" ? "GCC" : c}
                  </button>
                ))}
              </div>
            </div>
            <label className="flex flex-col gap-2">
              <span className="text-sm text-white/70">Target date (optional, up to 4 months away)</span>
              <input type="date" value={draft.deadline} onChange={(e) => set("deadline", e.target.value)}
                min={isoDate(1)} max={isoDate(16 * 7)}
                className="w-fit rounded-lg bg-night px-3 py-2 ring-1 ring-white/10" />
              <span className="text-xs text-white/40">Leave it empty and we plan for 16 weeks. Plans never run longer than 4 months.</span>
            </label>
          </div>
        )}

        {step === 2 && (
          <div className="flex flex-col gap-4">
            <h1 className="text-2xl font-bold">Rate yourself honestly</h1>
            <p className="text-sm text-white/60">This only shapes your plan. You can take a 5-question checkpoint later to skip topics you know.</p>
            {competencies.map((c) => {
              const v = draft.ratings[c.slug] ?? 0;
              return (
                <label key={c.slug} className="flex flex-col gap-1">
                  <span className="flex justify-between text-sm"><b>{c.name}</b><span className="text-white/60">{RATING_LABELS[v]}</span></span>
                  <input type="range" min={0} max={5} value={v} className="accent-violet"
                    onChange={(e) => set("ratings", { ...draft.ratings, [c.slug]: Number(e.target.value) })} />
                </label>
              );
            })}
          </div>
        )}

        {step === 3 && (
          <div className="flex flex-col gap-4">
            <h1 className="text-2xl font-bold">When can you study?</h1>
            <div className="flex gap-2">
              {(["windows", "shift"] as const).map((m) => (
                <button key={m} onClick={() => set("mode", m)}
                  className={`rounded-lg px-3 py-2 text-sm ring-1 ${draft.mode === m ? "bg-violet/25 ring-violet" : "ring-white/10"}`}>
                  {m === "windows" ? "Regular day job" : "Night shift"}
                </button>
              ))}
            </div>
            {draft.mode === "windows" ? (
              <div className="grid gap-4 sm:grid-cols-2">
                <TimeBlock title="Weekdays" start={draft.weekdayStart} minutes={draft.weekdayMinutes}
                  onStart={(v) => set("weekdayStart", v)} onMinutes={(v) => set("weekdayMinutes", v)} />
                <TimeBlock title="Weekends" start={draft.weekendStart} minutes={draft.weekendMinutes}
                  onStart={(v) => set("weekendStart", v)} onMinutes={(v) => set("weekendMinutes", v)} />
              </div>
            ) : (
              <div className="grid gap-4 sm:grid-cols-2">
                <label className="flex flex-col gap-1 text-sm">I wake up at
                  <input type="time" value={draft.wake} onChange={(e) => set("wake", e.target.value)} className="rounded-lg bg-night px-3 py-2 ring-1 ring-white/10" />
                </label>
                <label className="flex flex-col gap-1 text-sm">My shift starts at
                  <input type="time" value={draft.shiftStart} onChange={(e) => set("shiftStart", e.target.value)} className="rounded-lg bg-night px-3 py-2 ring-1 ring-white/10" />
                </label>
              </div>
            )}
            <label className="flex items-center gap-3 text-sm">Catch-up day
              <select value={draft.catchUpDay} onChange={(e) => set("catchUpDay", e.target.value)} className="rounded-lg bg-night px-3 py-2 ring-1 ring-white/10">
                {DAYS.map((d) => <option key={d} value={d}>{d[0] + d.slice(1).toLowerCase()}</option>)}
              </select>
            </label>
            <p className="text-sm text-white/60">That&apos;s about <b className="text-white">{weeklyHours(draft)} hours a week</b>.</p>
          </div>
        )}

        {step === 4 && (
          <div className="flex flex-col gap-3">
            <h1 className="text-2xl font-bold">Paste a job post you like (optional)</h1>
            <p className="text-sm text-white/60">We match its skills to your plan and tell you what it asks for that we don&apos;t cover yet.</p>
            <textarea value={draft.jdText} onChange={(e) => set("jdText", e.target.value.slice(0, 10000))} rows={10}
              placeholder="Paste the job description here"
              className="rounded-xl bg-night p-3 text-sm outline-none ring-1 ring-white/10 focus:ring-violet" />
          </div>
        )}

        {error && <Notice tone="error">{error}</Notice>}

        <div className="flex justify-between">
          <Button variant="ghost" onClick={() => setStep((s) => Math.max(0, s - 1))} disabled={step === 0}>Back</Button>
          {step < STEPS.length - 1 ? (
            <Button onClick={() => setStep((s) => s + 1)} disabled={!canNext}>Next</Button>
          ) : (
            <Button onClick={finish} disabled={saving}>{saving ? "Building your plan…" : "Build my plan"}</Button>
          )}
        </div>
      </Card>

      <aside className="flex flex-col gap-4">
        {preview ? (
          <SkillReportCard report={preview} compact />
        ) : (
          <Card className="flex flex-col items-center gap-3 text-center">
            <ProgressRing value={0} size={110} label="ready" />
            <p className="text-sm text-white/60">Your readiness and timeline appear here as you answer.</p>
          </Card>
        )}
      </aside>
    </div>
  );
}

function TimeBlock({ title, start, minutes, onStart, onMinutes }: {
  title: string; start: string; minutes: number; onStart: (v: string) => void; onMinutes: (v: number) => void;
}) {
  return (
    <div className="flex flex-col gap-2 rounded-xl bg-night p-4">
      <p className="font-semibold">{title}</p>
      <label className="flex items-center justify-between text-sm">From
        <input type="time" value={start} onChange={(e) => onStart(e.target.value)} className="rounded-lg bg-night-2 px-2 py-1 ring-1 ring-white/10" />
      </label>
      <label className="flex flex-col gap-1 text-sm">For {minutes} min a day
        <input type="range" min={0} max={240} step={15} value={minutes} onChange={(e) => onMinutes(Number(e.target.value))} className="accent-violet" />
      </label>
    </div>
  );
}
