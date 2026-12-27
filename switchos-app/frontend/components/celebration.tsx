"use client";

import { useEffect, useRef, type CSSProperties, type ReactNode } from "react";
import { Art } from "./brand";
import { Icon } from "./icons";

const COLORS = ["#4f46e5", "#0284c7", "#f59e0b", "#10b981", "#ea580c", "#e11d48"];

export function Confetti({ pieces = 44 }: { pieces?: number }) {
  return (
    <div className="pointer-events-none absolute inset-0 overflow-hidden" aria-hidden="true">
      {Array.from({ length: pieces }, (_, i) => (
        <span key={i} className="confetti" style={{
          left: `${(i * 37) % 100}%`,
          background: COLORS[i % COLORS.length],
          animationDelay: `${(i * 53) % 700}ms`,
          "--drift": `${((i * 29) % 120) - 60}px`,
          "--spin": `${360 + ((i * 71) % 540)}deg`,
        } as CSSProperties} />
      ))}
    </div>
  );
}

/** Full-screen moment for things that matter: finishing the day or earning a badge. */
export function Celebration({ title, text, xp, onClose }: { title: string; text: ReactNode; xp?: number; onClose: () => void }) {
  const ref = useRef<HTMLDialogElement>(null);
  useEffect(() => {
    const dialog = ref.current;
    if (dialog && !dialog.open) dialog.showModal();
  }, []);
  return (
    <dialog ref={ref} onClose={onClose} aria-labelledby="celebration-title"
      className="fixed inset-0 m-auto w-[calc(100%-2rem)] max-w-sm overflow-hidden rounded-[2rem] bg-surface p-0 text-ink shadow-2xl ring-1 ring-line backdrop:bg-ink/45 backdrop:backdrop-blur-sm">
      <div className="absolute inset-0 bg-gradient-to-b from-violet/12 via-sky/5 to-transparent" />
      <Confetti />
      <div className="relative flex flex-col items-center gap-3 p-7 text-center">
        <Art name="celebrate" className="pop h-52 w-52" decorative />
        <h2 id="celebration-title" className="text-3xl font-extrabold text-ink">{title}</h2>
        <div className="text-ink-2">{text}</div>
        {(xp ?? 0) > 0 && (
          <p className="flex items-center gap-1.5 rounded-full bg-gold/10 px-4 py-1.5 font-bold text-gold ring-1 ring-gold/25">
            <Icon name="star" className="h-4 w-4" /> +{xp} XP
          </p>
        )}
        <button autoFocus onClick={() => ref.current?.close()}
          className="mt-2 w-full rounded-xl bg-gradient-to-r from-violet to-cobalt px-5 py-3 font-semibold text-white shadow-md shadow-violet/25 transition hover:brightness-110">
          Keep going
        </button>
      </div>
    </dialog>
  );
}

/** Small reward for a single task. Announced to screen readers and never blocks the page. */
export function RewardToast({ children }: { children: ReactNode }) {
  return (
    <div role="status" className="pointer-events-none fixed inset-x-4 bottom-24 z-40 flex justify-center lg:bottom-8">
      {children && (
        <p className="pop flex items-center gap-2 rounded-2xl bg-gradient-to-r from-mint to-lime px-5 py-3 font-bold text-white shadow-xl shadow-mint/30">
          <Icon name="star" className="h-5 w-5 shrink-0" /> {children}
        </p>
      )}
    </div>
  );
}
