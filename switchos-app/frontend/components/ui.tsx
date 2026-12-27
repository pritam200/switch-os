"use client";

import Link from "next/link";
import { useEffect, useState, type ReactNode } from "react";

export function Card({ children, className = "", id }: { children: ReactNode; className?: string; id?: string }) {
  return <div id={id} className={`rounded-2xl bg-night-2 p-6 ring-1 ring-white/5 ${className}`}>{children}</div>;
}

export function Button({
  children,
  onClick,
  variant = "primary",
  disabled,
  type = "button",
  className = "",
}: {
  children: ReactNode;
  onClick?: () => void;
  variant?: "primary" | "ghost" | "danger";
  disabled?: boolean;
  type?: "button" | "submit";
  className?: string;
}) {
  const styles = {
    primary: "bg-violet text-white shadow-lg shadow-violet/25 hover:bg-violet/90",
    ghost: "bg-night text-white ring-1 ring-white/10 hover:ring-violet",
    danger: "bg-red-600 text-white hover:bg-red-500",
  }[variant];
  return (
    <button type={type} onClick={onClick} disabled={disabled}
      className={`rounded-xl px-4 py-2.5 text-sm font-semibold transition disabled:cursor-not-allowed disabled:opacity-50 ${styles} ${className}`}>
      {children}
    </button>
  );
}

export function LinkButton({ href, children, variant = "primary" }: { href: string; children: ReactNode; variant?: "primary" | "ghost" }) {
  const styles = variant === "primary"
    ? "bg-violet text-white shadow-lg shadow-violet/25 hover:bg-violet/90"
    : "bg-night text-white ring-1 ring-white/10 hover:ring-violet";
  return <Link href={href} className={`inline-block rounded-xl px-4 py-2.5 text-sm font-semibold transition ${styles}`}>{children}</Link>;
}

export function ProgressRing({ value, size = 96, label }: { value: number; size?: number; label?: string }) {
  const stroke = 9;
  const r = (size - stroke) / 2;
  const c = 2 * Math.PI * r;
  const pct = Math.max(0, Math.min(100, value));
  return (
    <div className="relative" style={{ width: size, height: size }}>
      <svg width={size} height={size} className="-rotate-90">
        <circle cx={size / 2} cy={size / 2} r={r} stroke="rgba(255,255,255,0.08)" strokeWidth={stroke} fill="none" />
        <circle cx={size / 2} cy={size / 2} r={r} stroke="url(#ring)" strokeWidth={stroke} fill="none" strokeLinecap="round"
          strokeDasharray={c} strokeDashoffset={c - (pct / 100) * c} style={{ transition: "stroke-dashoffset 600ms ease" }} />
        <defs>
          <linearGradient id="ring" x1="0" y1="0" x2="1" y2="1">
            <stop offset="0%" stopColor="#6c47ff" />
            <stop offset="100%" stopColor="#12b886" />
          </linearGradient>
        </defs>
      </svg>
      <div className="absolute inset-0 flex flex-col items-center justify-center">
        <span className="text-xl font-bold">{Math.round(pct)}%</span>
        {label && <span className="text-[10px] uppercase tracking-wide text-white/50">{label}</span>}
      </div>
    </div>
  );
}

export function Bar({ value, color = "bg-violet" }: { value: number; color?: string }) {
  return (
    <div className="h-2 w-full overflow-hidden rounded-full bg-white/10">
      <div className={`h-full rounded-full ${color}`} style={{ width: `${Math.max(0, Math.min(100, value))}%`, transition: "width 500ms ease" }} />
    </div>
  );
}

export function Notice({ tone = "info", children }: { tone?: "info" | "warn" | "error" | "ok"; children: ReactNode }) {
  const styles = {
    info: "bg-violet/15 text-white ring-violet/30",
    warn: "bg-flame/15 text-white ring-flame/40",
    error: "bg-red-500/15 text-red-100 ring-red-400/40",
    ok: "bg-mint/15 text-white ring-mint/40",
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
    <div className="flex flex-col items-center gap-3 py-16 text-center text-white/50">
      <p>{slow ? "This is taking longer than it should." : "Loading…"}</p>
      {slow && (
        <button onClick={() => window.location.reload()} className="rounded-lg px-3 py-1.5 text-sm text-white ring-1 ring-white/20 hover:ring-violet">
          Try again
        </button>
      )}
    </div>
  );
}
