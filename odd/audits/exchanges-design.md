# Exchanges design audit (phase 4)

Audit of the Figma states in phase 4 (flow 06 Intercambios `354:2501`, flow 07 Chat `359:5474`, 11.04 Reseñas, and what phase 3 carried over), done on 2026-11-28 with the android-design skill (Material 3 Expressive) and Nielsen's ten usability heuristics (H1–H10), the same method as `odd/audits/items-design.md`. **Approved and applied on 2026-11-28**: the user approved every finding and accepted every decision (D1–D12) with its recommendation; four writers applied them in Figma (tracking and node ids: `odd/tasks/exchanges-design-audit.md`). Scope findings 1–8 are applied in the phase 4 code.

Scope audited (PLAN.md §8, approved 2026-11-28): 6.01–6.10, 6.12–6.17; 7.01–7.05; 11.04; 4.01 (propose), 4.02 (reserved), 4.03 (received proposals), 4.04 (object QR), the Intercambios tab, owner reputation, 3.07 "Reputación mínima" and "Mejor calificado". Out: 6.11, 6.18, 6.19.

## How the findings would be applied

Same convention as phase 3: the Figma file describes the whole product, so later-phase elements stay in the mockups.

- **Scope findings (1–8)** change `PLAN.md` §8 and the phase 4 code only: later-phase elements are hidden in the build, not drawn disabled.
- **Usability findings (9–42) and android-design findings (E1–E6)** change the Figma mockups. Every modified state is first copied to "Archivo · Interfaces obsoletas" (`462:6114`) with the ` · obsoleta` suffix.
- **Open product decisions (D1–D12)** block some findings; they are listed separately at the end.

## Scope findings (PLAN.md and code)

| # | Finding | Proposal |
|---|---|---|
| 1 | Eco-Puntos (post-MVP) in in-scope states: 6.01 text button "Proponer con Eco-Puntos" (`354:2598`); 6.02 outlined button (`354:2646`) and body "Publica algo que ya no uses para ofrecerlo, o propón el trueque con tus Eco-Puntos." (`354:2640`); 6.05 row "Lámpara ⇄ 150 pts · Eco-Puntos" (`355:1661`, `355:1665`); the 4.01 split button menu (`380:12451`) and its expanded twins (`485:6685`, `481:6716`). | Hide. A split button with one option is an empty menu, so 4.01 gets a plain filled "Proponer trueque" (see finding 39 for the verb). 6.02 keeps one action, "Publicar un objeto", with body "Publica algo que ya no uses para poder ofrecerlo." The mock seed has no point trades. |
| 2 | 6.04–6.06 navigation bar (`355:1471`, `355:1599`, `355:1726`) and the rail component (`477:192`) show five destinations, including Comunidad (post-MVP). | Build shows Inicio, Buscar, Intercambios, Perfil, in that order, on both bar and rail. |
| 3 | "Raíz Verificada" (post-MVP): `icon/verified_user` in every chat header (`359:5518`, `359:5610`, `359:5747`, `359:5827`, `359:5908`); seal and badge in 4.01/4.02 (`382:12940`, `382:12964`, `382:12943`, `382:12968`). | Keep hidden, chat header included. |
| 4 | Reports are post-MVP (PLAN §1 "reportes"; phase 3 deferred "reportar" in 4.07), yet phase 4 states link to flow 14: 6.16 "Reportar un problema" (`357:5353`), "Reportar a Lucía" inside the 7.05 dialog (`382:13314`). | Hide both. 6.13 "Algo no está bien" is handled in finding 24. |
| 5 | Presence "En línea" (`359:5517` and siblings) and "Lucía está escribiendo…" (`359:5553`) need a realtime channel the Ktor `MockEngine` does not have; presence also exposes when someone is active. | Hide presence and typing in the MVP; keep "Leído", which a fetch can derive. See D10. |
| 6 | 6.04's search icon (top app bar `355:1456`) opens nothing: there is no search state for exchanges. | Hide until a search state is designed. |
| 7 | `ListingStatus` in `features/items/domain/Listing.kt` has only `ACTIVE` and `PAUSED`; phase 4 needs `RESERVED` (4.02, 6.08) and `TRADED` (4.05 is built from NotFound today, `odd/tasks/items-phase3.md` L11). | Add both statuses in the items domain; 4.05 reads `TRADED`. |
| 8 | Reputation comes back in phase 4: owner line "4,8 de 5 · 23 trueques" (`359:6045`), 3.07 "Reputación mínima" (`I358:5014;299:121;358:5056`) and the "Mejor calificado" sort, 11.02's reviews tab (hidden in phase 3). No state covers a person with no reviews. | Unhide all of them. With 0 reviews the owner line reads "Sin reseñas aún"; how filters treat unrated people is D9. |

