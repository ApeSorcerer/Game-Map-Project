# Game Map: frontend

React 19 + TypeScript + Vite 8, Leaflet for the map, Tailwind CSS v4 for styling, and
[shadcn/ui](https://ui.shadcn.com) (Radix primitives) for the components. Package manager: pnpm.
See the [root README](../README.md) for running it together with the Spring Boot backend.

## Run

```bash
pnpm install
pnpm dev        # http://localhost:5173; /rooms and the /game websocket are proxied to the backend on :8081
pnpm lint
pnpm exec tsc -p tsconfig.app.json --noEmit   # type-check only
pnpm build      # type-check + build into ../backend/game-map/src/main/resources/static (served by Spring Boot)
```

Start the backend first, or API calls will fail with a proxy error.

## Styling

Tailwind CSS v4 through the official Vite plugin (`@tailwindcss/vite` in `vite.config.ts`). There is no
`tailwind.config.js`: all configuration lives in CSS.

- **Tokens:** `src/index.css`, in the `@theme` block. The default Tailwind palette is removed, so only
  project colours exist. Names are semantic: `paper` (page), `surface`, `raised` (floats over the map),
  `sunken` (inputs), `ink` / `ink-2` / `ink-3` / `ink-4` (text levels), `rule` / `rule-strong` (lines),
  `flag` (the action colour, orienteering-control orange, always with `flag-ink` text), `beacon` (you / your
  position), and the status colours `go`, `caution`, `alarm`. Those five accent colours each have a `-soft`
  (tinted background) and a `-strong` (text on that tint) partner.
- **Dark mode:** the same token names get dark values in a `prefers-color-scheme: dark` block, so components
  use `bg-surface text-ink` and never need `dark:` variants. There is no `.dark` class.
- **shadcn tokens:** shadcn/ui's names (`background`, `foreground`, `card`, `popover`, `primary`, `muted`,
  `muted-foreground`, `accent`, `destructive`, `border`, `input`, `ring`, `--radius`) are aliases of the project
  tokens (`primary` = `flag`, `muted` = `sunken`, `border` = `rule`, `input` = `rule-strong`, `ring` = `ink`...),
  so components added with the shadcn CLI come out in the project's colours. App code uses the project names.
  `rounded-md` equals `rounded-control` and `rounded-xl` equals `rounded-card`.
- **Fonts** (self-hosted with Fontsource, no external requests): Atkinson Hyperlegible Next for text
  (`font-sans`), Atkinson Hyperlegible Mono for codes and numbers (`font-mono`), and Archivo with its width
  axis for display type (`font-display`, used with `font-stretch-125%` for the wordmark and section labels).
- **Other tokens:** `rounded-control` / `rounded-card`, `shadow-lift` (cards) / `shadow-float` (HUD over
  the map), `ease-snap`, `animate-beacon` (pulsing ring).
- **Base layer:** a single focus style (3px ink outline) for everything, `color-scheme`, font smoothing,
  balanced headings, `prefers-reduced-motion` handling, and a bare `border` drawing in `rule` (as shadcn expects).
- **Animations and state variants:** `tw-animate-css` (`animate-in`, `fade-in-0`, `slide-in-from-bottom-2`...)
  is imported at the top. The `data-open:` / `data-closed:` / `data-checked:` / `data-vertical:`... variants that
  shadcn components use are copied into `index.css` from the shadcn package, so the app doesn't install the shadcn
  CLI as a dependency.
- **Leaflet:** `leaflet/dist/leaflet.css` is imported unlayered, so it beats Tailwind's preflight (which is in
  `@layer base`); tiles and markers keep their sizes.

### Design direction

A field kit for playing outdoors on a phone: ink-on-paper contrast that survives sunlight, 48px+ touch
targets, one action colour taken from the orienteering control flag (white/orange square, also the favicon
and the `ControlFlag` mark), hyperlegible type, and a "night map" dark theme.

## Components

### shadcn/ui primitives (`src/components/ui`)

Added with the shadcn CLI (`components.json`: Radix base, `@/` alias, CSS variables) and then restyled to the
design above: project tokens instead of the stock palette, the global ink focus outline instead of shadcn's focus
rings, the existing control sizes, and the project's icons (`src/components/icons.tsx`) instead of lucide. Import each from
its file, e.g. `import { Button } from '@/components/ui/button'`. Combine classes with `cn()` from
`src/lib/utils.ts` (clsx + tailwind-merge taught the custom theme names, so a `className` you pass overrides
the defaults).

