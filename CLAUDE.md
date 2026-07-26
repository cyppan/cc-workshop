# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## What this repo is for

A teaching repo for a workshop on migrating a Spring Boot + React codebase with
Claude Code. It is a *walking skeleton*: one endpoint, one page, and the wiring
between them. Participants add tooling and conventions themselves, step by step.

**Do not add dependencies, tests, CI, an ORM, migrations or configuration unless
asked.** The README's "Deliberately not here yet" section lists what is absent on
purpose — those are decisions, not gaps to fill.

## Commands

Everything is a mise task in `.mise.toml`, run from the repo root. `mise run …`
resolves the toolchain itself, so it works whether or not mise is shell-activated.

| Command | Purpose |
| --- | --- |
| `mise run verify` | The feedback loop: backend tests, frontend lint + type-check + build |
| `mise run dev` | API on :8080 and web app on :5173 together, prefixed logs |
| `mise run dev:api` / `dev:web` | One half only |
| `mise run db` | Start MySQL, blocking until it truly accepts connections |
| `mise run db:stop` / `db:reset` | Stop it, keeping or discarding data |
| `mise run setup` | Fetch Maven + npm dependencies |

`mise run verify` needs no Docker, and must stay that way — the backend tests mock
the database rather than reaching for a real one. Adding Testcontainers would
change that contract, so raise it rather than assuming.

A single backend test class, or one method:

```sh
cd backend && ./mvnw test -Dtest='HealthControllerTest'
cd backend && ./mvnw test -Dtest='HealthControllerTest#reportsDatabaseUpWhenTheProbeQuerySucceeds'
```

There is **no frontend test runner**; do not invoke `pnpm test`. On the frontend,
`pnpm build` runs `tsc -b` first, so building is also the type check, and
`pnpm lint` is oxlint (`.oxlintrc.json`), not ESLint.

## Architecture

Two independent projects, with no monorepo tooling — no workspace, no shared
dependency graph, no build cache. `backend/` (Maven) and `frontend/` (pnpm) do not
reference each other; the mise tasks at the root are the only thing joining them.

**The `/api` contract.** The frontend fetches relative URLs, and
`frontend/vite.config.ts` proxies `/api` to `localhost:8080`. The browser only ever
sees one origin, which is why there is no CORS configuration in Spring and no API
base URL or environment variable in the frontend. Keep new endpoints under `/api`
so they inherit this; do not introduce CORS config or a configurable base URL.

**Only MySQL is containerised** (`compose.yaml`). The API and web app run on the
host, which is what keeps reloads fast and a debugger attachable.

**Failure reporting is deliberate.** `HealthController` catches the exception from
its `select 1` probe and reports `database: "down"` instead of propagating, and
`spring.datasource.hikari.initialization-fail-timeout=-1` lets the app boot with
MySQL stopped. Both look like bugs and are not — they make a broken link in the
chain self-diagnosing. Leave them alone.

**Persistence is JDBC only**: `spring-boot-starter-jdbc` and `JdbcTemplate`. There
is no JPA, no entity, no schema and no migration tooling, and the `workshop`
database is empty. Adding an ORM is a deliberate step, not a prerequisite.

## Spring Boot 4 specifics

Boot 4 renamed things, so Boot 3 material and older training data will be wrong:

- `spring-boot-starter-webmvc`, not `spring-boot-starter-web`
- `spring-boot-starter-webmvc-test` and `spring-boot-starter-jdbc-test`, not the
  monolithic `spring-boot-starter-test`
- `@MockitoBean`, not `@MockBean` (removed in Boot 4)
- `MockMvcTester` lives in `org.springframework.test.web.servlet.assertj` — Spring
  Framework, not a Boot package

Java version is set by `<java.version>` in `backend/pom.xml`. Backend tests print
several `Mockito is currently self-attaching` warnings on Java 25: known noise, not
a failure, and fixing it needs pom changes we have chosen not to pre-bake.

## Frontend specifics

TypeScript `strict` is set explicitly in `tsconfig.app.json` and
`tsconfig.node.json`, because the create-vite template omits it.

The frontend hot-reloads. **The backend does not** — Spring DevTools is not
installed, so a Java change needs `mise run dev` restarted before it takes effect.
