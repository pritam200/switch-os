import type { Today } from "@/lib/types";
import { Icon } from "./icons";
import { TONE_HEX, type Tone } from "./ui";

type Stats = NonNullable<Today["stats"]>;

type Badge = { id: string; name: string; rule: string; icon: string; tone: Tone; left?: (s: Stats) => string };

const daysLeft = (goal: number) => (s: Stats) => {
  const n = Math.max(1, goal - (s.streakDays ?? 0));
  return `${n} more day${n === 1 ? "" : "s"} in a row`;
};

// The ids and rules mirror ProgressService and CheckpointService in the backend.
export const BADGES: Badge[] = [
  { id: "first-task", name: "First step", rule: "Finish your first task", icon: "bolt", tone: "violet" },
  { id: "streak-3", name: "Warming up", rule: "Study 3 days in a row", icon: "flame", tone: "flame", left: daysLeft(3) },
  { id: "first-checkpoint", name: "Proved it", rule: "Pass your first checkpoint", icon: "target", tone: "mint" },
  { id: "streak-7", name: "Full week", rule: "Study 7 days in a row", icon: "calendar", tone: "sky", left: daysLeft(7) },
  { id: "xp-500", name: "500 club", rule: "Earn 500 XP", icon: "trophy", tone: "gold", left: (s) => `${Math.max(1, 500 - (s.xp ?? 0))} XP to go` },
];

export function badgeName(id: string) {
  return BADGES.find((b) => b.id === id)?.name ?? id;
}

export function BadgeShelf({ stats }: { stats: Stats }) {
  const earned = new Set(stats.badges ?? []);
  const next = BADGES.find((b) => !earned.has(b.id));
  return (
    <div className="flex flex-col gap-3">
      <ul className="grid grid-cols-5 gap-2">
        {BADGES.map((b) => {
          const has = earned.has(b.id);
          const [a, c] = TONE_HEX[b.tone];
          return (
            <li key={b.id} title={`${b.name}: ${b.rule}`} className="flex flex-col items-center gap-1 text-center">
              <span className={`flex aspect-square w-full max-w-12 items-center justify-center rounded-2xl ${has ? "text-white shadow-md" : "bg-surface-2 text-ink-3 ring-1 ring-line"}`}
                style={has ? { backgroundImage: `linear-gradient(135deg, ${a}, ${c})` } : undefined}>
                <Icon name={has ? b.icon : "lock"} className="h-5 w-5" />
              </span>
              <span className={`text-[10px] leading-tight ${has ? "font-medium text-ink" : "text-ink-3"}`}>{b.name}</span>
              <span className="sr-only">{has ? "earned" : `locked. ${b.rule}`}</span>
            </li>
          );
        })}
      </ul>
      {next && (
        <p className="rounded-xl bg-surface-2 px-3 py-2 text-xs text-ink-2">
          <b className="text-ink">Next: {next.name}.</b> {next.left ? next.left(stats) : next.rule}
        </p>
      )}
    </div>
  );
}