Already hidden and still hidden: favorites (heart in 4.01/4.02, "guardados" `359:6196`), the notifications bell, Comunidad, impact.

## Exchange state machine coverage

What the design draws for each transition (viewer in parentheses). "Missing" items are covered by the usability findings in brackets.

| Step | Drawn | Missing |
|---|---|---|
| Propose | 6.01 select, 6.02 no listings, 6.03 sent | validation and send error [28]; already proposed on this listing [25] |
| Pending (proposer) | 6.04 "Esperando respuesta" row | withdraw the proposal; expiry (D5) [9] |
| Received (owner) | 6.07 | decline with feedback [14]; questions before accepting (D6) |
| Accepted | 6.08 owner view, listing Reservada | proposer's view of the acceptance [9]; other proposals and offered listings (D4) |
| Rejected | — | both views [9] |
| Coordinate | 6.09 place, 6.10 meeting card | time picker [27]; "Encuentro fijado" state and the way into closing [10] |
| Close | 6.12 show code, 6.13 scan + confirm, 6.14 type code, 6.15 offline | camera permission, close, invalid code [11]; wrong code [31]; waiting for the other confirmation, success screen [12]; sync failure [30] |
| Rate | 6.17 | after sending, "Más tarde" path [18], [37] |
| Cancel | 6.16 (the other person cancelled) | my own cancellation and its confirmation [13]; block side effects (D8) [33] |

## Usability findings (Figma)

### High

