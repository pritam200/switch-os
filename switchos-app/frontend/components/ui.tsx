"use client";

import Link from "next/link";
import { useEffect, useId, useState, type CSSProperties, type ReactNode } from "react";
import { Art, type ArtName } from "./brand";
import { Icon } from "./icons";

export type Tone = "violet" | "pink" | "sky" | "mint" | "gold" | "flame";

/* Kept for older imports. New code uses the theme tokens below. */
export const TONE_HEX: Record<Tone, [string, string]> = {
  violet: ["#84cc16", "#65a30d"],
  pink: ["#e4572e", "#c7431f"],
  sky: ["#84cc16", "#65a30d"],
  mint: ["#84cc16", "#65a30d"],
  gold: ["#e4572e", "#c7431f"],
  flame: ["#e4572e", "#c7431f"],
};

const CORAL_TONES: Tone[] = ["pink", "gold", "flame"];
const isCoral = (tone: Tone) => CORAL_TONES.includes(tone);

export type Theme = "dark" | "light" | "neutral";
const THEMES: { value: Theme; label: string; icon: string }[] = [
  { value: "dark", label: "Dark", icon: "moon" },
  { value: "light", label: "Light", icon: "today" },
  { value: "neutral", label: "Neutral", icon: "settings" },
];

/** Dark / Light / Neutral switch. Choice is saved and restored before paint. */
export function ThemeSwitch({ className = "" }: { className?: string }) {
  const [theme, setTheme] = useState<Theme>("dark");
  useEffect(() => {
    const current = document.documentElement.dataset.theme;
    if (current === "light" || current === "neutral" || current === "dark") setTheme(current);
  }, []);
  function choose(next: Theme) {
    setTheme(next);
    document.documentElement.dataset.theme = next;
    try { localStorage.setItem("switchos-theme", next); } catch { /* private mode */ }
  }
  return (
    <div role="group" aria-label="Theme" className={`inline-flex rounded-full bg-surface-2 p-1 ring-1 ring-line ${className}`}>
      {THEMES.map((t) => (
        <button key={t.value} type="button" onClick={() => choose(t.value)} aria-pressed={theme === t.value}
          className={`flex items-center gap-1.5 rounded-full px-3 py-1.5 text-xs font-semibold transition ${theme === t.value ? "bg-accent text-accent-ink" : "text-ink-2 hover:text-ink"}`}>
          <Icon name={t.icon} className="h-3.5 w-3.5" />
          {t.label}
        </button>
      ))}
    </div>
  );
}

export function Card({ children, className = "", id, tone }: { children: ReactNode; className?: string; id?: string; tone?: Tone | "accent" }) {
  const style = tone
    ? ({ "--card-a": tone !== "accent" && isCoral(tone) ? "var(--coral)" : "var(--accent)" } as CSSProperties)
    : undefined;
  return (
    <div id={id} style={style}
      className={`card-glow rounded-2xl bg-surface p-6 ring-1 ring-line ${tone ? "card-accent overflow-hidden" : ""} ${className}`}>
      {children}
    </div>
  );
}

export function PageHeader({ eyebrow, title, subtitle, actions, icon, art, children }: {
  eyebrow?: ReactNode; title: ReactNode; subtitle?: ReactNode; actions?: ReactNode; icon?: string; art?: ArtName; children?: ReactNode;
}) {
  return (
    <header className="hero-panel relative overflow-hidden rounded-3xl p-6 ring-1 ring-line sm:p-7">
      <div className="relative flex items-center gap-6">
        <div className="min-w-0 flex-1">
          <div className="flex items-start gap-4">
            {icon && (
              <span className="mt-1 hidden h-12 w-12 shrink-0 items-center justify-center rounded-2xl bg-accent text-accent-ink sm:flex">
                <Icon name={icon} className="h-6 w-6" />
              </span>
            )}
            <div className="min-w-0">
              {eyebrow && <p className="text-xs font-bold uppercase tracking-[0.14em] text-accent-strong">{eyebrow}</p>}
              <h1 className="text-3xl font-extrabold leading-tight text-ink sm:text-4xl">{title}</h1>
              {subtitle && <p className="mt-2 max-w-2xl text-ink-2">{subtitle}</p>}
            </div>
          </div>
          {children && <div className="mt-5">{children}</div>}
          {actions && <div className="mt-5 flex flex-wrap gap-2">{actions}</div>}
        </div>
        {art && <Art name={art} decorative className="-my-4 hidden h-40 w-40 shrink-0 md:block" />}
      </div>
    </header>
  );
}

export function EmptyState({ art = "rest", title, children, action }: { art?: ArtName; title: string; children?: ReactNode; action?: ReactNode }) {
  return (
    <Card className="flex flex-col items-center gap-3 py-10 text-center">
      <Art name={art} decorative className="h-44 w-44" />
      <p className="text-xl font-bold text-ink">{title}</p>
      {children && <div className="max-w-md text-sm text-ink-2">{children}</div>}
      {action && <div className="mt-2">{action}</div>}
    </Card>
  );
}

