# Code review pass 2 — audit

Three read-only reviewers (gentle-shell, gpt-6.2-sol) on `develop` e0a3630, after review pass 1 and the motion feature. Reports kept verbatim below; the parent triage comes first.

## Triage (parent)

Parent spot checks: EX2-1 confirmed in `KtorExchangesRepository.kt` (`closeOffline` and `forgetPendingClose` read-modify-write the queue outside `flushLock`); EX2-2 confirmed in `UndoWindow.kt` (a resumed timer calls `claim()` after `start` installed a new action).

| Unit | Findings | Risk |
|---|---|---|
| U1 exchanges | EX2-1 pending-close queue under one lock (own commit); EX2-2 undo token; EX2-3 + CO2-1 send-path exception boundary and app-scope handler; EX2-4 reduced-motion keys on one-shots; EX2-5 day-divider modifier; F4 mutation check of the existing retry tests | EX2-1: item 4 (concurrency) → independent verifier |
| U2 items + profile | IT2-1 per-tab load state; IT2-2 crossfade render states; IT2-3 one cover registration; IT2-4 keep recognized `wants`; IT2-5 + CO2-6 items-owned profile projection; IT2-7 gallery `settledPage` | none named |
| U3 core + navigation + onboarding | CO2-3 + EX2-6 + IT2-6 chrome driven by the transition's settled state; CO2-2 Welcome intro owned above the pager; CO2-4 transition tests that tell fade from travel; CO2-5 strength meter segment targets | none named |

Not taken: the "not worth changing" lists of each report stand.


---


# Exchanges — code review pass 2

Ranked by benefit/cost. Paths below are relative to `app/src/main/java/com/trinitybytes/minka/`. Static review; tests named below were inspected, not run.

### EX2-1 — High · correctness — Pending-close writes can overwrite one another
**Evidence:** `features/exchanges/infrastructure/KtorExchangesRepository.kt:145–197`; `features/exchanges/infrastructure/ExchangesCache.kt:48–57`. The mutex serializes two flushes but not `closeOffline` or `forgetPendingClose`; all three read and replace the same per-viewer list. A flush can read A, suspend in HTTP while an offline scan appends B and returns `PendingSync`, then overwrite B with its stale snapshot. The app can tell the user a scan was saved and never send it.
**Change (~45–75 lines including tests):** Serialize all queue read/modify/write operations through the same repository mutex; do not nest acquisition. Gate the flush response in a test, enqueue another exchange concurrently, then prove the second scan survives and syncs. **Coverage:** `ConcurrentCloseFlushTest` checks flush vs. flush, and `ClosingSyncTest` checks ordinary sync/retry; neither covers another writer during a flush.

### EX2-2 — Medium · correctness — A stale undo timer can claim a replacement action
**Evidence:** `core/coroutines/ApplicationScope.kt:23–28`; `features/exchanges/application/UndoWindow.kt:19–26,39–55`. On `Dispatchers.Default`, a timer can resume from `delay` and wait for the monitor while `start` flushes the old action and installs a new one. Cancelling the old job does not stop its already-resumed, non-suspending `claim()`, which can take the replacement before its undo window elapses.
**Change (~25–45 lines):** Give each pending action a unique token and only claim under the lock if that token still owns the slot. Test a stale expiry arriving after a replacement. **Coverage:** `UndoWindowTest` covers sequential replacement/expiry on the test scheduler; `ExchangesViewModelTest` and `ExchangeThreadViewModelTest` exercise public undo/leave behavior, not this interleaving.

### EX2-3 — Medium · correctness — Application-owned undo sends can crash the process
**Evidence:** `core/coroutines/ApplicationScope.kt:23–28`; `features/exchanges/application/UndoWindow.kt:23–26,46`; `features/exchanges/presentation/list/ExchangesViewModel.kt:139–151`; `features/exchanges/presentation/thread/ExchangeThreadViewModel.kt:205–217`. Confirms pass-1 F2: `SupervisorJob` isolates siblings but does not handle uncaught `launch` failures. Normal `Outcome.Failure` is handled; an exception before the HTTP outcome exists (e.g. session flow read) also bypasses the optimistic-state reset.
**Change (~35–60 lines):** Route both undo send paths through the same non-cancellation exception boundary, log the cause and invoke the existing failure cleanup; rethrow cancellation. Add a reporting `CoroutineExceptionHandler` to the shared scope as a final safeguard, not as recovery. **Coverage:** `UndoWindowTest` covers normal expiry/flush; no throwing-send or application-scope reporting probe identified.

