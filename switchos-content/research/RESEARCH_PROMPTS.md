# SwitchOS content research prompts

Run each prompt with your research agents. Paste the output back into the chat as-is; I convert it, run the content validator and load it.

Ground rules for every prompt (these are already inside each prompt):

- Open every link. Mark something `verified: true` only if the agent actually opened the page and it matched.
- Link to resources, never copy them. No pasted problem statements, question text, course notes or screenshots.
- Free, legal, current sources first. No pirated PDFs, Telegram dumps or "leaked question" sites.
- Return the exact output format asked for, so it loads without hand edits.

| # | Prompt | Fixes | Attach |
| --- | --- | --- | --- |
| A | Primary resources for 20 Java Backend topics | "20 topics have no main learning resource" | `research/java-backend-topics.txt` (optional) |
| B | Verify the 112 practice problems | "112 problems not checked" | `shared/problems.yaml` |
| C | Company interview data | "No company data, sprints show coming soon" | `research/java-backend-topics.txt` |
| D | Verify every unverified resource link | Resource links still marked verified: false (all tracks) | `research/urls-to-verify.txt` |
| E | Expert review of checkpoint quizzes (after I write them) | Quiz correctness | the checkpoint YAML files I send |

---

## Prompt A: primary learning resource for 20 Java Backend topics

```text
You are curating learning resources for an Indian job-switch prep product for Java backend engineers (1–8 years experience, preparing for product companies, GCCs and startups in India). The product LINKS to resources; it never copies them.

For EACH topic below, find:
- 1 PRIMARY resource: the single best place to learn this topic well enough to explain it in an interview.
- Up to 2 ALTERNATES: a different format (e.g. video if primary is text) or a deeper source.

Rules:
1. Open every URL yourself. Only report resources you actually opened today. If a page is paywalled, gone, redirects to something else or needs login to read, do not use it.
2. Prefer, in order: official docs (spring.io, docs.oracle.com, dev.java, postgresql.org, kafka.apache.org, kubernetes.io, opentelemetry.io), well-known free engineering writing (Baeldung, Martin Fowler, vendor engineering blogs, Vlad Mihalcea), free university or conference talks (YouTube: InfoQ, Devoxx, Spring I/O, SpringOne), then reputable free courses.
3. Content must be current: Java 17/21+, Spring Boot 3.x/4.x, Spring Framework 6/7. Reject anything teaching javax.* packages, WebSecurityConfigurerAdapter, or Spring Boot 2 as current.
4. A paid resource (book or course) may be an ALTERNATE, never PRIMARY. Give its price in INR if shown.
5. No pirated copies, no Telegram/Drive links, no "interview question dump" sites.
6. For video, give the specific video or playlist URL, not a channel.

Topics (slug | title):
java-jvm | JVM: memory areas, class loading, GC (G1, ZGC), heap/thread dumps, JFR profiling
spring-core | Spring core: IoC, DI, bean lifecycle, scopes, proxies, AOP
spring-mvc-rest | Spring MVC REST: controllers, validation, @ControllerAdvice, ProblemDetail, API versioning
spring-testing | Testing: JUnit 5, Mockito, test slices, Testcontainers
spring-reactive-webflux-basics-and-when | Reactive/WebFlux basics and when not to use it (vs virtual threads)
api-grpc-and-graphql-vs-rest | gRPC and GraphQL vs REST
db-sql-querying | SQL querying: joins, group by, subqueries, window functions
db-schema-design-and-normalisation | Schema design and normalisation
db-replication-and-partitioning-sharding | Replication and partitioning/sharding
db-connection-pooling | Connection pooling (HikariCP) and DB performance tuning
msg-spring-kafka-in-practice | Spring Kafka in practice: retries, DLT, idempotent consumers, rebalancing
ms-resilience | Resilience: timeouts, retries, circuit breaker, bulkhead (Resilience4j)
ms-observability | Observability: structured logs, Micrometer metrics, OpenTelemetry tracing
ms-docker-kubernetes-basics-ci-cd | Docker, Kubernetes basics, CI/CD
hld-scalability | Scalability: stateless services, horizontal scaling, consistent hashing
hld-cap-pacelc-consistency-models-quorum | CAP/PACELC, consistency models, quorum, leader election/Raft (intro)
hld-india-flavoured-cases | India-flavoured cases: UPI-style payments, food delivery, flash sale
hld-mock-hld-interviews | Mock HLD interviews (timed, recorded, peer or paid)
behavioural-walk-me-through-your-system | "Walk me through your system" project deep-dive narrative
behavioural-offer-handling-in-india | Offer handling in India: notice period, buyouts, counter-offers, negotiation

Return ONLY this YAML, nothing else:

resources:
  - id: <short-kebab-case-unique-id, e.g. spring-docs-core-beans>
    title: "<exact page or video title>"
    url: <exact URL you opened>
    provider: <site or author, e.g. Spring, Baeldung, InfoQ>
    type: <docs | article | video | course | book | interactive>
    language: <en | hi>
    free: <true | false>
    price_inr: <number, only if free is false>
    recorded_year: <year, only for video/course>
    version_tag: "<e.g. Spring Boot 3.4, Java 21, only if the page names a version>"
    verified: true
mapping:
  - topic: <slug from the list>
    primary: <resource id>
    alternates: [<resource id>, <resource id>]
    why: "<one sentence: why this is the best primary for an Indian backend dev preparing for interviews>"
not_found:
  - topic: <slug>
    reason: "<what you searched and why nothing qualified>"
```

