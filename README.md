# Claude Code workshop

A greenfield Spring Boot + React repo, kept deliberately bare. It is the starting
point for the workshop: the tooling, conventions and Claude Code setup are things
we add together, step by step.

| Path           | What it is                                                            |
| -------------- | --------------------------------------------------------------------- |
| `backend/`     | Spring Boot 4.1 on Java 25, built with Maven. Two endpoints.          |
| `frontend/`    | React 19 + TypeScript on Vite 8. Two pages, both calling the API.     |
| `compose.yaml` | MySQL 8.4. Nothing else runs in Docker.                               |
| `.mise.toml`   | The pinned toolchain, and every command you need.                      |
| `.claude/`     | `settings.json` and the `run-fullstack-app` skill.                     |
| `.mcp.json`    | Playwright, shared with the team so Claude can drive a browser.        |
| `CLAUDE.md`    | What Claude Code needs that this README does not say. One per half too. |

It started as a *walking skeleton*: the thinnest slice that still touches every
layer. `GET /api/health` asks MySQL `select 1` and reports what happened; the
React page at `/` renders the result. If that works, the whole chain works, so
anything that breaks later is something you added.

On top of that sits the first real feature, at `/inscription`: a registration
form for French liberal practitioners. `POST /api/registrations` validates it by
hand and writes a row, which makes it the first thing here that stores anything.

## First-time setup

### 1. Install mise (once per machine)

