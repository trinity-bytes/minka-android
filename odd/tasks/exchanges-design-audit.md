# Exchanges design audit (phase 4, flows 06–07 + 11.04)

Objective: audit the Figma states of phase 4 (Exchanges + chat) against Material 3 Expressive (android-design skill) and Nielsen's heuristics, apply the corrections in Figma and archive the replaced screens. Code comes after design approval.
Branch: `docs/exchanges-design-audit` (from `develop`). Delivery strategy: ask-on-risk, local commits only. Test runner: none (design and docs only; structural readback).

## Specs

- **S1 — Scope.** User approved (2026-11-28): flow 06 6.01–6.10 and 6.12–6.17, flow 07 7.01–7.05, 11.04 Reseñas, plus the phase 3 carryovers (4.02 reserved, 4.04, propose from 4.01, received proposals in 4.03, Intercambios tab, reputation, "Reputación mínima", "Mejor calificado"). Post-MVP: 6.11, 6.18, 6.19. Recorded in `PLAN.md` §8.
- **S2 — Audit.** User: "lanza un subagente con opus 5.5 en esfuerzo xhigh para que haga la auditoria. pidele que sea minucioso use las skills relevantes y en especial las de diseño con android". Result: `odd/audits/exchanges-design.md` (scope 1–8, usability 9–42, android-design E1–E6, decisions D1–D12).
- **S3 — Apply and archive.** User: "va. aplica las correcciones en el figma. deja archivadas as pantallas deprecadas". Usability findings 9–42 and E1–E6 go into the Figma flows; every replaced screen is first copied to page "Archivo · Interfaces obsoletas" (`462:6114`) with the ` · obsoleta` suffix, following the phase 3 convention. Scope findings 1–8 are code-only (phase 4 implementation).
- **S4 — Decisions.** D1 approved ("va"); D2–D12: "Aceptar todas (Recommended)" — every recommendation in the audit's decision table is accepted.

## Tasks

| ID | Specs | Route | Status | Evidence |
|---|---|---|---|---|
| T1 | S1 | inline | done | PLAN.md §8 |
| T2 | S2 | delegated (Opus, xhigh, user request) | done | `odd/audits/exchanges-design.md` |
| T3 | S3, S4 | delegated, context backstop; writers run one after another (no parallel use_figma) | done, parent spot check 6.26 | W1 propose + list: 6.01–6.07, 4.01–4.04, 3.07, 11.04 |
| T4 | S3, S4 | delegated, after T3 | done, parent spot check 6.37 | W2 thread + chat: 6.08–6.10, 6.16, 7.01–7.05 |
| T5 | S3, S4 | delegated, after T4 | done, parent spot check 6.45 | W3 closing + rating: 6.12–6.15, 6.17, new "Intercambio completado" |
| T6 | S3 | delegated, after T5 | done, parent spot check 6.04 expanded | W4 E1 "Ventanas ≥840dp" rows for flows 06, 07 and 11.04 |
| T7 | S3, S4 | inline | done | `odd/audits/exchanges-design.md` marks decisions and deviations |

## Log

