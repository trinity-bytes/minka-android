# Code review pass 1 — findings (2026-12-04)

Three read-only reviewers (Claude sonnet) over exchanges, items+profile, core+navigation+auth+onboarding. Parent spot-checked EX-3, IT-1, EX-5. Decisions live in odd/tasks/code-review-1.md.

## Review: features/exchanges (prefix EX)

Overall: layering is clean. Presentation imports no infrastructure or DTOs, VMs use only use cases, domain/application have no Android/Ktor imports. Problems are duplication and a few placement issues.
Test coverage: ViewModels have no direct tests (presentation tests only cover closing/components and ExchangesBadgeViewModelTest). Use-case, repo and domain logic is well covered.

## EX-1 (medium, pattern) Poll-and-overlay machinery copied across three VMs
Evidence: ExchangeThreadViewModel.kt:189-202, ClosingViewModel.kt:176-184, ExchangesViewModel.kt:97-108 (identical `retries.flatMapLatest{observe}.scan(Remote()){Success->..., Failure->previous.copy}`); "local result overlays remote until a newer poll" in ExchangeThreadViewModel.kt:464 (changed/changedAt/remoteSeq), ClosingViewModel.kt:~190 and ExchangesViewModel.kt:~113 (`updatedAt` compare).
Problem: the retry/scan/stale-overlay rule is re-encoded three different ways (seq counter vs `updatedAt` compare); this is where stale-state bugs would hide.
Change: extract an internal `PolledResource<T>` (retries + flatMapLatest + scan into `Loadable(loading, value, fromCache, error)`) plus one `overlay(fetched, recorded)` helper keyed on `updatedAt`. Move thread to the same `updatedAt` rule and drop `remoteSeq`/`changedAt`.
Est: about -80/+60 lines across 3 VMs.
Tests: infrastructure tests (ConcurrentCloseFlushTest, ClosingSyncTest) do not touch the VMs. No VM tests, so add a small fake-use-case test for the helper first.

## EX-2 (medium, architecture) Business predicates live in ThreadUiState
Evidence: ExchangeThreadViewModel.kt:90-128 (canAnswer, canWithdraw, canCancel, meetingToAnswer, meetingWaiting, meetingFixed); ClosingViewModel.kt:~120 (`Exchange.canClose` private ext) and `stage` derivation.
Problem: role/status/blocked rules sit in the UI state and are re-checked by the VM (accept(), cancel(), acceptMeetingNow()) and, presumably, again in the use cases/mock rules (ExchangeRules). Two sources of truth for what an exchange allows.
Change: move to pure `Exchange` extensions in domain/Exchange.kt (or an `ExchangeActions` value: `Exchange.allowedActions(withdrawing)`); the UiState delegates. Closing `canClose` goes there too.
Est: about 40 lines moved, about 0 net.
Tests: ExchangeDomainTest and ExchangeRulesTest are the natural homes. Moved predicates are currently untested.

## EX-3 (medium, correctness) Orphan scope on onCleared; undo job can cancel an in-flight send
Evidence: ExchangeThreadViewModel.kt:491 `CoroutineScope(Dispatchers.Main + NonCancellable).launch { withdrawProposal(id) }`; withdraw()/undoWithdraw() lines 116-143.
Problems: (a) an unowned scope with hardcoded Dispatchers.Main, untestable and with no failure path (the user is never told it failed); (b) once `delay` ends and `sendWithdrawal` runs, `undoWithdraw()` still cancels `withdrawJob`, which can cancel the HTTP call mid-flight while `withdrawing` flips back to false, so the UI shows "pending" for a request that may have landed.
Change: (a) inject an application `CoroutineScope` (@ApplicationScope) and a `PendingActions`/outbox-style use case "WithdrawProposal after undo window" so leave-flush is owned by the app; (b) set `withdrawJob = null` before the request begins, or ignore undo once sending starts.
Same shape in ExchangesViewModel.reject (line 124-141): leaving the list within 10 s drops the rejection silently (cancelled with viewModelScope). Share one `UndoableAction` helper (EX-4).
Est: about 40 lines.
Tests: none cover this path.