[mise](https://mise.jdx.dev) is a version manager for every language — think nvm,
but it also handles the JDK, and it reads the versions from a file in the repo.
You do **not** need to install Java, Maven or Node yourself.

```sh
brew install mise
echo 'eval "$(mise activate zsh)"' >> ~/.zshrc
exec zsh
```

### 2. Set up the repo

```sh
git clone <this repo> && cd cc-workshop
mise install     # fetches JDK 25, Node 24, pnpm 10 (~1 min, once)
mise run setup   # downloads Maven + npm dependencies
mise run db      # starts MySQL — needs Docker running
mise run dev     # API on :8080, web app on :5173
```

Open <http://localhost:5173>. Both rows, `API` and `MySQL`, should read `up` in
green. If MySQL is red, the app is still running fine — it is telling you the
database is not reachable, and the page says which command fixes it.

### 3. Code intelligence (one extra step for Java)

`.claude/settings.json` turns on a language server for each half of the stack, so
Claude Code reports type and compilation errors **as it edits** instead of only
when something runs a build. It also powers go-to-definition and find-references.

The TypeScript server is pinned in `.mise.toml`, so `mise install` already
fetched it. The Java one cannot be distributed that way and needs Homebrew:

```sh
brew install jdtls
```

Two things to know:

- **Launch Claude Code from a shell where mise is active.** The language servers
  are found on `PATH`, so without `eval "$(mise activate zsh)"` in your shell the
  TypeScript server is invisible and Java gets checked against the wrong JDK.
- **Restart Claude Code after the first setup.** Plugins are read at startup, so
  a session that was already open will keep reporting no server available.

This is a convenience, not a safety net: `mise run verify` remains the ground
truth for both languages.

### If you'd rather use your own JDK

Nothing here is mise-specific. The requirements are **JDK 25** and **Node 24**;
`backend/mvnw` downloads its own Maven. With those on your `PATH` you can skip
mise entirely and run `./mvnw` and `pnpm` directly — read `.mise.toml` for the
exact commands each task wraps.

## Everyday commands

```sh
mise tasks       # list all of these with descriptions
```

| Command             | What it does                                              |
| ------------------- | --------------------------------------------------------- |
| `mise run dev`      | API and web app together, with prefixed logs              |
| `mise run dev:api`  | Just Spring Boot, on :8080                                |
| `mise run dev:web`  | Just Vite, on :5173                                       |
| `mise run verify`   | What CI would check: formatting, tests, types, build       |
| `mise run format`   | Reformat everything in place (Java + TypeScript)          |
| `mise run smoke`    | Drive the running app in a browser and assert it works    |
| `mise run db`       | Start MySQL and wait until it really accepts connections  |
| `mise run db:stop`  | Stop MySQL, keeping the data                              |
| `mise run db:reset` | Stop MySQL and delete the data                            |

`mise run …` works even if you skipped the `mise activate` line — mise resolves
the toolchain itself. You only need activation for bare `java` / `./mvnw`.

## Formatting

One formatter per language, both enforced by `mise run verify`:

| Files | Tool | Style |
| --- | --- | --- |
| Java | spring-javaformat | Spring's own — tabs, which is what this code already used by hand |
| TS, JS, JSON | oxfmt | Prettier-compatible defaults: double quotes, semicolons |

`mise run format` fixes everything at once, but you should rarely need it:
`.claude/settings.json` registers a `PostToolUse` hook per language, so Claude
Code reformats each file as it edits it and formatting never reaches review.

Neither style is customised. `frontend/.oxfmtrc.json` is deliberately empty, and
spring-javaformat is not configurable by design — the point of a formatter is to
end the argument. If you do want create-vite's old look, set `singleQuote` and
`semi` in `.oxfmtrc.json`.

One asymmetry worth knowing: spring-javaformat has no single-file mode, so the
Java hook reformats the whole module (~0.9s per edit). oxfmt takes just the
edited file (~10ms).

## Verifying against the running app

Tests and type checks cannot tell you whether the page actually renders. Two
pieces close that gap.

**`mise run smoke`** drives the running app in headless Chromium, asserts every
status row reads `up`, fails on any console error, and writes a screenshot to
`frontend/e2e/screenshots/`. It is the scripted check — one command, exit 0 or a
message naming what broke. The driver is `frontend/e2e/smoke.mjs`.

Smoke visits **`/` only**, on purpose. It fails on any console error, and a form
submission the server rejects makes Chromium log `Failed to load resource: 400`,
so covering `/inscription` would mean either whitelisting error text or testing
the happy path alone — both of which weaken the guarantee that makes smoke worth
trusting. Check the form interactively instead.

**Playwright, via `.mcp.json`**, is the interactive counterpart: the MCP server is
shared through the repo rather than each person's own config, so Claude Code can
open the page, poke at it and screenshot without a script.

Both need the browser binary, which is a separate download from the npm package:

```sh
mise exec -- pnpm --dir frontend exec playwright install chromium
```

**The `run-fullstack-app` skill**, at `.claude/skills/run-fullstack-app/`. The
bundled `/run` and `/verify` skills otherwise guess how to launch a project from
its `package.json` and README, which breaks down as soon as a database, a second
process or a multi-step build is involved — all three are true here. The skill
records the real recipe instead: prerequisites, the two readiness lines to wait
for, how to probe health through the proxy, and which states look like failures
but are not.

Two things to expect the first time:

- Claude Code asks you to **approve the project MCP server**. `.mcp.json` is
  executable config arriving from version control, so approval is deliberate.
  `enabledMcpjsonServers` in `.claude/settings.json` pre-approves it, but that is
  ignored until you have trusted the workspace, so a fresh clone still prompts
  once. Until then `claude mcp get playwright` reports `⏸ Pending approval`.
- The skill and the MCP server are both read at **startup**, so restart an
  already-open session.

## How the pieces connect

```
browser  ──▶  Vite dev server  ──▶  Spring Boot  ──▶  MySQL
              :5173                 :8080             :3306 (Docker)
                     /api/* proxied
```

The frontend calls `/api/health` as a **relative** URL. Vite forwards anything
under `/api` to `localhost:8080` (`frontend/vite.config.ts`), so the browser only
ever sees one origin. That means no API base URL to configure per environment,
and no CORS to set up in Spring. Only the database runs in Docker — the API and
web app run on the host, so both keep fast reloads and an attachable debugger.

Ports in use: **5173** (Vite), **8080** (Spring), **3306** (MySQL). If you
already run MySQL locally, change the host port in `compose.yaml` and the
matching `spring.datasource.url` in
`backend/src/main/resources/application.properties`.

## Reading the backend, if you know TypeScript and not Spring

| Spring / Maven                    | The equivalent you already know                                                             |
| --------------------------------- | ------------------------------------------------------------------------------------------- |
| `pom.xml`                         | `package.json`. The `spring-boot-starter-*` entries are meta-packages that pull in a stack.  |
| `./mvnw`                          | The Maven wrapper — committed to the repo, downloads the right Maven itself. Like `npx`.     |
| `target/`                         | Build output, gitignored. Roughly `dist/`.                                                  |
| `application.properties`          | Your `.env` / config file.                                                                  |
| `@SpringBootApplication`          | The entrypoint. It scans the package for annotated classes and wires them together for you.  |
| `@RestController` + `@GetMapping` | The route definition. There is no central route table — routes live next to their handlers.  |
| `@PostMapping` + `@RequestBody`   | A POST route whose JSON body is already parsed into a record. No `JSON.parse`, no schema.     |
| `record Health(...)`              | A TS `type` plus a constructor. Returned records are serialised to JSON automatically.       |
| Constructor parameters            | Dependency injection. Spring passes `JdbcTemplate` in; nothing calls `new` on it.            |
| `@Component`                      | A class Spring should instantiate and inject, but which is not a route. Like a module export. |
| `@ExceptionHandler` + `@ResponseStatus` | How a non-200 is produced: throw, and the matching handler turns it into a status plus a body. |
| `JdbcClient`                      | The fluent query API — `sql(...).paramSource(...).update(...)`. `JdbcTemplate` is the older one. |
| `schema.sql`                      | Plain DDL, run at boot by `SchemaInitializer`. Not a migration tool — see below.              |
| `@WebMvcTest`                     | Boots only the web layer rather than the whole app, so the test stays fast.                 |
| `@MockitoBean`                    | Replaces one bean with a mock, so the test needs no real database.                          |

Worth knowing: annotations are how Spring does nearly everything, so the wiring
is implicit. When you cannot see where something is connected, it is usually an
annotation doing it.

## Deliberately not here yet

This repo is the *before* picture. Everything below is missing on purpose,
because deciding and configuring it together is the workshop:

- **No subagents, and no skills beyond `run-fullstack-app`.** What `.claude/`
  holds today: `settings.json` (language servers, format-on-edit hooks, MCP
  approval), one skill, and a `CLAUDE.md` at the root plus one per half.
- **Only one MCP server.** `.mcp.json` shares Playwright with the whole team;
  anything else you see in your own Claude Code comes from your personal
  user-level config and is not shared.
- **No JPA / Hibernate.** The backend uses plain `spring-boot-starter-jdbc`, so
  there is a real database connection but no ORM. We add JPA when we port the
  first real entity.
- **No migration tool** (Flyway / Liquibase). There *is* a schema now —
  `backend/src/main/resources/schema.sql`, reapplied at every startup — but
  nothing versions or alters it. It is one `create table if not exists`, so MySQL
  ignores an edit once the table exists and you need `mise run db:reset` to see
  it. Closing that gap is what Flyway would be for.
- **No validation library** (no `spring-boot-starter-validation`, so no `@Valid`).
  `RegistrationValidator` is a hand-written list of rules returning French
  messages. Explicit, and a fair before/after for the annotated version.
- **No tests against a real MySQL** (Testcontainers). `mise run verify` is fast
  and needs no Docker, which is why the tests mock the database.
- **No test runner on the frontend** (no Vitest, no Testing Library). There is
  one committed browser script, `frontend/e2e/smoke.mjs`, but it asserts the app
  is up rather than testing behaviour — it is not an E2E suite.
- **No CI pipeline.**
- **No auth, data-fetching or styling library.** The pages use `fetch` and
  hand-written CSS. There is now a router — `react-router` in declarative mode
  only, no loaders, no actions, no framework mode.

Known noise, neither a bug:

- On Java 25 the backend tests print a few `Mockito is currently self-attaching`
  warnings. Harmless, and fixing it properly means adding pom configuration we
  would rather discuss than pre-bake.
- `mise run verify` prints one stack trace from
  `RegistrationControllerTest.answersServiceUnavailableWhenTheDatabaseIsDown`.
  That test asserts the endpoint answers 503 when MySQL is down, and the
  controller logs the cause on the way — which is the behaviour you want in
  production, so the log stays.
