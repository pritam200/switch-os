import Link from "next/link";
import { LandingExtras } from "@/components/landing-extras";

const STEPS = [
  { icon: "🎯", title: "Tell us the job", text: "Your role, years, the kind of company you want and the hours you really have." },
  { icon: "🧭", title: "Get your roadmap", text: "Every topic ordered and explained. Nothing you already know." },
  { icon: "🔥", title: "Show up tonight", text: "A short plan each night, with revision built in, streaks and XP." },
];

export default function Home() {
  return (
    <main className="flex flex-1 flex-col">
      <header className="mx-auto flex w-full max-w-5xl items-center justify-between px-6 pt-6">
        <span className="text-lg font-extrabold">SwitchOS</span>
        <Link href="/sign-in" className="rounded-lg px-4 py-2 text-sm font-semibold ring-1 ring-white/20 hover:bg-white/10">
          Sign in
        </Link>
      </header>
      <section className="relative overflow-hidden px-6 pb-20 pt-16 text-center">
        <div className="pointer-events-none absolute left-1/2 top-0 h-[480px] w-[900px] -translate-x-1/2 rounded-full bg-violet/25 blur-3xl" />
        <div className="relative mx-auto flex max-w-3xl flex-col items-center gap-7">
          <span className="rounded-full bg-night-2 px-4 py-1 text-sm text-gold ring-1 ring-gold/30">Founding price ₹199/month, locked for 12 months</span>
          <h1 className="text-4xl font-extrabold leading-tight sm:text-6xl">
            Know exactly what to study <span className="bg-gradient-to-r from-violet to-mint bg-clip-text text-transparent">tonight</span> to land the switch.
          </h1>
          <p className="max-w-xl text-lg text-white/70">
            A personal roadmap built from your role, your hours and the kind of company you are aiming for, with every step explained. Done in 16 weeks or less.
          </p>
          <div className="flex flex-wrap justify-center gap-3">
            <Link href="/sign-in" className="rounded-xl bg-violet px-6 py-3 text-lg font-semibold shadow-lg shadow-violet/30 hover:bg-violet/90">
              Start your 3-day free trial
            </Link>
          </div>
          <p className="text-sm text-white/50">
            No card needed for the trial. Already a member? <Link href="/sign-in" className="text-white underline">Sign in</Link>
          </p>
        </div>
      </section>
      <section className="mx-auto grid w-full max-w-5xl gap-4 px-6 pb-16 sm:grid-cols-3">
        {STEPS.map((s) => (
          <div key={s.title} className="rounded-2xl bg-night-2 p-6 ring-1 ring-white/5">
            <p className="text-3xl">{s.icon}</p>
            <p className="mt-3 text-lg font-bold">{s.title}</p>
            <p className="mt-1 text-white/60">{s.text}</p>
          </div>
        ))}
      </section>
      <LandingExtras />
      <footer className="border-t border-white/5 px-6 py-8 text-center text-sm text-white/40">
        SwitchOS · Data stored in India · We link to the best free and paid resources; we never copy them.
      </footer>
    </main>
  );
}