## EX-4 (low, pattern) Undo-window logic duplicated
Evidence: ExchangeThreadViewModel.kt:116-143 and ExchangesViewModel.kt:121-146 (job + delay + send + clear pending; WITHDRAW_UNDO_WINDOW vs REJECT_UNDO_WINDOW).
Change: `class UndoWindow(scope, window)` with `start(action)`, `undo()`, `flush()`. Fixes EX-3 once. Fold into EX-3 work.
Est: about -30 lines net.

## EX-5 (medium, architecture) Shared type misplaced and cross-feature coupling
Evidence: `Loaded<T>` is declared in features/items/domain/Search.kt:37 but is used by exchanges domain (ExchangesRepository.kt:4, :52,:55), application, infrastructure and profile VM. `ListingStatus` (items) is used in exchanges domain/Exchange.kt:3,:117 as a status field.
Problem: exchanges domain depends on the items domain only for a generic cache wrapper; a rename in items ripples.
Change: move `Loaded` to core/domain (next to Outcome), update 5 imports. For ListingStatus in Exchange keep it (it is a real shared concept) or add a small exchange-owned enum only if it grows.
Est: about 10 lines.
Tests: compile only.

## EX-6 (medium, architecture) ProposeViewModel orchestrates items use cases
Evidence: ProposeViewModel.kt:13-17,:89-106 imports items.application (GetListingDetail, GetMyListings), items.domain (ItemsError, Listing, ListingStatus), builds 4 parallel calls and merges failures; `Listing.isOfferable` rule at line 209.
Problem: the aggregation (listing + my listings by status, error merge, offerable rule) is domain logic in a VM, and the VM leaks ItemsError into exchanges UI.
Change: add an exchanges use case `LoadProposalContext(listingId)` returning `ProposalContext(listing, offerable)` or ExchangesError, behind a port `ExchangeListings` (already exists in infrastructure for the mock; extend it on the app side). The VM then only holds selection/message state.
Est: about 50 lines.
Tests: none for ProposeViewModel.

## EX-7 (low, spaghetti) Oversized screens / misplaced files
Evidence: ClosingScreen.kt (806 lines, 20+ private composables), Coordination.kt (669; also holds `ClosingSheet` at :652 which is a closing entry, and date formatters at :95-103), ExchangeThreadScreen.kt (743).
Change: split ClosingScreen into Stages (Show/Scan/Type/Confirm/Waiting) and Completed/Summary files; move `ClosingSheet` to presentation/closing; move shortMeeting/longMeeting and `openingText` into a formatter file beside ChatTimeline. Pure moves, no behavior change.
Est: about 0 net (about 900 moved).
Tests: ClosingScreen has presentation/closing tests; unchanged.

## EX-8 (low, spaghetti) Long action bags
Evidence: ThreadActions (ExchangeThreadScreen.kt:102, 25+ lambdas), ClosingActions (ClosingScreen.kt:108). Closing and thread VMs already expose methods with the same names.
Change: pass a small `ThreadActions` interface implemented by the VM (or pass the VM through the route function) to remove the lambda-by-lambda wiring in the Screen wrapper; keep the data class only for previews. Only worth doing when touching these screens.
Est: about -60 lines.

## EX-9 (low, pattern) Pass-through use cases
Evidence: ExchangesUseCases.kt:31-190, about 20 one-line classes delegating to `repository.x()` (GetExchanges, GetExchangeThread, AcceptProposal, ...). Real logic only in Observe*, RetryClose, BlockInExchange.
Note only: consistent with the "VMs use use cases only" contract and Hilt-trivial, so do not collapse. If cost grows, drop unused ones (GetExchanges/GetExchangeThread: check callers).
Est: about -10.

