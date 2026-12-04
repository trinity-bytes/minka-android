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
| T1 | S2–S4 | U1 exchanges: EX2-1 (own commit, verifier), EX2-2, EX2-3+CO2-1, EX2-4, EX2-5, F4 check — delegated (parallel), worktree `cr2-exchanges` | done; verifier PASS | aa1c265, cecc71a, 14813f7, 7b94008, d09394c, 49d65c1 |
| T2 | S2–S4 | U2 items + profile: IT2-1..IT2-7, CO2-6 — delegated (parallel), worktree `cr2-items` | done | 69c8325, 6990f5b, 82be7e4, 084b26c, 79443b0 |
| T3 | S2–S4 | U3 core + navigation + onboarding: CO2-2..CO2-5 (+EX2-6, IT2-6) — delegated (parallel), worktree `cr2-core` | done | 8c53f7f, a7dcb42, 9831e1f |
| T4 | S4 | parent merge, full connected suite, independent verifier for EX2-1 | done; unit 590/0/0, connected 257/0, rotation check | fd075ff, 3e5ec9c, 2fd08b9 |

## Log

- **L1 (2026-12-04, user):** "si, ademas no te quedes solo con 'imolementar animaciones'  asegurate de que esten bien imoemmentsdas, que tengan sentido y se vean profesionales. asi como las transiciones entre pantallas. y si terminas todo eso vuelve a realizar oasadas de revision al codifo del proyecto"
- **L2 — Start.** Motion merged into develop (e0a3630). Three gentle-shell reviewers (exchanges, items+profile, core+navigation+auth+onboarding) map pass 2 findings, with the motion code and the known follow-ups as focus.
- **L3 — Triage.** Reports in; parent confirmed EX2-1 (offline scan or forget can be overwritten by a flush's stale snapshot) and EX2-2 (resumed stale timer claims a replacement action) in code. Duplicates merged (app scope handler EX2-3/CO2-1; chrome timer EX2-6/IT2-6/CO2-3; ProfileDto IT2-5/CO2-6). Three units with disjoint surfaces launched as parallel gentle-shell writers in worktrees (writer reason: parallel independent units, each several files); emulator runs serialized with `flock`. F4: both reviewers found retry covered by `ClosingViewModelTest` and `ClosingContentTest`; U1 only confirms by mutation.
- **L4 — ChatGPT limit again.** All three gentle-shell writers stopped on the Subscription Sharing usage limit: U1 had EX2-1 (aa1c265), EX2-2 (cecc71a), EX2-3+CO2-1 (14813f7) committed and EX2-4 drafted; U2 and U3 had uncommitted drafts. Continued by Claude sonnet writers in the same worktrees (handoff: treat drafts as unverified, prove RED by reverting the production hunk).
- **L5 — Units done.** U1: EX2-1 one `pendingCloseLock` for every queue write (no re-entry), EX2-2 per-action identity, EX2-3/CO2-1 `SendUndoAction` boundary + reporting handler, EX2-4 `rememberOneShotSettle`, EX2-5 divider modifier; F4: mutating the retry wiring makes `ClosingContentTest` and `ClosingViewModelTest` fail (evidence only). Independent verifier (Claude sonnet) PASS on all four checks; its probes (c) second flush + scan and (d) cancelled flush added by the parent as `ClosingSyncTest` regressions (49d65c1; 3 failures on the base repository, green on the fix). U2: all IT2 findings fixed; IT2-1 RED observed by the parent (2 new VM tests fail with the old ViewModel); IT2-7 has no committed test (drag test was racy; probe showed currentPage 1 vs settledPage 0 mid-drag). U3: chrome waits for the displayed scene to resume, Welcome intro above the pager, rendered-frame nav tests, strength meter; shell entries re-keyed `(tab, contentKey)` with `ShellTabMetadata`. Lessons: comma-separated `class=` runs only the first class; a hung instrumentation held the emulator lock 19 min (now `timeout 900`). Merged into `refactor/code-review-2`; `assembleDebug testDebugUnitTest compileDebugAndroidTestKotlin` 590/0/0, `git diff --check` clean.
- **L6 — Closed.** Full `connectedDebugAndroidTest` 257/0 on the merged branch. Rotation check on the emulator for the re-keyed shell entries: Inicio detail survives portrait → landscape → portrait; an open Intercambios thread survives rotation and a tab switch on the rail. Worktrees and unit branches removed. Open follow-ups: IT2-7 without a committed test (racy drag); B1 transition visibility on a real device (motion L8).
