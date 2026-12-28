"use client";

import { type SubmitEvent, useCallback, useEffect, useMemo, useState } from "react";
import { api } from "@/lib/api/client";
import type { components } from "@/lib/api/schema";
import { problemMessage, useLoad } from "@/lib/use-session";
import { Button, Card, Chip, EmptyState, Loading, Notice, PageHeader, type Tone } from "@/components/ui";
import { Icon } from "@/components/icons";

type Experience = components["schemas"]["Experience"];
type ExperiencePage = components["schemas"]["ExperiencePage"];

const TRACKS: Record<string, string> = {
  "java-backend": "Java backend",
  frontend: "Frontend",
  "devops-sre": "DevOps / SRE",
  sdet: "SDET",
  "fresher-sde": "Fresher SDE",
};

const OUTCOMES: Record<string, { label: string; tone: Tone }> = {
  offer: { label: "Got the offer", tone: "mint" },
  rejected: { label: "Not selected", tone: "flame" },
  pending: { label: "Waiting", tone: "gold" },
  unknown: { label: "Result not shared", tone: "sky" },
};

const WHEN = [
  { value: "", label: "Any time" },
  { value: "3", label: "Last 3 months" },
  { value: "6", label: "Last 6 months" },
  { value: "12", label: "Last 12 months" },
  { value: "24", label: "Last 2 years" },
];

const KINDS = [
  { value: "", label: "All" },
  { value: "member", label: "From members" },
  { value: "linked", label: "From the web" },
  { value: "mine", label: "Mine" },
];

const CARD_TONES: Tone[] = ["violet", "pink", "sky", "mint", "gold", "flame"];

function toneFor(company: string): Tone {
  let h = 0;
  for (const c of company.toLowerCase()) h = (h * 31 + c.charCodeAt(0)) >>> 0;
  return CARD_TONES[h % CARD_TONES.length];
}

function monthLabel(m?: string) {
  if (!m) return "";
  const [y, mo] = m.split("-").map(Number);
  return new Date(y, mo - 1, 1).toLocaleDateString("en-IN", { month: "short", year: "numeric" });
}

