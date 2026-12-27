"use client";

import { useEffect, useState } from "react";
import { api } from "@/lib/api/client";
import type { Suggestion, UserResource } from "@/lib/types";
import { problemMessage } from "@/lib/use-session";
import { Button, Card, Notice, PageHeader } from "@/components/ui";

export default function ResourcesPage() {
  const [title, setTitle] = useState("");
  const [url, setUrl] = useState("");
  const [sectionsText, setSectionsText] = useState("");
  const [suggestions, setSuggestions] = useState<Suggestion[] | null>(null);
  const [topics, setTopics] = useState<{ slug: string; title: string }[]>([]);
  const [mine, setMine] = useState<UserResource[]>([]);
  const [message, setMessage] = useState<{ tone: "ok" | "error"; text: string } | null>(null);

  useEffect(() => {
    api.GET("/api/v1/resources").then(({ data }) => data && setMine(data));
    api.GET("/api/v1/plan").then(({ data }) => data && setTopics((data.topics ?? []).map((t) => ({ slug: t.slug ?? "", title: t.title ?? "" }))));
  }, []);

  async function preview() {
    const sections = sectionsText.split("\n").map((s) => s.trim()).filter(Boolean).slice(0, 60);
    const { data, error } = await api.POST("/api/v1/resources/preview", { body: { sections } });
    if (data) setSuggestions(data);
    else setMessage({ tone: "error", text: problemMessage(error) });
  }

  async function apply() {
    const sections = (suggestions ?? []).filter((s) => s.topicSlug).map((s) => ({ section: s.section ?? "", topicSlug: s.topicSlug }));
    const { data, error } = await api.POST("/api/v1/resources", { body: { title, url, sections } });
    if (data) {
      setMine((m) => [data, ...m]);
      setSuggestions(null);
      setTitle("");
      setUrl("");
      setSectionsText("");
      setMessage({ tone: "ok", text: "Added. Your plan now uses it for the matched topics. You can undo this from the Journey." });
    } else setMessage({ tone: "error", text: problemMessage(error) });
  }

  const input = "rounded-lg bg-surface-2/75 px-3 py-2 text-ink outline-none ring-1 ring-line placeholder:text-ink-3 focus:bg-surface focus:ring-violet";

  return (
    <div className="mx-auto flex max-w-3xl flex-col gap-6">
      <PageHeader icon="resources" art="study" title="Add your own resource" subtitle="Already have a course or book? Paste its chapter list and we'll fit it into your plan." />
      {message && <Notice tone={message.tone}>{message.text}</Notice>}
      <Card tone="mint" className="flex flex-col gap-3">
        <input value={title} onChange={(e) => setTitle(e.target.value)} placeholder="Name, e.g. My Udemy Spring course" className={input} />
        <input value={url} onChange={(e) => setUrl(e.target.value)} placeholder="https://…" className={input} />
        <textarea value={sectionsText} onChange={(e) => setSectionsText(e.target.value)} rows={8}
          placeholder={"One chapter per line\nSpring Boot basics\nTransactions and @Transactional\nKafka consumers"}
          className={`${input} p-3 text-sm`} />
        <Button onClick={preview} disabled={!sectionsText.trim()}>Match to my plan</Button>
      </Card>
      {suggestions && (
        <Card tone="gold" className="flex flex-col gap-3">
          <h2 className="font-semibold text-ink">Check the matches</h2>
          {suggestions.map((s, i) => (
            <div key={`${s.section}-${i}`} className="flex flex-col gap-1 sm:flex-row sm:items-center sm:justify-between">
              <span className="text-sm text-ink">{s.section}</span>
              <select value={s.topicSlug ?? ""} className="rounded-lg bg-surface-2 px-2 py-1 text-sm text-ink ring-1 ring-line focus:bg-surface focus:ring-violet"
                onChange={(e) => setSuggestions((list) => (list ?? []).map((x, j) => (j === i ? { ...x, topicSlug: e.target.value || undefined } : x)))}>
                <option value="">Skip this chapter</option>
                {topics.map((t) => <option key={t.slug} value={t.slug}>{t.title}</option>)}
              </select>
            </div>
          ))}
          <Button onClick={apply} disabled={!title.trim() || !/^https?:\/\//.test(url) || !suggestions.some((s) => s.topicSlug)}>Add to my plan</Button>
        </Card>
      )}
      {mine.length > 0 && (
        <Card tone="flame" className="flex flex-col gap-2">
          <h2 className="font-semibold text-ink">Your resources</h2>
          {mine.map((r) => (
            <a key={r.id} href={r.url} target="_blank" rel="noopener noreferrer" className="flex justify-between rounded-lg px-3 py-2 text-ink transition hover:bg-surface-2">
              <span className="font-medium">{r.title}</span>
              <span className="text-xs text-ink-3">{r.sections?.length} chapters</span>
            </a>
          ))}
        </Card>
      )}
    </div>
  );
}