export function StatTile({ tone, icon, value, label, hint }: { tone: Tone; icon: ReactNode; value: ReactNode; label: string; hint?: ReactNode }) {
  const coral = isCoral(tone);
  return (
    <div className="card-glow relative overflow-hidden rounded-2xl bg-surface p-4 ring-1 ring-line">
      <div className={`flex h-9 w-9 items-center justify-center rounded-xl ${coral ? "bg-coral-soft text-coral-strong" : "bg-accent-soft text-accent-strong"}`}>
        {icon}
      </div>
      <p className="mt-3 text-2xl font-extrabold leading-none text-ink">{value}</p>
      <p className="mt-1 text-xs font-medium text-ink-2">{label}</p>
      {hint && <p className="mt-1 text-[11px] text-ink-3">{hint}</p>}
    </div>
  );
}

export function Chip({ tone = "violet", children }: { tone?: Tone; children: ReactNode }) {
  return (
    <span className={`inline-flex items-center gap-1 rounded-full px-2.5 py-0.5 text-xs font-semibold ${isCoral(tone) ? "bg-coral-soft text-coral-strong" : "bg-accent-soft text-accent-strong"}`}>
      {children}
    </span>
  );
}

export function Button({
  children, onClick, variant = "primary", disabled, type = "button", className = "",
}: {
  children: ReactNode; onClick?: () => void; variant?: "primary" | "ghost" | "danger";
  disabled?: boolean; type?: "button" | "submit"; className?: string;
}) {
  const styles = {
    primary: "bg-accent text-accent-ink hover:brightness-105 active:translate-y-px",
    ghost: "bg-surface text-ink ring-1 ring-line hover:bg-surface-2",
    danger: "bg-red-600 text-white hover:bg-red-700",
  }[variant];
  return (
    <button type={type} onClick={onClick} disabled={disabled}
      className={`rounded-xl px-4 py-2.5 text-sm font-semibold transition disabled:cursor-not-allowed disabled:opacity-50 ${styles} ${className}`}>
      {children}
    </button>
  );
}

export function LinkButton({ href, children, variant = "primary", className = "" }: { href: string; children: ReactNode; variant?: "primary" | "ghost"; className?: string }) {
  const styles = variant === "primary"
    ? "bg-accent text-accent-ink hover:brightness-105"
    : "bg-surface text-ink ring-1 ring-line hover:bg-surface-2";
  return <Link href={href} className={`inline-block rounded-xl px-4 py-2.5 text-sm font-semibold transition ${styles} ${className}`}>{children}</Link>;
}

export function ProgressRing({ value, size = 96, label }: { value: number; size?: number; label?: string }) {
  const stroke = 9;
  const r = (size - stroke) / 2;
  const c = 2 * Math.PI * r;
  const pct = Math.max(0, Math.min(100, value));
  useId();
  return (
    <div className="relative" style={{ width: size, height: size }}>
      <svg width={size} height={size} className="-rotate-90">
        <circle cx={size / 2} cy={size / 2} r={r} stroke="var(--line)" strokeWidth={stroke} fill="none" />
        <circle cx={size / 2} cy={size / 2} r={r} stroke="var(--accent-strong)" strokeWidth={stroke} fill="none" strokeLinecap="round"
          strokeDasharray={c} strokeDashoffset={c - (pct / 100) * c} style={{ transition: "stroke-dashoffset 600ms ease" }} />
      </svg>
      <div className="absolute inset-0 flex flex-col items-center justify-center">
        <span className="text-xl font-bold text-ink">{Math.round(pct)}%</span>
        {label && <span className="text-[10px] uppercase tracking-wide text-ink-3">{label}</span>}
      </div>
    </div>
  );
}

export function Bar({ value, color = "bg-accent" }: { value: number; color?: string }) {
  return (
    <div className="h-2 w-full overflow-hidden rounded-full bg-ink/[0.08]">
      <div className={`h-full rounded-full ${color}`} style={{ width: `${Math.max(0, Math.min(100, value))}%`, transition: "width 500ms ease" }} />
    </div>
  );
}

export function Notice({ tone = "info", children }: { tone?: "info" | "warn" | "error" | "ok"; children: ReactNode }) {
  const styles = {
    info: "bg-accent-soft text-ink ring-accent/30",
    warn: "bg-coral-soft text-ink ring-coral/30",
    error: "bg-red-500/10 text-ink ring-red-500/30",
    ok: "bg-accent-soft text-ink ring-accent/30",
  }[tone];
  return <div className={`rounded-xl px-4 py-3 text-sm ring-1 ${styles}`}>{children}</div>;
}

export function Loading() {
  const [slow, setSlow] = useState(false);
  useEffect(() => {
    const t = setTimeout(() => setSlow(true), 8000);
    return () => clearTimeout(t);
  }, []);
  return (
    <div className="flex flex-col gap-5" aria-busy="true">
      <p role="status" className={slow ? "text-center text-ink-2" : "sr-only"}>{slow ? "This is taking longer than it should." : "Loading…"}</p>
      {slow && (
        <button onClick={() => window.location.reload()} className="mx-auto rounded-lg px-3 py-1.5 text-sm text-ink ring-1 ring-line hover:ring-accent-strong">
          Try again
        </button>
      )}
      <div className="skeleton h-40 rounded-3xl" />
      <div className="grid grid-cols-2 gap-3 sm:grid-cols-4">
        {[0, 1, 2, 3].map((i) => <div key={i} className="skeleton h-28 rounded-2xl" />)}
      </div>
      <div className="skeleton h-24 rounded-2xl" />
      <div className="skeleton h-24 rounded-2xl" />
    </div>
  );
}
