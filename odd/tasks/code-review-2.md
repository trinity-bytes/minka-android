# Code review pass 2

Objective: second review round after review pass 1 and the motion feature: spaghetti code, architecture and pattern improvements, plus the follow-ups left by pass 1 and motion.
Branch: `refactor/code-review-2` (from `develop` e0a3630). Delivery: `ask-on-risk`; work-unit commits per unit. Test runner: `./gradlew assembleDebug testDebugUnitTest`; Compose UI with `./gradlew connectedDebugAndroidTest` (API 37 emulator, parent runs it at the seam).

## Specs

- **S1 — User request.** "y si terminas todo eso vuelve a realizar oasadas de revision al codifo del proyecto" (L1).
- **S2 — Scope.** Findings in `odd/audits/code-review-2.md` accepted in `## Tasks`; known follow-ups from `odd/tasks/code-review-1.md` L4–L6 and `odd/tasks/motion.md` L5–L8 confirmed or refuted.
- **S3 — Rules.** Same as pass 1 S6: hexagonal per feature, ViewModels depend on use cases only, no cosmetic churn, behavior preserved and pinned by tests (RED first for correctness fixes), light theme only, motion through the motion package.
- **S4 — Close.** `./gradlew assembleDebug testDebugUnitTest` and `connectedDebugAndroidTest` green; independent verifier for named high-risk items.

## Tasks

| ID | Specs | Route | Status | Commit |
|---|---|---|---|---|
| T0 | S2 | three read-only reviewers (Herdr gentle-shell, gpt-6.2-sol) | done | audit `odd/audits/code-review-2.md` |
| T1 | S2–S4 | U1 exchanges: EX2-1 (own commit, verifier), EX2-2, EX2-3+CO2-1, EX2-4, EX2-5, F4 check — delegated (parallel), worktree `cr2-exchanges` | running | |
| T2 | S2–S4 | U2 items + profile: IT2-1..IT2-7, CO2-6 — delegated (parallel), worktree `cr2-items` | running | |
| T3 | S2–S4 | U3 core + navigation + onboarding: CO2-2..CO2-5 (+EX2-6, IT2-6) — delegated (parallel), worktree `cr2-core` | running | |
| T4 | S4 | parent merge, full connected suite, independent verifier for EX2-1 | pending | |

## Log

- **L1 (2026-12-04, user):** "si, ademas no te quedes solo con 'imolementar animaciones'  asegurate de que esten bien imoemmentsdas, que tengan sentido y se vean profesionales. asi como las transiciones entre pantallas. y si terminas todo eso vuelve a realizar oasadas de revision al codifo del proyecto"
- **L2 — Start.** Motion merged into develop (e0a3630). Three gentle-shell reviewers (exchanges, items+profile, core+navigation+auth+onboarding) map pass 2 findings, with the motion code and the known follow-ups as focus.
- **L3 — Triage.** Reports in; parent confirmed EX2-1 (offline scan or forget can be overwritten by a flush's stale snapshot) and EX2-2 (resumed stale timer claims a replacement action) in code. Duplicates merged (app scope handler EX2-3/CO2-1; chrome timer EX2-6/IT2-6/CO2-3; ProfileDto IT2-5/CO2-6). Three units with disjoint surfaces launched as parallel gentle-shell writers in worktrees (writer reason: parallel independent units, each several files); emulator runs serialized with `flock`. F4: both reviewers found retry covered by `ClosingViewModelTest` and `ClosingContentTest`; U1 only confirms by mutation.
- **L4 — ChatGPT limit again.** All three gentle-shell writers stopped on the Subscription Sharing usage limit: U1 had EX2-1 (aa1c265), EX2-2 (cecc71a), EX2-3+CO2-1 (14813f7) committed and EX2-4 drafted; U2 and U3 had uncommitted drafts. Continued by Claude sonnet writers in the same worktrees (handoff: treat drafts as unverified, prove RED by reverting the production hunk).
