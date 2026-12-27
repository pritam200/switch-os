"use client";

import { useRouter, useSearchParams } from "next/navigation";
import { useCallback, useEffect, useState, type ReactNode, type SubmitEvent } from "react";
import { api } from "@/lib/api/client";
import { problemMessage, useLoad } from "@/lib/use-session";

type Mode = "signin" | "signup" | "verify" | "forgot" | "reset";

const input = "w-full rounded-xl bg-surface-2/75 px-4 py-3 text-ink outline-none ring-1 ring-line transition placeholder:text-ink-3 focus:bg-surface focus:ring-violet";
const button = "w-full rounded-xl bg-gradient-to-r from-violet to-cobalt px-4 py-3 font-semibold text-white shadow-md shadow-violet/25 transition hover:brightness-110 disabled:cursor-not-allowed disabled:opacity-60";
const link = "font-semibold text-violet hover:underline";

function strength(pw: string) {
  let score = 0;
  if (pw.length >= 8) score++;
  if (pw.length >= 12) score++;
  if (/[a-z]/.test(pw) && /[A-Z]/.test(pw)) score++;
  if (/\d/.test(pw)) score++;
  if (/[^A-Za-z0-9]/.test(pw)) score++;
  return Math.min(4, score);
}

const STRENGTH = [
  { label: "Too short", color: "bg-flame" },
  { label: "Weak", color: "bg-flame" },
  { label: "Okay", color: "bg-gold" },
  { label: "Good", color: "bg-mint" },
  { label: "Strong", color: "bg-mint" },
];

function Field({ id, label, children, aside }: { id: string; label: string; children: ReactNode; aside?: ReactNode }) {
  return (
    <div className="flex flex-col gap-1.5">
      <div className="flex items-baseline justify-between">
        <label htmlFor={id} className="text-sm font-medium text-ink-2">{label}</label>
        {aside}
      </div>
      {children}
    </div>
  );
}

function PasswordInput({ id, value, onChange, autoComplete, showMeter }: {
  id: string; value: string; onChange: (v: string) => void; autoComplete: string; showMeter?: boolean;
}) {
  const [show, setShow] = useState(false);
  const s = strength(value);
  return (
    <div className="flex flex-col gap-2">
      <div className="relative">
        <input id={id} type={show ? "text" : "password"} required minLength={showMeter ? 8 : undefined} maxLength={64}
          autoComplete={autoComplete} value={value} onChange={(e) => onChange(e.target.value)} className={`${input} pr-16`} />
        <button type="button" onClick={() => setShow(!show)} aria-label={show ? "Hide password" : "Show password"}
          className="absolute inset-y-0 right-2 my-auto h-8 rounded-lg px-2 text-xs font-semibold text-ink-2 hover:bg-ink/5 hover:text-ink">
          {show ? "Hide" : "Show"}
        </button>
      </div>
      {showMeter && value.length > 0 && (
        <div className="flex items-center gap-2" aria-live="polite">
          <div className="flex flex-1 gap-1">
            {[1, 2, 3, 4].map((i) => (
              <span key={i} className={`h-1.5 flex-1 rounded-full ${i <= s ? STRENGTH[s].color : "bg-ink/10"}`} />
            ))}
          </div>
          <span className="w-16 text-right text-xs text-ink-2">{STRENGTH[value.length < 8 ? 0 : s].label}</span>
        </div>
      )}
      {showMeter && <p className="text-xs text-ink-3">At least 8 characters. A short phrase is easy to remember and hard to guess.</p>}
    </div>
  );
}

