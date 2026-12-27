"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import type { ReactNode } from "react";
import { useSession } from "@/lib/use-session";

const NAV = [
  { href: "/today", label: "Today" },
  { href: "/plan", label: "My plan" },
  { href: "/tracker", label: "Tracker" },
  { href: "/journey", label: "Journey" },
  { href: "/report", label: "Skill report" },
  { href: "/sprint", label: "Sprint" },
  { href: "/invite", label: "Invite" },
  { href: "/settings", label: "Settings" },
];

export function AppShell({ children }: { children: ReactNode }) {
  const user = useSession();
  const path = usePathname();
  const items = user?.admin ? [...NAV, { href: "/admin", label: "Admin" }] : NAV;
  return (
    <div className="flex min-h-full flex-1 flex-col">
      <header className="sticky top-0 z-10 border-b border-white/5 bg-night/85 backdrop-blur">
        <div className="mx-auto flex max-w-5xl items-center gap-6 overflow-x-auto px-4 py-3">
          <Link href="/today" className="shrink-0 text-lg font-extrabold tracking-tight">
            Switch<span className="text-violet">OS</span>
          </Link>
          <nav className="flex gap-1 text-sm">
            {items.map((n) => (
              <Link key={n.href} href={n.href}
                className={`shrink-0 rounded-lg px-3 py-1.5 transition ${path.startsWith(n.href) ? "bg-violet/20 text-white" : "text-white/60 hover:text-white"}`}>
                {n.label}
              </Link>
            ))}
          </nav>
        </div>
      </header>
      <main className="mx-auto w-full max-w-5xl flex-1 px-4 py-8">{children}</main>
    </div>
  );
}
