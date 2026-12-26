import { Suspense } from "react";
import { SignInForm } from "./sign-in-form";

export default function SignInPage() {
  return (
    <main className="flex flex-1 items-center justify-center px-6 py-16">
      <div className="w-full max-w-sm rounded-2xl bg-night-2 p-8 shadow-xl">
        <h1 className="mb-2 text-2xl font-bold">Sign in to SwitchOS</h1>
        <p className="mb-6 text-sm text-white/60">New or returning member, sign in the same way. No password: we email you a 6-digit code. Your plan and membership are tied to your email.</p>
        <Suspense fallback={null}>
          <SignInForm />
        </Suspense>
      </div>
    </main>
  );
}