---

## Prompt B: verify the 112 practice problems

Attach `shared/problems.yaml` from the content repo.

```text
Attached is a YAML list of LeetCode problems (platform, id, title, url). For EVERY entry:
1. Open the URL.
2. Confirm the page is the problem with that exact number and title.
3. Record the difficulty shown on the page (easy / medium / hard) and whether it is premium-only (locked for free users).
4. If the URL is wrong but the problem exists, give the correct URL. If the problem no longer exists, say so.

Do NOT copy the problem statement, examples or constraints. Only the fields below.

Return ONLY this YAML, one entry per input problem, same order:

problems:
  - platform: leetcode
    id: "<number as string>"
    title: "<exact title on the page>"
    url: <correct URL>
    difficulty: <easy | medium | hard>
    premium: <true | false>
    verified: <true if you opened it and it matched, else false>
    note: "<only if something was wrong or changed>"
```

---

## Prompt C: company interview data (enables interview sprints)

Attach `research/java-backend-topics.txt`. Run it once per batch of 3–5 companies. Start with:

- Product: Flipkart, Swiggy, Zomato, PhonePe, Razorpay, CRED, Meesho, Atlassian (India), Uber (India), Amazon (India SDE-2)
- GCC: JPMorgan Chase, Goldman Sachs, Walmart Global Tech, Target, Intuit
- Service and consulting (lateral): TCS Digital, Infosys Specialist Programmer, Thoughtworks

```text
You are building an evidence-based summary of what Java backend interviews at a company in India cover, for engineers with 2–8 years of experience. The output decides which topics a candidate practises in a 3–14 day "interview sprint", so it must be factual and sourced.

Company: <COMPANY NAME>
Role scope: backend / SDE-2 / senior software engineer roles in India using Java (or language-agnostic backend loops)
Time window: interview experiences dated January 2024 to today only

Rules:
1. Use only PUBLIC interview-experience write-ups: LeetCode Discuss interview posts, GeeksforGeeks interview experiences, Medium/personal blogs, Glassdoor and AmbitionBox interview reviews, public YouTube walkthroughs by the candidate. Open each one.
2. Each distinct candidate report counts once. Do not count reposts or aggregator copies of the same report.
3. NEVER copy question text, code or problem statements. Classify each report only by WHICH TOPICS were tested, using the topic slugs in the attached list. If a report mentions something not in the list, put it under unmapped.
4. Skip any report that says it is under NDA or that reproduces confidential material.
5. Need at least 3 distinct reports for the company. If fewer exist, say so and stop.
6. Rounds: describe the typical loop in short neutral phrases (e.g. "Online assessment: 2 DSA problems, 90 min", "Machine coding: 90 min", "HLD", "Hiring manager"), based on what most reports describe.

Return ONLY this, nothing else:

# sources (one line per distinct report: date | site | URL | role | years of experience)
# 2025-03 | LeetCode Discuss | https://... | SDE-2 | 4
# ...
slug: <company-kebab-case, e.g. flipkart>
name: <Company name>
type: <product | gcc | service | startup>
rounds:
  - "<round description>"
source_count: <number of distinct reports used>
topic_frequencies:
  <topic-slug>: <number of reports in which this topic was tested; never more than source_count>
unmapped:
  - "<topic tested that is not in the slug list>: <count>"
```