| # | State | Heuristic | Problem | Proposal |
|---|---|---|---|---|
| 9 | 6.03 `354:2654`, 6.04 `355:1446`, 6.07 `356:2026` | H1, H3 | The proposer never sees an outcome: no state for "accepted", "rejected" or "withdrawn"; a pending proposal ("Enviada", `355:1565`) cannot be withdrawn. | Thread states for the proposer: banner "Lucía aceptó tu propuesta" (moves to coordination), read-only thread "Lucía rechazó tu propuesta" with "Ver objetos similares". Overflow "Retirar propuesta" while pending, with an undo snackbar. |
| 10 | 6.08 `356:2106`, 6.10 `356:2265` | H6, H7 | Nothing in the thread leads to closing: 6.12–6.14 have no entry point, and "Encuentro fijado" (6.04 badge `355:1536`) has no state. | New state "Encuentro fijado": the meeting card becomes a pinned summary and the thread gets one primary action, "Cerrar el intercambio", which offers "Mostrar mi código" (6.12) or "Escanear el de Lucía" (6.13). |
| 11 | 6.13 `357:4710` | H3, H5, H9; permissions | The camera screen has no close button, no way to type the code instead (6.14 has no entry point), no torch, no invalid-code error, and no camera-permission path (rationale, denied, permanently denied). | Depends on D2. With Google code scanner: no permission states; after the scan, the same 6.13 confirmation sheet. With CameraX: close (X), torch toggle, text button "Escribir el código" (6.14), rationale with the flow 01 "Permission dialog" (`382:13116`), a denied state that offers "Escribir el código" and, when permanently denied, "Abrir ajustes"; error "Este código no es de este intercambio". Text over the viewfinder on a scrim. |
| 12 | 6.13 `357:5062`, 6.17 `358:5236` | H1; android-design hero moments | Closing led to 6.18, which is post-MVP, so the product's hero moment has no MVP state. 6.13 also shows only "Lucía ya confirmó"; the case where I confirm first has no "Esperando que Lucía confirme". | New state "Intercambio completado": 6.18's composition (expressive shape, Fraunces headline "¡Trueque completado!", sticker) with the trade summary instead of impact numbers, primary "Calificar a Lucía", text button "Ir a Intercambios". Add the waiting state to the 6.13 sheet. |
| 13 | 6.07 `356:2036`, 6.08 `356:2116`, 6.10 `356:2275`, 7.01–7.05 | H3, H5 | The only route to cancel is an overflow menu that is never drawn. Cancelling a coordinated exchange notifies the other person and frees the listing: it cannot be undone. | Draw the menu ("Ver perfil de Lucía", "Cancelar intercambio", "Bloquear" if D8 keeps it). Cancel asks in a dialog: "¿Cancelar el intercambio?" / "Lucía recibirá un aviso y tu bicicleta volverá a estar activa." / "Volver", "Cancelar intercambio" (Destructive). |
| 14 | 6.07 `356:2094` | H2, H4 | Declining a proposal is labeled "Cancelar": it reads as closing the screen, and PLAN's verb is "rechazar". Declining has no feedback. | "Rechazar" (outlined) beside "Aceptar". Decline sends after an undo snackbar ("Rechazaste la propuesta de Lucía" · "Deshacer"), as 4.07 and 4.09 do. |
| 15 | 6.08/6.10/6.16 vs 7.01–7.05 | H4, H8 | One conversation has two screens: the exchange thread (large title "Intercambio con Lucía", summary, stepper, chat) and the chat (contact row, summary with "Ver" `359:5528`, chat). "Ver" from the chat goes back to the exchange that opened it. | One screen: the exchange thread is the chat. Header from 7.01 (avatar, name), compact summary and stepper from 6.08, messages, composer. "Ver" goes; the summary row opens the listing. See E2 for the app bar. |
| 16 | 4.04 `I359:6293;299:121;359:6747`, 6.12 `382:12996`, 6.14 `357:5107`, `357:5136` | H4, H5 | Three code formats for one job: 4.04 "MNK-4F7K-29" (per object), 6.12 "MNK-TR-8K2P" (per exchange), 6.14 caption "código de 8 caracteres" (the code has 9). 6.14's helper "Ej.: MNK-TR-8K2P" is the live code itself. | One code per exchange (D1). Fixed prefix shown, not typed; the person types only the variable part; alphabet without look-alikes (0/O, 1/I/L, 8/B); helper shows the format ("Ej.: MNK-TR-XXXX"), never a real code. |
| 17 | 4.04 `I359:6293;299:121;359:6756`, `…359:6761` | H5 | If the code closes a trade, "Compartir" (filled, primary) and "Descargar" spread a secret: anyone holding it could close the exchange. | Follows D1. If 4.04 stays a closing code: no share or download. If it becomes a printed tag for traceability: copy must not say "Muéstralo al cerrar el trueque". |
| 18 | 6.17 `358:5304` | H3, H6 | "Más tarde" relies on a 24 h push reminder (caption `358:5235`), and push is post-MVP: there is no way back to rate. | Group "Por calificar" at the top of 6.04 Activos; the closed thread and its 6.05 row show "Calificar". |
| 19 | 7.04 `359:5845`, `359:5848` | Contrast, 48dp, H9 | The failed bubble uses 60 % opacity (an alpha hack): text measures 4.3:1, under 4.5:1. "Toca para reintentar" is a 16dp line. No "sending" state exists. | Full-opacity bubble with the error icon and an error outline; tapping the bubble opens "Reintentar" / "Eliminar". A clock icon marks "Enviando". |
| 20 | 6.09 `356:2191`, 6.10 card `356:2318` | Scope, performance | The map needs the maps SDK that 3.06 was postponed for; phase 3 removed the 5.07 map for the same reason (finding 15). "Favoritos" (`356:2223`) implies saved places with no screen to manage them. | Safe points as a list (rows like 5.07 with "Seguro" badge, hours, and "comisaría a 100 m"); the 6.10 thumbnail becomes the place icon. Chips "Sugeridos" and "Cerca de Lucía" (district level). |

### Medium

