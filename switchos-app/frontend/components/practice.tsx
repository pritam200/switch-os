"use client";

import Link from "next/link";
import { useEffect, useRef, useState } from "react";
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
  { value: "solved", label: "Solved", style: "bg-mint text-white" },
  { value: "revise", label: "Revise", style: "bg-gold text-white" },
  { value: "attempted", label: "Tried", style: "bg-violet text-white" },
  { value: "mastered", label: "Mastered", style: "bg-ink text-white" },
];

export const STATUS_DOT: Record<string, string> = {
  solved: "bg-mint",
  mastered: "bg-ink",
  revise: "bg-gold",
  attempted: "bg-violet",
};

export function formatDay(date?: string) {
  if (!date) return "";
  return new Date(`${date}T00:00:00`).toLocaleDateString("en-IN", { day: "numeric", month: "short" });
}

const SANDBOX: Record<string, { label: string; url: string }[]> = {
  "java-backend": [{ label: "Run Java in OneCompiler", url: "https://onecompiler.com/java" }],
  frontend: [
    { label: "Open a React sandbox (StackBlitz)", url: "https://stackblitz.com/fork/react" },
    { label: "TypeScript playground", url: "https://www.typescriptlang.org/play" },
  ],
  "devops-sre": [
    { label: "Free Linux / Kubernetes playground (Killercoda)", url: "https://killercoda.com/playgrounds" },
    { label: "Play with Docker", url: "https://labs.play-with-docker.com/" },
  ],
  sdet: [
    { label: "Playwright playground", url: "https://try.playwright.tech/" },
    { label: "Run Java in OneCompiler", url: "https://onecompiler.com/java" },
  ],
  "fresher-sde": [
    { label: "Run Java in OneCompiler", url: "https://onecompiler.com/java" },
    { label: "Run Python in OneCompiler", url: "https://onecompiler.com/python" },
  ],
};

const RUNNABLE = new Set(["hands_on", "output", "debugging"]);

export function practiceLinks(kind?: string, track?: string): { label: string; url: string }[] {
  if (kind === "design") return [{ label: "Sketch it on Excalidraw (free, no sign-in)", url: "https://excalidraw.com/" }];
  if (kind && RUNNABLE.has(kind) && track) return SANDBOX[track] ?? [];
  return [];
}

export function NoteBox({
  noteKey,
  topic,
  initial,
  placeholder,
  rows = 4,
  onBlocked,
  onSaved,
}: {
  noteKey: string;
  topic: string;
  initial?: string | null;
  placeholder: string;
  rows?: number;
  onBlocked?: () => void;
  onSaved?: (body: string) => void;
}) {
  const [text, setText] = useState(initial ?? "");
  const [state, setState] = useState<"idle" | "saving" | "saved" | "error">("idle");
  const saved = useRef(initial ?? "");
  const timer = useRef<ReturnType<typeof setTimeout> | null>(null);

  async function save(value: string) {
    if (value.trim() === saved.current.trim()) return;
    setState("saving");
    const { data, response } = await api.PUT("/api/v1/notes", { body: { key: noteKey, topic, body: value } });
    if (response.status === 402) {
      setState("idle");
      onBlocked?.();
      return;
    }
    if (!data) {
      setState("error");
      return;
    }
    saved.current = value;
    setState("saved");
    onSaved?.(value.trim());
  }

  useEffect(() => () => {
    if (timer.current) clearTimeout(timer.current);
  }, []);

  function change(value: string) {
    setText(value);
    if (timer.current) clearTimeout(timer.current);
    timer.current = setTimeout(() => save(value), 1200);
  }

  return (
    <div className="flex flex-col gap-1">
      <textarea value={text} onChange={(e) => change(e.target.value)} onBlur={() => save(text)} rows={rows} maxLength={4000}
        placeholder={placeholder} aria-label={placeholder}
        className="w-full resize-y rounded-lg bg-surface px-3 py-2 text-sm text-ink outline-none ring-1 ring-line placeholder:text-ink-3 focus:ring-violet" />
      <p className="text-right text-[11px] text-ink-3">
        {state === "saving" ? "Saving…" : state === "saved" ? "Saved to your Notes" : state === "error" ? "Couldn't save. Try again." : "Saved automatically · see all in Notes"}
      </p>
    </div>
  );
}

