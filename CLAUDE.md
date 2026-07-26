# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

`backend/CLAUDE.md` and `frontend/CLAUDE.md` cover each half of the stack. This
file holds only what spans both.

## What this repo is for

A teaching repo for a workshop on migrating a Spring Boot + React codebase with
Claude Code. It grew from a *walking skeleton* — one endpoint, one page and the
wiring between them — and now carries one real feature on top: a registration form
for French liberal practitioners at `/inscription`, backed by
`POST /api/registrations`.

That feature is where the conventions live now: hand-rolled validation with French
messages, English identifiers everywhere, one error-body shape for every failure
status. Follow it rather than inventing a second pattern.

**Do not add dependencies, tests, CI, an ORM, migrations or configuration unless
asked.** The README's "Deliberately not here yet" section lists what is absent on
purpose — those are decisions, not gaps to fill.

## Commands

Everything is a mise task in `.mise.toml`, run from the repo root. `mise run …`
resolves the toolchain itself, so it works whether or not mise is shell-activated.

| Command | Purpose |
| --- | --- |
| `mise run verify` | The feedback loop: formatting, backend tests, frontend lint + type-check + build |
| `mise run format` | Reformat everything in place |
| `mise run dev` | API on :8080 and web app on :5173 together, prefixed logs |
| `mise run dev:api` / `dev:web` | One half only |
| `mise run db` | Start MySQL, blocking until it truly accepts connections |
| `mise run db:stop` / `db:reset` | Stop it, keeping or discarding data |
| `mise run setup` | Fetch Maven + npm dependencies |

`mise run verify` needs no Docker, and `backend/CLAUDE.md` explains why that must
stay true.

**Do not spend effort on formatting.** A `PostToolUse` hook in
`.claude/settings.json` reformats every file you edit, so match the surrounding
style loosely and let the hook settle it. `verify` fails on formatting drift, so
if you edited files outside the hook's reach, `mise run format` fixes it.

**To launch or verify the app, follow the `run-fullstack-app` skill** rather than
inferring a launch. It records the prerequisites, the readiness lines to wait for,
and which states only look like failures.

`verify` passing is not evidence that the page renders: it never starts the app.
Use `mise run smoke` for that — it drives a real browser and asserts the whole
chain. The Playwright MCP server in `.mcp.json` is for interactive poking.

## Architecture

Two independent projects with no monorepo tooling — no workspace, no shared
dependency graph, no build cache. `backend/` (Maven) and `frontend/` (pnpm) do not
reference each other; the mise tasks at the root are the only thing joining them.

**The `/api` contract.** The frontend fetches relative URLs and Vite proxies
`/api` to `localhost:8080`, so the browser only ever sees one origin. That is why
there is no CORS configuration in Spring and no API base URL in the frontend.
Keep new endpoints under `/api` and neither becomes necessary.

**Only MySQL is containerised** (`compose.yaml`). The API and web app run on the
host, which is what keeps reloads fast and a debugger attachable.
