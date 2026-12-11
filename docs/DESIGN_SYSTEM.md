# Smart Focus Mode — Design System

Version: 1.0  
Status: Initial shared specification for M1; visual values are design tokens, not permission to change protection behavior.

## Product principles

- Clear, calm, focused and low-distraction.
- Functional hierarchy before decoration; avoid unnecessary motion and visual noise.
- Shared semantic tokens and component behavior across Android and Windows.
- Preserve native platform conventions and accessibility.
- Android remains XML Views + Material Components; do not migrate to Jetpack Compose.

## Themes

Support three user choices:

- **System** — follow the operating-system appearance.
- **Light** — use the light token set.
- **Dark** — use the dark token set.

The preference must be persisted without changing protection settings. The initial screen should render correctly before asynchronous preference loading completes.

## Color tokens

Use semantic names rather than hard-coded colors in screen layouts. The values below are the initial product palette for M1 and may be refined only through a documented design review.

| Token | Light | Dark | Purpose |
|---|---|---|---|
| `color.background` | `#F5F7F8` | `#101719` | App canvas |
| `color.surface` | `#FFFFFF` | `#182225` | Cards and dialogs |
| `color.surfaceElevated` | `#FFFFFF` | `#202D30` | Elevated surfaces |
| `color.textPrimary` | `#172326` | `#EDF4F3` | Main text |
| `color.textSecondary` | `#536568` | `#B5C4C3` | Supporting text |
| `color.primary` | `#176B63` | `#78C9B9` | Primary action and selected state |
| `color.onPrimary` | `#FFFFFF` | `#102321` | Text/icons on primary |
| `color.outline` | `#CBD5D5` | `#405154` | Borders and dividers |
| `color.success` | `#237A4B` | `#72D39A` | Confirmed success |
| `color.warning` | `#946000` | `#F0C36D` | Caution |
| `color.error` | `#B3261E` | `#FFB4AB` | Errors and destructive actions |
| `color.disabled` | `#879596` | `#718082` | Disabled content |

Do not communicate state by color alone; pair status colors with text and/or an icon. Maintain readable contrast for text, controls and focus indicators.

## Typography

Use the platform's standard sans-serif family. Establish a small consistent scale:

| Role | Android sp baseline |
|---|---:|
| Display / screen headline | 28 |
| Title | 22 |
| Section title | 18 |
| Body | 16 |
| Supporting / label | 14 |
| Caption | 12 |

Allow system font scaling. Avoid fixed-height text containers that clip Arabic glyphs or enlarged text.

## Spacing and shape

Use a 4 dp base grid. Standard spacing tokens: 4, 8, 12, 16, 24, 32 dp. Common card radius: 16 dp; input/button radius: 12 dp; use consistent control heights and touch targets of at least 48 dp.

## Components

Define consistent states for buttons, cards, text fields, dialogs, switches, status indicators, empty states and loading/error feedback. Destructive actions must be visually distinct and require clear confirmation when data may be lost.

## Localization and direction

- Languages: Arabic and English.
- Arabic uses RTL layout; English uses LTR.
- Use Android string resources, never embed user-facing strings in Kotlin.
- Do not concatenate translated sentence fragments; use complete localized strings and formatting arguments.
- Layouts must mirror directional navigation and spacing correctly without mirroring non-directional icons.
- Preserve readable dates, times and numbers according to locale.

## Android implementation mapping

- Default resources: `res/values/`.
- Dark resources: `res/values-night/`.
- Arabic strings: `res/values-ar/strings.xml`.
- English strings: `res/values-en/strings.xml`.
- Use AppCompat-compatible theme/language handling and Android resource direction support.
- System appearance is the default theme mode. Dynamic colors may be offered only as an opt-in compatible enhancement; they must not replace the semantic palette on every screen.

## Accessibility

- Minimum 48 dp touch targets.
- Sufficient contrast and visible keyboard/focus states.
- Content descriptions for meaningful icons; decorative icons are not announced.
- Support TalkBack and large font settings.
- Do not rely on animation or color alone to convey status.
- Respect reduced-motion expectations; transitions should be brief and nonessential.

## Protected scope

M1 defines the visual contract. M2 may update visible identity, resources, labels and layouts. It must not change the application ID, face-template storage, settings keys, Device Admin policy, protection schedule, face-recognition algorithm, 20-second grace period, 30-second cooldown, 0.600 threshold, or screen-lock mechanism.
