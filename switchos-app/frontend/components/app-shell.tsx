"use client";

import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import { useEffect, useState, type ReactNode } from "react";
import { api, logout } from "@/lib/api/client";
import type { SubscriptionState } from "@/lib/types";
import { useSession } from "@/lib/use-session";
import { Wordmark } from "./brand";
import { Icon } from "./icons";
import { TONE_HEX, type Tone } from "./ui";

type NavItem = { href: string; label: string; icon: string; tone: Tone; match?: string[] };

const GROUPS: { title: string; items: NavItem[] }[] = [
  {
    title: "Study",
    items: [
      { href: "/today", label: "Today", icon: "today", tone: "violet", match: ["/checkpoint"] },
      { href: "/plan", label: "My plan", icon: "plan", tone: "sky", match: ["/topics"] },
      { href: "/journey", label: "Journey", icon: "journey", tone: "mint" },
    ],
  },
  {
    title: "Practice",
    items: [
      { href: "/tracker", label: "Tracker", icon: "tracker", tone: "mint" },
      { href: "/interviews", label: "Interviews", icon: "building", tone: "pink" },
      { href: "/notes", label: "Notes", icon: "notes", tone: "gold" },
      { href: "/search", label: "Search", icon: "search", tone: "sky" },
    ],
  },
  {
    title: "Progress",
    items: [
      { href: "/report", label: "Skill report", icon: "report", tone: "flame" },
      { href: "/resources", label: "Resources", icon: "resources", tone: "mint" },
    ],
  },
  {
    title: "Account",
    items: [
      { href: "/billing", label: "Billing", icon: "billing", tone: "gold" },
      { href: "/invite", label: "Invite", icon: "invite", tone: "pink" },
      { href: "/settings", label: "Settings", icon: "settings", tone: "violet" },
    ],
  },
];

const ADMIN: NavItem = { href: "/admin", label: "Admin", icon: "admin", tone: "flame" };
const TABS = ["/today", "/plan", "/tracker", "/notes", "/report"];

function isActive(item: NavItem, path: string) {
  return [item.href, ...(item.match ?? [])].some((p) => path === p || path.startsWith(`${p}/`));
}

function NavLink({ item, path, onNavigate }: { item: NavItem; path: string; onNavigate?: () => void }) {
  const active = isActive(item, path);
  const [a, b] = TONE_HEX[item.tone];
  return (
    <Link href={item.href} onClick={onNavigate} aria-current={active ? "page" : undefined}
      className={`group flex items-center gap-3 rounded-xl px-2.5 py-2 text-sm transition ${active ? "bg-violet/[0.08] font-semibold text-ink ring-1 ring-violet/15" : "font-medium text-ink-2 hover:bg-surface-2 hover:text-ink"}`}>
      <span className="flex h-8 w-8 shrink-0 items-center justify-center rounded-lg transition"
        style={active ? { backgroundImage: `linear-gradient(135deg, ${a}, ${b})`, color: "#ffffff" } : { background: `${a}16`, color: a }}>
        <Icon name={item.icon} className="h-[18px] w-[18px]" />
      </span>
      {item.label}
      {active && <span className="ml-auto h-1.5 w-1.5 rounded-full" style={{ background: a }} />}
    </Link>
  );
}

function Logo() {
  return (
    <Link href="/today" aria-label="SwitchOS, go to today"><Wordmark /></Link>
  );
}

