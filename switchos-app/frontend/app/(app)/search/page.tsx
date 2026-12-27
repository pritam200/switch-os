"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import { api } from "@/lib/api/client";
import type { components } from "@/lib/api/schema";
import { Card, EmptyState, PageHeader } from "@/components/ui";
import { KIND_LABEL } from "@/components/practice";

type Hit = components["schemas"]["SearchHit"];

export default function SearchPage() {
  const [q, setQ] = useState("");
  const [hits, setHits] = useState<Hit[] | null>(null);

  useEffect(() => {
    const query = q.trim();
    const t = setTimeout(() => {
      if (query.length < 2) {
        setHits(null);
        return;
      }
      api.GET("/api/v1/search", { params: { query: { q: query } } }).then(({ data }) => setHits(data ?? []));
    }, 250);
    return () => clearTimeout(t);
  }, [q]);

  const groups: { label: string; type: string }[] = [
    { label: "Topics", type: "topic" },
    { label: "Questions", type: "question" },
    { label: "Your notes", type: "note" },
  ];

  return (
    <div className="mx-auto flex max-w-3xl flex-col gap-6">
      <PageHeader icon="search" title="Search" subtitle="Find any topic, question or note in your plan." />
      <input autoFocus value={q} onChange={(e) => setQ(e.target.value)} placeholder="Search topics, questions and your notes, e.g. HashMap, Kafka, idempotency"
        aria-label="Search" className="w-full rounded-xl bg-surface px-4 py-3 text-ink shadow-sm outline-none ring-1 ring-line placeholder:text-ink-3 focus:ring-violet" />
      {hits && hits.length === 0 && <EmptyState title={`Nothing in your plan matches “${q.trim()}”`}>Try a shorter word or a related term.</EmptyState>}
      {hits && groups.map((g) => {
        const list = hits.filter((h) => h.type === g.type);
        if (list.length === 0) return null;
        return (
          <Card tone="sky" key={g.type} className="flex flex-col gap-2">
            <h2 className="text-sm font-semibold uppercase tracking-wide text-ink-3">{g.label} · {list.length}</h2>
            {list.map((h) => (
              <Link key={`${h.type}-${h.key ?? h.topicSlug}`} href={h.key ? `/topics/${h.topicSlug}#q-${h.key}` : `/topics/${h.topicSlug}`}
                className="rounded-xl bg-surface-2/75 p-3 ring-1 ring-line/80 transition hover:bg-surface hover:ring-violet">
                <p className="font-medium text-ink">{h.title}</p>
                <p className="text-xs text-ink-3">
                  {h.type === "question" && <>{KIND_LABEL[h.kind ?? ""] ?? h.kind} · </>}
                  {h.type === "topic" ? h.snippet : h.topicTitle}
                </p>
                {h.type === "note" && <p className="mt-1 line-clamp-2 text-sm text-ink-2">…{h.snippet}…</p>}
              </Link>
            ))}
          </Card>
        );
      })}
    </div>
  );
}
