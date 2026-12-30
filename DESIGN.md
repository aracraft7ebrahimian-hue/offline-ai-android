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

## 7. Wispr Flow Floating Bubble & Online/Offline ASR
- Small transparent circular pill (no dark square, never covers chat messages) tinted with active Shardy accent & Liquid Glass styling.
- Smart visibility: appears **only** when an editable text box is focused and keyboard is open (Telegram, WhatsApp, Browser, SMS, etc.), with smooth spring appear/hide and manual Show trigger from notification/Settings.
- Boot & force-stop service recovery; clear permission checklist (Overlay, Accessibility, Microphone) with direct Settings buttons.
- Full floating recording bar above keyboard (`✕` cancel, live center waveform, accent `✓` confirm, live text, framed **«قطع و درج»** button), never hidden under keyboard or clipped off-screen.
- Privacy-strict Accessibility: checks focus & inserts text only — NEVER reads, logs, stores, or transmits other apps' text. Zero CPU/battery when hidden.
- Multi-language TinyASR (`TelegramMessenger/TinyASR` on Hugging Face) + optional user-key Online STT (Gemini / OpenAI-compatible) with offline-by-default privacy notice and 1-tap offline fallback preserving audio.

## 8. Non-Negotiables
- Never touch Shardy Voice (`v1.1.0`).
- Zero bundled models inside APK; zero raw API/stacktrace errors shown to users; never log, display, or screenshot user API keys.
- Verify screenshots across all 4 designs, 2 glass modes, 3 button shapes, multiple accents, Dark/Light themes, 3 UI languages, Live Monitor, and Wispr Flow bubble states before delivery.
