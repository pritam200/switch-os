# Release checklist

Status on 26 Dec 2026: **not ready for paying users.** The product works end to end locally. What's missing is production setup, legal pages and some content checks.

## Works today (verified)

- Sign in with an email code, onboarding with a live preview, plan build, Today, XP and streaks, Journey, topic pages, checkpoint quizzes, skill report with a share link, billing page with the 3-day trial, referrals, data export and account delete.
- 5 tracks: 371 topics, 234 resources, 251 problems, and 323 quizzes (every must-cover topic). Content validator: 0 errors.
- 40 API tests pass. Web typecheck, lint and production build pass.
- Payment activation only through a signed Razorpay webhook, stored once per event id.
- Fixed on 26 Dec: sign-in failed with a server error for any email longer than about 17 characters, because the session table stored the whole principal text. A test now covers long emails.

## Must do before launch

| # | Item | Why it blocks | Owner |
| --- | --- | --- | --- |
| 1 | Choose an email provider (Brevo, Amazon SES or Resend on your own domain) and put its SMTP settings in the config file | SMTP sending is built and tested; without a provider, email sign-in returns 503 and reminders only go to the log | Founder |
| 2 | Razorpay: complete KYC, create the ₹199/month (and optional ₹1,999/year) plans, set the keys, plan ids and webhook secret | No payments without these | Founder |
| 3 | Google OAuth client (redirect `<web origin>/login/oauth2/code/google`), added to the config file | The Google button stays hidden until it's configured | Founder |
| 4 | Hosting in Mumbai: managed PostgreSQL, API and worker instances, web app, domain and HTTPS | Nothing is deployed; session cookies need HTTPS | Founder picks provider; deploy config still to write |
| 5 | Privacy policy, terms, refund and cancellation policy, contact page | Razorpay KYC asks for these; the DPDP Act requires a privacy notice | Founder drafts; pages to add |
| 6 | Move CI to the repo root | Both repos were merged into one, but the workflows still sit in `switchos-app/.github` and `switchos-content/.github`. GitHub only runs `.github/workflows` at the repo root, so CI isn't running | Code change |
| 7 | Verify links: 65 resources and all 251 problems are `verified: false` | A broken link in a paid plan looks bad | Research prompts B and D |
| 8 | Error tracking, uptime check and daily database backups | You won't see failures or recover data otherwise | Founder picks tools |
| 9 | A full manual pass on a real phone and a real laptop, with a real email | The sign-in bug above was only found by testing from a fresh clone | Founder |

## Should do soon after

- Main resources for the 20 Java Backend topics that have none (prompt A).
- Company interview data, so company sprints work instead of showing "coming soon" (prompt C).
- An outside review of the quizzes (prompt E). Some judgement-based questions (resume, HR, behavioural) are less clear-cut.
- Fresher SDE plans start with networking topics; reorder so programming and DSA come first.
- Java Backend is still marked `draft`; switch it to `early_access` once prompt A is done.
- A way to make an account admin without SQL.
- Remove the committed `switchos-app/.git.backup/`, `switchos-content/.git.backup/` and `.idea/` folders, and add a root `.gitignore`.
