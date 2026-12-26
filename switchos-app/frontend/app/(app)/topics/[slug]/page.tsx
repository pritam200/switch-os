"use client";

import { useParams } from "next/navigation";
import { useEffect, useState } from "react";
import { api } from "@/lib/api/client";
import type { TopicDetail } from "@/lib/types";
import { Card, LinkButton, Loading, Notice } from "@/components/ui";

const DIFF: Record<string, string> = { easy: "text-mint", medium: "text-gold", hard: "text-flame" };

export default function TopicPage() {
  const { slug } = useParams<{ slug: string }>();
  const [topic, setTopic] = useState<TopicDetail | null>(null);
  const [missing, setMissing] = useState(false);

  useEffect(() => {
    api.GET("/api/v1/topics/{slug}", { params: { path: { slug } } }).then(({ data, response }) => {
      if (data) setTopic(data);
      else if (response.status === 404) setMissing(true);
    });
  }, [slug]);

  if (missing) return <Notice tone="error">This topic isn&apos;t in your plan.</Notice>;
  if (!topic) return <Loading />;

  return (
    <div className="flex flex-col gap-6">
      <div>
        <h1 className="text-3xl font-bold">{topic.title}</h1>
        <p className="mt-2 max-w-2xl text-white/60">{topic.reason}</p>
      </div>
      <Card className="flex flex-col gap-3">
        <h2 className="font-semibold">Learn from</h2>
        {(topic.resources ?? []).length === 0 && <p className="text-sm text-white/50">We&apos;re still picking the best resource for this topic.</p>}
        {(topic.resources ?? []).map((r) => (
          <a key={`${r.id}-${r.role}`} href={r.url} target="_blank" rel="noopener noreferrer"
            className="flex items-center justify-between rounded-xl bg-night p-4 ring-1 ring-white/5 hover:ring-violet">
            <div>
              <p className="font-semibold">{r.title}</p>
              <p className="text-xs text-white/50">{r.provider} · {r.type} · {r.role}</p>
            </div>
            <span className={`text-xs font-semibold ${r.free ? "text-mint" : "text-gold"}`}>{r.free ? "Free" : "Paid"}</span>
          </a>
        ))}
      </Card>
      {(topic.problems ?? []).length > 0 && (
        <Card className="flex flex-col gap-2">
          <h2 className="font-semibold">Practise</h2>
          {(topic.problems ?? []).map((p) => (
            <a key={`${p.platform}-${p.problemId}`} href={p.url} target="_blank" rel="noopener noreferrer"
              className="flex items-center justify-between rounded-lg px-3 py-2 hover:bg-night">
              <span>{p.title}{p.premium && <span className="ml-2 text-xs text-gold">premium</span>}</span>
              <span className={`text-xs capitalize ${DIFF[p.difficulty ?? ""] ?? "text-white/50"}`}>{p.difficulty}</span>
            </a>
          ))}
        </Card>
      )}
      {topic.hasCheckpoint && <div><LinkButton href={`/checkpoint/${topic.slug}`}>Take the checkpoint</LinkButton></div>}
    </div>
  );
}
