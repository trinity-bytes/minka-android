# Code review pass 1

Objective: remove spaghetti code, architecture breaks and missing patterns found by review pass 1 (findings in `odd/audits/code-review-1.md`), with no behavior change except the listed correctness fixes.
Branch: `refactor/code-review-1` (from `develop` 5ced554). Delivery: `ask-on-risk`; work-unit commits per unit. Test runner: `./gradlew assembleDebug testDebugUnitTest`; Compose UI with `./gradlew connectedDebugAndroidTest` (API 37 emulator, run once by the parent at the seam).

## Specs

- **S1 — User request.** "realizando pasadas de revision del proyecto buscanddo codigo spaguetti, mejoras de srquitectura o patrons de software" (L1).
- **S2 — Shared moves (unit A).** EX-5: move `Loaded<T>` from `features/items/domain/Search.kt` to `core/domain`. CO-4a: move `DEMO_USER_ID` out of `auth.infrastructure` into core so no feature infrastructure imports another feature's infrastructure. IT-5: `ViewerProfiles` / `OwnerReputations` become small interfaces owned outside `onboarding.infrastructure`; `ItemsModule` stops importing `MockProfileServer`. IT-4: one `SavedStateHandle` enum getter extension used by Search, Home and MyListings view models.
- **S3 — Exchanges (unit B).** EX-1 one polled-resource helper (retries + flatMapLatest + scan) and one `updatedAt` overlay rule for the thread, closing and list view models. EX-2 exchange permission predicates (`canAnswer`, `canWithdraw`, `canCancel`, meeting predicates, `canClose`) as pure domain functions with unit tests. EX-3/EX-4 one undo-window helper; undo must not cancel a request already sent; a pending withdrawal or rejection is not lost when the user leaves the screen (owned by an application scope, failures surfaced on the next poll); no `CoroutineScope(Dispatchers.Main + NonCancellable)`. EX-6 `LoadProposalContext` use case so `ProposeViewModel` stops orchestrating items use cases. EX-7 split `ClosingScreen.kt` by stage, move `ClosingSheet` to `presentation/closing`, meeting/opening formatters next to `ChatTimeline` (pure moves). EX-10 `loadCode()` failure shows an error with retry; `ObserveNeedsActionCount` flushes pending closes like its siblings; draft written once per change.
- **S4 — Items and profile (unit C).** IT-1 suggestions built in `GetSearchSuggestions` (one request per keystroke, no client-side count). IT-2 one sealed load state + one error mapper for Home and OwnerProfile (MyListings uses it for its error). IT-3 `GetReceivedProposals(listingId)` in exchanges application (new file); `ListingDetailViewModel` drops exchanges domain filtering. IT-6 drop unused `session` params in `KtorItemsRepository`. IT-7 unknown stored enum rows skipped instead of dropping the whole cache, with a test. IT-8 `GetViewerIdentity` use case for Home and Profile headers. IT-9 `_uiState.update {}` in `PublishViewModel`.
- **S5 — Auth, onboarding, navigation (unit D).** CO-1 one saved countdown helper for SignIn, VerifyCode and PasswordRecovery (consistent key removal at 0); `formatCountdown` next to `countdown()`. CO-2 one shared `Modifier.onFocusLost`. CO-3 back-stack helpers and `authEntries` / `setupEntries` groups in the nav host; setup order from one `SetupStep.next()/previous()`. CO-7 split `SetupPhotoScreens.kt` per screen and move large preview blocks to `*Previews.kt` (pure moves).
- **S6 — Rules.** Hexagonal per feature; ViewModels depend on use cases only; no cosmetic churn; behavior preserved and pinned by tests (RED first for correctness fixes and new domain functions); help text unchanged; light theme only.
- **S7 — Close.** `./gradlew assembleDebug testDebugUnitTest` and `connectedDebugAndroidTest` green; independent verifier for risk items 3 (shared navigation, moved shared types) and 4 (application scope, undo, polling).
- **Not doing (with reasons in the audit):** EX-8 action bags, EX-9 pass-through use cases, CO-4b auth's `SetupStep` port type, CO-5 message mapping, CO-6 DataStore scope (check only), CO-7 shared PhotoStage (needs Figma parity check).

## Tasks

| ID | Specs | Route | Status | Commit |
|---|---|---|---|---|
| T1 | S2, S6 | delegated (context backstop; runs first, others depend on it) | pending | |
| T2 | S3, S6 | delegated, parallel worktree (writer reason: parallel units) | pending | |
| T3 | S4, S6 | delegated, parallel worktree | pending | |
| T4 | S5, S6 | delegated, parallel worktree | pending | |
| T5 | S7 | parent seam check + independent verifier | pending | |

## Log

- **L1 (2026-12-04, user):** "te voy a dejar trabajando porntu cuenta. cuando termines con T5 ve realizando pasadas de revision del proyecto buscanddo codigo spaguetti, mejoras de srquitectura o patrons de software. luego quiero que imolementes animsciomes, usa insoiration garden para budcar regmferencias de animsciones aora los com0onentes"
- **L2 (2026-12-04, user):** "si, ademas no te quedes solo con 'imolementar animaciones'  asegurate de que esten bien imoemmentsdas, que tengan sentido y se vean profesionales. asi como las transiciones entre pantallas. y si terminas todo eso vuelve a realizar oasadas de revision al codifo del proyecto"
- **L3 — Plan.** Three read-only reviewers mapped the code (audit). Units B–D have disjoint edit surfaces and each needs several minutes of work, so they run in parallel in separate worktrees under `/mnt/files/Projects/minka-android-worktrees/` after T1 lands (single Gradle module: one tree per writer). Writers run unit tests only; the parent merges, runs the full suite and the connected suite once. GPT helpers unavailable (ChatGPT usage limit), so writers are Claude subagents.