### EX2-4 — Medium · pattern — Exchange one-shot motion captures the old accessibility setting
**Evidence:** `features/exchanges/presentation/closing/ClosingCompleted.kt:194–211`, `closing/ClosingStages.kt:176–183`, `list/ExchangeRow.kt:194–204`, `components/ExchangeStepper.kt:182–192`, and `rating/RateScreen.kt:290–307` (all under `features/exchanges/presentation/`). These one-shots repeat the remembered `Animatable`/effect pattern but omit reduced motion from their effect keys. Enabling it during a delayed success pop or active star pop leaves the old job/spec running; the QR reveal can start with motion even if reduction was enabled while waiting for the code.
**Change (~55–90 lines):** Share the small draw-only settle primitive where the one-shot semantics match (badge/check/success), with cancellation and `snapTo(1f)` on reduction; keep QR readiness and star selection policies local, but key their effects on reduction too. Turning motion back on must not replay a completed effect. **Coverage:** `ExchangesMotionTest` covers initial reduced mode for code, stepper, success and stars, not changing reduction while composed.

### EX2-5 — Low · correctness — Chat computes a day-divider animation but never applies it
**Evidence:** `features/exchanges/presentation/thread/ExchangeThreadScreen.kt:553–585`. `animateItem` assigns a fade spec specifically to `ChatItem.Day`, but the generated modifier reaches only text/outgoing bubbles. Day rows therefore snap on insertion and do not receive placement animation.
**Change (~10–20 lines):** Pass the modifier to the divider's item root; build it only for row types that actually consume it. **Coverage:** `ExchangeThreadChatTest.theChatShowsTheDayReadAndTheStepChips` checks divider presence; `ExchangesMotionTest` checks bubble motion, not a divider inserted at a day boundary.

### EX2-6 — Low · pattern — Shell chrome guesses when exchange navigation settles
**Evidence:** `navigation/MinkaShell.kt:270–290,351–368`; `core/designsystem/motion/NavMotion.kt:149–153,212–226`; `core/designsystem/motion/MinkaMotion.kt:17–20`. A fixed 220 ms delay stands in for transition completion even when an exchange modal exits in 150 ms; it also cannot account for predictive progress or an interrupted transition. This leaves returning chrome late or dependent on timing conventions across two files.
**Change (~35–65 lines):** Drive delayed reappearance from the actual NavDisplay transition's settled/idle signal at the shell boundary; keep hiding and reduced-motion paths immediate. **Coverage:** `MinkaShellTest.aPushedScreenHidesTheNavigationBarAndThePublishAction` and `NavMotionTest.aPushedScreenReplacesTheOneBelowAndBackReturnsToIt` cover visibility/navigation endpoints, not chrome relative to modal/predictive completion.

### Pass-1 follow-up disposition
- **ApplicationScope:** Confirmed, EX2-3.
- **`codeFailed` retry:** The behavior is present and has both VM failure→retry→success coverage (`ClosingViewModelTest`, “a code that could not be loaded says so and loads again on retry”) and rendered-button wiring coverage (`ClosingContentTest.aCodeThatCouldNotLoadOffersToTryAgain`). The missing *observed RED* is historical evidence, not a current missing test or a reason to rewrite the implementation.
- **Unknown `wants` and `MockItemsServer` → `ProfileDto`:** Both still exist (`features/items/infrastructure/RoomListingCache.kt:102`, `MockItemsServer.kt:17,25`), outside exchanges ownership; the former can affect proposal context through `LoadProposalContext`. Items should skip unknown optional `wants` entries without discarding the listing, and move the mock profile projection to the adapter boundary so Items consumes only the fields it needs. No evidence that exchanges directly imports the onboarding DTO.

## Not worth changing
- `LocalMinkaSharedScope` is bounded to the decorated entry, keyed by both scopes and explicitly absent in expanded panes (`MinkaShell.kt:380–388`); exchanges does not retain it. Keep the listing-gallery shared-element policy where it is.
- Chat bubble progress reads are already deferred to `graphicsLayer` and semantics (`ChatComponents.kt:254–269`), not composition. `ExchangesMotionTest.anOutgoingBubbleKeepsEnteringWhenTheServerConfirmsIt` advances frames to sample a range and continuity, not exact pixels or an exact per-frame curve; keep it.
- Chat does have a timeline rebuild on draft edits (`ExchangeThreadViewModel.kt:412–430`) and rescans seen bubble keys after recomposition (`ExchangeThreadScreen.kt:527–538`). Keep the existing state shape absent evidence of a long-history typing problem; isolate timeline inputs first if profiling shows one.
- Keep one-line use cases and cross-feature Nav3 route keys: they preserve the ViewModel and navigation boundaries without adding another dispatcher or facade.

