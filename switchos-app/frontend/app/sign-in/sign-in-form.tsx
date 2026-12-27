"use client";

import { useRouter, useSearchParams } from "next/navigation";
import { useCallback, useEffect, useState, type FormEvent } from "react";
import { api } from "@/lib/api/client";
import { useLoad } from "@/lib/use-session";

type Step = "email" | "code";

export function SignInForm() {
  const router = useRouter();
  const params = useSearchParams();
  const [step, setStep] = useState<Step>("email");
  const [email, setEmail] = useState("");
  const [code, setCode] = useState("");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(
    params.get("error") === "google" ? "Google sign-in did not complete. Try again or use your email." : null,
  );

  const [providers, setProviders] = useState<{ email: boolean; google: boolean } | null>(null);
  useLoad(useCallback(async () => {
    const { data } = await api.GET("/api/v1/auth/providers");
    setProviders({ email: data?.email ?? true, google: data?.google ?? false });
  }, []));

  const next = (() => {
    const n = params.get("next");
    return n && /^\/[a-z0-9/_\-#.]*$/i.test(n) && !n.startsWith("//") ? n : "/today";
  })();

  useEffect(() => {
    api.GET("/api/v1/me").then(({ response }) => {
      if (response.ok) router.replace(next);
    });
  }, [router, next]);

  const [resent, setResent] = useState(false);
  async function resend() {
    setResent(false);
    const { response } = await api.POST("/api/v1/auth/email-code", { body: { email } });
    if (response.status === 202) setResent(true);
    else if (response.status === 429) setError("Too many codes requested. Wait a few minutes and try again.");
    else setError("We couldn't send a code right now. Please try again.");
  }

  useEffect(() => {
    const ref = params.get("ref");
    if (ref && /^[A-Za-z0-9]{4,16}$/.test(ref)) {
      window.localStorage.setItem("switchos_ref", ref);
      document.cookie = `switchos_ref=${ref}; path=/; max-age=${60 * 60 * 24 * 30}; samesite=lax`;
    }
  }, [params]);

  async function requestCode(e: FormEvent) {
    e.preventDefault();
    setBusy(true);
    setError(null);
    const { response } = await api.POST("/api/v1/auth/email-code", { body: { email } });
    setBusy(false);
    if (response.status === 202) {
      setStep("code");
    } else if (response.status === 429) {
      setError("Too many codes requested. Wait a few minutes and try again.");
    } else if (response.status === 400) {
      setError("That email address doesn't look right.");
    } else {
      setError("We couldn't send a code right now. Please try again.");
    }
  }

  async function verifyCode(e: FormEvent) {
    e.preventDefault();
    setBusy(true);
    setError(null);
    const ref = window.localStorage.getItem("switchos_ref") ?? undefined;
    const { response } = await api.POST("/api/v1/auth/email-code/verify", { body: { email, code, ref } });
    setBusy(false);
    if (response.ok) {
      router.replace(next);
    } else {
      setError("That code is wrong or has expired.");
    }
  }

  const input = "w-full rounded-xl bg-night px-4 py-3 text-white outline-none ring-1 ring-white/10 focus:ring-violet";
  const button = "w-full rounded-xl bg-violet px-4 py-3 font-semibold hover:bg-violet/90 disabled:opacity-60";

  return (
    <div className="flex flex-col gap-4">
      {error && <p role="alert" className="rounded-lg bg-flame/15 px-3 py-2 text-sm text-flame">{error}</p>}
      {providers?.email === false ? null : step === "email" ? (
        <form onSubmit={requestCode} className="flex flex-col gap-3">
          <label htmlFor="email" className="text-sm text-white/70">Email</label>
          <input id="email" type="email" required autoComplete="email" value={email}
                 onChange={(e) => setEmail(e.target.value)} className={input} placeholder="you@example.com" />
          <button type="submit" disabled={busy} className={button}>{busy ? "Sending…" : "Email me a code"}</button>
        </form>
      ) : (
        <form onSubmit={verifyCode} className="flex flex-col gap-3">
          <label htmlFor="code" className="text-sm text-white/70">Code sent to {email}</label>
          <input id="code" inputMode="numeric" pattern="\d{6}" maxLength={6} required autoComplete="one-time-code"
                 value={code} onChange={(e) => setCode(e.target.value.replace(/\D/g, ""))}
                 className={`${input} tracking-[0.5em] text-center text-xl`} placeholder="••••••" />
          <button type="submit" disabled={busy || code.length !== 6} className={button}>{busy ? "Checking…" : "Sign in"}</button>
          <div className="flex justify-between text-sm">
            <button type="button" onClick={resend} className="text-white/60 hover:text-white">{resent ? "New code sent" : "Resend code"}</button>
            <button type="button" onClick={() => { setStep("email"); setCode(""); setResent(false); }} className="text-white/60 hover:text-white">
              Use a different email
            </button>
          </div>
        </form>
      )}
      {providers?.email === false && (
        <p className="rounded-lg bg-white/5 px-3 py-2 text-sm text-white/60">Email sign-in is switched off on this server.</p>
      )}
      {providers?.google && (
        <>
          <div className="flex items-center gap-3 text-xs text-white/40"><span className="h-px flex-1 bg-white/10" />or<span className="h-px flex-1 bg-white/10" /></div>
          <a href="/oauth2/authorization/google" className="w-full rounded-xl bg-white px-4 py-3 text-center font-semibold text-night hover:bg-white/90">
            Continue with Google
          </a>
        </>
      )}
    </div>
  );
}