function monthsAgo(n: number) {
  const d = new Date();
  d.setDate(1);
  d.setMonth(d.getMonth() - n);
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}`;
}

const input = "w-full rounded-xl bg-surface px-3 py-2 text-sm text-ink outline-none ring-1 ring-line placeholder:text-ink-3 focus:ring-violet";

export default function InterviewsPage() {
  const [page, setPage] = useState<ExperiencePage | null>(null);
  const [more, setMore] = useState<Experience[]>([]);
  const [pageNo, setPageNo] = useState(0);
  const [error, setError] = useState<string | null>(null);
  const [query, setQuery] = useState("");
  const [search, setSearch] = useState("");
  const [company, setCompany] = useState("");
  const [track, setTrack] = useState("");
  const [when, setWhen] = useState("");
  const [outcome, setOutcome] = useState("");
  const [kind, setKind] = useState("");
  const [sharing, setSharing] = useState(false);
  const [thanks, setThanks] = useState(false);

  useEffect(() => {
    const t = setTimeout(() => setSearch(query.trim()), 300);
    return () => clearTimeout(t);
  }, [query]);

  const load = useCallback(async (n: number) => {
    const { data, error: err } = await api.GET("/api/v1/experiences", {
      params: {
        query: {
          company: company || undefined,
          track: track || undefined,
          outcome: outcome || undefined,
          from: when ? monthsAgo(Number(when)) : undefined,
          q: search || undefined,
          kind: kind || undefined,
          page: n,
        },
      },
    });
    if (!data) {
      setError(problemMessage(err, "Couldn't load interview experiences. Try again."));
      return;
    }
    setError(null);
    if (n === 0) {
      setPage(data);
      setMore([]);
    } else {
      setMore((prev) => [...prev, ...(data.items ?? [])]);
    }
    setPageNo(n);
  }, [company, track, outcome, when, search, kind]);

  const loadFirst = useCallback(() => load(0), [load]);
  useLoad(loadFirst);

  const items = useMemo(() => [...(page?.items ?? []), ...more], [page, more]);
  const companies = page?.companies ?? [];
  const total = page?.total ?? 0;
  const filtered = Boolean(company || track || outcome || when || search || kind);

  async function remove(id: string) {
    if (!window.confirm("Delete your interview experience? This can't be undone.")) return;
    const { response } = await api.DELETE("/api/v1/experiences/{id}", { params: { path: { id } } });
    if (response.ok) load(0);
  }

  function clear() {
    setQuery("");
    setCompany("");
    setTrack("");
    setWhen("");
    setOutcome("");
    setKind("");
  }

  return (
    <div className="flex flex-col gap-6">
      <PageHeader icon="building" art="climb" eyebrow="Real interviews" title="Interview experiences"
        subtitle="What companies actually asked, round by round. Filter by company and date, and share yours to help the next person."
        actions={<Button onClick={() => { setSharing((s) => !s); setThanks(false); }}>{sharing ? "Close form" : "Share your interview"}</Button>} />

      {thanks && <Notice tone="ok">Thanks! Your interview is live below. You can delete it any time from the Mine tab.</Notice>}

      {sharing && (
        <ShareForm companies={companies.map((c) => c.name ?? "")}
          onDone={() => { setSharing(false); setThanks(true); clear(); setKind("mine"); }} />
      )}

      <Card tone="violet" className="flex flex-col gap-3">
        <div className="flex flex-wrap gap-2" role="tablist" aria-label="Show">
          {KINDS.map((k) => (
            <button key={k.value} type="button" role="tab" aria-selected={kind === k.value} onClick={() => setKind(k.value)}
              className={`rounded-full px-3 py-1.5 text-xs font-semibold transition ${kind === k.value
                ? "bg-gradient-to-r from-violet to-pink text-white"
                : "bg-surface-2 text-ink-2 ring-1 ring-line hover:text-ink"}`}>
              {k.label}
            </button>
          ))}
        </div>
        <div className="grid gap-2 sm:grid-cols-2 xl:grid-cols-5">
          <label className="relative xl:col-span-2">
            <span className="sr-only">Search</span>
            <span className="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 text-ink-3"><Icon name="search" className="h-4 w-4" /></span>
            <input value={query} onChange={(e) => setQuery(e.target.value)} placeholder="Search a topic, question or role"
              className={`${input} pl-9`} />
          </label>
          <select aria-label="Company" className={input} value={company} onChange={(e) => setCompany(e.target.value)}>
            <option value="">All companies</option>
            {companies.map((c) => <option key={c.name} value={c.name}>{c.name} ({c.count})</option>)}
          </select>
          <select aria-label="Track" className={input} value={track} onChange={(e) => setTrack(e.target.value)}>
            <option value="">All roles</option>
            {Object.entries(TRACKS).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
          </select>
          <div className="grid grid-cols-2 gap-2">
            <select aria-label="When" className={input} value={when} onChange={(e) => setWhen(e.target.value)}>
              {WHEN.map((w) => <option key={w.value} value={w.value}>{w.label}</option>)}
            </select>
            <select aria-label="Result" className={input} value={outcome} onChange={(e) => setOutcome(e.target.value)}>
              <option value="">Any result</option>
              {Object.entries(OUTCOMES).map(([k, v]) => <option key={k} value={k}>{v.label}</option>)}
            </select>
          </div>
        </div>
        {companies.length > 0 && (
          <div className="flex flex-wrap gap-1.5">
            {companies.slice(0, 14).map((c) => {
              const on = company.toLowerCase() === (c.name ?? "").toLowerCase();
              return (
                <button key={c.name} type="button" onClick={() => setCompany(on ? "" : c.name ?? "")}
                  className={`rounded-full px-2.5 py-1 text-xs font-medium ring-1 transition ${on ? "bg-violet/25 text-ink ring-violet" : "text-ink-2 ring-line hover:text-ink hover:ring-ink/30"}`}>
                  {c.name} <span className="text-ink-3">{c.count}</span>
                </button>
              );
            })}
          </div>
        )}
      </Card>

      {error && <Notice tone="error">{error}</Notice>}
      {!page && !error && <Loading />}

      {page && (
        <p className="text-sm text-ink-2" aria-live="polite">
          {total} interview{total === 1 ? "" : "s"}{filtered && <> · <button type="button" onClick={clear} className="font-medium text-violet hover:underline">Clear filters</button></>}
        </p>
      )}

      {page && items.length === 0 && (
        <EmptyState art="rest" title={kind === "mine" ? "You haven't shared an interview yet" : "No interviews match"}
          action={<Button onClick={() => setSharing(true)}>Share your interview</Button>}>
          <p>{kind === "mine" ? "Share the questions you were asked. It takes two minutes and helps everyone preparing for the same company." : "Try another company or a wider date range."}</p>
        </EmptyState>
      )}

      <div className="grid gap-4 xl:grid-cols-2">
        {items.map((e) => <ExperienceCard key={`${e.kind}-${e.id}`} e={e} onCompany={setCompany} onDelete={remove} />)}
      </div>

      {page && items.length < total && (
        <div className="flex justify-center">
          <Button variant="ghost" onClick={() => load(pageNo + 1)}>Show more</Button>
        </div>
      )}

      <p className="text-xs text-ink-3">
        &quot;From the web&quot; cards link to public posts by their authors. We only show a short summary in our own words: open the link to read the full post on its site.
        Never share questions you agreed to keep confidential.
      </p>
    </div>
  );
}

function ExperienceCard({ e, onCompany, onDelete }: { e: Experience; onCompany: (c: string) => void; onDelete: (id: string) => void }) {
  const tone = toneFor(e.company ?? "");
  const outcome = OUTCOMES[e.outcome ?? "unknown"] ?? OUTCOMES.unknown;
  const rounds = e.rounds ?? [];
  const questions = e.questions ?? [];
  const topics = e.topics ?? [];
  const linked = e.kind === "linked";
  return (
    <Card tone={tone} className="flex flex-col gap-3">
      <div className="flex items-start gap-3">
        <span className="grid h-11 w-11 shrink-0 place-items-center rounded-xl text-lg font-bold text-white"
          style={{ background: `linear-gradient(135deg, var(--card-a), var(--card-b))` }} aria-hidden>
          {(e.company ?? "?").charAt(0).toUpperCase()}
        </span>
        <div className="min-w-0 flex-1">
          <button type="button" onClick={() => onCompany(e.company ?? "")} className="text-left text-base font-semibold text-ink hover:underline">
            {e.company}
          </button>
          <p className="text-sm text-ink-2">{e.role}{e.experienceYears != null && <> · {e.experienceYears} yr{e.experienceYears === 1 ? "" : "s"} exp</>}</p>
        </div>
        <div className="flex flex-col items-end gap-1 text-right">
          <span className="inline-flex items-center gap-1 text-xs font-medium text-ink-2">
            <Icon name="calendar" className="h-3.5 w-3.5" />{e.dateBasis === "posted" ? `Posted ${monthLabel(e.interviewed)}` : monthLabel(e.interviewed)}
          </span>
          <Chip tone={outcome.tone}>{outcome.label}</Chip>
        </div>
      </div>

      {rounds.length > 0 && (
        <ol className="flex flex-wrap items-center gap-1.5 text-xs" aria-label="Rounds">
          {rounds.map((r, i) => (
            <li key={i} className="flex items-center gap-1.5">
              <span className="rounded-lg bg-surface-2 px-2 py-1 text-ink ring-1 ring-line"><b className="mr-1 text-ink-3">{i + 1}</b>{r}</span>
              {i < rounds.length - 1 && <span className="text-ink-3" aria-hidden>→</span>}
            </li>
          ))}
        </ol>
      )}

      {questions.length > 0 && (
        <div>
          <p className="mb-1 text-xs font-semibold uppercase tracking-wide text-ink-3">Questions asked</p>
          <ul className="flex list-disc flex-col gap-1 pl-5 text-sm text-ink">
            {questions.map((q, i) => <li key={i} className="whitespace-pre-line">{q}</li>)}
          </ul>
        </div>
      )}

      {e.body && <p className={`text-sm ${linked ? "text-ink-2" : "whitespace-pre-line text-ink-2"}`}>{linked ? e.body : <><b className="text-ink">Tips: </b>{e.body}</>}</p>}

      {topics.length > 0 && (
        <div className="flex flex-wrap gap-1.5">
          {e.track && TRACKS[e.track] && <Chip tone="violet">{TRACKS[e.track]}</Chip>}
          {topics.map((t) => <span key={t} className="rounded-full bg-surface-2 px-2 py-0.5 text-xs text-ink-2 ring-1 ring-line">{t}</span>)}
        </div>
      )}

      <div className="mt-auto flex flex-wrap items-center justify-between gap-2 border-t border-line pt-3 text-xs text-ink-3">
        {linked ? (
          <a href={e.url} target="_blank" rel="noopener noreferrer nofollow"
            className="inline-flex items-center gap-1 font-semibold text-sky hover:underline">
            Read the full post on {e.source} <Icon name="external" className="h-3.5 w-3.5" />
          </a>
        ) : (
          <span>Shared by {e.mine ? "you" : e.author ?? "a member"}{e.postedOn && <> · {new Date(e.postedOn).toLocaleDateString("en-IN", { day: "numeric", month: "short", year: "numeric" })}</>}</span>
        )}
        {e.mine && e.id && (
          <button type="button" onClick={() => onDelete(e.id!)} className="font-medium text-flame hover:underline">Delete</button>
        )}
      </div>
    </Card>
  );
}

function lines(s: string) {
  return s.split("\n").map((x) => x.trim()).filter(Boolean);
}

function ShareForm({ companies, onDone }: { companies: string[]; onDone: () => void }) {
  const [f, setF] = useState({
    company: "", role: "", track: "", interviewed: monthsAgo(0), outcome: "pending", years: "",
    rounds: "", questions: "", topics: "", tips: "", anonymous: true, nda: false,
  });
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const set = (patch: Partial<typeof f>) => setF((prev) => ({ ...prev, ...patch }));
  const ready = f.company.trim() && f.role.trim() && f.interviewed && lines(f.questions).length > 0 && f.nda;

  async function submit(ev: SubmitEvent<HTMLFormElement>) {
    ev.preventDefault();
    if (!ready || busy) return;
    setBusy(true);
    setError(null);
    const { error: err, response } = await api.POST("/api/v1/experiences", {
      body: {
        company: f.company.trim(),
        role: f.role.trim(),
        track: f.track || undefined,
        interviewed: f.interviewed,
        outcome: f.outcome,
        experienceYears: f.years === "" ? undefined : Number(f.years),
        rounds: lines(f.rounds),
        questions: lines(f.questions),
        topics: f.topics.split(",").map((t) => t.trim()).filter(Boolean),
        tips: f.tips.trim() || undefined,
        anonymous: f.anonymous,
        ndaConfirmed: f.nda,
      },
    });
    setBusy(false);
    if (response.ok) onDone();
    else if (response.status === 429) setError("You've shared 5 interviews today. Try again tomorrow.");
    else setError(problemMessage(err, "Couldn't save. Check the fields and try again."));
  }

  return (
    <Card tone="pink">
      <form onSubmit={submit} className="flex flex-col gap-3">
        <h2 className="font-semibold text-ink">Share your interview</h2>
        <p className="text-sm text-ink-2">Questions help most. Add one per line, as you remember them.</p>
        <div className="grid gap-3 sm:grid-cols-2">
          <label className="flex flex-col gap-1 text-sm text-ink-2">Company *
            <input className={input} list="known-companies" maxLength={64} required value={f.company} onChange={(e) => set({ company: e.target.value })} placeholder="e.g. Flipkart" />
            <datalist id="known-companies">{companies.map((c) => <option key={c} value={c} />)}</datalist>
          </label>
          <label className="flex flex-col gap-1 text-sm text-ink-2">Role *
            <input className={input} maxLength={80} required value={f.role} onChange={(e) => set({ role: e.target.value })} placeholder="e.g. SDE 2 backend" />
          </label>
          <label className="flex flex-col gap-1 text-sm text-ink-2">Interview month *
            <input type="month" className={input} required max={monthsAgo(0)} value={f.interviewed} onChange={(e) => set({ interviewed: e.target.value })} />
          </label>
          <div className="grid grid-cols-2 gap-3">
            <label className="flex flex-col gap-1 text-sm text-ink-2">Result
              <select className={input} value={f.outcome} onChange={(e) => set({ outcome: e.target.value })}>
                {Object.entries(OUTCOMES).map(([k, v]) => <option key={k} value={k}>{v.label}</option>)}
              </select>
            </label>
            <label className="flex flex-col gap-1 text-sm text-ink-2">Years of exp
              <input type="number" min={0} max={40} className={input} value={f.years} onChange={(e) => set({ years: e.target.value })} />
            </label>
          </div>
          <label className="flex flex-col gap-1 text-sm text-ink-2">Role type
            <select className={input} value={f.track} onChange={(e) => set({ track: e.target.value })}>
              <option value="">Other</option>
              {Object.entries(TRACKS).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
            </select>
          </label>
          <label className="flex flex-col gap-1 text-sm text-ink-2">Topics (comma separated)
            <input className={input} value={f.topics} onChange={(e) => set({ topics: e.target.value })} placeholder="e.g. Kafka, LLD, SQL joins" />
          </label>
        </div>
        <label className="flex flex-col gap-1 text-sm text-ink-2">Rounds, one per line
          <textarea className={input} rows={3} value={f.rounds} onChange={(e) => set({ rounds: e.target.value })} placeholder={"Online test\nDSA\nSystem design\nHiring manager"} />
        </label>
        <label className="flex flex-col gap-1 text-sm text-ink-2">Questions asked, one per line *
          <textarea className={input} rows={5} required value={f.questions} onChange={(e) => set({ questions: e.target.value })} placeholder={"Design a URL shortener\nHow does HashMap handle collisions?"} />
        </label>
        <label className="flex flex-col gap-1 text-sm text-ink-2">Tips for others
          <textarea className={input} rows={3} maxLength={4000} value={f.tips} onChange={(e) => set({ tips: e.target.value })} placeholder="What would you do differently?" />
        </label>
        <label className="flex items-center gap-2 text-sm text-ink-2">
          <input type="checkbox" className="h-4 w-4 accent-violet" checked={f.anonymous} onChange={(e) => set({ anonymous: e.target.checked })} />
          Post anonymously (otherwise we show your first name only)
        </label>
        <label className="flex items-center gap-2 text-sm text-ink-2">
          <input type="checkbox" className="h-4 w-4 accent-violet" checked={f.nda} onChange={(e) => set({ nda: e.target.checked })} />
          This doesn&apos;t include anything I agreed to keep confidential. *
        </label>
        {error && <Notice tone="error">{error}</Notice>}
        <div><Button type="submit" disabled={!ready || busy}>{busy ? "Posting…" : "Post interview"}</Button></div>
      </form>
    </Card>
  );
}