---


# Pass 2 — Items and Profile

Ranked by value/cost. Source and test inspection only; no tests run. Paths below are relative to `app/src/main/java/com/trinitybytes/minka/`.

### IT2-1 — Medium · correctness — Profile reports a failed tab as empty
`features/profile/presentation/MyListingsViewModel.kt:127–151`, `MyListingsScreen.kt:173–177,237–250`. The global error is set only when all three requests fail. If drafts load but Active fails on first load, the Active tab shows the same empty state as a successful empty response (and a non-offline failure gets no banner). Track load/failure status per tab; show retry for the selected failed tab without data, and keep previously loaded data on refresh failure. **~65 lines.** `MyListingsViewModelTest` covers all-fail/retry and cached success; `MyListingsContentTest` covers empty/error rendering, not a mixed result.

### IT2-2 — Medium · correctness — Search cross-fade loses the outgoing content
`features/items/presentation/search/SearchViewModel.kt:236–248`, `SearchScreen.kt:195–212`. The transition retains an old phase but reads the newest payload: retry clears `state.error` immediately, so the outgoing error vanishes rather than fading; a failed refresh can likewise clear the outgoing list. Give `AnimatedContent` render states carrying their payload and use the phase as `contentKey`, so list updates within one phase do not restart the transition. Keep the motion spec in the shared helper rather than cloning it. **~40 lines.** `SearchMotionTest` checks settled loading→empty and filter count; `SearchContentTest` checks static states. Neither exercises retention on retry.

### IT2-3 — Medium · correctness — Detail temporarily registers two shared-photo targets
`features/items/presentation/detail/ListingDetailScreen.kt:135–168,199–225`, `DetailStates.kt:109–113`, `DetailGallery.kt:71–81`; `core/designsystem/motion/StateCrossfade.kt:17–18`, `SharedElements.kt:34–42`. A fast load can overlap the navigation push: the outgoing skeleton and incoming gallery both register `photo-<id>` in the same destination visibility scope while the phase cross-fades. That makes the match ambiguous just when the skeleton is meant to guarantee continuity. Give the destination one cover registration across loading→loaded; cross-fade the rest and hand off the gallery only after the cover transition settles. **~70 lines.** `ListingDetailScreenTest` checks the skeleton cover and loaded states independently; `NavMotionTest` uses stand-ins. Neither covers this overlap; add a controlled fast-load/navigation case.

### IT2-4 — Low · correctness — One unknown preference hides an otherwise valid cached listing
`features/items/infrastructure/RoomListingCache.kt:29–45,93–105`, `features/items/domain/Listing.kt:88–89`. Pass 1 F3 confirmed: one unknown `wants` value rejects the row in feeds, own lists, and detail. Keep recognized preferences and reject only if none remain, preserving the published-listing invariant. **~15 lines.** `ListingEntityMappingTest:57–60` explicitly asserts the current mixed-entry rejection; change that case and add an all-unknown case. `KtorItemsRepositoryTest` covers cache behavior, not that Room mapping.

### IT2-5 — Low · architecture — Items’ mock port still exports the onboarding wire DTO
`features/items/infrastructure/MockItemsServer.kt:17,25–26,137–143`, `features/onboarding/infrastructure/OnboardingModule.kt:64`. Pass 1 follow-up confirmed: moving the provider did not remove the compile-time dependency on `ProfileDto`; Items only consumes district name and interest IDs. Make those fields an Items-owned mock projection and map into it in the onboarding provider; no need for a new core abstraction. **~25 lines.** `MockItemsServerTest` and repository tests via `ItemsHarness` (also `ExchangesHarness`) exercise consumers; no dedicated binding/projection test.

### IT2-6 — Low · pattern — Shell chrome uses a timer as a transition signal
`navigation/MinkaShell.kt:261–286,350–365`, `core/designsystem/motion/NavMotion.kt:104–131,196–229`. A raw `delay(EnterMs)` on every reveal is not linked to NavDisplay settlement: a Home scroll-triggered FAB reveal waits without navigation, and a nonzero system animation scale can let the bar fade in over a still-moving scene. Hold returning chrome while the actual scene transition is active, then run the existing effects fade; skip the hold for a scroll-only change. **~50 lines.** `MinkaShellTest.aPushedScreenHidesTheNavigationBarAndThePublishAction` verifies hidden chrome; `NavMotionTest` verifies destination endpoints, not chrome sequencing.

