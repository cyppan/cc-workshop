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

Styling is hand-written CSS in `src/App.css` and `src/index.css`. There is no
styling library, and no router or data-fetching library either.