## EX-10 (low, correctness) Smaller smells
- ClosingViewModel.kt `loadCode()` ignores Failure (code never shown, no retry unless reload); ExchangeThreadViewModel.kt:249 `ChatDrafts` plus SavedStateHandle double-store the draft (two writes at 232-235, 245-246); `ObserveNeedsActionCount` (ExchangesUseCases.kt:51) does not sync pending closes, unlike its siblings.
- `ExchangeThreadViewModel` has 16 constructor deps with `@Suppress("LongParameterList")`; `present()` recomputes timeline/suggestions/templates on every local change (each keystroke), which is fine at current sizes.

## Not worth changing
- ChatDrafts as an in-memory @Singleton ConcurrentHashMap: intended, process-death handled via SavedStateHandle.
- `Local`/`Remote` private data classes per VM: they make the combine explicit; only the polling part is worth sharing (EX-1).
- Mock server/seed (MockExchangesServer 679, ExchangesSeed): test double, behind ExchangesRepository and covered by infrastructure tests.
- Nav entries (ExchangesEntries.kt) importing items/profile Routes: route keys only, the right seam for Nav3.
- BlockInExchange composing cancel/reject/withdraw then block: genuine domain orchestration, tested (BlockInExchangeTest).

## Review pass 1 — items + profile (prefix IT)

Scope read: all VMs, use cases, ItemsRepository/Ktor/Room cache, entries; composables only skimmed (sizes <400 lines, no god file). Layering is mostly clean: VMs use use cases only, domain is pure, no DTO leaks in presentation.

## Findings (ranked by value/cost)

**IT-1 (medium, pattern)** Suggestion matching logic lives in the VM and costs a second full search per keystroke.
Evidence: SearchViewModel.kt:~255-275 (`loadSuggestions`, `suggestion()`): calls `getSuggestions` AND `searchListings(SearchQuery(text))`, then derives category/nearbyCount by filtering titles client-side.
Problem: domain rule (count/category per suggestion) sits in presentation and doubles network work on every text change; `GetSearchSuggestions` is the only place it could live.
Change: make `GetSearchSuggestions` return `List<SearchSuggestion>` (move `SearchSuggestion` to items/domain, build it in the use case or server). VM just stores the list.
Lines: ~50. Tests: SearchViewModelTest (suggestions), ItemsUseCasesTest, MockItemsServerTest cover it; adjust.

**IT-2 (medium, pattern)** Same "load -> loading/offline/error flags" state machine hand-rolled four times.
Evidence: HomeViewModel.kt:62-88, MyListingsViewModel.kt:121-137, OwnerProfileViewModel.kt:131-153, ListingDetailViewModel.kt:96-125 (`DetailPhase`). Each uses a different boolean combo (`loading/offline/error/notFound`, `refreshing`); OwnerProfile derives `error = != NotFound && != Offline` by hand.
Problem: boolean-flag soup; impossible combos representable (offline+error, notFound+error); the error-to-flags mapping is repeated.
Change: one small sealed `LoadState` (Loading/Content(fromCache)/Failed(NotFound|Offline|Other)) in core/ or items presentation, plus a single `ItemsError -> LoadFailure` mapper. Apply to Home and OwnerProfile first (simple); MyListings keeps per-list data but uses it for its error. Do not force Detail onto it (already sealed).
Lines: ~120. Tests: HomeViewModelTest, OwnerProfileViewModelTest, MyListingsViewModelTest, HomeContentTest, OwnerProfileContentTest, MyListingsContentTest (UI tests would need state updates).

**IT-3 (medium, architecture)** ListingDetailViewModel holds exchange business rules and 3 exchange types.
Evidence: ListingDetailViewModel.kt:127-145 `refreshExchanges`: calls `getExchanges()` then filters by `requested.id == listing.id && viewerRole == OWNER && status == PENDING` and sorts; imports exchanges.domain Exchange/ExchangeRole/ExchangeStatus (lines 13-15). DetailInfo.kt also imports `exchanges.domain.Exchange`.
Problem: "unanswered proposals for my listing" is an exchanges rule fetched by pulling all exchanges to the client; a second use case in the exchanges feature (like `GetMyPendingProposal`) is the established pattern.
Change: add `GetReceivedProposals(listingId)` in features/exchanges/application; VM calls it, drops the three domain imports and filter.
Lines: ~40. Tests: ListingDetailViewModelTest (received proposals), exchanges use case tests.

