"use client";

import Link from "next/link";
import { useCallback, useState } from "react";
import { api } from "@/lib/api/client";
import type { PlanView, TopicProgress } from "@/lib/types";
import { problemMessage, useLoad } from "@/lib/use-session";
import { Icon } from "@/components/icons";
import { Bar, Button, Card, LinkButton, Loading, Notice, PageHeader, TONE_HEX, type Tone } from "@/components/ui";

const UNIT_TONES: Tone[] = ["violet", "sky", "mint", "gold", "flame", "pink"];
const UNIT_ICON: [RegExp, string][] = [
  [/dsa|algorithm|coding/i, "code"], [/spring|service|backend/i, "server"], [/data|sql/i, "tracker"], [/cloud|deploy|kube|devops/i, "cloud"],
  [/design|architect/i, "layout"], [/test|quality/i, "bug"], [/behav|career/i, "invite"], [/cach|messag|perf/i, "bolt"],
];
const NODE_ICON = { done: "check", active: "bolt", todo: "book", cut: "lock" };

function state(t: TopicProgress): "done" | "active" | "todo" | "cut" {
  if (t.cut) return "cut";
  const pct = (t.minutesDone ?? 0) / Math.max(1, (t.hours ?? 1) * 60);
  if (t.checkpointPassed || pct >= 0.9) return "done";
  if ((t.minutesDone ?? 0) > 0) return "active";
  return "todo";
}

const NODE = {
  done: "bg-mint text-white ring-mint shadow-sm",
  active: "bg-violet text-white ring-violet/30 shadow-lg shadow-violet/30",
  todo: "bg-surface text-ink-2 ring-line shadow-sm",
  cut: "bg-surface-2 text-ink-3 ring-line",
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
  const unitNames = [...new Set(units.map((u) => u.unit))];
  const done = topics.filter((t) => state(t) === "done").length;
  const planned = topics.filter((t) => !t.cut).length;

  return (
    <div className="flex flex-col gap-6">
      <PageHeader icon="journey" art="climb" eyebrow={`Version ${plan.versionNo} · ${plan.createdBy?.replace("_", " ")}`} title="Your journey"
        subtitle={`${done} of ${planned} topics done. Every step takes you closer to the offer.`}
        actions={<>
          <LinkButton href="/resources" variant="ghost">Add my own resource</LinkButton>
          <Button variant="ghost" onClick={() => run("replan")}>Rebuild plan</Button>
          {plan.canUndo && <Button variant="ghost" onClick={() => run("undo")}>Undo last change</Button>}
          <LinkButton href="/onboarding" variant="ghost">Edit answers</LinkButton>
        </>}>
        <div className="max-w-md"><Bar value={planned ? (done / planned) * 100 : 0} color="bg-gradient-to-r from-mint to-lime" /></div>
      </PageHeader>
      {message && <Notice tone={message.tone}>{message.text}</Notice>}

      {units.map((u) => {
        const [a, b] = TONE_HEX[UNIT_TONES[Math.max(0, unitNames.indexOf(u.unit)) % UNIT_TONES.length]];
        const inUnit = topics.filter((t) => !t.cut && (t.unit ?? "") === u.unit);
        return (
        <section key={`${u.unit}-${u.items[0]?.slug}`} className="flex flex-col gap-3">
          <div className="mt-2 flex items-center gap-3">
            <span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-2xl text-white shadow-sm" style={{ backgroundImage: `linear-gradient(135deg, ${a}, ${b})` }}>
              <Icon name={UNIT_ICON.find(([re]) => re.test(u.unit))?.[1] ?? "book"} className="h-5 w-5" />
            </span>
            <h2 className="text-lg font-extrabold text-ink">{u.unit || "Topics"}</h2>
            {inUnit.length > 0 && <span className="text-xs font-medium text-ink-3">{inUnit.filter((t) => state(t) === "done").length} of {inUnit.length} in this unit done</span>}
          </div>
          <div className="relative flex flex-col gap-3 pl-12">
            <div className="absolute bottom-2 left-[19px] top-2 w-1 rounded-full opacity-35" style={{ backgroundImage: `linear-gradient(${a}, ${b})` }} />
            {u.items.map((t) => {
              const s = state(t);
              return (
                <div key={t.slug} className="relative">
                  <span className={`absolute -left-12 top-4 flex h-10 w-10 items-center justify-center rounded-2xl ring-2 ${NODE[s]}`}>
                    <Icon name={s === "todo" && t.must ? "star" : NODE_ICON[s]} className="h-5 w-5" />
                  </span>
                  <Card className={`flex flex-col gap-1 ${s === "cut" ? "opacity-55" : ""}`}>
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <Link href={`/topics/${t.slug}`} className="text-lg font-semibold text-ink hover:text-violet">{t.title}</Link>
                      <span className="text-xs text-ink-3">
                        {Math.round((t.minutesDone ?? 0) / 60 * 10) / 10} / {t.hours} h
                        {t.must && <span className="ml-2 rounded-full bg-violet/10 px-2 py-0.5 font-semibold text-violet">must</span>}
                        {t.checkpointPassed && <span className="ml-2 rounded-full bg-mint/10 px-2 py-0.5 font-semibold text-mint">checkpoint passed</span>}
                      </span>
                    </div>
                    <p className="text-sm text-ink-2">{t.reason}</p>
                    {t.hasCheckpoint && !t.checkpointPassed && !t.cut && (
                      <Link href={`/checkpoint/${t.slug}`} className="mt-1 flex w-fit items-center gap-1.5 text-xs font-semibold text-gold hover:underline">
                        <Icon name="quiz" className="h-4 w-4" /> Already know this? Take the 5-question checkpoint
                      </Link>
                    )}
                  </Card>
                </div>
              );
            })}
          </div>
        </section>
        );
      })}

      {topics.some((t) => t.cut) && (
        <button onClick={() => setShowCut((v) => !v)} className="w-fit text-sm font-medium text-ink-3 hover:text-ink">
          {showCut ? "Hide" : "Show"} {topics.filter((t) => t.cut).length} topics that didn&apos;t fit your time
        </button>
      )}
    </div>
  );
}
