# Smart Focus Mode — Design System

Version: 1.0 | M1 shared visual specification

## Principles

Calm, clear, focused and low-distraction. Prioritize functional hierarchy, accessibility and platform-native behavior. Use shared semantic tokens across Android and Windows. Android remains XML Views + Material Components; no Jetpack Compose rewrite.

## Themes

Support System (default), Light and Dark. Persist the preference independently from protection settings. The UI must render correctly before asynchronous preference loading completes.

## Semantic colors

| Token | Light | Dark | Purpose |
|---|---|---|---|
| `background` | `#F5F7F8` | `#101719` | App canvas |
| `surface` | `#FFFFFF` | `#182225` | Cards/dialogs |
| `surfaceElevated` | `#FFFFFF` | `#202D30` | Elevated surfaces |
| `textPrimary` | `#172326` | `#EDF4F3` | Main text |
| `textSecondary` | `#536568` | `#B5C4C3` | Supporting text |
| `primary` | `#176B63` | `#78C9B9` | Primary actions |
| `onPrimary` | `#FFFFFF` | `#102321` | Content on primary |
| `outline` | `#CBD5D5` | `#405154` | Borders/dividers |
| `success` | `#237A4B` | `#72D39A` | Success |
| `warning` | `#946000` | `#F0C36D` | Caution |
| `error` | `#B3261E` | `#FFB4AB` | Error/destructive |
| `disabled` | `#879596` | `#718082` | Disabled content |

These are the initial product palette values for M1. Status must never be conveyed by color alone; pair color with text and/or icon and preserve readable contrast.

## Typography

Use the platform sans-serif family and system scaling.

| Role | Android baseline |
|---|---:|
| Screen headline | 28 sp |
| Title | 22 sp |
| Section title | 18 sp |
| Body | 16 sp |
| Supporting label | 14 sp |
| Caption | 12 sp |

Avoid fixed-height text containers that clip Arabic glyphs or enlarged text.

## Spacing and shape

Use a 4 dp grid: 4, 8, 12, 16, 24 and 32 dp. Common card radius 16 dp; input/button radius 12 dp. Interactive targets at least 48 dp.

## Components and states

Buttons, cards, text fields, dialogs, switches, status indicators, empty states and loading/error feedback must share consistent hierarchy and states. Destructive actions are distinct and clearly confirmed when data may be lost.

## Language and direction

- Languages: Arabic and English.
- Arabic: RTL. English: LTR.
- Use Android string resources; no user-facing hard-coded Kotlin strings.
- Use complete localized strings, not concatenated fragments.
- Mirror directional layout/navigation while keeping non-directional icons unmirrored.
- Format dates, times and numbers according to locale.

## Android resource mapping

- Default: `res/values/`.
- Dark: `res/values-night/`.
- Arabic: `res/values-ar/strings.xml`.
- English: `res/values-en/strings.xml`.
- Use AppCompat-compatible theme/language handling and Android resource direction support.
- System appearance is the default. Dynamic colors may be optional, but must not replace the semantic palette everywhere.

## Accessibility

Minimum 48 dp touch targets, sufficient contrast, visible focus states, TalkBack descriptions for meaningful icons, support for large text, and no reliance on animation or color alone. Keep transitions brief and nonessential.

## Protected scope

M1 defines the visual contract. M2 may change visible identity, resources, labels and layouts only. It must not change application ID, namespace, signing lineage, version code, face-template storage, settings keys, Device Admin, protection schedule, recognition algorithm, 20-second grace period, 30-second cooldown, 0.600 threshold or screen-lock mechanism.
