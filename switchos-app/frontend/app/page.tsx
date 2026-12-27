import Link from "next/link";
import { Art, Wordmark } from "@/components/brand";
import { Icon } from "@/components/icons";
import { LandingExtras } from "@/components/landing-extras";

const ROLES = [
  { name: "Java Backend", icon: "server", color: ["#ea580c", "#f59e0b"] },
  { name: "Frontend (React)", icon: "layout", color: ["#0284c7", "#4f46e5"] },
  { name: "DevOps / SRE", icon: "cloud", color: ["#059669", "#10b981"] },
  { name: "SDET / Automation", icon: "bug", color: ["#d97706", "#ea580c"] },
  { name: "Fresher SDE", icon: "course", color: ["#4f46e5", "#2563eb"] },
];

const STEPS = [
  { icon: "target", color: ["#ea580c", "#f59e0b"], title: "Tell us the job", text: "Your role, years, the kind of company you want and the hours you really have." },
  { icon: "journey", color: ["#4f46e5", "#2563eb"], title: "Get your roadmap", text: "Every topic ordered and explained, sized to finish in 16 weeks or less. Nothing you already know." },
  { icon: "flame", color: ["#059669", "#10b981"], title: "Show up tonight", text: "A short plan each night with practice and revision built in. Streaks and XP keep you going." },
];

const FEATURES = [
  { icon: "today", color: "#4f46e5", title: "Today's plan", text: "Exactly what to study tonight, in the time you have. Missed a day? Re-plan in one click." },
  { icon: "plan", color: "#0284c7", title: "Your full plan", text: "Every week and topic in one view, with the reason each topic is there." },
  { icon: "tracker", color: "#059669", title: "Question-wise tracking", text: "Mark each question Solved, Revise or Tried. Solved ones come back on day 3, 7, 21 and 45." },
  { icon: "notes", color: "#d97706", title: "Your notes, in one place", text: "Write answers as you practise. Read them all before the interview." },
  { icon: "report", color: "#ea580c", title: "Live skill report", text: "Readiness built from what you've actually done, not how you rated yourself." },
  { icon: "resources", color: "#0d9488", title: "The best free resources", text: "Hand-picked docs, videos and practice from several providers per topic. Linked, never copied." },
];

const FAQ = [
  { q: "Is the trial really free?", a: "Yes. 3 days with every feature and no card. Your plan and progress stay saved if you subscribe later." },
  { q: "What does the founding price include?", a: "Everything, for ₹199/month, locked for 12 months. Cancel any time from Billing; you keep access until the end of the period you paid for." },
  { q: "How long does the plan take?", a: "At most 16 weeks. If your must-cover topics don't fit your hours, the plan tells you what it moved to optional and how many hours a week would cover everything." },
  { q: "Where is my data stored?", a: "In India. You can download all of it or delete your account from Settings at any time." },
];

