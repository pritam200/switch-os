"use client";

import { useEffect, useState, type SubmitEvent } from "react";
import { api } from "@/lib/api/client";
import type { components } from "@/lib/api/schema";

type Story = components["schemas"]["PublicStory"];

export function LandingExtras() {
  const [stories, setStories] = useState<Story[]>([]);
  const [email, setEmail] = useState("");
  const [track, setTrack] = useState("");
  const [joined, setJoined] = useState(false);

  useEffect(() => {
    api.GET("/api/v1/public/offer-stories").then(({ data }) => data && setStories(data));
  }, []);

  async function join(e: SubmitEvent<HTMLFormElement>) {
    e.preventDefault();
    const slug = track.trim().toLowerCase().replace(/\s+/g, "-").slice(0, 64);
    const { response } = await api.POST("/api/v1/waitlist", { body: { email, track: slug } });
    if (response.status === 202) setJoined(true);
  }

  return (
    <section className="mx-auto flex w-full max-w-5xl flex-col gap-10 px-6 pb-20">
      {stories.length > 0 && (
        <div className="flex flex-col gap-4">
          <h2 className="text-2xl font-bold text-ink">People who made the switch</h2>
          <div className="grid gap-4 sm:grid-cols-2">
            {stories.slice(0, 4).map((s, i) => (
              <blockquote key={i} className="card-glow rounded-3xl bg-surface p-6 ring-1 ring-line">
                <p className="whitespace-pre-wrap text-ink-2">“{s.body}”</p>
                <footer className="mt-3 text-xs text-ink-3">Switched to a {s.companyType === "gcc" ? "GCC" : `${s.companyType} company`} · {s.createdAt}</footer>
              </blockquote>
            ))}
          </div>
        </div>
      )}
      <div className="card-glow rounded-3xl bg-surface p-6 ring-1 ring-line sm:p-8">
        <h2 className="text-xl font-bold text-ink">Role not covered yet?</h2>
        <p className="mt-1 text-ink-2">We open new roles in the order people ask for them.</p>
        {joined ? (
          <p className="mt-4 font-medium text-mint">You&apos;re on the list. We&apos;ll email you when it opens.</p>
        ) : (
          <form onSubmit={join} className="mt-4 flex flex-col gap-2 sm:flex-row">
            <input required type="email" value={email} onChange={(e) => setEmail(e.target.value)} placeholder="you@example.com"
              className="flex-1 rounded-xl bg-surface-2 px-4 py-3 text-ink outline-none ring-1 ring-line placeholder:text-ink-3 focus:bg-surface focus:ring-violet" />
            <input required value={track} onChange={(e) => setTrack(e.target.value)} placeholder="Role, e.g. Data engineer"
              className="flex-1 rounded-xl bg-surface-2 px-4 py-3 text-ink outline-none ring-1 ring-line placeholder:text-ink-3 focus:bg-surface focus:ring-violet" />
            <button className="rounded-xl bg-gradient-to-r from-violet to-cobalt px-5 py-3 font-semibold text-white shadow-md shadow-violet/25 hover:brightness-110">Notify me</button>
          </form>
        )}
      </div>
    </section>
  );
}
