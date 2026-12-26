# SwitchOS

A paid career-switch and interview-prep planner for engineers in India. You pick a target role, your hours and your date, and SwitchOS builds a day-by-day plan that it can explain, with free resources linked rather than copied, and quizzes that check each topic.

**To run it on your laptop:** [docs/RUN_ON_YOUR_LAPTOP.md](docs/RUN_ON_YOUR_LAPTOP.md)

## Where everything is

| What | Where |
| --- | --- |
| Run it locally | [docs/RUN_ON_YOUR_LAPTOP.md](docs/RUN_ON_YOUR_LAPTOP.md) |
| Release checklist and blockers | [docs/RELEASE_CHECKLIST.md](docs/RELEASE_CHECKLIST.md) |
| API and web: build, configuration, payments, security | [switchos-app/README.md](switchos-app/README.md) |
| Content: format, rules, track status | [switchos-content/README.md](switchos-content/README.md) |
| Research prompts for the remaining content gaps | [switchos-content/research/RESEARCH_PROMPTS.md](switchos-content/research/RESEARCH_PROMPTS.md) |
| Phase 1 strategy (market, pricing, positioning) | [Claude doc](https://claude.ai/artifact/3msL4DzxyWwbE4KBz4nFJv) |
| Roadmap and resource analysis per role | [Claude doc](https://claude.ai/artifact/JFfj3MYLwBXHLycT371FV7) |
| UX preview (screens) | [Claude design](https://claude.ai/artifact/SD9CZhPzJkLuPvDee8iKtj) |
| Phase 3 technical blueprint (architecture diagram, data model, API) | [Claude doc](https://claude.ai/artifact/Hv6iJmADKUmzukormKcGqr) |

The four Claude links open only for the repo owner while they are private.

## Architecture

```mermaid
flowchart LR
    U[Learner's browser] -->|HTTPS| W[Next.js web app]
    W -->|/api/v1 proxy| A[Spring Boot API]
    A --> DB[(PostgreSQL, Mumbai)]
    A -->|create subscription| R[Razorpay]
    R -->|signed webhook| A
    A -->|reminder emails| E[Email provider, not chosen yet]
    C[switchos-content repo, YAML] -->|validate, then load as a release| DB
    J[Worker jobs: 07:00 reminders, 02:00 roll-forward] --> DB
```

The worker jobs run inside the same API build when `SWITCHOS_WORKER_ENABLED=true`. Postgres advisory locks make sure only one instance runs each job.

## Learner journey

```mermaid
flowchart TD
    L[Landing page] --> S[Sign in: email code or Google]
    S --> O[Onboarding: track, hours, date, self-ratings]
    O --> P[Live preview: hours needed vs available, readiness]
    P --> B[Build plan: immutable plan version]
    B --> T[Today: tasks for the day]
    T --> D{Task done?}
    D -->|done| X[XP, streak, badges]
    D -->|skipped or missed| RS[Reschedule: new plan version, undo available]
    X --> Q[Checkpoint quiz: 4 of 5 to pass]
    Q --> SR[Skill report, shareable link]
    T --> J[Journey: all topics and progress]
    T --> SP[Company sprint: 3, 7 or 14 days]
```

## Payment flow

```mermaid
sequenceDiagram
    participant B as Browser
    participant A as API
    participant R as Razorpay
    B->>A: POST /billing/subscribe
    A->>R: Create subscription (server-side keys)
    R-->>A: subscription id
    A-->>B: subscription id
    B->>R: Razorpay checkout (card or UPI entered at Razorpay)
    R-->>B: success callback
    B->>A: Poll GET /billing (no activation here)
    R->>A: Webhook with X-Razorpay-Signature
    A->>A: Verify HMAC, store event id once
    A->>A: Mark active, set 12-month founding price lock
    A-->>B: Next poll shows active
```

Access: a 3-day trial with no card, then active until the period end plus 3 days of grace. The browser's success callback never activates anything; only a verified webhook does.

## Content pipeline

```mermaid
flowchart LR
    E[Edit YAML in switchos-content] --> V[Validator: schema, weights, links, quizzes]
    V -->|0 errors| L[Load as a new content release]
    L --> DB[(Database)]
    DB --> P[New plans use the latest release]
```
