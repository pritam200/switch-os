"use client";

import { useRouter } from "next/navigation";
import { useEffect, useState } from "react";
import { api, type SessionUser } from "./api/client";

export function useSession(): SessionUser | null {
  const router = useRouter();
  const [user, setUser] = useState<SessionUser | null>(null);
  useEffect(() => {
    let cancelled = false;
    api.GET("/api/v1/me").then(({ data, response }) => {
      if (cancelled) return;
      if (response.status === 401) router.replace(`/sign-in?next=${encodeURIComponent(window.location.pathname)}`);
      else if (data) setUser(data);
    });
    return () => {
      cancelled = true;
    };
  }, [router]);
  return user;
}

export function problemMessage(error: unknown, fallback = "Something went wrong. Try again."): string {
  if (error && typeof error === "object" && "detail" in error && typeof (error as { detail: unknown }).detail === "string") {
    return (error as { detail: string }).detail;
  }
  return fallback;
}

export function useLoad(load: () => Promise<unknown>): void {
  useEffect(() => {
    load();
  }, [load]);
}
