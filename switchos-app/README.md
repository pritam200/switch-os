# switchos-app

SwitchOS: a deterministic, explainable career-switch plan for engineers in India.

| Folder | What | Stack |
| --- | --- | --- |
| `backend/` | API, roadmap engine, scheduler, payments, content loader | Spring Boot 4.2, Java 21 bytecode (built with JDK 25), PostgreSQL, Flyway, Spring Security, Spring Session JDBC |
| `frontend/` | Front end | Next.js 16, React 19, Tailwind 4, typed client generated from the API's OpenAPI spec |

Content lives in the separate `switchos-content` repo and is loaded as immutable content releases.

## Backend

```bash
cd backend
./build.sh test
```

`build.sh` picks JDK 25 and uses Maven Central only (`.mvn/settings.xml`), so it does not depend on any company repository settings in `~/.m2`. Tests start an embedded PostgreSQL 16, so no database or Docker is needed.

Run locally on an embedded database with the dev profile (prints sign-in codes to the console, loads `../../switchos-content` on first start, Swagger UI at `/swagger-ui.html`):

```bash
cd backend
./build.sh spring-boot:test-run -Dspring-boot.run.main-class=com.switchos.support.LocalDevApplication
```

Validate or load content:

```bash
./build.sh -q compile exec:java -Dexec.args="validate ../../switchos-content"
SWITCHOS_DB_URL=... SWITCHOS_DB_USER=... SWITCHOS_DB_PASSWORD=... ./build.sh -q compile exec:java -Dexec.args="load ../../switchos-content <git-sha>"
```

### Configuration

All settings can live in one YAML file: `backend/config/local.yaml` by default, or the path in `SWITCHOS_CONFIG_FILE`. Copy `backend/config/local.example.yaml`, which documents every key (web address, sign-in code delivery, SMTP, Google, Razorpay, worker). The file is git-ignored. Values in it override the packaged defaults. Environment variables still work, which suits container deployments:


| Variable | Purpose |
| --- | --- |
| `SWITCHOS_DB_URL`, `SWITCHOS_DB_USER`, `SWITCHOS_DB_PASSWORD` | PostgreSQL (Mumbai) |
| `SWITCHOS_CODE_PEPPER` | Secret used to hash sign-in codes; required, keep in the secret store |
| `SWITCHOS_CODE_SENDER` | `smtp` to email codes (needs `SPRING_MAIL_HOST`, `SPRING_MAIL_PORT`, `SPRING_MAIL_USERNAME`, `SPRING_MAIL_PASSWORD`, `SWITCHOS_MAIL_FROM`); `none` switches email sign-in off (503); `log` prints codes, dev profile only |
| `SWITCHOS_WEB_BASE_URL` | Public web origin, for example `https://switchos.in`. Set it for the API and also when running `npm run build` for the web app; without it, link previews point at `localhost` |
| `SPRING_PROFILES_ACTIVE=google` + `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET` | Google sign-in; redirect URI is `<web origin>/login/oauth2/code/google` |
| `SWITCHOS_RAZORPAY_KEY_ID`, `SWITCHOS_RAZORPAY_KEY_SECRET` | Razorpay API keys; without them `/billing/subscribe` returns 503 |
| `SWITCHOS_RAZORPAY_WEBHOOK_SECRET` | Secret set on the Razorpay webhook pointing at `<api origin>/api/v1/webhooks/razorpay` |
| `SWITCHOS_RAZORPAY_MONTHLY_PLAN_ID`, `SWITCHOS_RAZORPAY_ANNUAL_PLAN_ID` | Razorpay plan ids for ₹199/month and ₹1,999/year (annual optional) |
| `SWITCHOS_WORKER_ENABLED=true` | Run the 07:00 IST reminder email and 02:00 IST plan roll-forward on this instance (Postgres advisory locks keep them single-run) |

### Payments

- A subscription becomes active only from a Razorpay webhook whose `X-Razorpay-Signature` (HMAC-SHA256 of the raw body) matches; the browser's success callback only starts polling `GET /api/v1/billing`.
- Webhook events are stored once by `X-Razorpay-Event-Id`, so retries are harmless. No card or bank data ever reaches SwitchOS.
- Access: 3-day trial with no card, then active until the period end plus 3 days grace; the founding price lock is set to 12 months on first activation.

### Background jobs

Spring `@Scheduled` with Postgres advisory locks replaces the db-scheduler library named in the blueprint, which did not yet support Spring Boot 4. Email reminders go through the `EmailSender` interface, which sends by SMTP when `spring.mail.host` is set and only logs otherwise.

### Sign-in and security

- Email one-time code: 6 digits, 10-minute expiry, 5 tries, 3 codes per email per 15 minutes; only an HMAC of the code is stored.
- Google sign-in requires a verified Google email and links to an existing account with the same email.
- Sessions are stored in Postgres (`SESSION` cookie: httpOnly, Secure, SameSite=Lax). Every state-changing call needs the `X-XSRF-TOKEN` header matching the `XSRF-TOKEN` cookie; `GET /api/v1/auth/csrf` issues it.

## Frontend

```bash
cd frontend
npm install
npm run dev          # proxies /api/v1, /oauth2 and /login/oauth2 to SWITCHOS_API_ORIGIN (default http://localhost:8080)
npm run gen:api      # regenerate lib/api/schema.d.ts after ./build.sh test writes backend/target/openapi.json
npm run typecheck && npm run lint && npm run build
```