### IT2-7 — Low · correctness — Gallery indicator is not settled in reduced motion
`features/items/presentation/detail/DetailGallery.kt:103–126`. The comment promises the settled page, but the reduced branch reads `currentPage`, which can change during a drag that is then canceled. The normal branch also reads the fractional offset in composition and resizes every dot per scroll tick. Use `settledPage` for reduced motion; if optimizing the normal branch, draw the interpolated dots with a draw-phase read while preserving their geometry. **~5 lines for correctness; ~30 with draw refactor.** `ListingDetailScreenTest` has no pager-indicator or reduced-motion drag test.

## Other pass 1 follow-ups

- **F2 confirmed, no Items/Profile consumer:** `core/coroutines/ApplicationScope.kt:23–27` has `SupervisorJob` but no `CoroutineExceptionHandler`; current consumers are Exchanges. At that boundary, contain expected failures in the app-owned undo operation and report unexpected uncaught failures through an app-scope handler; do not treat a handler as user-facing recovery.
- **F4 outside this area:** `ClosingViewModelTest:81` now provides source evidence of VM retry coverage, not an observed RED or UI wiring coverage. Add a failure→tap Retry→code-visible Compose regression in Exchanges and observe it fail with the binding removed.

## Not worth changing

- Items’ thin use cases and Profile’s presentation-only package: VMs honor the use-case boundary; empty layers add no behavior.
- `LocalMinkaSharedScope` lifetime: the shell decorator keys the wrapper on both scopes, limits it to the entry subtree, and provides null on expanded/pane layouts; the overlap above is within one entry, not a leaked scope.
- Publish’s 30 dp page swap is not the full-screen `NavMotion` push. `StateCrossfade` already lives in core; don’t add a generic transition framework. `StepProgress` reads animated progress in composition, but the restart scope is small and outside the form fields; profile before widening the progress API. The success pop already reads inside `graphicsLayer`.
- Clock-driven `HomeMotionTest`, `SearchMotionTest`, `PublishMotionTest`, and `NavMotionTest` assert outcomes after time windows, not exact positions or pixels per frame. Keep that style; add targeted lifecycle/interaction coverage where missing.

---


# Pass 2 — Core, navigation, auth, onboarding, and app entry points

Ranked by value/cost. Static review; test references are existing coverage, not new runs. Evidence paths are relative to `app/src/main/java/com/trinitybytes/minka/` unless noted.

### CO2-1 — medium · correctness · App-owned undo work can crash the app
**Evidence:** `core/coroutines/ApplicationScope.kt:24–27`; `features/exchanges/application/UndoWindow.kt:21–24,40–46` (consumer evidence). Pass 1 F2 confirmed: `SupervisorJob` isolates siblings but does not handle an unexpected exception escaping either `launch`; expected `Outcome.Failure` handling is not a fallback for thrown exceptions.
**Change (~25–45 lines):** Add a reporting `CoroutineExceptionHandler` to the application scope as its last-resort policy. Keep expected failures and user-facing recovery in the operation, not in the handler; verify an unexpected exception is reported without taking down sibling work. **Tests:** `UndoWindowTest` covers undo/flush with a test scope, not the production exception policy.

### CO2-2 — medium · correctness · Welcome can replay its first-page entrance
**Evidence:** `features/onboarding/presentation/WelcomeScreen.kt:119–125,148–154,336–346`; `core/designsystem/motion/RiseIn.kt:13–25`. `playIntro` is frozen for the lifetime of `WelcomeContent`, not the first visit to page zero. When the lazy pager disposes and recreates page zero, its local animatables start again at zero; the entrance decision also never rechecks reduced motion.
**Change (~45–70 lines):** Own the intro timeline above the lazy pager, keep the consumed flag saveable, and draw the three staggered pieces from that timeline. Finish immediately when reduced motion becomes active. Reuse the existing draw-phase fade/rise implementation where possible; keep the one-shot lifecycle in Welcome. **Tests:** `WelcomeScreenTest` covers navigation/layout and `MotionSystemTest` covers rise endpoints; neither checks page-zero re-entry nor an in-flight preference change.