| # | State | Heuristic | Problem | Proposal |
|---|---|---|---|---|
| 21 | 6.03 `354:2681`, 6.04 `355:1521`–`355:1565`, 6.07 `356:2059`, 6.08 `356:2139` | H4 | One status, several labels and colors: "Esperando respuesta" (6.03) vs "Enviada" (6.04); "Propuesta" (6.07) vs "Nueva" (6.04); "En coordinación" in brand green (6.08) vs "Coordinando" in neutral (6.04). | One vocabulary per perspective: "Nueva" (amber), "Enviada" (neutral), "En coordinación" (neutral), "Encuentro fijado" (brand), "Finalizado" (brand), "Rechazada" and "Cancelado" (error). The same label and tone in the list, the thread and 6.03. |
| 22 | 4.02 gallery `359:6085`, 6.16 `357:5346`; code `strings_profile.xml` | H4 | Listing status agrees with "objeto" in some places and "publicación" in others: sticker "RESERVADO" vs "Tu bicicleta quedó Reservada"; badge "Activo" next to "Tu bicicleta volvió a estar Activa."; phase 3 code shows badges "Activo"/"Pausado" under filters "Activas"/"Pausadas" and the detail tag "Pausada". | Statuses agree with "publicación": "Reservada", "Activa", "Pausada", in Figma and in `strings_profile.xml`. |
| 23 | 6.10 `356:2330`, `356:2331` | H1, H2 | The meeting card has no sender, so it is unclear who may accept it; "Lucía: Disponible ahora" means nothing defined. | Card headed "Lucía propone"; only the recipient sees "Cambiar" / "Aceptar", the sender sees "Esperando respuesta" and "Retirar". Drop "Disponible ahora". |
| 24 | 6.13 `I357:5062;299:121;357:5103` | H3 | "Algo no está bien" opens nothing, and reports are post-MVP. | Text button "Todavía no": closes the sheet without confirming and returns to the thread, where cancelling follows finding 13. |
| 25 | 4.01 `359:5993` | H5 | Nothing stops a second proposal on the same listing. | If a proposal is pending, the button reads "Ver tu propuesta" and opens the thread. |
| 26 | 4.03 `359:6197`, `359:6208` | H3, H7 | "Ver las 3 propuestas" leads to an undrawn screen. | Opens 6.04 Activos filtered by this listing (same rows, "Por responder"), with a chip naming the listing to clear the filter. |
| 27 | 6.10, 7.02 "Proponer hora" | H7; M3 time pickers | No date or time picker is drawn. | Sheet with day chips (Hoy, Mañana, next weekend days), time slots as a button group, and "Otra hora" opening the scroll time picker with its keyboard toggle; slots outside the point's hours stay disabled with the 6.09 notice. |
| 28 | 6.01 `354:2512` | H5, H6, H9 | No state for sending with nothing selected; own listings that are reserved or paused are not handled; the owner's wants ("Busca a cambio") are not shown; leaving discards selections silently; no send error. | "Enviar propuesta" always enabled, validates on tap ("Elige al menos un objeto"), as phase 3 finding 7. Under the "Para:" card, the owner's wants as chips. Unavailable listings show disabled with their status. Back with changes asks "¿Descartar la propuesta?". Send errors as a snackbar. |
| 29 | 6.04–6.06 | H1, H9 | No loading, offline, "Activos empty but history exists" or "Historial empty" states; with push post-MVP, nothing outside the tab says something needs attention. | Skeleton rows (3.03 pattern), offline per 2.05 (cached list at full contrast), two empty variants, and an M3 badge on the Intercambios destination counting exchanges that need action. |
| 30 | 6.15 `357:5269`, `357:5271` | H2, H9 | "Pendiente de sincronizar · intento 1 de 3" exposes internals; there is no state after the third failure; "Reintentar ahora" is the primary action while offline. | Copy "Se enviará solo cuando vuelvas a tener conexión." Failure state "No pudimos registrar el cierre" with "Reintentar" and "Escribir a Lucía". The 6.04 row shows "Pendiente de enviar". See D3. |
| 31 | 6.14 `357:5136` | H9, H4 | No wrong or expired code error. Phase 2 already has a code input (`MinkaCodeInput`, `core/designsystem/component/CodeInput.kt`). | Error state under the field ("Este código no coincide. Revisa el teléfono de Lucía."). Reuse `MinkaCodeInput` once D1 fixes the length. After a valid code, show the 6.13 confirmation sheet so both paths share the double confirmation. |
| 32 | 7.01 `359:5555`, `359:5565`; 7.02 `359:5655` | H8; Android conventions | Two entries to the same five templates: the chips row and "+" opening 7.02. The chips row takes height above the keyboard. 7.02 rows use trailing chevrons. | "+" opens 7.02. Chips show at most two suggestions for the current step and hide while typing. No chevrons (phase 3 finding 18). "Llego en 10 min" only on the meeting day. |
| 33 | 7.05 `382:13314` | M3 dialogs, H3 | Three actions in one dialog (Material allows two), one of them a post-MVP report. After blocking, nothing shows the blocked thread, and no screen can unblock (flow 14 `360:4692` has none). | Dialog keeps "Cancelar" and "Bloquear" (Destructive style of `MinkaDialog`). Blocked thread: read-only, "Bloqueaste a Lucía" with "Desbloquear". Whether blocking ships is D8. |
| 34 | 6.12 `357:4696` | H7 | "Brillo al máximo para leerlo mejor" asks the person to do what the app can do. | The app raises window brightness and keeps the screen on while the code shows; the tip goes. |
| 35 | 11.04 `354:1071` | H1, accessibility | "4,9" (`354:1102`) does not match the histogram (10×5 + 2×4 over 12 = 4,8). Each review's score is stars only. No empty state. The title "Reseñas" does not say whose. | Average "4,8". Stars with a text alternative ("5 de 5"). Empty state "Aún no hay reseñas". Title "Reseñas de Lucía" when opened from 11.02. Colors in E6. |
| 36 | 3.07 `I358:5014;299:121;381:12551` | 48dp targets | "Reputación mínima" is a 156×28 star row used as input: each star is about 28dp. | Single-select chips: "Todas", "3 o más", "4 o más", "4,5 o más". |
| 37 | 6.17 `358:5236` | H1, H9 | No feedback after "Enviar calificación"; nothing says what happens with zero stars. | Validate on tap ("Elige de 1 a 5 estrellas"); after sending, a snackbar "Calificación enviada" and the closed thread. |

