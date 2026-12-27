"use client";

import Link from "next/link";
import { useParams } from "next/navigation";
import { useEffect, useState } from "react";
import { api } from "@/lib/api/client";
import type { TopicDetail, TopicPractice } from "@/lib/types";
import { Bar, Card, LinkButton, Loading, Notice } from "@/components/ui";
import { NoteBox, QuestionRow } from "@/components/practice";

const FILTERS = [
  { value: "all", label: "All" },
  { value: "open", label: "To do" },
  { value: "revise", label: "Revise" },
  { value: "done", label: "Done" },
];

export default function TopicPage() {
  const { slug } = useParams<{ slug: string }>();
  const [topic, setTopic] = useState<TopicDetail | null>(null);
  const [practice, setPractice] = useState<TopicPractice | null>(null);
  const [missing, setMissing] = useState(false);
  const [blocked, setBlocked] = useState(false);
  const [filter, setFilter] = useState("all");
  const [statuses, setStatuses] = useState<Record<string, string | undefined>>({});

  useEffect(() => {
    api.GET("/api/v1/topics/{slug}", { params: { path: { slug } } }).then(({ data, response }) => {
      if (data) setTopic(data);
      else if (response.status === 404) setMissing(true);
    });
    api.GET("/api/v1/topics/{slug}/practice", { params: { path: { slug } } }).then(({ data }) => {
      if (!data) return;
      setPractice(data);
      const s: Record<string, string | undefined> = {};
      (data.items ?? []).forEach((r) => { s[r.item?.key ?? ""] = r.progress?.status; });
      setStatuses(s);
      const hash = decodeURIComponent(window.location.hash.slice(1));
      if (hash) setTimeout(() => document.getElementById(hash)?.scrollIntoView({ behavior: "smooth", block: "center" }), 100);
    });
  }, [slug]);

  async function markResource(id: string, done: boolean, helpful: number | undefined) {
    const { data, response } = await api.PUT("/api/v1/resources/{id}/progress", { params: { path: { id } }, body: { done, helpful } });
    if (response.status === 402) setBlocked(true);
    if (data && practice) setPractice({ ...practice, resources: { ...(practice.resources ?? {}), [id]: data } });
  }

  if (missing) return <Notice tone="error">This topic isn&apos;t in your plan.</Notice>;
  if (!topic) return <Loading />;

  const rows = practice?.items ?? [];
  const finished = rows.filter((r) => ["solved", "mastered"].includes(statuses[r.item?.key ?? ""] ?? "")).length;
  const visible = rows.filter((r) => {
    const s = statuses[r.item?.key ?? ""];
    if (filter === "open") return !s || s === "attempted";
    if (filter === "revise") return s === "revise";
    if (filter === "done") return s === "solved" || s === "mastered";
    return true;
  });
  const resources = topic.resources ?? [];
  const primary = resources.filter((r) => r.role === "primary");
  const others = resources.filter((r) => r.role !== "primary");

  return (
    <div className="flex flex-col gap-6">
      <div>
        <Link href="/plan" className="text-sm text-white/50 hover:text-white">← My plan</Link>
        <h1 className="mt-1 text-3xl font-bold">{topic.title}</h1>
        <p className="mt-2 max-w-2xl text-white/60">{topic.reason}</p>
      </div>
      {blocked && (
        <Notice tone="warn">Your trial has ended. <Link href="/billing" className="font-semibold underline">Subscribe for ₹199/month</Link> to keep tracking.</Notice>
      )}

      <Card className="flex flex-col gap-4">
        <div className="flex items-baseline justify-between">
          <h2 className="text-lg font-semibold">1 · Learn</h2>
          {practice?.minutes && <span className="text-sm text-white/50">about {Math.round(practice.minutes / 6) / 10} h</span>}
        </div>
        {practice?.focus && (
          <div className="rounded-xl bg-violet/10 p-4 text-sm leading-relaxed ring-1 ring-violet/25">
            <p className="mb-1 text-xs font-semibold uppercase tracking-wide text-violet">What to do</p>
            {practice.focus}
          </div>
        )}
        {resources.length === 0 && <p className="text-sm text-white/50">We&apos;re still picking the best resource for this topic.</p>}
        {[...primary, ...others].map((r) => {
          const state = practice?.resources?.[r.id ?? ""];
          return (
            <div key={`${r.id}-${r.role}`} className={`flex flex-wrap items-center gap-3 rounded-xl bg-night p-4 ring-1 ${r.role === "primary" ? "ring-violet/30" : "ring-white/5"}`}>
              <a href={r.url} target="_blank" rel="noopener noreferrer" className="min-w-0 flex-1 hover:text-violet">
                <p className={`font-semibold ${state?.done ? "line-through opacity-60" : ""}`}>{r.title} <span className="text-xs text-white/40">↗</span></p>
                <p className="text-xs text-white/50">
                  {r.role === "primary" ? "Start here" : "Alternative"} · {r.provider} · {r.type} ·{" "}
                  <span className={r.free ? "text-mint" : "text-gold"}>{r.free ? "Free" : "Paid"}</span>
                </p>
              </a>
              <div className="flex items-center gap-1.5 text-xs">
                <button onClick={() => markResource(r.id ?? "", !state?.done, state?.helpful ?? undefined)}
                  className={`rounded-lg px-2.5 py-1 font-semibold ${state?.done ? "bg-mint text-night" : "text-white/60 ring-1 ring-white/10 hover:text-white"}`}>
                  {state?.done ? "✓ Done" : "Mark done"}
                </button>
                <button aria-label="Helpful" onClick={() => markResource(r.id ?? "", state?.done ?? false, state?.helpful === 1 ? undefined : 1)}
                  className={`rounded-lg px-2 py-1 ${state?.helpful === 1 ? "bg-mint/20" : "ring-1 ring-white/10"}`}>👍</button>
                <button aria-label="Not helpful" onClick={() => markResource(r.id ?? "", state?.done ?? false, state?.helpful === -1 ? undefined : -1)}
                  className={`rounded-lg px-2 py-1 ${state?.helpful === -1 ? "bg-flame/20" : "ring-1 ring-white/10"}`}>👎</button>
              </div>
            </div>
          );
        })}
      </Card>

      {rows.length > 0 && (
        <Card className="flex flex-col gap-4">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div>
              <h2 className="text-lg font-semibold">2 · Practise, question by question</h2>
              <p className="text-sm text-white/50">Answer out loud first, then open the key points. Mark each one; we bring it back for revision.</p>
            </div>
            <div className="w-40">
              <p className="mb-1 text-right text-sm text-white/60">{finished} / {rows.length} done</p>
              <Bar value={(finished / rows.length) * 100} color="bg-mint" />
            </div>
          </div>
          <div className="flex gap-1 text-sm">
            {FILTERS.map((f) => (
              <button key={f.value} onClick={() => setFilter(f.value)}
                className={`rounded-lg px-3 py-1 ${filter === f.value ? "bg-violet/20 text-white" : "text-white/50 hover:text-white"}`}>
                {f.label}
              </button>
            ))}
          </div>
          <div className="flex flex-col gap-2">
            {visible.map((r) => (
              <QuestionRow key={r.item?.key} item={r.item!} progress={r.progress} note={r.note} track={practice?.track}
                onBlocked={() => setBlocked(true)}
                onChange={(p) => setStatuses((s) => ({ ...s, [r.item?.key ?? ""]: p?.status }))} />
            ))}
            {visible.length === 0 && <p className="py-4 text-center text-sm text-white/40">Nothing here.</p>}
          </div>
        </Card>
      )}

      {practice && (
        <Card className="flex flex-col gap-3">
          <div className="flex flex-wrap items-baseline justify-between gap-2">
            <h2 className="text-lg font-semibold">My notes on this topic</h2>
            <Link href="/notes" className="text-sm text-violet hover:underline">All my notes →</Link>
          </div>
          <NoteBox key={slug} noteKey={`t:${slug}`} topic={slug} initial={practice.topicNote} rows={5} onBlocked={() => setBlocked(true)}
            placeholder="Summary in your own words, gotchas, things to say in the interview…" />
        </Card>
      )}

      {topic.hasCheckpoint && (
        <Card className="flex items-center justify-between gap-4">
          <div>
            <h2 className="text-lg font-semibold">3 · Prove it</h2>
            <p className="text-sm text-white/50">A 5-question checkpoint. Pass it to close the topic.</p>
          </div>
          <LinkButton href={`/checkpoint/${topic.slug}`}>Take the checkpoint</LinkButton>
        </Card>
      )}
    </div>
  );
}
