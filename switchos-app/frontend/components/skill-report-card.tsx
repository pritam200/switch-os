import type { SkillReport } from "@/lib/types";
import { Bar, Card, ProgressRing } from "./ui";

export const RATING_LABELS = ["Never touched", "Heard of it", "Basics", "Comfortable", "Strong", "Could teach it"];

export const PACE = {
  no_deadline: { label: "No target date", color: "text-ink-2", bg: "bg-surface-2" },
  default_weeks: { label: "16-week plan", color: "text-violet", bg: "bg-violet/10" },
  on_track: { label: "On track for your date", color: "text-mint", bg: "bg-mint/10" },
  tight: { label: "Tight for your date", color: "text-gold", bg: "bg-gold/10" },
  late: { label: "Finishes after your date", color: "text-flame", bg: "bg-flame/10" },
} as const;

export function formatDate(d?: string | null) {
  return d ? new Date(`${d}T00:00:00`).toLocaleDateString("en-IN", { day: "numeric", month: "short", year: "numeric" }) : "";
}

export function SkillReportCard({ report, compact = false }: { report: SkillReport; compact?: boolean }) {
  const f = report.feasibility;
  const pace = PACE[(report.paceStatus ?? "no_deadline") as keyof typeof PACE] ?? PACE.no_deadline;
  return (
    <Card className="flex flex-col gap-5">
      <div className="flex items-center gap-4">
        <ProgressRing value={report.readinessPercent ?? 0} size={compact ? 96 : 120} label="today" />
        <div>
          <p className="text-sm text-ink-3">{report.trackName}</p>
          <p className="text-lg font-bold text-ink">Starting point: {report.readinessPercent}%</p>
          <p className="text-xs text-ink-3">From how you rated yourself. It rises as you finish topics, solve questions and pass checkpoints.</p>
          <span className={`mt-1.5 inline-block rounded-full px-2.5 py-0.5 text-xs font-semibold ${pace.bg} ${pace.color}`}>{pace.label}</span>
        </div>
      </div>

      <div className="grid grid-cols-3 gap-2 text-center text-sm">
        <div className="rounded-xl bg-surface-2 p-3 ring-1 ring-line/80"><p className="text-xl font-bold text-ink">{Math.round(f?.plannedHours ?? 0)}h</p><p className="text-xs text-ink-3">to study</p></div>
        <div className="rounded-xl bg-surface-2 p-3 ring-1 ring-line/80"><p className="text-xl font-bold text-ink">{report.weeklyHours ? `${report.weeklyHours}h` : "–"}</p><p className="text-xs text-ink-3">per week</p></div>
        <div className="rounded-xl bg-surface-2 p-3 ring-1 ring-line/80"><p className="text-xl font-bold text-ink">{report.scheduledWeeks || f?.weeks}</p><p className="text-xs text-ink-3">weeks</p></div>
      </div>
      {report.finishDate && (
        <p className="-mt-2 text-sm text-ink-2">
          At this pace you finish on <b className="text-ink">{formatDate(report.finishDate)}</b>
          {report.deadline ? <> (target {formatDate(report.deadline)})</> : null}.
        </p>
      )}

      <div className="flex flex-col gap-3">
        <p className="text-sm font-semibold text-ink">Where you start</p>
        {(report.gaps ?? [])
          .slice()
          .sort((a, b) => (b.gap ?? 0) * (b.weight ?? 0) - (a.gap ?? 0) * (a.weight ?? 0))
          .slice(0, compact ? 4 : 8)
          .map((g) => (
            <div key={g.slug}>
              <div className="mb-1 flex justify-between text-xs">
                <span className="font-medium text-ink">{g.name}</span>
                <span className="text-ink-3">{RATING_LABELS[g.current ?? 0]} → target {RATING_LABELS[g.target ?? 4]}</span>
              </div>
              <Bar value={((g.current ?? 0) / Math.max(1, g.target ?? 1)) * 100} color={(g.current ?? 0) <= 1 ? "bg-flame" : "bg-violet"} />
            </div>
          ))}
      </div>

      {(report.options ?? []).length > 0 && (
        <div className="flex flex-col gap-1 text-sm">
          <p className="font-semibold text-ink">How this fits your time</p>
          {(report.options ?? []).map((o) => <p key={o} className="text-ink-2">• {o}</p>)}
        </div>
      )}

      {!compact && (report.timeline ?? []).length > 0 && (
        <div className="flex flex-col gap-1 text-sm">
          <p className="font-semibold text-ink">If you study more each week</p>
          {(report.timeline ?? []).map((t) => (
            <p key={t.weeklyHours} className="text-ink-2">{t.weeklyHours} h/week → about {t.weeks} weeks</p>
          ))}
        </div>
      )}

      {(report.firstTopics ?? []).length > 0 && (
        <div className="flex flex-col gap-1 text-sm">
          <p className="font-semibold text-ink">You start with</p>
          {(report.firstTopics ?? []).slice(0, compact ? 3 : 8).map((t, i) => <p key={t} className="text-ink-2">{i + 1}. {t}</p>)}
        </div>
      )}

      {(report.jdNotCovered ?? []).length > 0 && (
        <p className="text-xs text-ink-3">The job post also asks for {(report.jdNotCovered ?? []).join(", ")}, which this roadmap doesn&apos;t cover yet.</p>
      )}
    </Card>
  );
}
