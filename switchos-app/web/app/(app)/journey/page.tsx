"use client";

import Link from "next/link";
import { useCallback, useState } from "react";
import { api } from "@/lib/api/client";
import type { PlanView, TopicProgress } from "@/lib/types";
import { problemMessage, useLoad } from "@/lib/use-session";
import { Button, Card, LinkButton, Loading, Notice } from "@/components/ui";

function state(t: TopicProgress): "done" | "active" | "todo" | "cut" {
  if (t.cut) return "cut";
  const pct = (t.minutesDone ?? 0) / Math.max(1, (t.hours ?? 1) * 60);
  if (t.checkpointPassed || pct >= 0.9) return "done";
  if ((t.minutesDone ?? 0) > 0) return "active";
  return "todo";
}

const NODE = {
  done: "bg-mint text-night ring-mint",
  active: "bg-violet text-white ring-violet animate-pulse",
  todo: "bg-night text-white/70 ring-white/15",
  cut: "bg-night text-white/30 ring-white/5",
};

export default function JourneyPage() {
  const [plan, setPlan] = useState<PlanView | null>(null);
  const [message, setMessage] = useState<{ tone: "ok" | "error"; text: string } | null>(null);
  const [showCut, setShowCut] = useState(false);

  const load = useCallback(async () => {
    const { data } = await api.GET("/api/v1/plan");
    if (data) setPlan(data);
  }, []);

  useLoad(load);

  async function run(action: "replan" | "undo") {
    const result = action === "replan" ? await api.POST("/api/v1/plan/replan", { body: {} }) : await api.POST("/api/v1/plan/undo", { body: {} });
    if (result.data) {
      setPlan(result.data);
      setMessage({ tone: "ok", text: action === "replan" ? "Plan rebuilt from your latest progress." : "Went back to your previous plan." });
    } else setMessage({ tone: "error", text: problemMessage(result.error) });
  }

  if (!plan) return <Loading />;
  const topics = plan.topics ?? [];
  const visible = topics.filter((t) => showCut || !t.cut);
  const units: { unit: string; items: TopicProgress[] }[] = [];
  for (const t of visible) {
    const last = units[units.length - 1];
    if (last && last.unit === t.unit) last.items.push(t);
    else units.push({ unit: t.unit ?? "", items: [t] });
  }
  const done = topics.filter((t) => state(t) === "done").length;
  const planned = topics.filter((t) => !t.cut).length;

  return (
    <div className="flex flex-col gap-6">
      <div className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <p className="text-sm text-white/50">Version {plan.versionNo} · {plan.createdBy?.replace("_", " ")}</p>
          <h1 className="text-3xl font-bold">Your journey</h1>
          <p className="text-white/60">{done} of {planned} topics done</p>
        </div>
        <div className="flex flex-wrap gap-2">
          <LinkButton href="/resources" variant="ghost">Add my own resource</LinkButton>
          <Button variant="ghost" onClick={() => run("replan")}>Rebuild plan</Button>
          {plan.canUndo && <Button variant="ghost" onClick={() => run("undo")}>Undo last change</Button>}
          <LinkButton href="/onboarding" variant="ghost">Edit answers</LinkButton>
        </div>
      </div>
      {message && <Notice tone={message.tone}>{message.text}</Notice>}

      {units.map((u) => (
        <section key={`${u.unit}-${u.items[0]?.slug}`} className="flex flex-col gap-3">
          <h2 className="text-sm font-semibold uppercase tracking-wider text-white/50">{u.unit}</h2>
          <div className="relative flex flex-col gap-3 pl-8">
            <div className="absolute bottom-2 left-[15px] top-2 w-0.5 bg-white/10" />
            {u.items.map((t) => {
              const s = state(t);
              return (
                <div key={t.slug} className="relative">
                  <span className={`absolute -left-8 top-4 flex h-8 w-8 items-center justify-center rounded-full text-xs font-bold ring-2 ${NODE[s]}`}>
                    {s === "done" ? "✓" : t.must ? "★" : "·"}
                  </span>
                  <Card className={`flex flex-col gap-1 ${s === "cut" ? "opacity-50" : ""}`}>
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <Link href={`/topics/${t.slug}`} className="text-lg font-semibold hover:text-violet">{t.title}</Link>
                      <span className="text-xs text-white/50">
                        {Math.round((t.minutesDone ?? 0) / 60 * 10) / 10} / {t.hours} h
                        {t.must && <span className="ml-2 rounded-full bg-violet/20 px-2 py-0.5 text-violet">must</span>}
                        {t.checkpointPassed && <span className="ml-2 rounded-full bg-mint/20 px-2 py-0.5 text-mint">checkpoint ✓</span>}
                      </span>
                    </div>
                    <p className="text-sm text-white/60">{t.reason}</p>
                    {t.hasCheckpoint && !t.checkpointPassed && !t.cut && (
                      <Link href={`/checkpoint/${t.slug}`} className="w-fit text-xs font-semibold text-flame hover:underline">
                        Already know this? Take the 5-question checkpoint →
                      </Link>
                    )}
                  </Card>
                </div>
              );
            })}
          </div>
        </section>
      ))}

      {topics.some((t) => t.cut) && (
        <button onClick={() => setShowCut((v) => !v)} className="w-fit text-sm text-white/50 hover:text-white">
          {showCut ? "Hide" : "Show"} {topics.filter((t) => t.cut).length} topics that didn&apos;t fit your time
        </button>
      )}
    </div>
  );
}
