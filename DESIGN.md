# DESIGN.md — Shardy (شاردی) v5.0

> Read this file before designing or changing any screen. Every screen must follow it.
> Sources: **ZedSecure** (`github.com/CluvexStudio/ZedSecure`, AGPL-3.0), Material 3 Expressive, UI/UX Pro Max.
> License: **GNU Affero General Public License v3.0 (AGPL-3.0)** — preserve copyright, `LICENSE`, `NOTICE`, and ZedSecure attribution in About and release reports.

## 1. Four Selectable Designs (ZedSecure Architecture + Shardy Identity)
- **Liquid Glass (لیکویید گلس):** vivid colorful gradient rounded feature cards (NOT milky glass!) with bold Persian typography; prismatic Liquid Glass with edge refraction applies **only** to floating chrome (floating bottom pill bar, detached round Search button, and Wispr Flow floating pill). Two selectable glass materials — **Transparent (شفاف)** and **Frosted (مات)** — automatically simplified on ≤ 4 GB RAM devices.
- **Bento (بنتو):** warm cream backdrop in Light mode, large asymmetric pastel feature cards with distinct color per feature (Lavender Chat, Mint Voice, Sky Translate, Blush Agent, Peach OCR, Teal Skin), selectable corner roundness (`Leaf`/`Round`/`Soft`) and density (`Comfortable`/`Compact`).
- **Pixel (پیکسل):** sharp pixel corners (`4dp`), crisp 3×2 neon-bordered square tool cards with distinct border color per feature, Cyan primary accent, pixel-styled hero banner, and detached Search button.
- **Classic (قدیمی):** grounded traditional cards, docked bottom navigation bar, high-clarity everyday layout.
- **Conditional Per-Design Settings:** settings specific to a design (e.g., Liquid Glass Transparent/Frosted toggle, Bento corner/density controls) appear **ONLY** when that design is active.

## 2. Colors, Accents & Per-Section Identity
- **12+ Accent Colors:** Blue, Indigo, Purple, Pink, Red, Orange, Gold, Green, Mint, Teal, Cyan, Graphite (plus AMOLED Pure Black toggle in Dark mode). User selection applies across the entire app AND the Wispr Flow floating bubble/recording bar immediately without restart.
- **No monotonous single green:** every feature area carries its own distinct identity color:
  - Voice / ASR (`Cyan`), Chat (`Indigo`/`Violet`), Translate (`Blue`), OCR (`Amber`/`Gold`), Agents (`Purple`/`Magenta`), Minecraft Skin (`Emerald`), TTS (`Rose`/`Pink`), Live Monitor (`Teal`).
- **Dark & Light Themes:** must render accurately across all 4 designs with **≥ 4.5:1** text contrast (≥ 3:1 large text) and zero gray-on-gray.

## 3. Selectable Primary Action Shape
- Users can choose among **3 primary control shapes**: **Button (دکمه)**, **Switch (کلید)**, and **Slider (کشویی)**, applied live without restart.

## 4. Typography, Languages & Concise Cards
- **3 UI Languages:** Persian (`فارسی`, RTL, Vazirmatn + Persian digits), English (`English`, LTR, clean sans-serif + Latin digits), Arabic (`العربية`, RTL, Vazirmatn/Arabic + native presentation). Layout direction switches automatically and persists.
- **Concise, Scannable Cards:** short title + 1-sentence description + compact size/RAM/speed/accuracy badges. Never truncate card copy with `...` ellipsis; shorten text cleanly instead. Full technical details expand on tap.
- Touch targets **≥ 48×48dp**, spacing ≥ 8dp. No broken badges or letter-by-letter wrapping.

## 5. Floating Glass Bottom Navigation & Navigation Guarantees
- Floating glass pill bar + detached round Search button (`جست‌وجو`) in Liquid Glass / Bento / Pixel; clean docked bar in Classic.
- **Zero navigation traps:** Home from Offline & Online Chat ALWAYS returns cleanly to Home; every bottom bar button works from every top-level screen; system Back from Chat returns to previous destination; chat session and draft are preserved across tab switches; active tab always reflects the real current screen.

## 6. Live System & AI Engine Monitor (ZedSecure-Derived)
- Battery circular arc ring + % + charging/mA state; thermal headroom (distance to throttling) + battery °C + live sparkline; app CPU % (`/proc/self/stat`) + sparkline; app RAM MB (`/proc/self/status` `VmRSS`) + sparkline + separate active offline AI model RAM; offline engine status, active ASR/Chat models, and real last ASR & Chat speeds.
- Lifecycle-scoped polling: **zero background CPU work** when Monitor is closed.

