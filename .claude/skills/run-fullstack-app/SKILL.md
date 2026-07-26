---
description: How to build, launch and verify this Spring Boot + React app. Use when running, starting, restarting or screenshotting the app, and when confirming a change works against the running app rather than against tests.
---

# Run and verify this app

Three processes: MySQL in Docker, the Spring Boot API, and the Vite dev server.
Do not infer the launch from `package.json` or the README — use the commands
below. Every one of them is a `mise` task, run from the repo root.

## Prerequisites

Once per machine:

```sh
brew install mise && mise install   # JDK 25, Node 24, pnpm, TS language server
brew install jdtls                  # only needed for Java code intelligence
mise run setup                      # Maven + npm dependencies
npx playwright install chromium     # only needed for the Playwright MCP server
```

Docker must be running before the database starts.

## Launch

```sh
mise run db     # MySQL 8.4; blocks until it genuinely accepts connections
mise run dev    # API on :8080 and Vite on :5173, logs prefixed [dev:api]/[dev:web]
```

`mise run dev` never exits, so start it in the background and **wait for both
readiness lines** before probing anything:

- `[dev:api] ... Started BackendApplication in N seconds`
- `[dev:web] ... VITE vX.Y.Z ready in N ms`

Roughly a second each. Treating the command as finished, or probing before both
lines appear, produces a spurious connection-refused failure.

## Verify

Check through the Vite proxy on :5173 rather than hitting :8080 directly — that
exercises the whole chain, which is the point of the endpoint:

```sh
curl -s http://localhost:5173/api/health
# {"service":"backend","database":"up"}
```

Then, for anything user-visible, use the **Playwright MCP server** (configured in
`.mcp.json`) to open <http://localhost:5173>. The page shows one row per link in
the chain; both should read `up` in green:

```
API      up
MySQL    up
```

## Things that look like failures and are not

- **`database: down` with HTTP 200** is by design: the app boots even when MySQL
  is unreachable so the page can name the problem. If you are verifying anything
  that touches the database, check `mise run db` actually ran.
- **`Mockito is currently self-attaching` warnings** during backend tests are
  known noise on Java 25.

## Restarting

The frontend hot-reloads, so a `.tsx` edit needs nothing. **The backend does
not** — there is no Spring DevTools, so after any Java change, stop and re-run
`mise run dev` or the old classes keep serving.

Ports **5173**, **8080** and **3306** must be free; a previous run holding them
gives a bind error rather than a useful message. Check with
`lsof -ti:8080` before assuming the code is broken.

## Teardown

Stop the `mise run dev` process, then:

```sh
mise run db:stop    # stop MySQL, keep the data
mise run db:reset   # stop MySQL and delete the data
```
