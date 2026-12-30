import Link from "next/link";
import { Art, Wordmark } from "@/components/brand";
import { Icon } from "@/components/icons";
import { LandingExtras } from "@/components/landing-extras";
import { ThemeSwitch } from "@/components/ui";

const ROLES = [
  { name: "Java Backend", icon: "server", coral: true },
  { name: "Frontend (React)", icon: "layout", coral: false },
  { name: "DevOps / SRE", icon: "cloud", coral: false },
  { name: "SDET / Automation", icon: "bug", coral: true },
  { name: "Fresher SDE", icon: "course", coral: false },
];

const STEPS = [
  { icon: "target", coral: true, title: "Tell us the job", text: "Your role, years, the kind of company you want and the hours you really have." },
  { icon: "journey", coral: false, title: "Get your roadmap", text: "Every topic ordered and explained, sized to finish in 16 weeks or less. Nothing you already know." },
  { icon: "flame", coral: true, title: "Show up tonight", text: "A short plan each night with practice and revision built in. Streaks and XP keep you going." },
];

const FEATURES = [
  { icon: "today", coral: false, title: "Today's plan", text: "Exactly what to study tonight, in the time you have. Missed a day? Re-plan in one click." },
  { icon: "plan", coral: false, title: "Your full plan", text: "Every week and topic in one view, with the reason each topic is there." },
  { icon: "tracker", coral: false, title: "Question-wise tracking", text: "Mark each question Solved, Revise or Tried. Solved ones come back on day 3, 7, 21 and 45." },
  { icon: "building", coral: true, title: "Interviews, tracked", text: "Every application and interview round in one place, so nothing slips while you prepare." },
  { icon: "notes", coral: true, title: "Your notes, in one place", text: "Write answers as you practise. Read them all before the interview." },
  { icon: "report", coral: true, title: "Live skill report", text: "Readiness built from what you've actually done, not how you rated yourself." },
  { icon: "journey", coral: false, title: "Your journey", text: "See how far you have come, week by week, from day one to offer letter." },
  { icon: "resources", coral: false, title: "The best free resources", text: "Hand-picked docs, videos and practice from several providers per topic. Linked, never copied." },
];

const FAQ = [
  { q: "Is the trial really free?", a: "Yes. 3 days with every feature and no card. Your plan and progress stay saved if you subscribe later." },
  { q: "What does the founding price include?", a: "Everything, for ₹199/month, locked for 12 months. Cancel any time from Billing; you keep access until the end of the period you paid for." },
  { q: "How long does the plan take?", a: "At most 16 weeks. If your must-cover topics don't fit your hours, the plan tells you what it moved to optional and how many hours a week would cover everything." },
  { q: "Where is my data stored?", a: "In India. You can download all of it or delete your account from Settings at any time." },
];

