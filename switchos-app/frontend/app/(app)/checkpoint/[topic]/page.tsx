"use client";

import { useParams } from "next/navigation";
import { useEffect, useState } from "react";
import { api } from "@/lib/api/client";
import type { Attempt, PublicQuestion } from "@/lib/types";
import { problemMessage } from "@/lib/use-session";
import { Art } from "@/components/brand";
import { Confetti } from "@/components/celebration";
import { Icon } from "@/components/icons";
import { Bar, Button, Card, LinkButton, Loading, Notice } from "@/components/ui";

export default function CheckpointPage() {
  const { topic } = useParams<{ topic: string }>();
  const [questions, setQuestions] = useState<PublicQuestion[] | null>(null);
  const [answers, setAnswers] = useState<(number | null)[]>([]);
  const [result, setResult] = useState<Attempt | null>(null);
  const [current, setCurrent] = useState(0);
  const [sending, setSending] = useState(false);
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
    setSending(true);
    const { data, error } = await api.POST("/api/v1/checkpoints/{topic}/attempts", {
      params: { path: { topic } },
      body: { answers: answers.map((a) => a ?? -1) },
    });
    setSending(false);
    if (data) {
      setResult(data);
      window.scrollTo({ top: 0 });
    }
    else setError(problemMessage(error));
  }

  function retry() {
    setResult(null);
    setCurrent(0);
    setAnswers((questions ?? []).map(() => null));
  }

  if (error) return <Notice tone="error">{error}</Notice>;
  if (!questions) return <Loading />;

  const total = questions.length;
  const showAnswers = (result?.results ?? []).length > 0;
  const answered = answers.filter((a) => a !== null).length;

  return (
    <div className="mx-auto flex max-w-2xl flex-col gap-5">
      {!result && (
        <div className="flex flex-col gap-3">
          <div className="flex items-center justify-between gap-3">
            <h1 className="text-3xl font-extrabold text-ink">Checkpoint</h1>
            <span className="text-sm font-semibold text-ink-2">Question {current + 1} of {total}</span>
          </div>
          <Bar value={total ? (answered / total) * 100 : 0} color="bg-gradient-to-r from-mint to-lime" />
        </div>
      )}
      {result && (
        <Card tone={result.passed ? "mint" : "violet"} className="flex flex-col items-center gap-3 text-center">
          {result.passed && <Confetti />}
          <Art name={result.passed ? "celebrate" : "study"} decorative className="pop h-52 w-52" />
          <h1 className="text-4xl font-extrabold text-ink">{result.passed ? "You passed!" : "Not yet"}</h1>
          <p className="text-2xl font-extrabold text-ink">{result.score}/{total}</p>
          <p className="text-ink-2">{result.passed ? "This topic counts as done." : "You need 4 right to pass. Go over the topic, then try again. You'll see the answers and explanations once you pass."}</p>
          {(result.xpAwarded ?? 0) > 0 && (
            <p className="flex items-center gap-1.5 rounded-full bg-gold/10 px-4 py-1.5 font-bold text-gold ring-1 ring-gold/25">
              <Icon name="star" className="h-4 w-4" /> +{result.xpAwarded} XP
            </p>
          )}
          <div className="flex flex-wrap justify-center gap-2 pt-2">
            <LinkButton href={result.passed ? "/journey" : `/topics/${topic}`}>{result.passed ? "Back to journey" : "Review the topic"}</LinkButton>
            {!result.passed && <Button variant="ghost" onClick={retry}>Try again</Button>}
          </div>
        </Card>
      )}
      {showAnswers && <h2 className="text-xl font-bold text-ink">Your answers</h2>}
      {questions.map((q, qi) => {
        const r = result?.results?.[qi];
        if (result ? !showAnswers : qi !== current) return null;
        return (
          <Card tone="violet" key={q.number} className="flex flex-col gap-3">
            <p className={result ? "font-semibold text-ink" : "text-xl font-bold leading-snug text-ink"}>{result ? `${q.number}. ` : ""}{q.stem}</p>
            <div className="mt-2 flex flex-col gap-2.5">
              {(q.options ?? []).map((o, oi) => {
                const chosen = answers[qi] === oi;
                const correct = r && r.correctAnswer === oi;
                const wrong = r && chosen && !r.correct;
                return (
                  <button key={oi} aria-pressed={chosen} disabled={Boolean(result)}
                    onClick={() => setAnswers((a) => a.map((v, i) => (i === qi ? oi : v)))}
                    className={`flex items-center gap-3 rounded-2xl px-4 py-3.5 text-left text-sm text-ink ring-2 transition ${
                      correct ? "bg-mint/10 ring-mint" : wrong ? "bg-red-50 ring-red-400" : chosen ? "bg-violet/10 ring-violet" : "bg-surface-2/75 ring-line hover:ring-violet/40"
                    }`}>
                    <span className={`flex h-7 w-7 shrink-0 items-center justify-center rounded-lg text-xs font-bold ${correct ? "bg-mint text-white" : wrong ? "bg-red-500 text-white" : chosen ? "bg-violet text-white" : "bg-surface text-ink-2 ring-1 ring-line"}`}>
                      {correct ? <Icon name="check" className="h-4 w-4" /> : wrong ? <Icon name="close" className="h-4 w-4" /> : String.fromCharCode(65 + oi)}
                    </span>
                    {o}
                  </button>
                );
              })}
            </div>
            {r && <p className="text-sm text-ink-2">{r.explanation}</p>}
          </Card>
        );
      })}
      {!result && (
        <div className="flex justify-between gap-3">
          <Button variant="ghost" onClick={() => setCurrent((c) => c - 1)} disabled={current === 0}>Back</Button>
          {current < total - 1
            ? <Button onClick={() => setCurrent((c) => c + 1)} disabled={answers[current] === null}>Next question</Button>
            : <Button onClick={submit} disabled={sending || answers.some((a) => a === null)}>{sending ? "Checking…" : "Check my answers"}</Button>}
        </div>
      )}
    </div>
  );
}
