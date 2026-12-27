"use client";

import { useEffect, useState, type SubmitEvent } from "react";
import { api } from "@/lib/api/client";
import { problemMessage } from "@/lib/use-session";
import { Button, Card, Notice } from "./ui";

type Account = { name?: string; email?: string; hasPassword?: boolean };

export function AccountCard() {
  const [account, setAccount] = useState<Account | null>(null);
  const [name, setName] = useState("");
  const [current, setCurrent] = useState("");
  const [next, setNext] = useState("");
  const [message, setMessage] = useState<{ tone: "ok" | "error"; text: string } | null>(null);
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    api.GET("/api/v1/me/account").then(({ data }) => {
      if (!data) return;
      setAccount(data);
      setName(data.name ?? "");
    });
  }, []);

  async function saveName(e: SubmitEvent<HTMLFormElement>) {
    e.preventDefault();
    const { data, error } = await api.PUT("/api/v1/me/profile", { body: { name } });
    if (data) {
      setAccount(data);
      setMessage({ tone: "ok", text: "Name saved." });
    } else setMessage({ tone: "error", text: problemMessage(error) });
  }

  async function savePassword(e: SubmitEvent<HTMLFormElement>) {
    e.preventDefault();
    setBusy(true);
    const { data, error, response } = await api.PUT("/api/v1/me/password", {
      body: { currentPassword: account?.hasPassword ? current : undefined, newPassword: next },
    });
    setBusy(false);
    if (data) {
      setAccount(data);
      setCurrent("");
      setNext("");
      setMessage({ tone: "ok", text: "Password saved. You've been signed out on your other devices." });
    } else {
      setMessage({ tone: "error", text: response.status === 429 ? "Too many tries. Wait a few minutes." : problemMessage(error) });
    }
  }

  const input = "rounded-xl bg-surface-2/70 px-3 py-2.5 text-sm text-ink outline-none ring-1 ring-line transition focus:bg-surface focus:ring-violet";

  if (!account) return null;
  return (
    <Card tone="violet" className="flex flex-col gap-5">
      <div>
        <h2 className="font-semibold text-ink">Account</h2>
        <p className="text-sm text-ink-3">Signed in as {account.email}</p>
      </div>
      {message && <Notice tone={message.tone}>{message.text}</Notice>}
      <form onSubmit={saveName} className="flex flex-col gap-2 sm:flex-row sm:items-end">
        <label className="flex flex-1 flex-col gap-1.5 text-sm">
          <span className="text-ink-2">Name</span>
          <input required maxLength={80} autoComplete="name" value={name} onChange={(e) => setName(e.target.value)} className={input} />
        </label>
        <Button type="submit" variant="ghost" disabled={!name.trim() || name === account.name}>Save name</Button>
      </form>
      <form onSubmit={savePassword} className="flex flex-col gap-3">
        <p className="text-sm font-medium text-ink">{account.hasPassword ? "Change password" : "Set a password"}</p>
        {!account.hasPassword && (
          <p className="text-xs text-ink-3">You signed up with a code or Google. Set a password to sign in with your email and password.</p>
        )}
        {account.hasPassword && (
          <input type="password" required autoComplete="current-password" placeholder="Current password" aria-label="Current password"
            value={current} onChange={(e) => setCurrent(e.target.value)} className={input} />
        )}
        <input type="password" required minLength={8} maxLength={64} autoComplete="new-password" placeholder="New password (at least 8 characters)"
          aria-label="New password" value={next} onChange={(e) => setNext(e.target.value)} className={input} />
        <Button type="submit" disabled={busy || next.length < 8 || (account.hasPassword && !current)} className="self-start">
          {busy ? "Saving…" : account.hasPassword ? "Change password" : "Set password"}
        </Button>
      </form>
    </Card>
  );
}
