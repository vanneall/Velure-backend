# Velure UI kit

Source: [Disney+, But Better (Copy)](https://www.figma.com/design/7GO5VHgrwnj5Kr3AB49RVZ/Disney---But-Better--Copy-?node-id=1017-6392). The connected Figma API did not expose inspect values, so the numeric palette is based on the public canvas preview. Keep the tokens in `src/ui-kit.css` as the single place for visual adjustments.

## Color tokens

| Role | Dark | Light | CSS token |
| --- | --- | --- | --- |
| Page | `#08090d` | `#f8f8f5` | `--ui-bg` |
| Surface | `#111318` | `#ffffff` | `--ui-surface` |
| Raised surface | `#1b1e25` | `#eeefed` | `--ui-surface-raised` |
| Hover surface | `#252a33` | `#e3e5e3` | `--ui-surface-hover` |
| Primary text | `#f6f7f9` | `#15181d` | `--ui-text` |
| Secondary text | `#a4aab5` | `#616874` | `--ui-text-muted` |
| Accent | `#f1d986` | `#776126` | `--ui-accent` |
| Danger | `#ff8b8b` | `#b83e49` | `--ui-danger` |

The existing `--md-sys-*` aliases map to these tokens for every page. Use contrast from surface color and spacing to group content. Borders are reserved for focus, selection and controls that otherwise have no clear affordance.

## Type and shape

- Typeface: Inter, weights 400, 500, 600 and 700. Icons: `lucide-react`.
- Sizes: 12, 14, 16, 20 and 28 px; display heading `clamp(32px, 4vw, 52px)`.
- Radii: 10 px for small controls, 16 px for fields, 24 px for cards, 32 px for dialogs, full pill for buttons and chips.
- Spacing steps: 4, 8, 12, 16, 24, 32 and 48 px.

## Core components

The app's shared component classes are styled in `src/ui-kit.css`:

| Component | Class | Use |
| --- | --- | --- |
| Primary action | `.button.button-primary` | Main action in a view or dialog |
| Secondary action | `.button.button-secondary` | Supporting action |
| Quiet action | `.button.button-ghost` | Low emphasis action |
| Destructive action | `.button.button-danger` | Delete or remove |
| Field | `input`, `textarea`, `select` | Forms and search |
| Media card | `.movie-tile`, `.video-card` | Catalog and saved titles |
| Navigation | `.app-header`, `.management-nav` | Main and management routes |
| Surface | `.settings-panel`, `.manage-tile`, `.profile-card` | Grouped content |

Keyboard focus remains visible on all interactive elements. Reduced motion disables card lift.