---

## Prompt D: verify resource links for Frontend, DevOps/SRE, SDET and Fresher SDE

Attach `research/urls-to-verify.txt` (every resource still marked verified: false, as id | url). Split it into 2–4 agent runs if needed.

```text
Attached is a list of URLs grouped by career track (frontend, devops-sre, sdet, fresher-sde). They are candidate learning resources for an Indian job-switch prep product that LINKS to resources and never copies them.

For EVERY URL:
1. Open it.
2. Record: the exact page title, the provider (site or author), the type (docs | article | video | course | book | interactive | problem_set | tool), free or paid (and INR price if paid), and whether it is current (for frameworks/tools, name the version it teaches, e.g. React 19, Playwright 1.5x, Kubernetes 1.3x).
3. Mark status:
   - ok: loads, is what the URL suggests, is free to read or clearly priced, and is current
   - outdated: loads but teaches a version that is 2+ major versions old or deprecated practices
   - paywalled: needs payment or login to read the main content
   - broken: 404, redirect to unrelated page, or domain gone
4. If status is outdated or broken, suggest one replacement URL you opened that covers the same thing (official docs first).

Do NOT copy page content. Only the fields below.

Return ONLY this YAML:

results:
  - track: <frontend | devops-sre | sdet | fresher-sde>
    url: <the URL from the list>
    status: <ok | outdated | paywalled | broken>
    title: "<exact title>"
    provider: <provider>
    type: <type>
    free: <true | false>
    price_inr: <number, only if paid>
    version_tag: "<version taught, if applicable>"
    replacement_url: <only if outdated or broken>
    replacement_title: "<only if replacement given>"
```

---

## Prompt E: expert review of checkpoint quizzes

I am writing the 5-question checkpoint quizzes myself (one per must-cover topic, about 50 for Java Backend first). When I send you a batch of checkpoint YAML files, run this on each batch.

```text
You are a senior Java backend engineer and interviewer in India reviewing multiple-choice checkpoint quizzes. Each quiz has 5 questions; `answer` is the 0-based index of the correct option.

For every question, check:
1. Is the marked answer definitely correct for current Java 21+/Spring Boot 3.x/4.x behaviour?
2. Is exactly one option correct (no second defensible answer)?
3. Is the explanation accurate and does it teach why?
4. Is the question about understanding an interviewer would probe, not trivia?

Return ONLY this YAML, listing only questions that need a change:

issues:
  - topic: <topic slug from the file>
    question: <1-5>
    problem: <wrong_answer | ambiguous | wrong_explanation | trivia | outdated>
    detail: "<what is wrong>"
    fix: "<corrected answer index, option text or explanation>"
summary: "<n quizzes reviewed, n issues>"
```

---

## What happens with your output

| Output | What I do |
| --- | --- |
| A | Add resources to `shared/resources.yaml`, set `learn.primary` and `alternates` on the 20 topics, re-run the validator; the 20 warnings should go to 0 |
| B | Replace `shared/problems.yaml` with verified entries and difficulty; drop or replace problems that no longer exist |
| C | Add `companies/<slug>.yaml` per company, keeping your sources block as comments; sprints switch on for companies with 3+ reports |
| D | Build the resource lists for the 4 new tracks from the `ok` links and replacements |
| E | Apply the fixes to the checkpoint files |
