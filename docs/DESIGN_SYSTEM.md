# MOMENTA — Warm Editorial Design System

## Color Tokens
| Token | Hex | Usage |
| :--- | :--- | :--- |
| Warm Black | `#171717` | Primary canvas background |
| Surface | `#22211F` | Cards, sheets, navigation surface |
| Elevated Surface | `#2B2926` | Modals, active chips, input containers |
| Warm Ivory | `#F1EDE5` | Primary ink, headlines, active controls |
| Secondary Text | `#B8B1A7` | Metadata, descriptions, timestamps |
| Border | `#393631` | Hairline 1dp editorial dividers & card outlines |
| Muted Purple | `#8B79B8` | Meaningful accents (*Resonated*, *Ripple*, active state) |
| Muted Purple Deep | `#6F638F` | Secondary containers, subtle state fills |
| Neutral Accent | `#B8A995` | Editorial labels, warm sand highlights |

## Typography
Bundled locally as static `.ttf` fonts in `app/src/main/res/font/`:
- **Latin Editorial Display:** `Playfair Display` (`R.font.playfair_display`)
- **Latin Body & UI:** `Plus Jakarta Sans` (`R.font.plus_jakarta_sans`)
- **Arabic Editorial Display:** `Amiri` (`R.font.amiri`)
- **Arabic Body & UI:** `Cairo` (`R.font.cairo`)

Language-aware `MomentaTypography(isArabic)` switches font families seamlessly when the user selects Arabic (RTL) or English (LTR).

## Layout & Accessibility
- 8dp spacing grid with generous editorial breathing room.
- Subtle 1dp borders instead of heavy drop shadows or glowing neon cards.
- 48dp minimum touch targets on every interactive element.
- Explicit `contentDescription`, `testTag` (`snake_case`), and `WindowInsets` edge-to-edge handling.