- **L1 (2026-11-28, user):** "vamos a continuar con el desarrollo. en qu enos quedamos la ultima vez?" → "vava. que flujos abarca la fase 4?" → "va. me parece bien. lanza un subagente con opus 5.5 en esfuerzo xhigh para que haga la auditoria. pidele que sea minucioso use las skills relevantes y en especial las de diseño con android" → "va. aplica las correcciones en el figma. deja archivadas as pantallas deprecadas" → D2–D12: "Aceptar todas (Recommended)".
- **L2:** Scope approved with 6.11, 6.18, 6.19 to post-MVP and 11.04 joining phase 4.
- **L3:** Audit returned 8 scope, 34 usability (12 high), 6 android-design findings and 12 decisions. Parent spot check: file present, 42 numbered findings.
- **L4 — W1 done.** Findings 14, 41, 21, 39, 38, D7, 28, 29, E4, 18, D5, 25, 26, 22, 16+17 (4.04), 36, 35+E6 applied. New states 6.20–6.27, 4.10 `513:820`, 11.13 `513:1867`; archive `509:2310`, `509:2717`. Deviations accepted: 11.04 title "Reseñas de Carlos" (11.02 is Carlos Ramos); new variable `accent/amber-strong` (`VariableID:513:1808`) bound in shared Rating `381:180` (6.17 stars follow, as E6 wants); 4.04 single "Imprimir etiqueta". Handed on: 6.07 E2/E3 → W2; 4.04 E5 → W3; expanded 4.01 twins copy → W4.
- **L5 — W2 done.** Findings 15, E2, E3, 9, D4–D6, 10, 13, D8, 33, 19, 20, 21, 22, 23, 27, 32, 40, 42, D11, D12 applied. New components on Components page `516:214`: Exchange stepper `516:332` (200 % variant `516:325`), Exchange thread header `516:333`. New states 6.28–6.40, 7.06–7.08; archive `515:2573`. Deviations accepted: 6.16 primary "Ver mi publicación" (D4 already declined the others); 6.09 keeps its large title (picker, not chat); new badge "Retirada" in 6.32 (outside finding 21 vocabulary, accepted as the proposer's withdrawn state); writer-authored copy in 6.29, 6.30, 6.33, 6.38, 7.07. Handed on to W3: header on closing states, entry from 6.38, "Todavía no" back to the thread, badges, 11.02 "Desbloquear".
- **L6 (2026-11-28, user):** "va. contonua por tu cuenta hasta acabae la fase. y las siguientes con subagenres. para las siguienres fases es oa misma dinamica, relaixas oa auditoria y aplicas las mejoras usando las skills vorrespondientes: android design y android skills. tu encsrgate de tomar oas decisiones y de llevar eo avance tan lejos puedas. hasta terminar el mvp de oa app. te dejo a cargo" — the parent now decides open questions and continues into phase 4 implementation and phase 5 without asking; push, Play Console and credentials stay with the user.
- **L7 — W3 done.** Findings 11+D2, 12, 16+D1, 31, E5, 24, 30+D3, 34, 37, 18, E6 (Size=Large Rating bound to amber-strong), D8 (new 11.14 `524:10168`) applied. New states 6.41–6.49; archive `523:11802`. Deviations accepted: Google Sans Code for codes in Figma (Plugin API cannot set tnum/slashed zero; code uses Inter tnum + zero), stepper variant Step=Completado `523:12598`, 11.14 instead of editing 11.02, 6.14 button "Continuar", writer-authored copy in 6.42, 6.44, 6.45, 6.47, 6.48. Handed on to W4: 6.38 third row "Escribir el código" + clipped sheet text; 11.02 menu over the gesture bar.
- **L8 — W4 done.** E1 rows: flow 06 `526:9635` (6.01 `528:9969`, 6.04 list+thread `526:9688`, empty detail `527:9749`, 6.09 `528:10951`, 6.12 `528:10382`, 6.13 dialog `528:10585`, 6.17 `528:10187`), flow 07 `528:11253` (7.01 `528:11306`), 11.04 `528:11617` in row `489:6768`. Leftovers: 6.38 third row "Escribir el código" and clipping fixed; 11.02 menu under ⋮; expanded 4.01 twins `485:6624`, `481:6516` copy per D11. Archive `528:14964`. Deviations accepted: Buscar selected in the rail for 6.01 and 11.04 (reached from listing/profile); list pane 304dp; thread pane on `surface/container`; forms with small app bar and fixed bottom action. Residue: 11.02 and 11.14 stat label "trueques" in Figma; the code uses "intercambios" (D11).
- **L9 — Close.** Every finding 9–42 and E1–E6 applied; scope findings 1–8 move to `odd/tasks/exchanges-phase4.md`.