export function QuestionRow({
  item,
  progress,
  note,
  track,
  onChange,
  onBlocked,
  compact = false,
}: {
  item: PracticeItem;
  progress?: ItemProgress | null;
  note?: string | null;
  track?: string;
  onChange?: (p: ItemProgress | undefined, xp: number) => void;
  onBlocked?: () => void;
  compact?: boolean;
}) {
  const [open, setOpen] = useState(false);
  const [reveal, setReveal] = useState(false);
  const [state, setState] = useState<ItemProgress | undefined>(progress ?? undefined);
  const [hasNote, setHasNote] = useState(Boolean(note));
  const [busy, setBusy] = useState(false);
  const [flash, setFlash] = useState<string | null>(null);
  const status = state?.status;

  async function mark(value: string) {
    setBusy(true);
    const next = status === value ? "todo" : value;
    const { data, response } = await api.PUT("/api/v1/practice", {
      body: { key: item.key, topic: item.topicSlug, status: next, minutes: next === "todo" ? 0 : item.minutes },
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
  const links = practiceLinks(item.kind, track);
  return (
    <div id={`q-${item.key}`} className={`rounded-xl bg-surface-2/75 ring-1 transition ${status ? "ring-line" : "ring-line/80"} ${compact ? "p-3" : "p-4"}`}>
      <div className="flex items-start gap-3">
        <span className={`mt-1.5 h-2.5 w-2.5 shrink-0 rounded-full ${status ? STATUS_DOT[status] : "bg-ink/20"}`} />
        <div className="min-w-0 flex-1">
          <div className="flex flex-wrap items-center gap-2 text-xs">
            <span className="rounded-full bg-surface px-2 py-0.5 text-ink-2 ring-1 ring-line/70">{KIND_LABEL[item.kind ?? ""] ?? item.kind}</span>
            <span className={`capitalize font-medium ${DIFF_COLOR[item.difficulty ?? ""] ?? "text-ink-3"}`}>{item.difficulty}</span>
            <span className="text-ink-3">~{item.minutes} min</span>
            {item.premium && <span className="font-medium text-gold">premium</span>}
            {state?.nextReviewOn && <span className="text-ink-3">· review {formatDay(state.nextReviewOn)}</span>}
            {hasNote && <span className="font-medium text-violet">· has a note</span>}
            {flash && <span className="font-semibold text-mint">{flash}</span>}
          </div>
          <button onClick={() => setOpen(!open)} aria-expanded={open} className="mt-1 block text-left font-medium leading-snug text-ink hover:text-violet">
            {item.title}
          </button>
        </div>
      </div>

      {open && compact && (
        <div className="mt-3 ml-5 flex flex-col gap-2 text-sm">
          {isProblem ? (
            <a href={item.url} target="_blank" rel="noopener noreferrer" className="self-start rounded-lg bg-gradient-to-r from-violet to-cobalt px-3 py-1.5 text-xs font-semibold text-white transition hover:brightness-110">
              Solve it on the platform ↗
            </a>
          ) : (
            <ul className="list-disc space-y-1 rounded-lg bg-surface p-3 pl-8 text-ink-2 ring-1 ring-line">
              {(item.keyPoints ?? []).map((k) => <li key={k}>{k}</li>)}
            </ul>
          )}
          <Link href={`/topics/${item.topicSlug}#q-${item.key}`} className="text-xs font-medium text-violet hover:underline">Practise with notes on the topic page →</Link>
        </div>
      )}

      {open && !compact && (
        <div className="mt-3 ml-5 flex flex-col gap-3 rounded-lg bg-surface p-3 text-sm ring-1 ring-line">
          <p className="text-xs font-semibold uppercase tracking-wide text-ink-3">Practise here</p>
          {isProblem ? (
            <div className="flex flex-col gap-2">
              <p className="text-ink-2">1. Solve it on the platform. Read the problem, code it, and pass the hidden tests.</p>
              <a href={item.url} target="_blank" rel="noopener noreferrer" className="self-start rounded-lg bg-gradient-to-r from-violet to-cobalt px-3 py-1.5 text-xs font-semibold text-white transition hover:brightness-110">
                Open the problem ↗
              </a>
              <p className="text-ink-2">2. Note your approach, its time and space complexity, and the mistake you made.</p>
            </div>
          ) : (
            <p className="text-ink-2">
              1. Answer out loud or write it below, as you would in the interview.{links.length > 0 && " Run or sketch it first if you need to:"}
            </p>
          )}
          {links.length > 0 && (
            <div className="flex flex-wrap gap-2">
              {links.map((l) => (
                <a key={l.url} href={l.url} target="_blank" rel="noopener noreferrer"
                  className="rounded-lg bg-surface-2 px-2.5 py-1 text-xs font-medium text-ink ring-1 ring-line hover:ring-violet">{l.label} ↗</a>
              ))}
            </div>
          )}
          <NoteBox noteKey={item.key ?? ""} topic={item.topicSlug ?? ""} initial={note} onBlocked={onBlocked} onSaved={(b) => setHasNote(b.length > 0)}
            placeholder={isProblem ? "My approach, complexity and the mistake I made…" : "My answer…"} />
          {!isProblem && (
            <div>
              {!reveal ? (
                <button onClick={() => setReveal(true)} className="rounded-lg bg-surface-2 px-2.5 py-1 text-xs font-medium text-ink-2 ring-1 ring-line hover:text-ink">
                  2. Compare with what a strong answer covers
                </button>
              ) : (
                <div>
                  <p className="mb-2 text-xs font-semibold uppercase tracking-wide text-ink-3">A strong answer covers</p>
                  <ul className="list-disc space-y-1 pl-5 text-ink-2">
                    {(item.keyPoints ?? []).map((k) => <li key={k}>{k}</li>)}
                  </ul>
                </div>
              )}
            </div>
          )}
          <p className="text-ink-3">{isProblem ? "3." : "3."} Mark how it went. Solved questions come back for revision after 3, 7, 21 and 45 days.</p>
        </div>
      )}

      <div className="mt-3 ml-5 flex flex-wrap items-center gap-1.5">
        {!open && (
          <button onClick={() => setOpen(true)} className="rounded-lg bg-surface px-2.5 py-1 text-xs font-medium text-ink-2 ring-1 ring-line hover:text-ink">
            {compact ? (isProblem ? "Open" : "Show key points") : "Practise"}
          </button>
        )}
        {STATUS.filter((s) => s.value !== "mastered" || status === "solved" || status === "mastered").map((s) => (
          <button key={s.value} disabled={busy} onClick={() => mark(s.value)}
            className={`rounded-lg px-2.5 py-1 text-xs font-semibold transition disabled:opacity-50 ${status === s.value ? s.style : "bg-surface text-ink-2 ring-1 ring-line hover:text-ink"}`}>
            {s.label}
          </button>
        ))}
      </div>
    </div>
  );
}
