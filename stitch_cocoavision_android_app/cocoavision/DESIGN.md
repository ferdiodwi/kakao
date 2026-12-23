---
name: CocoaVision
colors:
  surface: '#f9faf6'
  surface-dim: '#d9dad7'
  surface-bright: '#f9faf6'
  surface-container-lowest: '#ffffff'
  surface-container-low: '#f3f4f0'
  surface-container: '#edeeea'
  surface-container-high: '#e7e9e5'
  surface-container-highest: '#e2e3df'
  on-surface: '#1a1c1a'
  on-surface-variant: '#414942'
  inverse-surface: '#2e312f'
  inverse-on-surface: '#f0f1ed'
  outline: '#717972'
  outline-variant: '#c0c9c0'
  surface-tint: '#38684c'
  primary: '#083d25'
  on-primary: '#ffffff'
  primary-container: '#24543a'
  on-primary-container: '#94c7a6'
  inverse-primary: '#9fd2b0'
  secondary: '#596058'
  on-secondary: '#ffffff'
  secondary-container: '#dde5da'
  on-secondary-container: '#5f665e'
  tertiary: '#56252b'
  on-tertiary: '#ffffff'
  tertiary-container: '#713b41'
  on-tertiary-container: '#f1a8ae'
  error: '#ba1a1a'
  on-error: '#ffffff'
  error-container: '#ffdad6'
  on-error-container: '#93000a'
  primary-fixed: '#baefcc'
  primary-fixed-dim: '#9fd2b0'
  on-primary-fixed: '#002111'
  on-primary-fixed-variant: '#1f5036'
  secondary-fixed: '#dde5da'
  secondary-fixed-dim: '#c1c9be'
  on-secondary-fixed: '#161d17'
  on-secondary-fixed-variant: '#414941'
  tertiary-fixed: '#ffdadc'
  tertiary-fixed-dim: '#fdb3b9'
  on-tertiary-fixed: '#370c13'
  on-tertiary-fixed-variant: '#6c373d'
  background: '#f9faf6'
  on-background: '#1a1c1a'
  surface-variant: '#e2e3df'
typography:
  display-lg:
    fontFamily: Inter
    fontSize: 36px
    fontWeight: '700'
    lineHeight: 44px
    letterSpacing: -0.02em
  display-lg-mobile:
    fontFamily: Inter
    fontSize: 28px
    fontWeight: '700'
    lineHeight: 36px
    letterSpacing: -0.015em
  headline-lg:
    fontFamily: Inter
    fontSize: 24px
    fontWeight: '600'
    lineHeight: 32px
    letterSpacing: -0.01em
  headline-md:
    fontFamily: Inter
    fontSize: 20px
    fontWeight: '600'
    lineHeight: 28px
    letterSpacing: -0.005em
  headline-sm:
    fontFamily: Inter
    fontSize: 18px
    fontWeight: '600'
    lineHeight: 24px
  title-md:
    fontFamily: Inter
    fontSize: 16px
    fontWeight: '600'
    lineHeight: 24px
  body-lg:
    fontFamily: Inter
    fontSize: 16px
    fontWeight: '400'
    lineHeight: 24px
  body-md:
    fontFamily: Inter
    fontSize: 14px
    fontWeight: '400'
    lineHeight: 20px
  body-sm:
    fontFamily: Inter
    fontSize: 12px
    fontWeight: '400'
    lineHeight: 16px
  label-lg:
    fontFamily: Inter
    fontSize: 14px
    fontWeight: '600'
    lineHeight: 20px
    letterSpacing: 0.01em
  label-md:
    fontFamily: Inter
    fontSize: 12px
    fontWeight: '600'
    lineHeight: 16px
    letterSpacing: 0.02em
  label-sm:
    fontFamily: Inter
    fontSize: 11px
    fontWeight: '500'
    lineHeight: 16px
    letterSpacing: 0.03em
rounded:
  sm: 0.25rem
  DEFAULT: 0.5rem
  md: 0.75rem
  lg: 1rem
  xl: 1.5rem
  full: 9999px
spacing:
  gutter: 1rem
  margin: 1.25rem
  space-xs: 0.25rem
  space-sm: 0.5rem
  space-md: 1rem
  space-lg: 1.5rem
  space-xl: 2rem
---

## Brand & Style

CocoaVision is a native Android field utility for agricultural technicians, farm managers, and agronomists performing cocoa pod detection and harvest workforce estimation. The interface prioritizes rapid legibility in bright outdoor conditions, gloved or one-handed operation, and immediate clarity between live camera analysis and structured farm data.

This design system adopts a **Corporate / Modern** aesthetic grounded in **Material Design 3** and **Minimalism**. It relies on crisp, high-contrast surfaces, flat tonal layering, and disciplined 8-point geometry. Gradients, glassmorphism, decorative floating shapes, and heavy shadows are strictly excluded to keep the interface fast, predictable, and distraction-free in production Kotlin and Jetpack Compose environments.

## Colors

The palette is locked to **light mode** to maximize screen contrast under direct sunlight.

