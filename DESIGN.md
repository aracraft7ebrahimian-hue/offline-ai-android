# DESIGN.md — Shardy (شاردی)

> Read this file before designing or changing any screen. Every screen must follow it.
> Sources: Material 3 Expressive (mobile-design-android skill), UI/UX Pro Max, UI Styles.

## Visual theme
- Base style: Material 3 Expressive + Bento Grid home + dark Aurora background.
- Glassmorphism only for the floating voice icon and hero cards, over dark backdrop.
- Personality: calm, premium, friendly. Not a Material template demo.
- Each screen: max 1–2 hero moments (shape morph + spring motion + emphasized type + rich color). Everything else stays quiet.

## Colors (brand)
- Primary cyan: #22D3EE
- Secondary blue: #2563EB
- Tertiary violet: #A855F7
- Accent magenta: #D946EF
- Dark navy background: #0B1026 (dark variant 1), pure black #000000 (dark variant 2, AMOLED)
- Light background: #FFFFFF (light variant 1), warm cream #FAF6EE (light variant 2)
- Theme picker: only two choices — Dark / Light — each with two variants. Never four separate options.
- Use full M3 color roles (primary, secondary, tertiary, containers, 5 surface container levels). Never primary-on-white everywhere.
- Contrast: text 4.5:1 minimum, large text 3:1. No gray-on-gray.

## Typography
- Font: Vazirmatn everywhere. Persian digits. Jalali dates. Full RTL.
- Emphasized headline for hero content, bodyLarge for supporting text. Never uniform bodyMedium everywhere.
- Body text minimum 16sp, labels minimum 12sp, line height 1.5.
- No model names anywhere in the app. The assistant is only «شاردی».

## Layout
- Home: Bento Grid — rounded tiles of different sizes, each tile one feature, equal gaps, one hero tile (chat).
- Cards must not be identical rectangles. Vary size, shape and emphasis per content type.
- Bottom navigation max 5 items, pill-shaped active indicator, active label in secondary color.
- Primary actions in thumb reach (bottom). Touch targets minimum 48×48dp, 8dp+ spacing.
- Edge-to-edge with proper WindowInsets. Content never hidden under system bars or toasts.
- Badges and titles never wrap letter-by-letter or break into two lines. Shorten text instead.

## Motion
- Springs, not tweens. Never hardcoded tween(300).
- Spatial springs (bouncy) for position/size/shape. Effects springs (critically damped) for color/opacity. Never bouncy spring on alpha.
- Match speed to size: fast for switches/buttons, default for sheets, slow for full-screen.
- Shape morphing on state change, not simple cross-fade.
- Respect remove-animations setting: fall back to snap/fade.
- Every tap gets immediate feedback under 100ms (visual + haptic).

## Components
- Buttons: rounded, real framed buttons. Never loose text acting as a button.
- FAB: rounded square, not circular.
- Chips: pill shape. Segmented choices: connected button group.
- Loading: shape-morphing indicator, not circular spinner.
- Sliders and switches must move in correct RTL direction and show value.
- Settings: grouped sections with clear titles, one-line titles, tidy rows.

## Chat UX
- Empty state is onboarding: greeting, one-line scope, 3–5 tappable example prompts with real tasks.
- Suggested prompt chips under the input, refreshed by context.
- Streaming reply token-by-token; send button becomes stop button while generating.
- Message actions on tap: copy, regenerate, edit, share.
- Offline/online mode shown in the header, never hidden in settings.
- Errors: what happened + next step + retry. Never raw API errors.

## Floating voice icon
- Circular Shardy logo, transparent edges, no dark square, draggable, snaps to edge.
- Tap to record with live waveform and bubble text. Clear «قطع و درج» button while recording; never require silence.
- Insert text directly at cursor in other apps (accessibility), else copy to clipboard with «کپی شد» message.
- Clean up speech: remove fillers/repetitions, add Persian punctuation, lists from spoken items, personal dictionary, voice shortcuts.
- Long-press menu: open Shardy, history, hide icon.

## Never do
- Uniform rounded rectangles everywhere.
- Identical card layouts in every list.
- Emoji as icons. Use SVG/Material icons.
- Four theme options. Model names in UI. «تحویل فوری» wording.
- Toasts covering bottom navigation.
- Fake progress bars for generation.

## Before delivery
- Screenshot every screen in dark and light, both variants.
- Check awkward states: empty, loading, error, offline, long text, small screen.
- Verify Persian text rendering, RTL direction, badge wrapping, slider direction.
- Report what was checked and what was skipped.
