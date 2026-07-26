# CLAUDE.md — frontend

React 19 + TypeScript on Vite 8. The repo root `CLAUDE.md` covers what spans both
halves of the stack.

## Commands

`mise run dev:web` and `mise run verify:web` from the repo root wrap these.

- **There is no test runner.** Do not invoke `pnpm test`.
- `pnpm smoke` (or `mise run smoke`) drives the running app in headless Chromium
  via `e2e/smoke.mjs` and asserts the chain is up. It needs the app running.
- `pnpm build` runs `tsc -b` first, so building is also the type check.
- `pnpm lint` is oxlint (`.oxlintrc.json`), not ESLint.

Vite hot-reloads, so an edit is visible without restarting anything.

## Formatting

oxfmt, configured by an intentionally empty `.oxfmtrc.json`, so its defaults
apply: **double quotes and semicolons** (Prettier-compatible). It also formats
JSON. `pnpm format` fixes, `pnpm format:check` gates, and a `PostToolUse` hook
already formats each file as it is edited.

Do not reintroduce single quotes or drop semicolons to match older code — the
formatter will simply put them back.

## Conventions

TypeScript `strict` is set explicitly in `tsconfig.app.json` and
`tsconfig.node.json`, because the create-vite template omits it.

API calls use **relative** URLs, and the `/api` proxy that makes them work lives
in `vite.config.ts`. Do not introduce an API base URL or an environment variable
for it.

Styling is hand-written CSS in three files: `src/index.css` (the design tokens on
`:root`, plus the dark-mode overrides), `src/App.css` (the shell — the nav and the
`main` layout) and `src/RegistrationPage.css` (the form, every selector scoped
under `.form` or `.field`). Use the existing tokens and dark mode costs nothing;
note that `background: var(--bg)` on inputs is load-bearing, since the user agent
default is white. There is no styling library, and no data-fetching library.

## Routing

`react-router` in declarative mode. Routes are declared in `src/App.tsx`, pages are
flat files in `src/` named `*Page.tsx` — there is no `pages/` directory, and two
pages do not warrant one.

- **Imports come from `react-router`.** `react-router-dom` was removed in v8 and is
  frozen at 7.x on npm; do not install it.
- Declarative mode only: `BrowserRouter` / `Routes` / `Route` / `Link` / `NavLink`.
  No loaders, no actions, no `@react-router/dev`, no framework mode.
- `NavLink` sets `aria-current="page"` itself, so active styling keys off that
  attribute rather than a parallel class.
- Deep links like `/inscription` work in dev with no config, because Vite's
  `appType` defaults to `"spa"` and installs an html fallback. A static production
  host would need its own rewrite rule — there is no deployment story here yet.
- Keep the catch-all `path="*"` route. Without it an unknown path renders nothing
  _and_ React Router warns on the console, which `e2e/smoke.mjs` treats as a
  failure.

## What smoke.mjs constrains

`e2e/smoke.mjs` scrapes `.row`, `.label` and `.value` on `/` and fails on **any**
console error. So: do not rename those classes, do not reuse them for anything
else, and keep `/` free of console output. It visits `/` only — the registration
form is checked interactively through the Playwright MCP server, because
submitting an invalid form makes Chromium log a 400 as a console error.
