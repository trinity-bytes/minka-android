# Motion: component animations and screen transitions

Objective: purposeful, professional motion across the app and its screen transitions, following `odd/audits/motion.md` (audit + inspiration garden references).
Branch: `feat/motion` (from `develop` c9c9b35). Delivery: `ask-on-risk`; work-unit commits per unit. Test runner: `./gradlew assembleDebug testDebugUnitTest`; Compose UI with `./gradlew connectedDebugAndroidTest` on the API 37 emulator (parent runs the full suite at the seam).

## Specs

- **S1 — User request.** "quiero que imolementes animsciomes, usa insoiration garden para budcar regmferencias de animsciones aora los com0onentes" (L1) and "no te quedes solo con 'imolementar animaciones'  asegurate de que esten bien imoemmentsdas, que tengan sentido y se vean profesionales. asi como las transiciones entre pantallas." (L2). Every animation has a stated purpose (feedback, continuity, state change, hierarchy, or a sparing success moment); the audit's reject list is honored.
- **S2 — Motion system (U1).** `core/designsystem/motion/` holds the tokens and helpers of audit §1: motionScheme specs for spatial vs effects, the few duration tokens, fade-through, shimmer `MinkaBone` (replaces the three `Bone` copies), reduced-motion local (`ANIMATOR_DURATION_SCALE == 0`, observed), a press-scale modifier for cards/rows without M3 press feedback, and the shared-element scaffolding (`LocalMinkaSharedScope` + `Modifier.minkaSharedPhoto(key)` that is a no-op when no scope or reduced motion). Buttons use M3 Expressive press (shape morph) instead of a custom scale. Badge appear/number change and other design-system component motion from audit §3 (items 2, 11, 12, 13 where they live in core). Fix `PublishResultPages` badge (audit §5). Tabular numerals on badges and counters.
- **S3 — Screen transitions (U2).** Audit §2 table: fade-through on tab switch; shared-axis X push/pop; predictive back; slide-up modal for Publish/Propose/Closing/Rate; fade-through for completion screens and `replaceAll` to Home; panes in list-detail do not move, detail pane cross-fades; listing photo shared element only on compact, provided by wrapping the shell `NavDisplay` in `SharedTransitionLayout` and providing `LocalMinkaSharedScope`. One definition per relation in `core/designsystem/motion/NavMotion.kt`.
- **S4 — Exchanges and chat motion (U3).** Audit §3 items 3, 4, 6, 7, 8, 9 in `features/exchanges/presentation/**`.
- **S5 — Items, onboarding, auth, profile motion (U4).** Audit §3 items 5, 10, 13 (gallery dots if in items), 15, 16, filter-chip `animateItem`, loading → content cross-fade, empty/error rise once, and applying `Modifier.minkaSharedPhoto` on `ListingCard` and the first `DetailGallery` page.
- **S6 — Quality bar.** Reduced motion respected everywhere through the helpers; animate graphicsLayer/alpha, not layout, in lists; no motion on keyboard-heavy fields; interruptible; no animation on first composition where the audit says so. Tests assert end states with `mainClock.autoAdvance = false` + `advanceTimeBy`, and the reduced-motion path; no frame-exact assertions.
- **S7 — Close.** `./gradlew assembleDebug testDebugUnitTest` and `connectedDebugAndroidTest` green; emulator screen recordings reviewed (tab switch, push/pop, predictive back, publish flow, chat send/receive, closing success, rating, Home cold load) at 1.0 and with `animator_duration_scale 0`; 200 % font scale check on the animated components; a final `review-animations` pass.

## Tasks

| ID | Specs | Route | Status | Commit |
|---|---|---|---|---|
| T1 | S2, S6 | delegated (context backstop; others depend on it) | done; unit green; core connected 45/0 | 859445b |
| T2 | S3, S6 | delegated, parallel worktree `motion-nav` | running | |
| T3 | S4, S6 | delegated, parallel worktree `motion-exchanges` | running | |
| T4 | S5, S6 | delegated, parallel worktree `motion-items` | running | |
| T5 | S7 | parent seam check, emulator recordings, review-animations pass | pending | |

## Log

- **L1 (2026-12-04, user):** "luego quiero que imolementes animsciomes, usa insoiration garden para budcar regmferencias de animsciones aora los com0onentes"
- **L2 (2026-12-04, user):** "si, ademas no te quedes solo con 'imolementar animaciones'  asegurate de que esten bien imoemmentsdas, que tengan sentido y se vean profesionales. asi como las transiciones entre pantallas. y si terminas todo eso vuelve a realizar oasadas de revision al codifo del proyecto"
- **L3 — Plan.** Audit found almost no motion today and one wrong transition (tab switch plays push). Parent adjustments to the audit: buttons keep M3 Expressive press instead of a custom scale; shared-element scaffolding lives in the motion system so navigation (U2) and items (U4) don't edit the same files. Garden pages fetched for principles (audit "Garden references"). U1 first, then U2–U4 in parallel worktrees.
- **L4 — T1 committed** (859445b). Motion package `core/designsystem/motion/` (MinkaMotion tokens, minkaSpatialSpec/minkaEffectsSpec returning snap when reduced, LocalReducedMotion from ANIMATOR_DURATION_SCALE via ContentObserver, fadeThrough, minkaPressScale, minkaRiseIn, MinkaBone, MinkaSharedScope/LocalMinkaSharedScope/minkaSharedPhoto, tabularNumerals). MinkaButton uses `ButtonDefaults.shapes()`; nav badge pop + vertical number cross-fade; PublishResultPages badge fixed; three Bones replaced. Core connected 45/0 (19 new). Left to T4: PagerDots, FiltersButton count. T2–T4 launched in parallel worktrees off 859445b; full connected suite at the seam (MinkaButton change touches every screen).