### Low

| # | State | Heuristic | Problem | Proposal |
|---|---|---|---|---|
| 38 | 6.05 `355:1668`, `355:1684` | H4 | Heading "Septiembre" next to "21 set"; 4.01 text says "setiembre". Peru uses "setiembre". | "Setiembre", "21 set." Dates come from the es-PE locale in code (assumption: CLDR es-PE gives "setiembre"; verify). |
| 39 | 4.01, 6.06 `355:1776`, 6.12 `357:4359`, owner line `359:6045` vs tab, titles, 6.13 | H4 | "trueque" and "intercambio" name the same thing. | "intercambio" in functional copy (buttons, titles, statuses, counts: "Proponer intercambio", "23 intercambios"); "trueque" only in celebration and brand copy. See D11. |
| 40 | 7.03 `359:5770` | H2 | "Chat protegido" suggests encryption that is not defined anywhere. | "Sin teléfonos ni correos", or drop the pill (the line above already says it). |
| 41 | 6.07 `356:2080`, `356:2087`; 4.03 `359:6208` | Android conventions | Trailing chevrons on rows. | Remove; the whole row is the target (phase 3 finding 18). |
| 42 | 7.01 `359:5565`, `359:5528`, `359:5570` | 48dp targets, H5 | "+" is a 40dp disc and "Ver" is 40dp tall; send looks active with an empty field. | 48dp icon buttons; send disabled until there is text. |

## Dedicated android-design pass