function Preview() {
  const tiles = [
    { label: "minutes today", value: "45/90", icon: "clock", coral: false },
    { label: "day streak", value: "12", icon: "flame", coral: true },
    { label: "XP earned", value: "1,240", icon: "star", coral: true },
    { label: "questions solved", value: "86", icon: "check", coral: false },
  ];
  const tasks = [
    { tag: "Learn", coral: false, title: "Collections internals: HashMap, ConcurrentHashMap", meta: "Evening · 45 min · +20 XP" },
    { tag: "Practice", coral: false, title: "Sliding window: 4 problems", meta: "Evening · 30 min · +15 XP" },
    { tag: "Revise", coral: true, title: "Spring transactions: 3 questions due", meta: "Morning · 15 min · +5 XP" },
  ];
  return (
    <div className="relative mx-auto w-full min-w-0 max-w-4xl" aria-hidden="true">
      <div className="relative rounded-3xl bg-surface p-4 ring-1 ring-line sm:p-6">
        <div className="mb-4 flex items-center gap-1.5">
          <span className="h-2.5 w-2.5 rounded-full bg-coral" /><span className="h-2.5 w-2.5 rounded-full bg-ink-3" /><span className="h-2.5 w-2.5 rounded-full bg-accent" />
          <span className="ml-3 text-xs font-medium text-ink-3">Example: today&apos;s plan</span>
        </div>
        <div className="grid grid-cols-2 gap-3 sm:grid-cols-4">
          {tiles.map((t) => (
            <div key={t.label} className="rounded-2xl bg-surface-2/80 p-3 text-left ring-1 ring-line">
              <span className={`flex h-8 w-8 items-center justify-center rounded-lg ${t.coral ? "bg-coral-soft text-coral-strong" : "bg-accent-soft text-accent-strong"}`}>
                <Icon name={t.icon} className="h-4 w-4" />
              </span>
              <p className="mt-2 text-xl font-extrabold text-ink">{t.value}</p>
              <p className="text-[11px] text-ink-3">{t.label}</p>
            </div>
          ))}
        </div>
        <div className="mt-3 flex flex-col gap-2">
          {tasks.map((t) => (
            <div key={t.title} className="flex items-center gap-3 rounded-2xl bg-surface-2/70 p-3 text-left ring-1 ring-line" style={{ borderLeft: `3px solid ${t.coral ? "var(--coral)" : "var(--accent)"}` }}>
              <span className={`rounded-full px-2.5 py-0.5 text-[11px] font-semibold ${t.coral ? "bg-coral-soft text-coral-strong" : "bg-accent-soft text-accent-strong"}`}>{t.tag}</span>
              <div className="min-w-0">
                <p className="truncate text-sm font-semibold text-ink">{t.title}</p>
                <p className="text-[11px] text-ink-3">{t.meta}</p>
              </div>
            </div>
          ))}
        </div>
      </div>
    </div>
  );
}