### CO2-3 — medium · correctness · Shell chrome waits on a timer, not the navigation transition
**Evidence:** `navigation/MinkaShell.kt:267–296,301–320,347–368`; `core/designsystem/motion/NavMotion.kt:196–228`. `rememberSettledChrome` delays by `EnterMs` independently of NavDisplay's clock and transition selection. At nonzero animator scales other than 1× (or on interruption), the bar/FAB can start returning while the old scene is still on screen; the bar also changes the scaffold's content padding as it reappears.
**Change (~50–90 lines):** Drive re-entry from the displayed transition's settled state, preserve immediate hide/reduced behavior, and check that revealing the bar does not move the departing scene. Add a mid-transition assertion for a pop and an interrupted pop/push. **Tests:** `ShellChromeTest` covers policy, `MinkaShellTest` checks hidden chrome on a pushed screen, and `NavMotionTest` checks endpoints, not ordering.

### CO2-4 — medium · pattern · Nav tests can pass when the wrong transition runs
**Evidence:** `navigation/MinkaShell.kt:240–247,301–304,331–344,375–388`; `core/designsystem/motion/NavMotion.kt:202–227`; `app/src/androidTest/java/com/trinitybytes/minka/navigation/NavMotionTest.kt:41–97`. Tab classification depends on identity of the currently decorated entries; `TabSwitchTest` hands in those exact instances. The shell tests cannot distinguish a fade-through from a push or a snap, and shared-photo coverage only checks the no-scope case. Static review did not show a scope leak: the decorator provides null for expanded/pane content and keys the remembered wrapper to both scopes.
**Change (~45–80 lines, tests):** Add a manually clocked rendered-frame test distinguishing tab fade from horizontal travel, including populated tabs sharing a route key, and a compact positive/expanded negative shared-photo check. Use pixel or placement evidence appropriate to the effect, not just semantic presence. This protects the real Nav3 wiring; it does not replace the real-device first-visit check still open in `odd/tasks/motion.md` L8. **Tests:** `TabSwitchTest`, `NavMotionTest`, `MotionSystemTest.sharedPhotoIsANoOpWithoutAScope` (partial as above).

### CO2-5 — low · pattern · Strength meter animates already-animated colors
**Evidence:** `core/designsystem/component/StrengthMeter.kt:48–75`. The animated label tint is read in composition and fed back as the per-segment animation target, so the filled segments receive a moving target and can lag the label; color-only ticks also invalidate composition.
**Change (~20–35 lines):** Give each segment its final filled/unfilled target directly and read its animated color in a draw lambda; keep the icon/label tint independent. Verify that segments and label settle together on a level change. **Tests:** `MotionSystemTest.strengthMeterShowsTheNewLevelLabelAfterTheFill` and `ActionInputComponentsTest` check labels, not segment colors or timing.

### CO2-6 — low · architecture · Items mock's profile port still exposes onboarding's wire DTO
**Evidence:** `features/onboarding/infrastructure/OnboardingModule.kt:11,64`, `MockProfileServer.kt:54–66`; consumer `features/items/infrastructure/MockItemsServer.kt:17,25–27,137–143`. Pass 1 L4/L6 confirmed: binding ownership moved, but the port still returns `ProfileDto` even though the consumer only uses a district name and interest IDs.
**Change (~25–40 lines):** Return a small consumer-owned personalization projection from `ViewerProfiles` and map it at the onboarding Hilt binding. Keep the HTTP DTO and serialization local to onboarding. **Tests:** `MockItemsServerTest` supplies a DTO fake; `ProfileAuthorizationTest` and `DemoProfileSeedTest` cover onboarding behavior, not preservation of the cross-feature personalization mapping.

**Other pass 1 handoffs (outside assigned implementation area):** F3 is still present: `features/items/infrastructure/RoomListingCache.kt:102` drops a full listing on one unknown `wants` value; `ListingEntityMappingTest:56–59` pins the drop. Items should preserve recognized wants and the row, leaving strict handling of required enums intact. F4 is an evidence gap, not missing retry behavior: pass 1 records no observed RED, while `ClosingViewModelTest:81–91` now checks recovery and `ClosingContentTest:69–75` checks retry wiring. No new RED was run here; if needed, exchanges can verify the existing tests detect removal of the retry path in isolation.

## Not worth changing
- Keep the fixed-duration full-screen travel tweens: motion review documented the gap caused by overshooting springs; the open 1× first-visit issue needs real-device evidence before changing timing.
- Keep `StateCrossfade` shared and Welcome parallax local: the former already has one policy; the latter correctly reads pager offsets in `graphicsLayer` and is specific to the illustration.
- Keep thin auth use cases and Hilt's mock-route multibinding: they protect actual boundaries without introducing workflow machinery.
