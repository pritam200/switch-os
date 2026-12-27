import Link from "next/link";
import { Suspense } from "react";
import { Art, Wordmark } from "@/components/brand";
import { Icon } from "@/components/icons";
import { SignInForm } from "./sign-in-form";

const POINTS = [
  { icon: "today", text: "A short plan for tonight, sized to your time" },
  { icon: "revise", text: "Revision comes back before you forget" },
  { icon: "flame", text: "Streaks, XP and badges for real progress" },
];

export default function SignInPage() {
  return (
    <main className="grid flex-1 lg:grid-cols-2">
      <aside className="relative hidden flex-col items-center justify-center gap-8 overflow-hidden bg-gradient-to-br from-violet via-cobalt to-[#1d4ed8] p-12 text-white lg:flex">
        <div className="pointer-events-none absolute -right-24 -top-24 h-80 w-80 rounded-full bg-white/15 blur-3xl" />
        <div className="pointer-events-none absolute -bottom-24 -left-24 h-80 w-80 rounded-full bg-sky/25 blur-3xl" />
        <Art name="climb" preload sizes="440px" className="float relative h-[26rem] w-full max-w-md" />
        <div className="relative max-w-md">
          <p className="text-3xl font-extrabold leading-tight">Your next job starts with tonight&apos;s hour.</p>
          <ul className="mt-5 flex flex-col gap-3 text-white/90">
            {POINTS.map((p) => (
              <li key={p.text} className="flex items-center gap-3">
                <span className="flex h-9 w-9 shrink-0 items-center justify-center rounded-xl bg-white/15"><Icon name={p.icon} /></span>{p.text}
              </li>
            ))}
          </ul>
        </div>
      </aside>
      <div className="flex flex-col items-center justify-center gap-6 px-6 py-12">
        <Link href="/" aria-label="SwitchOS home"><Wordmark size={40} /></Link>
        <Art name="climb" decorative className="h-40 w-40 lg:hidden" />
        <div className="relative w-full max-w-sm">
          <div className="absolute -inset-3 rounded-[2rem] bg-gradient-to-r from-violet/15 via-sky/15 to-mint/15 blur-2xl" />
          <div className="relative overflow-hidden rounded-3xl bg-surface p-8 shadow-xl shadow-ink/10 ring-1 ring-line">
            <div className="absolute inset-x-0 top-0 h-1 bg-gradient-to-r from-violet via-cobalt to-sky" />
            <Suspense fallback={<div className="skeleton h-96 rounded-2xl" />}>
              <SignInForm />
            </Suspense>
          </div>
        </div>
        <p className="text-center text-xs text-ink-3">3-day free trial · no card needed · data stored in India</p>
      </div>
    </main>
  );
}