export function SignInForm() {
  const router = useRouter();
  const params = useSearchParams();
  const [mode, setMode] = useState<Mode>(params.get("mode") === "signup" ? "signup" : "signin");
  const [name, setName] = useState("");
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [code, setCode] = useState("");
  const [busy, setBusy] = useState(false);
  const [info, setInfo] = useState<string | null>(null);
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

  useEffect(() => {
    const ref = params.get("ref");
    if (ref && /^[A-Za-z0-9]{4,16}$/.test(ref)) {
      window.localStorage.setItem("switchos_ref", ref);
      document.cookie = `switchos_ref=${ref}; path=/; max-age=${60 * 60 * 24 * 30}; samesite=lax`;
    }
  }, [params]);

  function go(m: Mode) {
    setMode(m);
    setError(null);
    setInfo(null);
    setCode("");
    if (m === "signin" || m === "signup" || m === "forgot") setPassword("");
  }

  function failure(status: number, err: unknown, fallback: string) {
    if (status === 429) return "Too many tries. Wait a few minutes and try again.";
    if (status === 503) return "We couldn't send email right now. Please try again shortly.";
    return problemMessage(err, fallback);
  }

  async function run(fn: () => Promise<void>) {
    setBusy(true);
    setError(null);
    setInfo(null);
    try {
      await fn();
    } finally {
      setBusy(false);
    }
  }

  const signIn = (e: SubmitEvent<HTMLFormElement>) => {
    e.preventDefault();
    run(async () => {
      const { response, error: err } = await api.POST("/api/v1/auth/login", { body: { email, password } });
      if (response.ok) router.replace(next);
      else setError(failure(response.status, err, "That email and password don't match."));
    });
  };

  const signUp = (e: SubmitEvent<HTMLFormElement>) => {
    e.preventDefault();
    run(async () => {
      const { response, error: err } = await api.POST("/api/v1/auth/register", { body: { name, email, password } });
      if (response.status === 202) {
        setMode("verify");
        setInfo(`We sent a 6-digit code to ${email}. Enter it to confirm your email.`);
      } else {
        setError(failure(response.status, err, "Check your details and try again."));
      }
    });
  };

  const verify = (e: SubmitEvent<HTMLFormElement>) => {
    e.preventDefault();
    run(async () => {
      const ref = window.localStorage.getItem("switchos_ref") ?? undefined;
      const { response, error: err } = await api.POST("/api/v1/auth/register/verify", { body: { name, email, password, code, ref } });
      if (response.ok) router.replace(next);
      else setError(failure(response.status, err, "That code is wrong or has expired."));
    });
  };

  const forgot = (e: SubmitEvent<HTMLFormElement>) => {
    e.preventDefault();
    run(async () => {
      const { response, error: err } = await api.POST("/api/v1/auth/password/forgot", { body: { email } });
      if (response.status === 202) {
        setMode("reset");
        setPassword("");
        setInfo(`If ${email} has an account, we've sent it a 6-digit code.`);
      } else {
        setError(failure(response.status, err, "Check the email address and try again."));
      }
    });
  };

  const reset = (e: SubmitEvent<HTMLFormElement>) => {
    e.preventDefault();
    run(async () => {
      const { response, error: err } = await api.POST("/api/v1/auth/password/reset", { body: { email, code, password } });
      if (response.ok) router.replace(next);
      else setError(failure(response.status, err, "That code is wrong or has expired."));
    });
  };

  async function resend() {
    setError(null);
    const { response } = mode === "verify"
      ? await api.POST("/api/v1/auth/register", { body: { name, email, password } })
      : await api.POST("/api/v1/auth/password/forgot", { body: { email } });
    if (response.status === 202) setInfo("New code sent. Check your inbox and spam folder.");
    else setError(response.status === 429 ? "Too many codes requested. Wait a few minutes." : "We couldn't send a code right now.");
  }

  const codeInput = (
    <Field id="code" label="6-digit code">
      <input id="code" inputMode="numeric" pattern="\d{6}" maxLength={6} required autoComplete="one-time-code" autoFocus
        value={code} onChange={(e) => setCode(e.target.value.replace(/\D/g, ""))}
        className={`${input} text-center text-xl tracking-[0.5em]`} placeholder="••••••" />
    </Field>
  );

  const heading: Record<Mode, [string, string]> = {
    signin: ["Welcome back", "Sign in with your email and password."],
    signup: ["Create your account", "3-day free trial. No card needed."],
    verify: ["Confirm your email", "One last step."],
    forgot: ["Reset your password", "We'll email you a code to set a new one."],
    reset: ["Set a new password", "Enter the code we emailed you."],
  };

  if (providers && !providers.email && !providers.google) {
    return <p className="rounded-lg bg-surface-2 px-3 py-2 text-sm text-ink-2">Sign-in is switched off on this server.</p>;
  }

  return (
    <div className="flex flex-col gap-5">
      {(mode === "signin" || mode === "signup") && (
        <div className="grid grid-cols-2 rounded-xl bg-surface-2 p-1 ring-1 ring-line" role="tablist">
          {(["signin", "signup"] as const).map((m) => (
            <button key={m} type="button" role="tab" aria-selected={mode === m} onClick={() => go(m)}
              className={`rounded-lg py-2 text-sm font-semibold transition ${mode === m ? "bg-surface text-ink shadow-sm ring-1 ring-line/60" : "text-ink-2 hover:text-ink"}`}>
              {m === "signin" ? "Sign in" : "Create account"}
            </button>
          ))}
        </div>
      )}

      <div>
        <h1 className="text-2xl font-extrabold text-ink">{heading[mode][0]}</h1>
        <p className="mt-1 text-sm text-ink-2">{heading[mode][1]}</p>
      </div>

      {error && <p role="alert" className="rounded-xl bg-red-50 px-3 py-2 text-sm text-red-900 ring-1 ring-red-200">{error}</p>}
      {info && <p role="status" className="rounded-xl bg-mint/10 px-3 py-2 text-sm text-mint ring-1 ring-mint/25">{info}</p>}

      {providers?.email !== false && mode === "signin" && (
        <form onSubmit={signIn} className="flex flex-col gap-4">
          <Field id="email" label="Email">
            <input id="email" type="email" required autoComplete="email" value={email} onChange={(e) => setEmail(e.target.value)} className={input} placeholder="you@example.com" />
          </Field>
          <Field id="password" label="Password" aside={<button type="button" onClick={() => go("forgot")} className="text-xs font-medium text-ink-3 hover:text-violet">Forgot password?</button>}>
            <PasswordInput id="password" value={password} onChange={setPassword} autoComplete="current-password" />
          </Field>
          <button type="submit" disabled={busy} className={button}>{busy ? "Signing in…" : "Sign in"}</button>
          <p className="text-center text-sm text-ink-2">New here? <button type="button" onClick={() => go("signup")} className={link}>Create an account</button></p>
        </form>
      )}

      {providers?.email !== false && mode === "signup" && (
        <form onSubmit={signUp} className="flex flex-col gap-4">
          <Field id="name" label="Your name">
            <input id="name" required maxLength={80} autoComplete="name" value={name} onChange={(e) => setName(e.target.value)} className={input} placeholder="Asha Rao" />
          </Field>
          <Field id="email" label="Email">
            <input id="email" type="email" required autoComplete="email" value={email} onChange={(e) => setEmail(e.target.value)} className={input} placeholder="you@example.com" />
          </Field>
          <Field id="new-password" label="Password">
            <PasswordInput id="new-password" value={password} onChange={setPassword} autoComplete="new-password" showMeter />
          </Field>
          <button type="submit" disabled={busy || !name.trim() || password.length < 8} className={button}>{busy ? "Creating…" : "Create account"}</button>
          <p className="text-center text-sm text-ink-2">Already have an account? <button type="button" onClick={() => go("signin")} className={link}>Sign in</button></p>
        </form>
      )}

      {mode === "verify" && (
        <form onSubmit={verify} className="flex flex-col gap-4">
          {codeInput}
          <button type="submit" disabled={busy || code.length !== 6} className={button}>{busy ? "Checking…" : "Confirm and start"}</button>
          <div className="flex justify-between text-sm">
            <button type="button" onClick={resend} className="text-ink-2 hover:text-ink">Resend code</button>
            <button type="button" onClick={() => go("signup")} className="text-ink-2 hover:text-ink">Change details</button>
          </div>
        </form>
      )}

      {mode === "forgot" && (
        <form onSubmit={forgot} className="flex flex-col gap-4">
          <Field id="email" label="Email">
            <input id="email" type="email" required autoComplete="email" value={email} onChange={(e) => setEmail(e.target.value)} className={input} placeholder="you@example.com" />
          </Field>
          <button type="submit" disabled={busy} className={button}>{busy ? "Sending…" : "Email me a code"}</button>
          <button type="button" onClick={() => go("signin")} className="text-sm text-ink-2 hover:text-ink">← Back to sign in</button>
        </form>
      )}

      {mode === "reset" && (
        <form onSubmit={reset} className="flex flex-col gap-4">
          {codeInput}
          <Field id="reset-password" label="New password">
            <PasswordInput id="reset-password" value={password} onChange={setPassword} autoComplete="new-password" showMeter />
          </Field>
          <button type="submit" disabled={busy || code.length !== 6 || password.length < 8} className={button}>{busy ? "Saving…" : "Save and sign in"}</button>
          <div className="flex justify-between text-sm">
            <button type="button" onClick={resend} className="text-ink-2 hover:text-ink">Resend code</button>
            <button type="button" onClick={() => go("signin")} className="text-ink-2 hover:text-ink">Back to sign in</button>
          </div>
        </form>
      )}

      {providers?.google && (mode === "signin" || mode === "signup") && (
        <>
          <div className="flex items-center gap-3 text-xs text-ink-3"><span className="h-px flex-1 bg-line" />or<span className="h-px flex-1 bg-line" /></div>
          <a href="/oauth2/authorization/google" className="w-full rounded-xl bg-surface px-4 py-3 text-center font-semibold text-ink ring-1 ring-line transition hover:bg-surface-2">
            Continue with Google
          </a>
        </>
      )}
    </div>
  );
}
