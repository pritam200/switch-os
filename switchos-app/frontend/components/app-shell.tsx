"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { useEffect, useState, type ReactNode } from "react";
import { api } from "@/lib/api/client";
import type { SubscriptionState } from "@/lib/types";
import { useSession } from "@/lib/use-session";

const NAV = [
  { href: "/today", label: "Today" },
  { href: "/plan", label: "My plan" },
  { href: "/tracker", label: "Tracker" },
  { href: "/notes", label: "Notes" },
  { href: "/search", label: "Search" },
  { href: "/journey", label: "Journey" },
  { href: "/report", label: "Skill report" },
  { href: "/resources", label: "Resources" },
  { href: "/billing", label: "Billing" },
  { href: "/invite", label: "Invite" },
  { href: "/settings", label: "Settings" },
];

export function AppShell({ children }: { children: ReactNode }) {
  const user = useSession();
  const path = usePathname();
  const items = user?.admin ? [...NAV, { href: "/admin", label: "Admin" }] : NAV;
  const [billing, setBilling] = useState<SubscriptionState | null>(null);
  const [trialDaysLeft, setTrialDaysLeft] = useState<number | null>(null);
  useEffect(() => {
    if (!user) return;
    api.GET("/api/v1/billing").then(({ data }) => {
      if (!data) return;
      setBilling(data);
      setTrialDaysLeft(data.status === "trialing" && data.trialEndsAt
        ? Math.max(0, Math.ceil((new Date(data.trialEndsAt).getTime() - Date.now()) / 86400000)) : null);
    });
  }, [user, path]);
  return (
    <div className="flex min-h-full flex-1 flex-col">
      <header className="sticky top-0 z-10 border-b border-white/5 bg-night/85 backdrop-blur">
        <div className="mx-auto flex max-w-5xl flex-wrap items-center gap-x-6 gap-y-2 px-4 py-3">
          <Link href="/today" className="shrink-0 text-lg font-extrabold tracking-tight">
            Switch<span className="text-violet">OS</span>
          </Link>
          <nav aria-label="Main" className="flex flex-wrap gap-1 text-sm">
            {items.map((n) => (
              <Link key={n.href} href={n.href}
                className={`shrink-0 rounded-lg px-3 py-1.5 transition ${path.startsWith(n.href) ? "bg-violet/20 text-white" : "text-white/60 hover:text-white"}`}>
                {n.label}
              </Link>
            ))}
          </nav>
        </div>
        {billing && !billing.hasAccess && (
          <div className="bg-flame/15 px-4 py-2 text-center text-sm">
            Your {billing.status === "trialing" ? "free trial has ended" : "subscription isn't active"}. Your plan and progress are saved.{" "}
            <Link href="/billing" className="font-semibold underline">Subscribe for ₹199/month</Link>
          </div>
        )}
        {billing?.hasAccess && trialDaysLeft !== null && (
          <div className="bg-violet/15 px-4 py-1.5 text-center text-xs text-white/80">
            Free trial: {trialDaysLeft === 0 ? "ends today" : `${trialDaysLeft} day${trialDaysLeft === 1 ? "" : "s"} left`}.{" "}
            <Link href="/billing" className="underline">Lock the ₹199 founding price</Link>
          </div>
        )}
      </header>
      <main className="mx-auto w-full max-w-5xl flex-1 px-4 py-8">{children}</main>
    </div>
  );
}