function Preview() {
  const tiles = [
    { label: "minutes today", value: "45/90", c: ["#4f46e5", "#2563eb"], icon: "clock" },
    { label: "day streak", value: "12", c: ["#ea580c", "#f59e0b"], icon: "flame" },
    { label: "XP earned", value: "1,240", c: ["#d97706", "#f59e0b"], icon: "star" },
    { label: "questions solved", value: "86", c: ["#059669", "#10b981"], icon: "check" },
  ];
  const tasks = [
    { tag: "Learn", c: "#4f46e5", title: "Collections internals: HashMap, ConcurrentHashMap", meta: "Evening · 45 min · +20 XP" },
    { tag: "Practice", c: "#059669", title: "Sliding window: 4 problems", meta: "Evening · 30 min · +15 XP" },
    { tag: "Revise", c: "#d97706", title: "Spring transactions: 3 questions due", meta: "Morning · 15 min · +5 XP" },
  ];
  return (
    <div className="relative mx-auto w-full min-w-0 max-w-4xl" aria-hidden="true">
      <div className="absolute -inset-4 rounded-[2rem] bg-gradient-to-r from-violet/15 via-sky/15 to-mint/15 blur-2xl" />
      <div className="relative rounded-3xl bg-surface p-4 shadow-xl shadow-ink/10 ring-1 ring-line sm:p-6">
        <div className="mb-4 flex items-center gap-1.5">
          <span className="h-2.5 w-2.5 rounded-full bg-rose-400" /><span className="h-2.5 w-2.5 rounded-full bg-amber-400" /><span className="h-2.5 w-2.5 rounded-full bg-emerald-400" />
          <span className="ml-3 text-xs font-medium text-ink-3">Example: today&apos;s plan</span>
        </div>
        <div className="grid grid-cols-2 gap-3 sm:grid-cols-4">
          {tiles.map((t) => (
            <div key={t.label} className="rounded-2xl bg-surface-2/80 p-3 text-left ring-1 ring-line/80">
              <span className="flex h-8 w-8 items-center justify-center rounded-lg text-white shadow-sm" style={{ backgroundImage: `linear-gradient(135deg, ${t.c[0]}, ${t.c[1]})` }}>
                <Icon name={t.icon} className="h-4 w-4" />
              </span>
              <p className="mt-2 text-xl font-extrabold text-ink">{t.value}</p>
              <p className="text-[11px] text-ink-3">{t.label}</p>
            </div>
          ))}
        </div>
        <div className="mt-3 flex flex-col gap-2">
          {tasks.map((t) => (
            <div key={t.title} className="flex items-center gap-3 rounded-2xl bg-surface-2/70 p-3 text-left ring-1 ring-line/80" style={{ borderLeft: `3px solid ${t.c}` }}>
              <span className="rounded-full px-2.5 py-0.5 text-[11px] font-semibold" style={{ background: `${t.c}16`, color: t.c }}>{t.tag}</span>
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
      <header className="sticky top-0 z-20 border-b border-line/80 bg-surface/85 backdrop-blur-xl">
        <div className="mx-auto flex w-full max-w-6xl items-center justify-between px-6 py-3">
          <Wordmark />
          <nav className="flex items-center gap-2 text-sm">
            <a href="#features" className="hidden rounded-lg px-3 py-2 font-medium text-ink-2 hover:text-ink sm:block">Features</a>
            <a href="#pricing" className="hidden rounded-lg px-3 py-2 font-medium text-ink-2 hover:text-ink sm:block">Pricing</a>
            <a href="#faq" className="hidden rounded-lg px-3 py-2 font-medium text-ink-2 hover:text-ink sm:block">FAQ</a>
            <Link href="/sign-in" className="rounded-xl bg-surface px-4 py-2 font-semibold text-ink ring-1 ring-line transition hover:bg-surface-2">Sign in</Link>
          </nav>
        </div>
      </header>

      <section className="relative overflow-hidden px-6 pb-16 pt-10 sm:pt-14">
        <div className="pointer-events-none absolute right-0 top-0 h-[34rem] w-[42rem] rounded-full bg-violet/[0.08] blur-3xl" />
        <div className="relative mx-auto grid w-full max-w-6xl items-center gap-8 lg:grid-cols-[1.05fr_1fr]">
          <div className="flex flex-col items-center gap-6 text-center lg:items-start lg:text-left">
            <span className="flex items-center gap-2 rounded-full bg-gold/10 px-4 py-1.5 text-sm font-semibold text-gold ring-1 ring-gold/25">
              <Icon name="lock" className="h-4 w-4 shrink-0" /> Founding price ₹199/month, locked for 12 months
            </span>
            <h1 className="text-4xl font-extrabold leading-[1.06] tracking-tight text-ink sm:text-6xl">
              Know exactly what to study{" "}
              <span className="bg-gradient-to-r from-violet via-cobalt to-sky bg-clip-text text-transparent">tonight</span>{" "}
              to land the switch.
            </h1>
            <p className="max-w-xl text-lg text-ink-2">
              A personal roadmap built from your role, your hours and the kind of company you are aiming for, with every step explained. Done in 16 weeks or less.
            </p>
            <div className="flex flex-wrap justify-center gap-3">
              <Link href="/sign-in?mode=signup" className="flex items-center gap-2 rounded-xl bg-gradient-to-r from-violet to-cobalt px-6 py-3.5 text-lg font-semibold text-white shadow-lg shadow-violet/25 transition hover:brightness-110 active:translate-y-px">
                Start your 3-day free trial <Icon name="arrow" />
              </Link>
              <a href="#how" className="rounded-xl bg-surface px-6 py-3.5 text-lg font-semibold text-ink ring-1 ring-line transition hover:bg-surface-2">See how it works</a>
            </div>
            <p className="text-sm text-ink-3">No card needed. Already a member? <Link href="/sign-in" className="font-medium text-violet underline">Sign in</Link></p>
          </div>
          <Art name="climb" preload sizes="(min-width: 1024px) 560px, 90vw" className="float mx-auto aspect-[10/11] w-full max-w-[22rem] sm:max-w-md lg:max-w-none" />
        </div>
      </section>

      <section aria-labelledby="roles" className="mx-auto w-full max-w-6xl px-6 pb-20">
        <h2 id="roles" className="text-center text-sm font-semibold uppercase tracking-[0.14em] text-ink-3">Pick your track</h2>
        <ul className="mt-5 flex flex-wrap justify-center gap-3">
          {ROLES.map((r) => (
            <li key={r.name} className="card-glow flex w-[calc(50%-0.375rem)] flex-col items-center gap-3 rounded-3xl bg-surface p-5 text-center font-semibold text-ink ring-1 ring-line sm:w-[calc(33.33%-0.5rem)] lg:w-[calc(20%-0.6rem)]">
              <span className="flex h-14 w-14 items-center justify-center rounded-2xl text-white shadow-md" style={{ backgroundImage: `linear-gradient(135deg, ${r.color[0]}, ${r.color[1]})` }}>
                <Icon name={r.icon} className="h-7 w-7" />
              </span>
              {r.name}
            </li>
          ))}
        </ul>
      </section>

      <section id="how" className="scroll-mt-14 border-y border-line/80 bg-violet/[0.04] px-6 py-20 text-ink">
        <div className="mx-auto w-full max-w-6xl">
          <h2 className="mx-auto max-w-2xl text-balance text-center text-3xl font-extrabold sm:text-4xl">Three steps to a plan you&apos;ll actually follow</h2>
          <div className="mt-10 grid gap-4 sm:grid-cols-3">
            {STEPS.map((s, i) => (
              <div key={s.title} className="card-glow rounded-3xl bg-surface p-6 ring-1 ring-line">
                <div className="flex items-center justify-between">
                  <span className="flex h-14 w-14 items-center justify-center rounded-2xl text-white shadow-md" style={{ backgroundImage: `linear-gradient(135deg, ${s.color[0]}, ${s.color[1]})` }}>
                    <Icon name={s.icon} className="h-7 w-7" />
                  </span>
                  <span className="text-5xl font-extrabold text-violet/15" aria-hidden="true">{i + 1}</span>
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
        <p className="text-center text-sm font-semibold uppercase tracking-[0.14em] text-violet">Everything in one place</p>
        <h2 className="mt-2 text-center text-3xl font-extrabold text-ink">Built for people switching jobs while working full time</h2>
        <div className="mt-8 grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
          {FEATURES.map((f) => (
            <div key={f.title} className="card-glow relative overflow-hidden rounded-3xl bg-surface p-6 ring-1 ring-line">
              <div className="pointer-events-none absolute -right-10 -top-10 h-32 w-32 rounded-full opacity-10 blur-2xl" style={{ background: f.color }} />
              <span className="flex h-14 w-14 items-center justify-center rounded-2xl text-white shadow-sm" style={{ background: f.color }}>
                <Icon name={f.icon} className="h-7 w-7" />
              </span>
              <h3 className="mt-4 text-lg font-bold text-ink">{f.title}</h3>
              <p className="mt-1 text-ink-2">{f.text}</p>
            </div>
          ))}
        </div>
      </section>

      <section id="pricing" className="mx-auto w-full max-w-6xl scroll-mt-20 px-6 pb-20">
        <div className="relative overflow-hidden rounded-[2rem] bg-gradient-to-br from-violet via-cobalt to-sky p-8 text-white shadow-xl shadow-violet/20 sm:p-12">
          <div className="pointer-events-none absolute -right-20 -top-20 h-72 w-72 rounded-full bg-white/15 blur-3xl" />
          <div className="relative grid items-center gap-8 lg:grid-cols-2">
            <div>
              <p className="text-sm font-semibold uppercase tracking-[0.14em] text-white/85">Founding members</p>
              <h2 className="mt-2 text-3xl font-extrabold sm:text-4xl">One plan. Everything included.</h2>
              <p className="mt-3 text-white/90">Lock the founding price for 12 months. Cancel any time from Billing.</p>
              <Art name="celebrate" decorative sizes="320px" className="mx-auto mt-4 aspect-square w-full max-w-xs" />
            </div>
            <div className="rounded-3xl bg-surface p-6 text-ink shadow-xl sm:p-8">
              <p className="text-5xl font-extrabold text-ink">₹199<span className="text-lg font-medium text-ink-3">/month</span></p>
              <p className="mt-1 text-sm text-ink-3">or ₹1,999 a year</p>
              <ul className="mt-5 flex flex-col gap-2 text-sm text-ink-2">
                {["Personal plan, done in 16 weeks or less", "Daily tasks with revision built in", "Question-wise tracking and notes", "Live skill report you can share", "3-day free trial, no card"].map((x) => (
                  <li key={x} className="flex items-center gap-2"><span className="text-mint"><Icon name="check" className="h-4 w-4" /></span>{x}</li>
                ))}
              </ul>
              <Link href="/sign-in?mode=signup" className="mt-6 block rounded-xl bg-gradient-to-r from-violet to-cobalt px-5 py-3 text-center font-semibold text-white shadow-md shadow-violet/25 transition hover:brightness-110">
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
            <details key={f.q} className="card-glow group rounded-2xl bg-surface p-5 ring-1 ring-line open:ring-violet/40">
              <summary className="flex cursor-pointer list-none items-center justify-between gap-4 font-semibold text-ink">
                {f.q}
                <Icon name="chevron" className="h-5 w-5 shrink-0 text-violet transition group-open:rotate-90" />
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
