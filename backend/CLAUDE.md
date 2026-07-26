# CLAUDE.md — backend

Spring Boot 4.1 on Java 25, built with Maven. The repo root `CLAUDE.md` covers
what spans both halves of the stack.

## Commands

`mise run dev:api` and `mise run verify:api` from the repo root wrap the usual
build. To run one test class, or a single method:

```sh
cd backend && ./mvnw test -Dtest='HealthControllerTest'
cd backend && ./mvnw test -Dtest='HealthControllerTest#reportsDatabaseUpWhenTheProbeQuerySucceeds'
cd backend && ./mvnw test -Dtest='Registration*'
```

The tests mock the database, which is why `mise run verify` needs no Docker. Keep
it that way: introducing Testcontainers changes that contract, so raise it rather
than assuming.

**There is no hot reload.** Spring DevTools is not installed, so a Java change
needs `mise run dev` restarted before it takes effect.

## Formatting

spring-javaformat (Spring's own style: tabs, and the wrapping conventions the
Spring codebase uses). `spring-javaformat:validate` is bound to the `validate`
phase in `pom.xml`, so any Maven goal past validation fails on drift — including
`mise run verify`. `./mvnw spring-javaformat:apply` fixes it, and a `PostToolUse`
hook already runs that after every Java edit.

It has no single-file mode, so both the hook and the task reformat the whole
module. That takes about a second; do not try to optimise it per file.

## Spring Boot 4 specifics

Boot 4 renamed things, so Boot 3 material and older training data will be wrong:

- `spring-boot-starter-webmvc`, not `spring-boot-starter-web`
- `spring-boot-starter-webmvc-test` and `spring-boot-starter-jdbc-test`, not the
  monolithic `spring-boot-starter-test`
- `@MockitoBean`, not `@MockBean` (removed in Boot 4)
- `MockMvcTester` lives in `org.springframework.test.web.servlet.assertj` — Spring
  Framework, not a Boot package
- **Jackson is 3.x**, so the package root is `tools.jackson.*`.
  `com.fasterxml.jackson.databind` is not on the classpath at all, and
  `JacksonException` is unchecked, so `writeValueAsString` needs no try/catch.
  Boot-3-era snippets get this wrong.

The Java version comes from `<java.version>` in `pom.xml`.

Two things the tests print that are noise rather than failures: several
`Mockito is currently self-attaching` warnings on Java 25 (silencing it needs pom
configuration we have chosen not to pre-bake), and one stack trace from
`RegistrationControllerTest.answersServiceUnavailableWhenTheDatabaseIsDown`, which
is `RegistrationController` logging the cause of the 503 it is asserting.

## Persistence

JDBC only — no JPA, no entity, no ORM. Adding one is a deliberate step, not a
prerequisite. `JdbcTemplate` runs the health probe; `JdbcClient` (the fluent API)
runs the insert in `RegistrationStore`, which is the only writer.

The schema is `src/main/resources/schema.sql`, applied at every startup by
`SchemaInitializer`. It is **not** a migration tool: it is one
`create table if not exists`, so MySQL ignores an edit once the table exists.
**After changing the DDL, run `mise run db:reset`** or you will chase a column
that is not there.

`spring.sql.init.*` is deliberately untouched — see below for why.

## Validation

Hand-rolled, in `RegistrationValidator`. `spring-boot-starter-validation` is
deliberately not a dependency, so there is no `@Valid`, no `@NotBlank` and no
Jakarta Bean Validation anywhere; keep it that way unless someone asks.

The French messages in that class are the only French in the backend and reach the
practitioner unchanged. It is also the single source of truth for the allowed
values of `civility`, `profession` and `sector` — `schema.sql` has no CHECK
constraints on purpose, so an unknown value is a 400 with a message rather than a
500 out of MySQL.

400, 409 and 503 all answer with the same `{"errors":[{"field","message"}]}` body,
so the form has one rendering path. A null `field` means "not attributable to one
input, show a banner".

Adding a field touches four places: a component on `RegistrationForm`, a rule in
`RegistrationValidator`, a column in `schema.sql` and the insert in
`RegistrationStore`, plus a case in `RegistrationValidatorTest`.

## Failure reporting is deliberate

`HealthController` catches the exception from its `select 1` probe and reports
`database: "down"` rather than propagating, and
`spring.datasource.hikari.initialization-fail-timeout=-1` lets the app boot with
MySQL stopped. Both look like bugs and are not: together they make a broken link
in the chain self-diagnosing. Leave them alone.

`SchemaInitializer` swallowing its exception is the third of these, and the one
most likely to be mistaken for over-engineering — it exists instead of a one-line
`spring.sql.init.mode=always`. That property acquires a connection during context
refresh inside `DatabasePopulatorUtils.execute`, which rewraps the failure as an
`UncategorizedScriptException` that nothing catches, so with MySQL stopped the app
refuses to start and `/api/health` never exists to report `database: down`.
Neither property that looks like a fix is one:
`initialization-fail-timeout=-1` only covers pool construction, and
`spring.sql.init.continue-on-error` only decides what happens when an individual
statement fails — and no statement ever ran.

This is verifiable in about a minute, and worth doing before touching it: delete
the `catch`, run `mise run db:stop`, then `mise run dev:api`. Startup fails with
`BeanCreationException`. With the catch, it starts, logs one `WARN`, answers
`database: down`, and `POST /api/registrations` returns 503.