**IT-4 (low-medium, pattern)** `SavedStateHandle` enum/field plumbing duplicated, and manual save/restore diverges per VM.
Evidence: SearchViewModel.kt `savedEnum` (private inline), HomeViewModel.kt:56-58 and MyListingsViewModel.kt:76-79 each re-implement `entries.firstOrNull { it.name == name }`; Search `save()` rewrites 7 keys on every state change.
Change: one `SavedStateHandle.getEnum<E>(key)` extension in core/ui; use in the 3 VMs. (Optional: `SearchFilters` as `@Parcelize`/ Serializable saved as a single key.)
Lines: ~30. Tests: Home/MyListings/SearchViewModelTest cover restore.

**IT-5 (low-medium, architecture)** items infrastructure reaches into other features' infrastructure.
Evidence: ItemsModule.kt:9 imports `onboarding.infrastructure.MockProfileServer`; `ViewerProfiles(server::profileOf)` and `OwnerReputations` consumed by MockItemsServer and also exchanges (ExchangesModule, MockReviewBook).
Problem: mock-server wiring crosses features by concrete class; moving/removing onboarding mock breaks items build. Only mock-side, so low risk.
Change: expose `ViewerProfiles`/`OwnerReputations` as small interfaces in core/network (or the owning feature's domain) and provide them from the owning module; ItemsModule stops importing MockProfileServer.
Lines: ~40. Tests: MockItemsServerTest, ItemsHarness (build wiring).

**IT-6 (low, spaghetti)** Unused `session` parameter threaded through Ktor helpers.
Evidence: KtorItemsRepository.kt `send(session, ...)` and `get(session, ...)` never read `session` in `send` body (only `authorize` in lambda callers).
Change: drop param from `send`/`get`; move `authorize` into `get`/`post`/`put` helpers (they already take session). Also the 3 `Boolean`-typed `send<Boolean, Unit>` delete/put calls could be a `sendUnit` helper.
Lines: ~35, mechanical. Tests: KtorItemsRepositoryTest covers all.

**IT-7 (low, correctness)** `saveToCache`/`readCache` swallow all exceptions silently; `Category.valueOf`/`Condition.valueOf` in RoomListingCache.toDomain:~100 throw on an unknown stored enum, taking down the entire cached list (caught in readCache -> null, offline shows error not stale data).
Change: map unknown enum rows to null (skipped like photo-less rows) and log failures once. Lines: ~15. Tests: none for RoomListingCache (add a Robolectric/in-memory test).

**IT-8 (low, pattern)** Own-profile header loading duplicated: ProfileViewModel.kt:31-40 and HomeViewModel.kt:44-51 both read session name + `getSetupSummary` + `initialsOf`. A `GetViewerIdentity` use case (name, initials, district) removes the double read and the two-step state update in ProfileViewModel (flashes name then district). Lines: ~45. Tests: ProfileViewModelTest, HomeViewModelTest.

**IT-9 (low, correctness)** PublishViewModel persists the whole draft to SavedStateHandle on every keystroke (`change` -> `persist`, lines ~340-348) and `change` is non-atomic `_uiState.value = transform(value)` (OK on Main but fragile with the `viewModelScope.launch` callers at `onDistrictRowTapped`, `save`, `publish`). Use `_uiState.update {}` and debounce persist if the draft grows. Lines: ~10. Tests: PublishViewModelTest.

## Not worth changing
- ItemsUseCases.kt: ~20 pass-through use cases: they match the contract (VMs use use cases only) and are one-liners; collapsing them would break the convention and tests.
- Profile feature having only a presentation layer: it owns no domain, just composes items/exchanges use cases; adding empty layers would be ceremony.
- `OwnerProfile` in items/domain while the screen is in profile: the data is served by the items service; fine.
- PublishViewModel size (372) and page/overlay sealed state: already a reducer-style `change`; the pure validation lives in domain (DraftValidationTest).
- `MyListingsViewModel.selectedId` not cleared on delete: screen falls back to first item (MyListingsScreen.kt:214).
- SearchFilters in presentation next to domain SearchQuery: filters carry UI-only draft/sheet semantics and `queryOf` maps them; one-way and small.
- Event `Channel(BUFFERED)` + `receiveAsFlow` in every VM: consistent and correct for one-shot events.
- 250-390 line composable files (PublishScreen, OwnerProfileScreen, MyListingsScreen): already split into page/section files with an Actions holder; no deep nesting found.

## Review CO (core, navigation, auth, onboarding)

Overall: core/ is clean (domain has no Android/Ktor/Room imports; `ktorCall` and `MockApi` are tidy). Findings are mostly duplication in auth/navigation. Ranked by value/cost.

## CO-1 (medium, pattern) Countdown/deadline logic copy-pasted in 3 ViewModels
- Evidence: `features/auth/presentation/SignInViewModel.kt:215-232` (startLock/runLock), `VerifyCodeViewModel.kt:189-201`, `PasswordRecoveryViewModel.kt:141-154` (startCountdown/runCountdown). Identical `deadline = clock.millis() + seconds.coerceAtLeast(0)*1000`, `savedStateHandle[KEY]=deadline`, `Job` cancel, `launch(UNDISPATCHED){ countdown(...).collect }`, and remove-key-at-0 (VerifyCode omits the remove: a divergence, so a restored VM may restart a stale 0 deadline harmlessly, but it is inconsistent).
- Change: add `class SavedCountdown(scope, clock, savedState, key, onTick:(Long?)->Unit)` in `core/domain` (or `core/presentation`) with `start(seconds)`, `resume()`, `cancel()`; each VM keeps only its `onTick` mapping. Also move `formatCountdown` (declared in SignInViewModel.kt:75 but used by PasswordRecoveryScreen:265 and VerifyCodeScreen:136) next to `countdown()` in core.
- Est: ~-60/+40 lines net -20, touches 4 files. Tests: SignInViewModelTest, VerifyCodeViewModelTest, PasswordRecoveryViewModelTest, core/domain/CountdownTest cover the behavior.

## CO-2 (medium, pattern) `Modifier.onFocusLost` duplicated and private in two screens
- Evidence: `SignInScreen.kt:352-360` and `RegisterScreen.kt:311-319` are byte-identical.
- Change: move one copy to `core/designsystem/component/TextField.kt` (or a `Modifier` extension file) and delete both. Any field validated on blur in later features reuses it.
- Est: ~-12 lines, 3 files. Tests: none directly (Compose UI only); SignIn/Register VM tests cover the callbacks, behavior unchanged.

## CO-3 (medium, spaghetti) Back-stack handling repeated 12x in MinkaNavHost
- Evidence: `navigation/MinkaNavHost.kt` repeats `dropUnlessResumed { if (stack.size > 1) stack.removeLastOrNull() }` (lines ~105, 111, 117, 130, 140-143) plus local `replace()`; `pushOnce`/`popIf` already exist as helpers but are used only for Publish. Setup screens differ subtly (District `onBack` null at root, Interests replaces with District), a hidden state machine encoded in ifs.
- Change: local helpers `fun NavBackStack<NavKey>.pop()` and `@Composable fun NavBackStack<NavKey>.dropBack()`; extract the auth and setup entry groups into `EntryProviderScope.authEntries(stack)` / `setupEntries(stack)` like `shellEntries`. Also make setup order a single `SetupStep.next()/previous()` in onboarding domain so routes are not hard-coded in the NavHost (District->Interests->Notifications->AllSet appears in NavHost plus `SetupStep.route()`).
- Est: ~60 lines moved, ~-25 net. Tests: `navigation/PushOnceTest`, `TabNavigationTest`, `MinkaShellTest` (androidTest); no test for auth/setup back behavior, add a small JVM test for the extracted pop helper.

## CO-4 (medium, architecture) Auth reaches into onboarding presentation/domain types, and feature infra imports another feature's infra
- Evidence: `auth/presentation/SignInViewModel.kt:17,45` and `SignInScreen.kt:68` use `onboarding.domain.SetupStep` (auth already has the port `auth/domain/OnboardingPorts.kt` that imports it too, so the port leaks the type). `features/items/infrastructure/ItemsSeed.kt` and `onboarding/infrastructure/MockProfileServer.kt` import `auth.infrastructure.DEMO_USER_ID` (const in `MockAuthServer.kt:25`).
- Change: (a) put `DEMO_USER_ID` in `core/network` (or `core/domain`) next to MockApi; (b) make the port return a neutral value (e.g. `PendingSetup` own enum in auth domain, or `String` route key) so only `navigation/` maps to routes; (c) `SignedIn` event carries that, NavHost maps it. Cost vs benefit: (a) is trivial and removes infra-to-infra coupling; (b) is optional.
- Est: (a) ~6 lines; (b) ~30 lines. Tests: SignInViewModelTest, SplashViewModelTest, ItemsSeed/DemoProfileSeedTest.

## CO-5 (low, pattern) `…toMessage()` / `…MessageText()` mapping scattered with per-screen private copies
- Evidence: `messageText` (SignInScreen:343), `registerMessageText` (RegisterScreen:298), `verifyMessageText` (VerifyCodeScreen:217), `messageText` (PasswordRecoveryScreen:278), `setupMessageText` (DistrictScreen:241); each repeats Offline -> `R.string.offline_snackbar`, Unexpected -> own string. VMs also repeat `AuthError.toMessage()` (SignInVM:240, VerifyCodeVM:208).
- Change: a shared `sealed interface ScreenMessage` subset `Offline`/`Unexpected` in core presentation, mapped once; keep feature-specific cases local. Only worth it if CO-1/2 are done; otherwise skip.
- Est: ~40 lines, 8 files. Tests: all auth/onboarding VM tests.

## CO-6 (low, correctness) Default DataStore scope never cancelled
- Evidence: `core/datastore/MinkaDataStore.kt:16` default `CoroutineScope(Dispatchers.IO + SupervisorJob())`. Fine if provided as a singleton once (verify Hilt module provides it only once; multiple DataStores for one file would crash). Note only.
- Est: 0-5. Tests: MinkaDataStoreTest.

## CO-7 (low, spaghetti) Oversized screen files
- `WelcomeScreen.kt` 421 lines, `SignInScreen.kt` 410 (about 80 preview lines), `RegisterScreen.kt` 366, `SetupPhotoScreens.kt` 302 (Notifications + AllSet + photo layouts in one file named by layout, not content). `WelcomeScreen.kt:215 AdaptivePhotoLayout` and `SetupPhotoScreens.kt:169 PhotoStepLayout` plus `PhotoStage.colors()` / `WelcomeAccent.colors()` are two parallel photo-stage implementations.
- Change: extract a shared `PhotoStage` composable and move previews to `*Previews.kt`; split SetupPhotoScreens per screen. Only do if the two stages are visually the same in Figma; otherwise leave.
- Est: ~100 lines moved, low risk. Tests: none (Compose previews).

## Not worth changing
- `ktorCall` with 5 parameters: inline generic, correct cancellation handling, used by 3 repos.
- `SignInViewModel` RetryAction sealed interface and separate `lockSecondsLeft` flow: deliberate, documented (limits recomposition).
- `SignIn`/`GetGoogleAccounts`/`RequestPasswordReset` pass-through use cases: contract says VMs use use cases only; trivial cost.
- Nested `ktor` MockApi route-set via Hilt multibinding: appropriately decoupled, features own their routes.
- Navigation `VerifyCodeRoute` fields mirrored as `ARG_*` string keys (`VerifyCodeViewModel.kt:205`): documented coupling; assisted factory already exists, low value to refactor.
- Design system in `core/designsystem/component` is used consistently (83 snackbar-related uses go through shared components); no re-implemented buttons/dialogs found in auth/onboarding.

