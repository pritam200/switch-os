# switchos-content

Learning content for SwitchOS: tracks, topics, prerequisites, linked resources and practice problems. The app loads a validated snapshot of this repo as a **content release**; plans keep using their own release until the user's next re-plan.

## Rules

- **Link, never copy.** Resources are links. Problems are stored as platform + ID + title + URL only, never the problem text. The validator rejects any unknown field, so a pasted `statement:` fails the build.
- **No scraping** of sites whose terms forbid it (Glassdoor, AmbitionBox, GeeksforGeeks). roadmap.sh content is linked for orientation only.
- Prices are in INR (`price_inr`). Videos, playlists and courses need `recorded_year`.
- `verified: true` only after a curator has opened the link and checked it (title, free or paid, version).

## Layout

```
tracks/<track>/track.yaml    name, status, competencies with weights (must add up to 100) and target depth
tracks/<track>/topics.yaml   ordered topics: unit, competency, hours, importance, must, requires, learn, practice
shared/resources.yaml        every linked resource, referenced by id from topics
shared/problems.yaml         every practice problem, referenced as "<platform>:<id>"
companies/                   company profiles for interview sprints (coming)
```

Track `status` is one of `draft`, `early_access`, `complete`, `coming_soon`. Curation gaps (missing or unverified primary Learn resource, paid primary) are warnings for draft and early-access tracks and errors for complete tracks, so a track cannot be marked complete until it is fully curated.

## Validate locally

Needs a checkout of `switchos-app` next to this repo:

```bash
../switchos-app/backend/build.sh -q compile exec:java -Dexec.args="validate $(pwd)"
```

## Current state

| Track | Status | Topics | Hours | Checkpoints | Gaps |
| --- | --- | --- | --- | --- | --- |
| Java Backend | draft | 80 | 329 (313 must) | 74 | 20 curation warnings |
| Frontend (React) | early_access | 85 | 222 (188.5 must) | 71 | 37 curation warnings |
| DevOps / SRE | early_access | 72 | 246 (232 must) | 66 | 10 curation warnings |
| SDET | early_access | 58 | 214 (189 must) | 48 | 12 curation warnings |
| Fresher SDE | early_access | 76 | 434 (363 must) | 64 | 10 curation warnings |

All 251 practice problems are `verified: false` until someone opens each link (research prompt B). Resources marked `verified: false` need one click-through each (prompts A and D). No company profiles yet (prompt C). Research prompts and their attachments are in `research/`; `research/staging/` holds the per-track files that were merged into `shared/`.