| # | State | Rule | Problem | Proposal |
|---|---|---|---|---|
| E1 | Flows 06, 07, 11.04 | Adaptation (Google: reflow and reveal); "Social and chat: list-detail conversations; Enter sends" | No "Ventanas ≥840dp" row in flows 06 or 07, and none for 11.04. Exchanges are where list-detail pays most; the shell already uses Nav3 `ListDetailSceneStrategy`. | One expanded row per flow: rail with Intercambios selected; 6.04 list + thread side by side with a placeholder "Elige un intercambio"; 6.01 and 6.17 at `FormMaxWidth` (480dp); 6.12 code centered, not stretched; 6.13 viewfinder fills the window and the confirmation becomes a dialog (bottom sheet → dialog); 6.09 list + selected point; 11.04 summary pane + reviews list. |
| E2 | 6.07–6.10, 6.16 (`356:2036`…) | App bars; edge-to-edge IME | A 152dp large app bar, a 78dp summary and a 30dp stepper sit above a chat: with the keyboard and composer open, the messages get a sliver, worse in landscape. 7.01 uses a 64dp bar for the same content. | Small app bar (name, subtitle "Bicicleta ⇄ 2 libros", overflow), summary and stepper in one compact pinned row; composer pinned above the keyboard. |
| E3 | Stepper `356:2061`, `356:2141` | Contrast 3:1, 200 % text, semantics | Upcoming dot `#d5e0d8` on `#eef3ef` is 1.2:1; done and upcoming differ only by an 8dp dot's color; labels are 11sp, no-wrap and clipped in 94dp columns, so "Coordinación" and "Calificación" clip at 200 %. | Done steps with a check, current label emphasized, indicators ≥3:1; at large font scale a single line "Paso 2 de 4 · Coordinación"; one semantic description for the whole stepper. |
| E4 | 6.04–6.06 tabs `355:1508` (component "Tab" `297:43`) | Components (tabs vs segmented control) | Filled pill + plain text, the same pattern phase 3 replaced in 11.05 (P3). | Primary tabs "Activos" / "Historial": two lists with their own grouping, not filters of one list (which is why 11.05 got chips). |
| E5 | 6.12 `382:12996`, 4.04 `…359:6747`, 6.14 field | Typography: codes and data in tabular or monospace | Codes are set in Fraunces, whose display shapes blur K/R, 8/B and 2/Z. | Inter with `tnum` and slashed zero (or one bundled mono), grouped with spacing; QR with a content description ("Código QR para cerrar el intercambio") and the code as text. |
| E6 | 11.04 stars and histogram, 6.17 `381:12552` | Charts and icons ≥3:1 | Amber `#f0c64a` is 1.63:1 on white and 1.3:1 against the histogram track: stars and bars fall under 3:1. | Bars and filled stars in a darker amber role (≥3:1), track on `surface/container-highest`; keep the counts as text. |

## Kept as designed

6.04 grouped by what to do next ("Por responder", "En coordinación", "Esperando respuesta"), as android-design asks for action lists; 6.08's reserved banner; 6.12's waiting state with "Escanear en su lugar"; the trade summary and double confirmation in the 6.13 sheet; 6.16's system message and read-only thread; 6.17's star label ("Muy bien") and attribute chips; 7.03's safety copy; 11.04's expressive average.

## 200 % font scale risks (check on the emulator)

Stepper labels (E3); "Intercambios" in a four-item navigation bar; 6.04 rows with badge + name on one line ("Encuentro fijado · Lucía M."); trade titles ("Mesa ⇄ Herramientas"); 6.07 "Rechazar" / "Aceptar" side by side; 6.10 card buttons; quick-reply chips; 6.14 code field.

## Implementation notes (code only, no design change)

- Chat: `adjustResize`, composer with `fitInside(WindowInsetsRulers.Ime.current)` or `imePadding()` (edge-to-edge skill), reversed message list, draft kept per exchange with `rememberSaveable(exchangeId)`, incoming messages announced politely to TalkBack, Enter sends with a hardware keyboard.
- Navigation: 6.03 replaces 6.01 on the back stack; "Ir al intercambio" switches to the Intercambios tab with [list, thread], so back lands on the list.
- 6.12: window brightness to max and keep-screen-on while visible (finding 34).
- Received offered items in 6.07 open their 4.01 detail.
- Phase 3 code strings to fix with finding 22: `my_listings_badge_active`, `my_listings_badge_paused`.

## Product decisions (all accepted 2026-11-28 as recommended)

