import type { SkillReport } from "@/lib/types";
import { Bar, Card, ProgressRing } from "./ui";

const STATUS = {
  GREEN: { label: "On track", color: "text-mint", bg: "bg-mint/15" },
  AMBER: { label: "Tight but doable", color: "text-gold", bg: "bg-gold/15" },
  RED: { label: "Needs a change", color: "text-flame", bg: "bg-flame/15" },
} as const;

export function SkillReportCard({ report, compact = false }: { report: SkillReport; compact?: boolean }) {
  const f = report.feasibility;
  const status = STATUS[(f?.status ?? "AMBER") as keyof typeof STATUS];
  return (
    <Card className="flex flex-col gap-5">
      <div className="flex items-center gap-4">
        <ProgressRing value={report.readinessPercent ?? 0} size={compact ? 96 : 120} label="ready" />
        <div>
          <p className="text-sm text-white/50">{report.trackName}</p>
          <p className="text-lg font-bold">You&apos;re {report.readinessPercent}% interview-ready</p>
          {f && <span className={`mt-1 inline-block rounded-full px-2 py-0.5 text-xs font-semibold ${status.bg} ${status.color}`}>{status.label}</span>}
        </div>
      </div>

      {f && (
        <div className="grid grid-cols-3 gap-2 text-center text-sm">
          <div className="rounded-xl bg-night p-3"><p className="text-xl font-bold">{Math.round(f.mustHours ?? 0)}h</p><p className="text-xs text-white/50">must-do</p></div>
          <div className="rounded-xl bg-night p-3"><p className="text-xl font-bold">{Math.round(f.availableHours ?? 0)}h</p><p className="text-xs text-white/50">you have</p></div>
          <div className="rounded-xl bg-night p-3"><p className="text-xl font-bold">{f.weeks}</p><p className="text-xs text-white/50">weeks</p></div>
        </div>
      )}

      <div className="flex flex-col gap-3">
        <p className="text-sm font-semibold">Biggest gaps</p>
        {(report.gaps ?? [])
          .slice()
          .sort((a, b) => (b.gap ?? 0) * (b.weight ?? 0) - (a.gap ?? 0) * (a.weight ?? 0))
          .slice(0, compact ? 4 : 8)
          .map((g) => (
            <div key={g.slug}>
              <div className="mb-1 flex justify-between text-xs"><span>{g.name}</span><span className="text-white/50">{g.current}/{g.target}</span></div>
              <Bar value={((g.current ?? 0) / Math.max(1, g.target ?? 1)) * 100} color={(g.gap ?? 0) > 0.6 ? "bg-flame" : "bg-violet"} />
            </div>
          ))}
      </div>

      {(f?.options ?? []).length > 0 && (
        <div className="flex flex-col gap-1 text-sm">
          <p className="font-semibold">Ways to make it fit</p>
          {(f?.options ?? []).map((o) => <p key={o} className="text-white/70">• {o}</p>)}
        </div>
      )}

      {!compact && (report.timeline ?? []).length > 0 && (
        <div className="flex flex-col gap-1 text-sm">
          <p className="font-semibold">Timeline at different paces</p>
          {(report.timeline ?? []).map((t) => (
            <p key={t.weeklyHours} className="text-white/70">{t.weeklyHours} h/week → about {t.weeks} weeks</p>
          ))}
        </div>
      )}

      {(report.firstTopics ?? []).length > 0 && (
        <div className="flex flex-col gap-1 text-sm">
          <p className="font-semibold">You start with</p>
          {(report.firstTopics ?? []).slice(0, compact ? 3 : 8).map((t, i) => <p key={t} className="text-white/70">{i + 1}. {t}</p>)}
        </div>
      )}

      {(report.jdNotCovered ?? []).length > 0 && (
        <p className="text-xs text-white/50">The job post also asks for {(report.jdNotCovered ?? []).join(", ")}, which this roadmap doesn&apos;t cover yet.</p>
      )}
    </Card>
  );
}