export default function Home() {
  return (
    <main className="flex flex-1 flex-col overflow-x-clip">
      <header className="sticky top-0 z-20 border-b border-line bg-surface/90 backdrop-blur-xl">
        <div className="mx-auto flex w-full max-w-6xl items-center justify-between gap-3 px-6 py-3">
          <Wordmark />
          <nav className="flex items-center gap-2 text-sm">
            <a href="#features" className="hidden rounded-lg px-3 py-2 font-medium text-ink-2 hover:text-ink lg:block">Features</a>
            <a href="#pricing" className="hidden rounded-lg px-3 py-2 font-medium text-ink-2 hover:text-ink lg:block">Pricing</a>
            <a href="#faq" className="hidden rounded-lg px-3 py-2 font-medium text-ink-2 hover:text-ink lg:block">FAQ</a>
            <ThemeSwitch className="hidden md:inline-flex" />
            <Link href="/sign-in" className="rounded-xl bg-surface px-4 py-2 font-semibold text-ink ring-1 ring-line transition hover:bg-surface-2">Sign in</Link>
          </nav>
        </div>
      </header>

      <section className="relative overflow-hidden px-6 pb-16 pt-10 sm:pt-14">
        <div className="relative mx-auto grid w-full max-w-6xl items-center gap-8 lg:grid-cols-[1.05fr_1fr]">
          <div className="flex flex-col items-center gap-6 text-center lg:items-start lg:text-left">
            <span className="flex items-center gap-2 rounded-full bg-coral-soft px-4 py-1.5 text-sm font-semibold text-coral-strong ring-1 ring-coral/30">
              <Icon name="lock" className="h-4 w-4 shrink-0" /> Founding price ₹199/month, locked for 12 months
            </span>
            <h1 className="text-4xl font-extrabold leading-[1.06] tracking-tight text-ink sm:text-6xl">
              Know exactly what to study{" "}
              <span className="text-accent-strong underline decoration-coral decoration-4 underline-offset-8">tonight</span>{" "}
              to land the switch.
            </h1>
            <p className="max-w-xl text-lg text-ink-2">
              A personal roadmap built from your role, your hours and the kind of company you are aiming for, with every step explained. Done in 16 weeks or less.
            </p>
            <div className="flex flex-wrap justify-center gap-3">
              <Link href="/sign-in?mode=signup" className="flex items-center gap-2 rounded-xl bg-accent px-6 py-3.5 text-lg font-semibold text-accent-ink transition hover:brightness-105 active:translate-y-px">
                Start your 3-day free trial <Icon name="arrow" />
              </Link>
              <a href="#how" className="rounded-xl bg-surface px-6 py-3.5 text-lg font-semibold text-ink ring-1 ring-line transition hover:bg-surface-2">See how it works</a>
            </div>
            <p className="text-sm text-ink-3">No card needed. Already a member? <Link href="/sign-in" className="font-medium text-accent-strong underline">Sign in</Link></p>
            <ThemeSwitch className="md:hidden" />
          </div>
          <Art name="climb" preload sizes="(min-width: 1024px) 560px, 90vw" className="mx-auto aspect-[10/11] w-full max-w-[22rem] sm:max-w-md lg:max-w-none" />
        </div>
      </section>

      <section aria-labelledby="roles" className="mx-auto w-full max-w-6xl px-6 pb-20">
        <h2 id="roles" className="text-center text-sm font-semibold uppercase tracking-[0.14em] text-ink-3">Pick your track</h2>
        <ul className="mt-5 flex flex-wrap justify-center gap-3">
          {ROLES.map((r) => (
            <li key={r.name} className="card-glow flex w-[calc(50%-0.375rem)] flex-col items-center gap-3 rounded-3xl bg-surface p-5 text-center font-semibold text-ink ring-1 ring-line sm:w-[calc(33.33%-0.5rem)] lg:w-[calc(20%-0.6rem)]">
              <span className={`flex h-14 w-14 items-center justify-center rounded-2xl ${r.coral ? "bg-coral-soft text-coral-strong" : "bg-accent-soft text-accent-strong"}`}>
                <Icon name={r.icon} className="h-7 w-7" />
              </span>
              {r.name}
            </li>
          ))}
        </ul>
      </section>

      <section id="how" className="scroll-mt-14 border-y border-line bg-surface/60 px-6 py-20 text-ink">
        <div className="mx-auto w-full max-w-6xl">
          <h2 className="mx-auto max-w-2xl text-balance text-center text-3xl font-extrabold sm:text-4xl">Three steps to a plan you&apos;ll actually follow</h2>
          <div className="mt-10 grid gap-4 sm:grid-cols-3">
            {STEPS.map((s, i) => (
              <div key={s.title} className="card-glow rounded-3xl bg-surface p-6 ring-1 ring-line">
                <div className="flex items-center justify-between">
                  <span className={`flex h-14 w-14 items-center justify-center rounded-2xl ${s.coral ? "bg-coral-soft text-coral-strong" : "bg-accent-soft text-accent-strong"}`}>
                    <Icon name={s.icon} className="h-7 w-7" />
                  </span>
                  <span className="text-5xl font-extrabold text-ink/10" aria-hidden="true">{i + 1}</span>
                </div>
                <h3 className="mt-5 text-xl font-bold text-ink">{s.title}</h3>
                <p className="mt-1 text-ink-2">{s.text}</p>
              </div>
            ))}
          </div>
        </div>
      </section>

      <section className="mx-auto grid w-full max-w-6xl items-center gap-10 px-6 py-20 lg:grid-cols-[0.8fr_1.2fr]">
        <div className="flex min-w-0 flex-col gap-4">
          <Art name="study" sizes="(min-width: 1024px) 420px, 90vw" className="aspect-square w-full max-w-sm self-center lg:self-start" />
          <h2 className="text-3xl font-extrabold text-ink">Sit down. Open today. Start.</h2>
          <p className="text-ink-2">No deciding what comes next after a long day at work. Your tasks are ready, sized to the time you have.</p>
        </div>
        <Preview />
      </section>

      <section id="features" className="mx-auto w-full max-w-6xl scroll-mt-20 px-6 pb-20">
        <p className="text-center text-sm font-bold uppercase tracking-[0.14em] text-accent-strong">Everything in one place</p>
        <h2 className="mt-2 text-center text-3xl font-extrabold text-ink">Built for people switching jobs while working full time</h2>
        <div className="mt-8 grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
          {FEATURES.map((f) => (
            <div key={f.title} className="card-glow relative overflow-hidden rounded-3xl bg-surface p-6 ring-1 ring-line">
              <span className={`flex h-14 w-14 items-center justify-center rounded-2xl ${f.coral ? "bg-coral-soft text-coral-strong" : "bg-accent-soft text-accent-strong"}`}>
                <Icon name={f.icon} className="h-7 w-7" />
              </span>
              <h3 className="mt-4 text-lg font-bold text-ink">{f.title}</h3>
              <p className="mt-1 text-ink-2">{f.text}</p>
            </div>
          ))}
        </div>
      </section>

      <section id="pricing" className="mx-auto w-full max-w-6xl scroll-mt-20 px-6 pb-20">
        <div className="relative overflow-hidden rounded-[2rem] bg-night p-8 text-white ring-1 ring-line sm:p-12">
          <div className="pointer-events-none absolute inset-0 bg-[repeating-radial-gradient(circle_at_108%_-12%,transparent_0_44px,rgba(198,242,78,0.08)_44px_45px)]" />
          <div className="relative grid items-center gap-8 lg:grid-cols-2">
            <div>
              <p className="text-sm font-bold uppercase tracking-[0.14em] text-[#c6f24e]">Founding members</p>
              <h2 className="mt-2 text-3xl font-extrabold sm:text-4xl">One plan. Everything included.</h2>
              <p className="mt-3 text-white/85">Lock the founding price for 12 months. Cancel any time from Billing.</p>
              <Art name="celebrate" decorative sizes="320px" className="mx-auto mt-4 aspect-square w-full max-w-xs" />
            </div>
            <div className="rounded-3xl bg-surface p-6 text-ink ring-1 ring-line sm:p-8">
              <p className="text-5xl font-extrabold text-ink">₹199<span className="text-lg font-medium text-ink-3">/month</span></p>
              <p className="mt-1 text-sm text-ink-3">or ₹1,999 a year</p>
              <ul className="mt-5 flex flex-col gap-2 text-sm text-ink-2">
                {["Personal plan, done in 16 weeks or less", "Daily tasks with revision built in", "Question-wise tracking, notes and interviews", "Live skill report you can share", "3-day free trial, no card"].map((x) => (
                  <li key={x} className="flex items-center gap-2"><span className="text-accent-strong"><Icon name="check" className="h-4 w-4" /></span>{x}</li>
                ))}
              </ul>
              <Link href="/sign-in?mode=signup" className="mt-6 block rounded-xl bg-accent px-5 py-3 text-center font-semibold text-accent-ink transition hover:brightness-105">
                Start free trial
              </Link>
            </div>
          </div>
        </div>
      </section>

      <section id="faq" className="mx-auto w-full max-w-3xl scroll-mt-20 px-6 pb-16">
        <h2 className="text-center text-3xl font-extrabold text-ink">Questions</h2>
        <div className="mt-6 flex flex-col gap-3">
          {FAQ.map((f) => (
            <details key={f.q} className="card-glow group rounded-2xl bg-surface p-5 ring-1 ring-line open:ring-accent-strong">
              <summary className="flex cursor-pointer list-none items-center justify-between gap-4 font-semibold text-ink">
                {f.q}
                <Icon name="chevron" className="h-5 w-5 shrink-0 text-accent-strong transition group-open:rotate-90" />
              </summary>
              <p className="mt-3 text-ink-2">{f.a}</p>
            </details>
          ))}
        </div>
      </section>

      <LandingExtras />

      <footer className="border-t border-line bg-surface/60 px-6 py-8">
        <div className="mx-auto flex max-w-6xl flex-col items-center justify-between gap-3 text-sm text-ink-3 sm:flex-row">
          <Wordmark />
          <p>Data stored in India · We link to the best free and paid resources; we never copy them.</p>
        </div>
      </footer>
    </main>
  );
}
