"use client";

import Link from "next/link";
import { useParams } from "next/navigation";
import { useEffect, useState } from "react";
import { api } from "@/lib/api/client";
import type { Attempt, PublicQuestion } from "@/lib/types";
import { problemMessage } from "@/lib/use-session";
import { Button, Card, Loading, Notice } from "@/components/ui";

export default function CheckpointPage() {
  const { topic } = useParams<{ topic: string }>();
  const [questions, setQuestions] = useState<PublicQuestion[] | null>(null);
  const [answers, setAnswers] = useState<(number | null)[]>([]);
  const [result, setResult] = useState<Attempt | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    api.GET("/api/v1/checkpoints/{topic}", { params: { path: { topic } } }).then(({ data, error, response }) => {
      if (data) {
        setQuestions(data);
        setAnswers(data.map(() => null));
      } else setError(response.status === 402 ? "Your trial has ended. Subscribe to take checkpoints." : problemMessage(error));
    });
  }, [topic]);

  async function submit() {
    const { data, error } = await api.POST("/api/v1/checkpoints/{topic}/attempts", {
      params: { path: { topic } },
      body: { answers: answers.map((a) => a ?? -1) },
    });
    if (data) setResult(data);
    else setError(problemMessage(error));
  }

  function retry() {
    setResult(null);
    setAnswers((questions ?? []).map(() => null));
  }

  if (error) return <Notice tone="error">{error}</Notice>;
  if (!questions) return <Loading />;

  return (
    <div className="mx-auto flex max-w-2xl flex-col gap-5">
      <h1 className="text-3xl font-bold">Checkpoint</h1>
      {result && (
        <Card className={`flex flex-col gap-2 ${result.passed ? "ring-mint/50" : "ring-flame/40"}`}>
          <p className="text-4xl font-extrabold">{result.score}/5</p>
          <p className="text-lg font-semibold">{result.passed ? "Passed. This topic counts as done." : "Not yet. Review and try again any time."}</p>
          {(result.xpAwarded ?? 0) > 0 && <p className="text-gold">+{result.xpAwarded} XP</p>}
          <div className="flex gap-2 pt-2">
            <Link href="/journey" className="text-sm font-semibold text-violet hover:underline">Back to journey</Link>
            {!result.passed && <button onClick={retry} className="text-sm text-white/60 hover:text-white">Try again</button>}
          </div>
        </Card>
      )}
      {questions.map((q, qi) => {
        const r = result?.results?.[qi];
        return (
          <Card key={q.number} className="flex flex-col gap-3">
            <p className="font-semibold">{q.number}. {q.stem}</p>
            <div className="flex flex-col gap-2">
              {(q.options ?? []).map((o, oi) => {
                const chosen = answers[qi] === oi;
                const correct = r && r.correctAnswer === oi;
                const wrong = r && chosen && !r.correct;
                return (
                  <button key={oi} disabled={Boolean(result)}
                    onClick={() => setAnswers((a) => a.map((v, i) => (i === qi ? oi : v)))}
                    className={`rounded-xl px-4 py-3 text-left text-sm ring-1 transition ${
                      correct ? "bg-mint/20 ring-mint" : wrong ? "bg-red-500/20 ring-red-400" : chosen ? "bg-violet/25 ring-violet" : "bg-night ring-white/10 hover:ring-white/30"
                    }`}>
                    {o}
                  </button>
                );
              })}
            </div>
            {r && <p className="text-sm text-white/70">{r.explanation}</p>}
          </Card>
        );
      })}
      {!result && <Button onClick={submit} disabled={answers.some((a) => a === null)}>Check my answers</Button>}
    </div>
  );
}
