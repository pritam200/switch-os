"use client";

import { useState } from "react";
import { api } from "@/lib/api/client";
import type { ItemProgress, PracticeItem } from "@/lib/types";

export const DIFF_COLOR: Record<string, string> = { easy: "text-mint", medium: "text-gold", hard: "text-flame" };

export const KIND_LABEL: Record<string, string> = {
  problem: "Problem",
  concept: "Concept",
  scenario: "Scenario",
  design: "Design",
  debugging: "Debugging",
  hands_on: "Hands-on lab",
  output: "Predict output",
};

const STATUS: { value: string; label: string; style: string }[] = [
  { value: "solved", label: "Solved", style: "bg-mint text-night" },
  { value: "revise", label: "Revise", style: "bg-gold text-night" },
  { value: "attempted", label: "Tried", style: "bg-violet text-white" },
  { value: "mastered", label: "Mastered", style: "bg-white text-night" },
];

export const STATUS_DOT: Record<string, string> = {
  solved: "bg-mint",
  mastered: "bg-white",
  revise: "bg-gold",
  attempted: "bg-violet",
};

export function formatDay(date?: string) {
  if (!date) return "";
  return new Date(`${date}T00:00:00`).toLocaleDateString("en-IN", { day: "numeric", month: "short" });
}

export function QuestionRow({
  item,
  progress,
  onChange,
  onBlocked,
  compact = false,
}: {
  item: PracticeItem;
  progress?: ItemProgress | null;
  onChange?: (p: ItemProgress | undefined, xp: number) => void;
  onBlocked?: () => void;
  compact?: boolean;
}) {
  const [open, setOpen] = useState(false);
  const [state, setState] = useState<ItemProgress | undefined>(progress ?? undefined);
  const [note, setNote] = useState(progress?.note ?? "");
  const [busy, setBusy] = useState(false);
  const [flash, setFlash] = useState<string | null>(null);
  const status = state?.status;

  async function mark(value: string) {
    setBusy(true);
    const next = status === value ? "todo" : value;
    const { data, response } = await api.PUT("/api/v1/practice", {
      body: { key: item.key, topic: item.topicSlug, status: next, minutes: next === "todo" ? 0 : item.minutes, note: note.trim() || undefined },
    });
    setBusy(false);
    if (response.status === 402) {
      onBlocked?.();
      return;
    }
    if (!data) return;
    const saved = next === "todo" ? undefined : data.progress;
    setState(saved);
    if ((data.xpAwarded ?? 0) > 0) {
      setFlash(`+${data.xpAwarded} XP`);
      setTimeout(() => setFlash(null), 1800);
    }
    onChange?.(saved, data.xpAwarded ?? 0);
  }

  const isProblem = item.kind === "problem";
  return (
    <div className={`rounded-xl bg-night ring-1 transition ${status ? "ring-white/10" : "ring-white/5"} ${compact ? "p-3" : "p-4"}`}>
      <div className="flex items-start gap-3">
        <span className={`mt-1.5 h-2.5 w-2.5 shrink-0 rounded-full ${status ? STATUS_DOT[status] : "bg-white/15"}`} />
        <div className="min-w-0 flex-1">
          <div className="flex flex-wrap items-center gap-2 text-xs">
            <span className="rounded-full bg-white/5 px-2 py-0.5 text-white/70">{KIND_LABEL[item.kind ?? ""] ?? item.kind}</span>
            <span className={`capitalize ${DIFF_COLOR[item.difficulty ?? ""] ?? "text-white/50"}`}>{item.difficulty}</span>
            <span className="text-white/40">~{item.minutes} min</span>
            {item.premium && <span className="text-gold">premium</span>}
            {state?.nextReviewOn && <span className="text-white/40">· review {formatDay(state.nextReviewOn)}</span>}
            {flash && <span className="font-semibold text-mint">{flash}</span>}
          </div>
          {isProblem ? (
            <a href={item.url} target="_blank" rel="noopener noreferrer" className="mt-1 block font-semibold hover:text-violet">
              {item.title} <span className="text-xs text-white/40">↗</span>
            </a>
          ) : (
            <button onClick={() => setOpen(!open)} className="mt-1 block text-left font-medium leading-snug hover:text-violet">
              {item.title}
            </button>
          )}
        </div>
      </div>
      {!isProblem && open && (
        <div className="mt-3 ml-5 rounded-lg bg-night-2 p-3 text-sm">
          <p className="mb-2 text-xs font-semibold uppercase tracking-wide text-white/40">A strong answer covers</p>
          <ul className="list-disc space-y-1 pl-5 text-white/80">
            {(item.keyPoints ?? []).map((k) => <li key={k}>{k}</li>)}
          </ul>
        </div>
      )}
      <div className="mt-3 ml-5 flex flex-wrap items-center gap-1.5">
        {!isProblem && !open && (
          <button onClick={() => setOpen(true)} className="rounded-lg px-2.5 py-1 text-xs text-white/50 ring-1 ring-white/10 hover:text-white">
            Show key points
          </button>
        )}
        {STATUS.filter((s) => s.value !== "mastered" || status === "solved" || status === "mastered").map((s) => (
          <button key={s.value} disabled={busy} onClick={() => mark(s.value)}
            className={`rounded-lg px-2.5 py-1 text-xs font-semibold transition disabled:opacity-50 ${status === s.value ? s.style : "text-white/60 ring-1 ring-white/10 hover:text-white"}`}>
            {s.label}
          </button>
        ))}
        {!compact && (
          <input value={note} onChange={(e) => setNote(e.target.value)} maxLength={2000} placeholder="Note to self (saved when you mark)"
            className="ml-auto min-w-[12rem] flex-1 rounded-lg bg-night-2 px-2.5 py-1 text-xs text-white/80 outline-none ring-1 ring-white/5 placeholder:text-white/30 focus:ring-violet" />
        )}
      </div>
    </div>
  );
}