## 7. Liquid Glass Technical Spec, Wispr Flow Single Pill & Pure Circular Icon
- **6 Mandatory Glass Layers (floating chrome ONLY — bottom pill bar, detached round Search button, Wispr Flow pill, and Settings miniature preview):**
  1. Live Clipped Backdrop Blur (`RenderEffect.createBlurEffect`, `22–26dp` bar/search, `16–20dp` bubble) over full-height scrollable content (`Box` overlay, NEVER `Scaffold(bottomBar)` reservation).
  2. Edge Refraction Lens Warp (API 33+ AGSL `RuntimeShader`, `8–14dp` edge band; enhanced rim on < API 33).
  3. Translucent Tint + `ColorMatrix` Vibrancy (`1.28–1.35×` saturation) + `4–8%` active Accent tint + `2.5%` micro-noise.
  4. Vertical Refractive Rim (`1.25–1.4dp` stroke: top white `0.62–0.72` → side `0.15` → bottom `0.10–0.22`).
  5. Top-Half-Only Glossy Specular Highlight (`white 0.24–0.28 → 0`).
  6. Outer-Only Soft Ambient Shadow (`ClipOp.Difference` strictly outside silhouette, `y = 8dp`, blur `26dp`, NEVER `Modifier.shadow` on translucent shapes).
- **Lightweight Fallback (API 26–30, `isLowRamDevice`, RAM ≤ 4 GB, or cross-window blur off):** vertical translucent glass gradient (`Light: white 0.60–0.68 → 0.40–0.48`, `Dark: #1C1C22 0.68–0.74 → 0.56–0.64`) + accent tint + refractive rim + top specular highlight + micro-noise.
- **Pure Circular Floating Icon:** `LiquidGlassFloatingIconView` strictly `≤ 1/10` screen width, `elevation = 0f`, `PixelFormat.TRANSLUCENT`, `alpha == 0` outside anti-aliased circle (ZERO light/dark square or halo on Light, Dark, or Colorful backgrounds). Detached from `WindowManager` when hidden (zero CPU/RAM/battery).
- **Single Ultra-Slim Wispr Flow Recording Capsule (`48dp` tall):** ONE single translucent glass pill above keyboard (`[ ✕ | live tapered waveform + live RTL text + Undo ↶ | Accent ✓ قطع و درج ]`), API 31+ `isCrossWindowBlurEnabled` + dynamic listener, never overlaps chat messages or input box.

## 8. Real-Time Streaming Voice Correction (Shardy Voice Typing Only)
- **3-Layer Non-Blocking Pipeline (`Dispatchers.Default` + `CONFLATED` channel):**
  1. Streaming ASR partials (`200–300ms`)
  2. Local Agreement Stabilizer (locks words after 2 consecutive agreeing hypotheses or `600ms` VAD silence; only trailing `3–6` words mutable; rate-limited ≤ 5 updates/sec; word-level diffs)
  3. Deterministic Offline Corrector (configurable Persian/English filler & stutter removal preserving meaningful «یعنی»/«like», semantic-category self-correction e.g. «فردا ساعت سه، نه چهار» → «فردا ساعت چهار», Arabic→Persian + ZWNJ half-space normalization, bidirectional contextual homophone rescoring + Personal Dictionary, 1-tap Undo `↶`, and tap-word alternative candidates).
- **Dual-Path Insertion (`StreamingTextBridge`):** `InputConnectionStreamingBridge` (`beginBatchEdit`/`commitText`/`setComposingText`/`endBatchEdit`) when `InputConnection` is available; `AccessibilityCommittedStreamingBridge` for third-party Accessibility overlays (uncertain trailing words remain cleanly inside the pill without flickering target text boxes).

## 9. Non-Negotiables
- Never touch Shardy Voice (`v1.1.0`, separate read-only repo).
- Zero bundled models inside APK; zero raw API/stacktrace errors shown to users; never log, display, or screenshot user API keys.
- All Section 7.8 pixel glass tests, Section 8 real-time voice correction tests, circular icon zero-square tests, 360dp + `1.3f` fontScale layout checks, and visual proof screenshots must pass before release.
