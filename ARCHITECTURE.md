# RSO Calc (`com.skidis.rsocalc`) — Architecture & Domain Contract

## 1. Core Architectural Guardrails
1. **Strict Package Separation:**
    - `com.skidis.rsocalc.domain`, `com.skidis.rsocalc.parser`, and `com.skidis.rsocalc.spatial` MUST remain **100% pure Kotlin** with **zero `android.*` imports**. All business logic, token parsing, spatial point-in-polygon lookups, and scoring math must execute in standard JVM unit tests (`./gradlew test`) without Android framework mocks.
    - `com.skidis.rsocalc.ui` (Jetpack Compose) is strictly a presentation and configuration layer. When using AI Studio for Compose UI work, do NOT modify classes inside `domain/`, `parser/`, or `spatial/`.
2. **Type-Safe Domain Modeling:**
    - Use `@JvmInline value class` wrappers for all domain primitives (`Cents`, `Minutes`, `Miles`, `PassengerRating`, `ZoneId`, `Multiplier`, etc.) to prevent unit-mixup bugs.
    - Represent parsing, file-import, and evaluation outcomes using exhaustive `sealed interface` hierarchies (`ParseResult<out T>`), never nullable primitives or thrown exceptions for expected bad input.
3. **Zero-Regex Token Parsing:**
    - Do NOT use `Regex` in the accessibility node parser (`parser/`). Extract values via deterministic anchor slicing (`indexOf` / `lastIndexOf`), prefix/suffix checks, character scanning, and `toDoubleOrNull()` / `toIntOrNull()`.
4. **Runtime-Imported Spatial & Scoring Data:**
    - Do NOT bundle St. Louis GeoJSON polygons or scoring matrices in `res/` or `assets/`. All spatial boundaries and time-profile scoring weights are imported at runtime by the user via Android's Storage Access Framework (`OpenDocument`) and persisted to app-private storage.

---

## 2. Verified Lyft Driver Accessibility Token Grammar
Captured from live St. Louis Lyft Driver sessions (`com.lyft.android.driver`):

### A. Window Filtering (`OfferAccessibilityService`)
- Queued ride offers render inside a floating modal window (`AccessibilityWindowInfo.TYPE_APPLICATION_PANEL`), while standard offers render in the main activity window (`TYPE_APPLICATION`).
- Always iterate `service.windows` (with `flagRetrieveInteractiveWindows`), filtering for `window.root?.packageName == "com.lyft.android.driver"`, and flatten visible node text / content descriptions in traversal order.

### B. Offer Slice Anchors (Mandatory Pre-Filter)
Background screens (home planner, Google Maps, calendar widgets) can appear after the action button in raw node dumps. Always slice the token list strictly between start and end anchors before extracting fields:
- **Start Anchor:** Index of `"Reject ride"` (must exist).
- **End Anchor:** First index after start of `"Accept"` (standard/scheduled offer) OR `"Add"` (queued offer).
- **Offer Mode:** If `"Add to queue"` appears immediately after `"Reject ride"`, classify as `OfferMode.QUEUED`; otherwise `OfferMode.STANDARD`.

### C. Token Extraction Rules Inside `[startIndex + 1 .. endIndex - 1]`
1. **Gross Pay & Included Bonus:**
    - First token starting with `"$"` (not containing `"/hr"`) $\rightarrow$ Gross upfront payout (e.g., `"$13.03"`).
    - Optional token starting with `"Incl. $"` $\rightarrow$ Included bonus amount (e.g., `"Incl. $1.18 bonus"`, `"Incl. $3 in bonuses"`).
2. **Pickup & Dropoff Legs:**
    - First two tokens containing `"•"` (e.g., `"7 min • 2.1 mi"`):
        - Match 1 = Pickup ETA (`Minutes`) & Pickup Distance (`Miles`). The token immediately following Match 1 is the Pickup Intersection/Landmark (`"Eitman & Sulphur, St Louis"`).
        - Match 2 = Dropoff ETA (`Minutes`) & Dropoff Distance (`Miles`). The token immediately following Match 2 is the Dropoff Intersection/Landmark (`"Garrison & Laclede, St Louis"`).
3. **Context Badges (Between Dropoff Location and Passenger Name):**
    - **Dropoff Zone Indicator:**
        - `"Drop-off in busy area"` $\rightarrow$ `DropoffZoneType.BusyArea`
        - Token starting with `"Drop-off in "` and ending with `"Turbo Zone"` $\rightarrow$ `DropoffZoneType.TurboZone(percent)` (e.g., `"Drop-off in 20% Turbo Zone"`).
    - **Scheduled Ride:** Token equal to `"Scheduled ride"` (often paired with `"Get paid for any wait time"`).
    - **Repeat Passenger History:** Token starting with `"You gave them "` and ending with `"on last ride"` (e.g., `"You gave them 5 stars on last ride"`).
    - **Multi-Stop Indicator:** Any token inside the offer slice containing `"stop"` or `"stops"` (case-insensitive) increments/flags `stopCount`.
4. **Tail Walk Backward from `endIndex` (`"Accept"` / `"Add"`):**
    - Skip transient `"Loading"` token if present directly before `endIndex`.
    - **Ride Tier:** Token immediately preceding the end anchor (e.g., `"Lyft"`, `"Comfort"`, `"Extra Comfort"`).
    - **Passenger Rating:** Token immediately preceding Ride Tier:
        - Equals `"NEW"` (case-insensitive) $\rightarrow$ `RiderRating.New`
        - Parses via `toDoubleOrNull()` $\rightarrow$ `RiderRating.Rated(value)` (e.g., `"5.0"`, `"4.9"`, `"4.7"`).
    - **Verified Status & Passenger Name:**
        - If token immediately preceding Rating equals `"Verified"`, `isVerified = true` and Passenger Name is the token before `"Verified"`.
        - Otherwise, `isVerified = false` and Passenger Name is the token immediately preceding Rating.