| # | Decision | Blocks | Recommendation |
|---|---|---|---|
| D1 | Closing code: per exchange (6.12–6.14) or per object (4.04)? | 16, 17, 31 | Per exchange; 4.04 leaves the MVP (its traceability role belongs to 6.19, post-MVP). Either person may show or scan, as 6.12 already allows. |
| D2 | Scanner: Google code scanner (Play services, no CAMERA permission, system UI) or CameraX + ML Kit (custom 6.13 viewfinder, permission flow)? | 11 | Google code scanner, as phase 3 finding 6 chose the Photo Picker over a permission. Assumption to verify: it runs on the API 37 emulator image with Play services. |
| D3 | Is an offline close valid (6.15)? Without the server, nothing proves the scanned code. | 30 | Accept only if the code is a signed token the phone can verify; otherwise require one of the two to be online. |
| D4 | When one proposal is accepted: what happens to the others for that listing, and are the proposer's offered listings reserved too? | 9, "Ver otras propuestas" in 6.16 | Others are declined automatically with a notice; offered listings become Reservada too. |
| D5 | Do pending proposals expire? | 9 | Yes, after 7 days, with the state "Vencida". |
| D6 | Can people chat before the owner accepts? 6.08's caption opens the chat only on acceptance. | 9, 14 | Allow messages while pending; accepting stays the only commitment. |
| D7 | Notifications in the MVP: "Avisarme si se libera" (4.02 `359:6143`), "Te avisaremos apenas responda" (6.03 `354:2674`), the rating reminder. Push is post-MVP. | 18, 29 | In-app only (navigation badge, "Por calificar"), copy changed to "Verás su respuesta en Intercambios."; 4.02 shows "Ver objetos similares" instead of "Avisarme". |
| D8 | Does blocking ship in the MVP? It needs an unblock path and no list of blocked people exists. | 13, 33 | Ship it, with "Desbloquear" in the blocked thread and in 11.02's overflow. |
| D9 | Reviews: published at once or after both rate? How many reviews before an average shows, and does "Reputación mínima" hide people with none? | 8, 35, 36 | Reveal when both rated or after 7 days; average from 3 reviews; unrated people stay in filtered results. |
| D10 | Presence and typing in the MVP. | 5 | Hidden until a realtime backend exists. |
| D11 | One word for the entity: "intercambio" or "trueque"? | 39 | "intercambio" in UI, "trueque" in brand copy. |
| D12 | The chat promises "Mink'a nunca muestra tu teléfono ni tu correo", yet people can type them. Warn when a message contains one? | — | Optional; a gentle inline warning before sending. |

## Applied with deviations

Accepted deviations from the proposals above (details in `odd/tasks/exchanges-design-audit.md` L4, L5, L7):

- 35: 11.04 title "Reseñas de Carlos" (11.02 is Carlos Ramos in the file).
- E6: new variable `accent/amber-strong` (alias of amber/ink, 6.25:1 on white) bound in the shared Rating component, sizes Small and Large.
- 17: 4.04 becomes "Etiqueta del objeto" with a single "Imprimir etiqueta".
- 15/E2/E3: new components Exchange thread header and Exchange stepper (with a 200 % variant and Step=Completado).
- 6.16 primary "Ver mi publicación": with D4 the other proposals are already declined.
- 21: the proposer's withdrawn state adds the label "Retirada".
- E5: Figma uses Google Sans Code for codes because the Plugin API cannot set OpenType features; code uses Inter with `tnum` and slashed zero.
- D8: unblocking is a new state 11.14, since 11.02 draws the menu for a person who is not blocked.

## Inspection coverage

- Every in-scope state was inspected from its screenshot and node tree: 6.01–6.10, 6.12–6.17, 7.01–7.05, 11.04, 4.01–4.04, the rail `477:192`. Design context and variables were read for 7.04's messages, the 6.08 stepper and the color tokens; contrast ratios above are computed from those tokens.
- 3.07 was reviewed from its node tree only (phase 3 audited the sheet). 6.11, 6.18 and 6.19 were read from their node trees to trace links into them.
- Not drawn anywhere, so not inspectable: every overflow menu in flows 06–07, the 6.04 search state, the time picker, the 4.03 proposals destination.
- Assumptions: es-PE month names (38), Google code scanner behavior on the emulator (D2), "Chat protegido" meaning no encryption (40).
