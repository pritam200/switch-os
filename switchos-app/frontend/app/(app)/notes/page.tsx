"use client";

import Link from "next/link";
import { useEffect, useMemo, useState } from "react";
import { api } from "@/lib/api/client";
import type { components } from "@/lib/api/schema";
import { Card, Loading, Notice } from "@/components/ui";
import { KIND_LABEL } from "@/components/practice";

type NoteGroup = components["schemas"]["NoteGroup"];

function when(iso?: string) {
  return iso ? new Date(iso).toLocaleDateString("en-IN", { day: "numeric", month: "short" }) : "";
}

export default function NotesPage() {
  const [groups, setGroups] = useState<NoteGroup[] | null>(null);
  const [missing, setMissing] = useState(false);
  const [query, setQuery] = useState("");

  useEffect(() => {
    api.GET("/api/v1/notes").then(({ data, response }) => {
      if (data) setGroups(data);
      else if (response.status === 404) setMissing(true);
    });
  }, []);

  const filtered = useMemo(() => {
    const q = query.trim().toLowerCase();
    if (!groups || !q) return groups ?? [];
    return groups
      .map((g) => ({
        ...g,
        notes: (g.notes ?? []).filter((n) => `${g.topicTitle} ${n.title} ${n.body}`.toLowerCase().includes(q)),
      }))
      .filter((g) => (g.notes ?? []).length > 0);
  }, [groups, query]);

  if (missing) return <Notice>Finish onboarding to start taking notes.</Notice>;
  if (!groups) return <Loading />;

  const total = groups.reduce((n, g) => n + (g.notes ?? []).length, 0);

  return (
    <div className="flex flex-col gap-6">
      <div className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold">My notes</h1>
          <p className="text-sm text-white/50">{total} note{total === 1 ? "" : "s"} across {groups.length} topic{groups.length === 1 ? "" : "s"}, in plan order. Read these before an interview.</p>
        </div>
        {total > 0 && (
          <input value={query} onChange={(e) => setQuery(e.target.value)} placeholder="Search notes" aria-label="Search notes"
            className="w-full max-w-xs rounded-xl bg-night-2 px-3 py-2 text-sm outline-none ring-1 ring-white/10 focus:ring-violet" />
        )}
      </div>

      {total === 0 && (
        <Card className="flex flex-col gap-2 text-sm text-white/70">
          <p className="font-semibold text-white">No notes yet</p>
          <p>Open any topic and click Practise on a question. Write your answer or approach in the box: it saves automatically and shows up here.
            Each topic page also has a &quot;My notes on this topic&quot; box for summaries and gotchas.</p>
          <Link href="/today" className="text-violet hover:underline">Go to today&apos;s tasks →</Link>
        </Card>
      )}

      {filtered.map((g) => (
        <Card key={g.topicSlug} className="flex flex-col gap-3">
          <div className="flex flex-wrap items-baseline justify-between gap-2">
            <Link href={`/topics/${g.topicSlug}`} className="text-lg font-semibold hover:text-violet">{g.topicTitle}</Link>
            {g.unit && <span className="text-[11px] uppercase tracking-wide text-violet/80">{g.unit}</span>}
          </div>
          {(g.notes ?? []).map((n) => (
            <div key={n.key} className="rounded-xl bg-night p-4">
              <div className="mb-1 flex flex-wrap items-center gap-2 text-xs text-white/50">
                <span className="rounded-full bg-white/5 px-2 py-0.5">{n.kind === "topic" ? "Topic" : KIND_LABEL[n.kind ?? ""] ?? n.kind}</span>
                <span>{when(n.updatedAt)}</span>
              </div>
              {n.kind === "topic" ? (
                <p className="mb-1 text-sm font-medium">Topic notes</p>
              ) : (
                <Link href={`/topics/${g.topicSlug}#q-${n.key}`} className="mb-1 block text-sm font-medium hover:text-violet">{n.title}</Link>
              )}
              <p className="whitespace-pre-wrap text-sm text-white/80">{n.body}</p>
            </div>
          ))}
        </Card>
      ))}
      {total > 0 && filtered.length === 0 && <p className="text-sm text-white/50">No notes match “{query}”.</p>}
    </div>
  );
}