- **Primary (`#24543A` Forest Green):** Used for primary action buttons, active navigation indicators, key metric highlights, and bounding-box confirmation states.
- **Secondary (`#E5EDE2` Sage Green):** Used for tonal button fills, active filter chips, selected list rows, and subtle status containers.
- **Background (`#F8F9F5` Warm Off-White):** The default screen canvas, reducing harsh glare compared to pure white while maintaining high contrast.
- **Surface (`#FFFFFF` Pure White):** Elevated cards, bottom sheets, dialogs, and top app bars.
- **On-Surface / Text:** Primary text uses `#18261E` for maximum legibility; secondary text and metadata use `#69736C`.
- **Outline / Divider (`#E0E5E0`):** Hairline 1dp borders for cards, list dividers, and input field strokes.
- **Semantic Accents:**
  - **Success (`#35834B`):** Healthy pod detection, completed scans, and target workforce met.
  - **Warning (`#C58A24`):** Moderate pod density, low lighting alerts, or workforce shortfall.
  - **Error (`#BD4545`):** Failed inference, diseased pod flags, and destructive actions.

## Typography

**Inter** is used across all typographic roles to provide clean, geometric legibility on high-DPI Android displays and strong outdoor contrast. Tabular numerals (`fontFeatureSettings = "tnum"`) should be enabled on all pod counts, confidence percentages, and workforce estimates so numbers align vertically in lists and summary cards.

- **Display & Headlines:** Reserved for total pod counts, harvest estimates, and screen titles. Use `display-lg-mobile` on compact phone viewports to prevent wrapping.
- **Body:** `body-lg` (16px) is the default for primary field descriptions and instructions; `body-md` (14px) handles secondary metadata and timestamps.
- **Labels:** Semi-bold weights (`label-lg`, `label-md`) ensure button text, chip labels, and camera overlay badges remain legible over varied foliage backgrounds.

## Layout & Spacing

This design system uses a **fluid grid** built on a strict **8-point (8dp) spacing system** (`0.5rem` base unit, with `0.25rem` / 4dp half-steps for tight icon-to-label pairing).

- **Mobile (Compact, `< 600dp`):** Single-column fluid layout with `20dp` (`1.25rem`) to `24dp` (`1.5rem`) horizontal screen margins and `16dp` (`1rem`) vertical gaps between cards.
- **Tablet / Foldable (Medium & Expanded, `>= 600dp`):** 2-column or 12-column fluid grid with `24dp` margins and `16dp` gutters, allowing camera/scan previews to sit alongside workforce estimation breakdowns.
- **Touch Targets:** Every interactive element (buttons, list items, icon toggles, chips) must maintain a minimum `48dp x 48dp` touch target, even when the visible icon or badge is smaller.

## Elevation & Depth

Visual hierarchy is achieved through **tonal layers** and **low-contrast outlines** rather than drop shadows.

- **Surface Separation:** Place `#FFFFFF` Pure White cards directly on the `#F8F9F5` Warm Off-White background, reinforced by a `1dp` `#E0E5E0` border.
- **No Excessive Shadows:** Do not use ambient or colored shadows on cards, buttons, or chips. Reserve minimal Material 3 elevation (`1dp–3dp` tonal/shadowed) strictly for floating action buttons (FABs), modal bottom sheets, and temporary snackbars.
- **Camera Overlays:** When displaying detection bounding boxes or live HUD metrics over the camera feed, use solid or high-opacity (`90%`) `#FFFFFF` or `#18261E` pill containers—never backdrop blurs or glassmorphism.

## Shapes

The shape language uses **Rounded** geometry (`roundedness: 2`) aligned with Material Design 3 defaults:

- **Cards & Containers:** `12dp` to `16dp` corner radius (`rounded-lg` / `1rem`) for scan summary cards, workforce estimation panels, and bottom sheets.
- **Buttons & Inputs:** `8dp` (`0.5rem`) corner radius for standard buttons and outlined text fields; `100%` pill shape for compact status chips and camera capture triggers.
- **Bounding Boxes:** `4dp` (`0.25rem`) corner radius on live computer vision detection frames to keep pod boundaries crisp.

## Components

- **Buttons:**
  - *Primary (Filled):* `#24543A` background, `#FFFFFF` label (`label-lg`), `48dp` minimum height, `8dp` corner radius.
  - *Secondary (Tonal):* `#E5EDE2` background, `#18261E` label, `48dp` minimum height.
  - *Outlined / Text:* Transparent background, `1dp` `#E0E5E0` border (for outlined), `#24543A` label.
- **Cards:** `#FFFFFF` surface, `1dp` `#E0E5E0` border, `12dp–16dp` corner radius, `16dp` (`space-md`) internal padding.
- **Chips:** Filter and status chips use `32dp` visual height (with `48dp` touch target padding), `#E5EDE2` fill when selected, `#FFFFFF` with `1dp` `#E0E5E0` border when unselected.
- **Lists:** Minimum `56dp` row height, `16dp` horizontal padding, `#18261E` primary title, `#69736C` supporting text, separated by `1dp` `#E0E5E0` hairline dividers.
- **Input Fields:** Material 3 OutlinedTextField style with `#FFFFFF` fill, `1dp` `#E0E5E0` resting border, `2dp` `#24543A` focused border, and `#BD4545` error border.
- **Checkboxes & Radio Buttons:** `#24543A` active fill with `#FFFFFF` checkmark/dot; `#69736C` `2dp` stroke when unchecked.
- **Domain-Specific Components:**
  - *Pod Detection HUD:* High-contrast top bar displaying live pod count, ripeness breakdown, and confidence badge.
  - *Workforce Estimation Card:* Structured summary card pairing total detected pods with recommended harvester count and estimated hours, using tabular numerals.