export function AppShell({ children }: { children: ReactNode }) {
  const user = useSession();
  const path = usePathname();
  const router = useRouter();
  const groups = user?.admin ? [...GROUPS, { title: "Team", items: [ADMIN] }] : GROUPS;
  const all = groups.flatMap((g) => g.items);
  const current = all.find((i) => isActive(i, path));
  const [billing, setBilling] = useState<SubscriptionState | null>(null);
  const [trialDaysLeft, setTrialDaysLeft] = useState<number | null>(null);
  const [menuOpen, setMenuOpen] = useState(false);

  useEffect(() => {
    if (!user) return;
    api.GET("/api/v1/billing").then(({ data }) => {
      if (!data) return;
      setBilling(data);
      setTrialDaysLeft(data.status === "trialing" && data.trialEndsAt
        ? Math.max(0, Math.ceil((new Date(data.trialEndsAt).getTime() - Date.now()) / 86400000)) : null);
    });
  }, [user, path]);

  useEffect(() => {
    if (!menuOpen) return;
    const onKey = (e: KeyboardEvent) => e.key === "Escape" && setMenuOpen(false);
    window.addEventListener("keydown", onKey);
    document.body.style.overflow = "hidden";
    return () => {
      window.removeEventListener("keydown", onKey);
      document.body.style.overflow = "";
    };
  }, [menuOpen]);

  async function signOut() {
    await logout();
    router.replace("/sign-in");
  }

  const initial = (user?.name || user?.email || "?").trim().charAt(0).toUpperCase();

  const sidebar = (onNavigate?: () => void) => (
    <div className="flex h-full flex-col gap-6">
      <nav aria-label="Main" className="flex flex-col gap-5">
        {groups.map((g) => (
          <div key={g.title} className="flex flex-col gap-1">
            <p className="px-2.5 text-[11px] font-semibold uppercase tracking-[0.14em] text-ink-3">{g.title}</p>
            {g.items.map((item) => <NavLink key={item.href} item={item} path={path} onNavigate={onNavigate} />)}
          </div>
        ))}
      </nav>
      <div className="mt-auto flex flex-col gap-3">
        {billing?.hasAccess && trialDaysLeft !== null && (
          <Link href="/billing" onClick={onNavigate}
            className="relative overflow-hidden rounded-2xl bg-gradient-to-br from-violet to-cobalt p-4 text-white shadow-md shadow-violet/20 transition hover:brightness-105">
            <p className="text-xs font-semibold uppercase tracking-wide text-white/80">Free trial</p>
            <p className="mt-1 text-lg font-bold">{trialDaysLeft === 0 ? "Ends today" : `${trialDaysLeft} day${trialDaysLeft === 1 ? "" : "s"} left`}</p>
            <p className="mt-1 text-xs text-white/85">Lock the ₹199/month founding price →</p>
          </Link>
        )}
        {user && (
          <div className="flex items-center gap-3 rounded-2xl bg-surface-2 p-3 ring-1 ring-line">
            <span className="flex h-9 w-9 shrink-0 items-center justify-center rounded-full bg-gradient-to-br from-violet to-cobalt font-bold text-white">{initial}</span>
            <div className="min-w-0 flex-1">
              <p className="truncate text-sm font-semibold text-ink">{user.name || "You"}</p>
              <p className="truncate text-xs text-ink-3">{user.email}</p>
            </div>
            <button onClick={signOut} aria-label="Sign out" title="Sign out" className="rounded-lg p-1.5 text-ink-3 transition hover:bg-ink/5 hover:text-ink">
              <Icon name="logout" className="h-4 w-4" />
            </button>
          </div>
        )}
      </div>
    </div>
  );

  return (
    <div data-accent={current?.tone ?? "violet"} className="flex min-h-full flex-1">
      <a href="#main" className="sr-only focus:not-sr-only focus:fixed focus:left-4 focus:top-4 focus:z-50 focus:rounded-lg focus:bg-surface focus:px-3 focus:py-2 focus:text-ink focus:shadow-lg focus:ring-1 focus:ring-line">Skip to content</a>

      <aside className="sticky top-0 hidden h-screen w-64 shrink-0 flex-col gap-6 overflow-y-auto border-r border-line bg-surface/95 px-4 py-5 backdrop-blur-xl lg:flex">
        <div className="px-1"><Logo /></div>
        {sidebar()}
      </aside>

      <div className="flex min-w-0 flex-1 flex-col">
        <header className="sticky top-0 z-30 flex items-center justify-between border-b border-line bg-surface/90 px-4 py-3 backdrop-blur-xl lg:hidden">
          <Logo />
          <div className="flex items-center gap-2">
            {current && <span className="text-sm font-medium text-ink-2">{current.label}</span>}
            <button onClick={() => setMenuOpen(true)} aria-label="Open menu" aria-expanded={menuOpen}
              className="rounded-xl p-2 text-ink ring-1 ring-line transition hover:bg-surface-2">
              <Icon name="menu" />
            </button>
          </div>
        </header>

        {menuOpen && (
          <div className="fixed inset-0 z-40 lg:hidden" role="dialog" aria-modal="true" aria-label="Menu">
            <button className="absolute inset-0 bg-ink/40 backdrop-blur-sm" aria-label="Close menu" onClick={() => setMenuOpen(false)} />
            <div className="absolute inset-y-0 left-0 flex w-[82%] max-w-xs flex-col gap-6 overflow-y-auto bg-surface px-4 py-5 shadow-2xl ring-1 ring-line">
              <div className="flex items-center justify-between px-1">
                <Logo />
                <button onClick={() => setMenuOpen(false)} aria-label="Close menu" className="rounded-lg p-1.5 text-ink-2 hover:bg-surface-2">
                  <Icon name="close" />
                </button>
              </div>
              {sidebar(() => setMenuOpen(false))}
            </div>
          </div>
        )}

        {billing && !billing.hasAccess && (
          <div className="border-b border-flame/20 bg-flame/10 px-4 py-2.5 text-center text-sm text-ink">
            Your {billing.status === "trialing" ? "free trial has ended" : "subscription isn't active"}. Your plan and progress are saved.{" "}
            <Link href="/billing" className="font-semibold text-flame underline">Subscribe for ₹199/month</Link>
          </div>
        )}

        <main id="main" className="app-main mx-auto w-full max-w-6xl flex-1 px-4 pb-28 pt-6 sm:px-6 lg:px-10 lg:pb-12 lg:pt-10">{children}</main>

        <nav aria-label="Quick" className="fixed inset-x-0 bottom-0 z-30 grid grid-cols-5 border-t border-line bg-surface/95 px-1 pb-[max(0.5rem,env(safe-area-inset-bottom))] pt-1.5 backdrop-blur-xl lg:hidden">
          {TABS.map((href) => {
            const item = all.find((i) => i.href === href)!;
            const active = isActive(item, path);
            const [a] = TONE_HEX[item.tone];
            return (
              <Link key={href} href={href} aria-current={active ? "page" : undefined}
                className="flex flex-col items-center gap-0.5 rounded-xl py-1 text-[11px] font-medium transition"
                style={{ color: active ? a : "#64748b" }}>
                <span className={`flex h-8 w-12 items-center justify-center rounded-full transition ${active ? "" : "bg-transparent"}`}
                  style={active ? { background: `${a}1a` } : undefined}>
                  <Icon name={item.icon} className="h-5 w-5" />
                </span>
                {item.label === "Skill report" ? "Report" : item.label}
              </Link>
            );
          })}
        </nav>
      </div>
    </div>
  );
}