| Component | Notes |
| --- | --- |
| `button` | `variant` default (flag orange) / secondary (= outline) / ghost / destructive / float (over the map) / link; `size` sm / default / lg / icon-sm / icon / icon-lg; `asChild`; `loading` (spinner, `aria-busy`, ignores clicks but keeps focus). Icons go in as children. Defaults to `type="button"`. |
| `badge` | `variant` neutral / flag (host) / beacon (you) / go / caution / alarm |
| `alert` | `Alert` (`variant` error / warning / info / success; errors are `role="alert"`, the rest `role="status"`) with a leading icon, `AlertTitle`, `AlertDescription`, `AlertAction` |
| `card` | `Card` (`variant` card / float / inset, `size` none / sm / default / lg, `asChild` for a `section` or `form`), `CardHeader`, `CardEyebrow` (map-legend label), `CardTitle` (`asChild` with an `h2`/`h3`), `CardDescription`, `CardAction`, `CardContent`, `CardFooter` |
| `input`, `label`, `field` | Text input and the `Field` family (`FieldLabel`, `FieldDescription`, `FieldError`, `FieldSet`, `FieldLegend`...). `FieldError` stays mounted as a polite live region |
| `select` | Radix select (listbox popover with typeahead and arrow keys); the trigger looks like the text inputs, the list floats like the map HUD |
| `radio-group` | Radix radio group (arrow keys move the selection) |
| `input-otp` | One real input drawn as cells (`input-otp`) |
| `tooltip` | Radix tooltip drawn like the player labels on the map; `TooltipProvider` wraps the app in `main.tsx` |
| `collapsible` | Unstyled Radix collapsible (the map's player sheet) |
| `avatar`, `separator`, `spinner` | `spinner` is the project's ring, `size` sm / md / lg, `label` to announce it |

To add another component: `pnpm dlx shadcn@latest add <name>`, then restyle it the same way (the CLI will
also want `lucide-react` for icons; swap them for `src/components/icons.tsx`).

### App components (`src/components`)

Built from the primitives. Form fields nest their control inside the `<label>` (and link it with `htmlFor`), so
"the input inside the label" lookups work; hint and error sit outside the label and are wired with
`aria-describedby`. The exception is `SelectField`: its trigger is a button with a hidden native `<select>` next
to it, so the label sits beside it and is linked by `htmlFor` only.

| Component | Purpose |
| --- | --- |
| `TextField` | Label, `hint`, `error` (sets `aria-invalid`, announced), all `<input>` props |
| `SelectField` | Label, `hint`, `error`, `options`, `value` / `onValueChange` around the shadcn select |
| `ChoiceGroup` | Radio cards with descriptions (e.g. location visibility), on the radio group |
| `NumberStepper` | Native number input (string `value`, so it can be cleared) with big − / + buttons; `min` / `max` / `step` / `required` validate on submit |
| `RoomCodeInput` | 6-digit code entry on `input-otp`, drawn as two groups of cells; digits only (pasting "482 913" works), tap a cell to replace that digit |
| `RoomCode` | The code as a big card with a "Room 123456" heading, Copy code, Copy link and (where supported) Share; `status` slot; `size="sm"` for the map HUD |
| `StatusDot`, `ConnectionStatus` | Coloured dot; websocket status (connecting / connected / reconnecting / disconnected) |
| `PlayerAvatar` | Player initial on the player's map colour (`playerColors(room.players)` in `src/lib` gives everyone a distinct colour, the same on every device) |
| `ControlFlag`, `Wordmark` | The brand mark and the "Game Map" wordmark |
| `icons.tsx` | Inline SVG icons (copy, share, crosshair, exit, users, ...) |
| `AppShell`, `CourseMap` | Header with the wordmark `<h1>` and a content column; the home page's how-it-works drawing (an orienteering course on a topo map) |

The game map's Leaflet chrome (tooltips, zoom buttons, attribution, the dark-mode tile filter) is styled at the
bottom of `src/index.css`, scoped to the `.game-map` container.

## Layout

```
index.html              title, theme-color, favicon
public/favicon.svg      control-flag mark
src/
  main.tsx              entry: imports index.css, renders <App />
  index.css             Tailwind entry: @theme tokens, dark values, shadcn token aliases, base layer
  App.tsx               screen switching, app shell, "Reconnecting to your room…" state
  screens/              Home, Join, Lobby screens
  ActiveGame.tsx        full-screen Leaflet map and its HUD; lazy-loaded (own chunk, prefetched in the lobby)
  api.ts, session.ts,   REST calls, session state, websocket and geolocation hooks
  use*.ts
  types.ts              shared types (Player, Room, GameSettings)
  components/           app components (above), icons.tsx
  components/ui/        shadcn/ui primitives (above)
  lib/                  cn() in utils.ts, playerColor() / playerColors(), useCopy(), useFieldIds()
```
