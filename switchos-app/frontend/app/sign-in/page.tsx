import Link from "next/link";
import { Suspense } from "react";
import { Art, Wordmark } from "@/components/brand";
import { Icon } from "@/components/icons";
import { ThemeSwitch } from "@/components/ui";
import { SignInForm } from "./sign-in-form";

const POINTS = [
  { icon: "today", text: "A short plan for tonight, sized to your time" },
  { icon: "revise", text: "Revision comes back before you forget" },
  { icon: "flame", text: "Streaks, XP and badges for real progress" },
];

export default function SignInPage() {
  return (
    <main className="grid flex-1 lg:grid-cols-2">
      <aside className="relative hidden flex-col items-center justify-center gap-8 overflow-hidden bg-night p-12 text-white lg:flex">
        <div className="pointer-events-none absolute inset-0 bg-[repeating-radial-gradient(circle_at_110%_-10%,transparent_0_44px,rgba(198,242,78,0.07)_44px_45px)]" />
        <Art name="climb" preload sizes="440px" className="relative h-[26rem] w-full max-w-md" />
        <div className="relative max-w-md">
          <p className="text-3xl font-extrabold leading-tight">Your next job starts with tonight&apos;s hour.</p>
          <ul className="mt-5 flex flex-col gap-3 text-white/85">
            {POINTS.map((p) => (
              <li key={p.text} className="flex items-center gap-3">
                <span className="flex h-9 w-9 shrink-0 items-center justify-center rounded-xl bg-white/10 text-[#c6f24e]"><Icon name={p.icon} /></span>{p.text}
              </li>
            ))}
          </ul>
        </div>
      </aside>
      <div className="flex flex-col items-center justify-center gap-6 px-6 py-12">
        <div className="flex w-full max-w-sm items-center justify-between gap-3">
          <Link href="/" aria-label="SwitchOS home"><Wordmark size={40} /></Link>
          <ThemeSwitch />
        </div>
        <Art name="climb" decorative className="h-40 w-40 lg:hidden" />
        <div className="relative w-full max-w-sm overflow-hidden rounded-3xl bg-surface p-8 ring-1 ring-line">
          <div className="absolute inset-x-0 top-0 h-1.5 bg-accent" />
          <Suspense fallback={<div className="skeleton h-96 rounded-2xl" />}>
            <SignInForm />
          </Suspense>
        </div>
        <p className="text-center text-xs text-ink-3">3-day free trial · no card needed · data stored in India</p>
      </div>
    </main>
  );
}
