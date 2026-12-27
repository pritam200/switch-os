"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useEffect, useState } from "react";
import { api, logout } from "@/lib/api/client";
import { problemMessage } from "@/lib/use-session";
import { AccountCard } from "@/components/account-card";
import { Button, Card, Notice, PageHeader } from "@/components/ui";

export default function SettingsPage() {
  const router = useRouter();
  const [confirm, setConfirm] = useState("");
  const [message, setMessage] = useState<{ tone: "ok" | "error"; text: string } | null>(null);
  const [report, setReport] = useState({ company: "", role: "", rounds: "", topics: "", consent: false, ndaConfirmed: false });
  const [story, setStory] = useState({ companyType: "product", consentLevel: "anonymous", body: "" });
  const [reminders, setReminders] = useState<boolean | null>(null);

  useEffect(() => {
    api.GET("/api/v1/me/notifications").then(({ data }) => {
      if (data) setReminders(data.emailReminders ?? true);
    });
  }, []);

  async function toggleReminders(value: boolean) {
    setReminders(value);
    const { data } = await api.PUT("/api/v1/me/notifications", { body: { emailReminders: value } });
    if (!data) {
      setReminders(!value);
      setMessage({ tone: "error", text: "Couldn't save your email setting. Try again." });
    }
  }

  async function signOut() {
    await logout();
    router.replace("/sign-in");
  }

  async function deleteAccount() {
    const { response, error } = await api.DELETE("/api/v1/me", { body: { confirm } });
    if (response.status === 204) router.replace("/");
    else setMessage({ tone: "error", text: problemMessage(error) });
  }

  async function sendReport() {
    const { response, error } = await api.POST("/api/v1/interview-reports", {
      body: {
        company: report.company,
        role: report.role,
        rounds: report.rounds.split("\n").map((s) => s.trim()).filter(Boolean),
        topics: report.topics.split(",").map((s) => s.trim()).filter(Boolean),
        consent: report.consent,
        ndaConfirmed: report.ndaConfirmed,
      },
    });
    if (response.status === 202) {
      setReport({ company: "", role: "", rounds: "", topics: "", consent: false, ndaConfirmed: false });
      setMessage({ tone: "ok", text: "Thanks. We review every report before using it." });
    } else setMessage({ tone: "error", text: problemMessage(error) });
  }

  async function sendStory() {
    const { response, error } = await api.POST("/api/v1/offer-stories", {
      body: { companyType: story.companyType, consentLevel: story.consentLevel, body: story.body },
    });
    if (response.status === 202) {
      setStory({ ...story, body: "" });
      setMessage({ tone: "ok", text: "Congratulations, and thank you for sharing." });
    } else setMessage({ tone: "error", text: problemMessage(error) });
  }

  const input = "rounded-lg bg-surface-2/75 px-3 py-2 text-sm text-ink outline-none ring-1 ring-line placeholder:text-ink-3 focus:bg-surface focus:ring-violet";

  return (
    <div className="mx-auto flex max-w-2xl flex-col gap-6">
      <PageHeader icon="settings" title="Settings" subtitle="Your account, reminders and data." />
      {message && <Notice tone={message.tone}>{message.text}</Notice>}

      <AccountCard />

      <Card tone="violet" className="flex flex-wrap gap-2">
        <Link href="/billing" className="rounded-xl bg-surface-2 px-4 py-2.5 text-sm font-semibold text-ink ring-1 ring-line hover:ring-violet">Plan &amp; billing</Link>
        <Link href="/onboarding" className="rounded-xl bg-surface-2 px-4 py-2.5 text-sm font-semibold text-ink ring-1 ring-line hover:ring-violet">Edit my answers</Link>
        <Button variant="ghost" onClick={signOut}>Sign out</Button>
      </Card>

      <Card tone="sky" id="notifications" className="flex flex-col gap-2">
        <h2 className="font-semibold text-ink">Email reminders</h2>
        <label className="flex items-center justify-between gap-4 text-sm">
          <span className="text-ink-2">A short email at 7 am IST with today&apos;s tasks</span>
          <input type="checkbox" className="h-5 w-5 accent-violet" checked={reminders ?? true} disabled={reminders === null}
            onChange={(e) => toggleReminders(e.target.checked)} aria-label="Daily email reminders" />
        </label>
      </Card>

      <Card tone="sky" id="stories" className="flex flex-col gap-3">
        <h2 className="font-semibold text-ink">Share an interview experience</h2>
        <p className="text-sm text-ink-2">Only what you&apos;re allowed to share. Never questions covered by an NDA. Reviewed before use, and kept anonymous.</p>
        <input className={input} placeholder="Company" value={report.company} onChange={(e) => setReport({ ...report, company: e.target.value })} />
        <input className={input} placeholder="Role, e.g. SDE 2 backend" value={report.role} onChange={(e) => setReport({ ...report, role: e.target.value })} />
        <textarea className={input} rows={3} placeholder="Rounds, one per line, e.g. DSA - 2 mediums" value={report.rounds} onChange={(e) => setReport({ ...report, rounds: e.target.value })} />
        <input className={input} placeholder="Topics, comma separated" value={report.topics} onChange={(e) => setReport({ ...report, topics: e.target.value })} />
        <label className="flex items-center gap-2 text-sm text-ink-2"><input type="checkbox" className="accent-violet" checked={report.consent} onChange={(e) => setReport({ ...report, consent: e.target.checked })} />I agree SwitchOS can use this, anonymised, to help others prepare.</label>
        <label className="flex items-center gap-2 text-sm text-ink-2"><input type="checkbox" className="accent-violet" checked={report.ndaConfirmed} onChange={(e) => setReport({ ...report, ndaConfirmed: e.target.checked })} />This doesn&apos;t include anything I agreed to keep confidential.</label>
        <Button onClick={sendReport} disabled={!report.company || !report.role || !report.consent || !report.ndaConfirmed}>Send report</Button>
      </Card>

      <Card tone="mint" className="flex flex-col gap-3">
        <h2 className="font-semibold text-ink">Got the offer? Tell us your story</h2>
        <div className="flex flex-wrap gap-2">
          <select className={input} value={story.companyType} onChange={(e) => setStory({ ...story, companyType: e.target.value })}>
            <option value="product">Product company</option>
            <option value="service">Service company</option>
            <option value="gcc">GCC</option>
            <option value="startup">Startup</option>
          </select>
          <select className={input} value={story.consentLevel} onChange={(e) => setStory({ ...story, consentLevel: e.target.value })}>
            <option value="anonymous">Show it anonymously</option>
            <option value="private">Just for the team, don&apos;t publish</option>
          </select>
        </div>
        <textarea className={input} rows={4} placeholder="How did your switch go?" value={story.body} onChange={(e) => setStory({ ...story, body: e.target.value })} />
        <Button onClick={sendStory} disabled={!story.body.trim()}>Share</Button>
      </Card>

      <Card tone="gold" className="flex flex-col gap-3">
        <h2 className="font-semibold text-ink">Your data</h2>
        <p className="text-sm text-ink-2">Your data is stored in India. Download everything we hold about you, or delete your account for good.</p>
        <a href="/api/v1/me/export" className="w-fit rounded-xl bg-surface-2 px-4 py-2.5 text-sm font-semibold text-ink ring-1 ring-line hover:ring-violet">Download my data</a>
        <div className="mt-2 flex flex-col gap-2 rounded-xl bg-red-50 p-4 ring-1 ring-red-200">
          <p className="text-sm text-red-900">Deleting removes your plan, progress and account right away. Type <b>DELETE</b> to confirm.</p>
          <div className="flex gap-2">
            <input className={`${input} flex-1 bg-surface`} value={confirm} onChange={(e) => setConfirm(e.target.value)} />
            <Button variant="danger" onClick={deleteAccount} disabled={confirm !== "DELETE"}>Delete account</Button>
          </div>
        </div>
      </Card>
    </div>
  );
}
