---
name: run-fullstack-app
description: Build, run, and drive this Spring Boot + React app. Use when asked to start or restart the app, run its tests, build it, take a screenshot of the UI, or confirm a change works against the running app rather than against tests.
---

Three processes: MySQL in Docker, a Spring Boot API on :8080, and a Vite dev
server on :5173. Drive it with the smoke driver at `frontend/e2e/smoke.mjs`,
which runs headless Chromium against the page and asserts the whole chain. All
paths below are relative to the repo root, and every command is a `mise` task.

Do not infer the launch from `package.json` — it has no `start` script, and the
database and the second process are invisible from there.

## Prerequisites

Once per machine. The Playwright browser is a separate download from the npm
package, and the app is not drivable without it:

```sh
brew install mise && mise install
mise run setup
mise exec -- pnpm --dir frontend exec playwright install chromium
```

Docker must be running before the database will start.

## Run

```sh
mise run db     # MySQL 8.4; blocks until it genuinely accepts connections
mise run dev    # API :8080 + Vite :5173, logs prefixed [dev:api] / [dev:web]
```

`mise run dev` never exits. Start it in the background and **wait for both
readiness lines** before probing — do not `sleep`:

- `[dev:api] ... Started BackendApplication in N seconds`
- `[dev:web] ... VITE vX.Y.Z ready in N ms`

## Drive (agent path)

```sh
mise run smoke
```

That runs `frontend/e2e/smoke.mjs`, which navigates to <http://localhost:5173>,
waits for the status rows, asserts every row reads `up`, collects console and
page errors, and writes `frontend/e2e/screenshots/walking-skeleton.png`.

Healthy output, exit 0:

```
  API      up
  MySQL    up
  screenshot -> .../frontend/e2e/screenshots/walking-skeleton.png

smoke OK
```

A broken chain exits 1 and names the culprit, for example:

```
smoke FAILED: MySQL reports "down" — is it running? `mise run db`
```

Point it elsewhere with `BASE_URL=http://localhost:4173 mise run smoke`.

**Smoke covers `/` only.** The registration form at `/inscription` is not in it, on
purpose: smoke fails on any console error, and a rejected submission makes Chromium
log `Failed to load resource: 400`. Use the Playwright **MCP** server in `.mcp.json`
for that page — and for interactive poking generally.

To check the form end to end without a browser:

```sh
curl -si -X POST http://localhost:5173/api/registrations -H 'Content-Type: application/json' \
  -d '{"civility":"docteur","lastName":"Dupont","firstName":"Claire","email":"claire.dupont@example.fr","phone":"01 23 45 67 89","profession":"medecin","rppsNumber":"12345678901","practiceAddress":"12 rue des Lilas","postalCode":"75008","city":"Paris","siretNumber":"12345678901234","sector":"secteur-1","gdprConsent":true}'
# 201 {"id":1}; the same RPPS number again -> 409; `-d '{}'` -> 400 with 13 field errors
```

## Verify without a browser

```sh
curl -s http://localhost:5173/api/health
# {"service":"backend","database":"up"}
```

Probe :5173, not :8080 — going through the Vite proxy is what exercises the whole
chain.

```sh
mise run verify   # formatting, backend tests, frontend lint + types + build
```

`verify` needs no Docker and never touches the running app, so it passing is not
evidence that the page renders. That is what `mise run smoke` is for.

## Restart and stop

The frontend hot-reloads. **The backend does not** — there is no Spring DevTools,
so after any change to Java or `application.properties`, restart or the old
classes keep serving. Free the ports first, or the relaunch dies on a bind error:

```sh
lsof -ti:8080 -sTCP:LISTEN | xargs -r kill
lsof -ti:5173 -sTCP:LISTEN | xargs -r kill
mise run dev
```

Avoid a broad `pkill -f` — it can match the agent's own command line and kill the
session.

```sh
mise run db:stop    # stop MySQL, keep the data
mise run db:reset   # stop MySQL and delete the data
```

## Gotchas

- **The Playwright npm package and its browser are versioned separately.**
  Upgrading `playwright` silently invalidates the cached browser and the driver
  dies with `Executable doesn't exist at .../chromium_headless_shell-1234`. Rerun
  the `playwright install chromium` line above; nothing else fixes it.
- **`spring.datasource.hikari.connection-timeout=2000` is load-bearing.** Remove
  it and Hikari reverts to a 30s default, so with MySQL down `/api/health` hangs
  for 30.02s instead of ~2s. The page then sits on "Contacting the API…" and the
  driver times out blaming the *server*, which sends you hunting in the wrong
  place. Measured both ways.
- **`database: down` with HTTP 200 is by design**, not a server error — the app
  boots without MySQL so the page can name the problem. `mise run smoke` still
  fails on it, because a half-up chain is not a working app.
- **Never wait for network idle.** Vite's HMR websocket means idle never settles;
  the driver waits for the `.row` elements instead.
- **The driver lives in `frontend/e2e/`, not in this skill directory**, because
  `import { chromium } from "playwright"` resolves from the importing file's
  location and Playwright is installed in `frontend/node_modules`.
- **Backend tests print `Mockito is currently self-attaching` warnings** on Java
  25, plus one stack trace from the test that asserts `POST /api/registrations`
  answers 503 when MySQL is down. Known noise, not failures.
- **`Could not apply schema.sql, the database is unreachable` on startup is
  correct behaviour**, not a broken app: the app boots without MySQL by design.
  Start MySQL and restart, and the table is created.
- **A DDL edit needs `mise run db:reset`.** `schema.sql` is one
  `create table if not exists`, so MySQL ignores changes once the table exists.

## Troubleshooting

| Symptom | Fix |
| --- | --- |
| `Executable doesn't exist at .../chromium_headless_shell-<n>` | `mise exec -- pnpm --dir frontend exec playwright install chromium` |
| `smoke FAILED: could not reach http://localhost:5173` | `mise run dev` is not running, or you probed before both readiness lines appeared |
| `smoke FAILED: MySQL reports "down"` | `mise run db`, and check `docker ps` shows the container healthy |
| Health request takes ~30s | The Hikari `connection-timeout` property was removed from `application.properties` |
| A Java edit appears to do nothing | No hot reload — kill the ports and rerun `mise run dev` |
| Relaunch fails to bind | A previous run still holds :8080 or :5173; kill the listeners as shown above |
| A `schema.sql` edit appears to do nothing | `create table if not exists` — `mise run db:reset`, then restart |
| `POST /api/registrations` returns 503 | MySQL is down; `mise run db` and restart the API so the schema is applied |
