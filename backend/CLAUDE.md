# CLAUDE.md — backend

Spring Boot 4.1 on Java 25, built with Maven. The repo root `CLAUDE.md` covers
what spans both halves of the stack.

## Commands

`mise run dev:api` and `mise run verify:api` from the repo root wrap the usual
build. To run one test class, or a single method:

```sh
cd backend && ./mvnw test -Dtest='HealthControllerTest'
cd backend && ./mvnw test -Dtest='HealthControllerTest#reportsDatabaseUpWhenTheProbeQuerySucceeds'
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

The Java version comes from `<java.version>` in `pom.xml`.

Tests print several `Mockito is currently self-attaching` warnings on Java 25:
known noise, not a failure. Silencing it needs pom configuration we have chosen
not to pre-bake.

## Persistence

JDBC only — `spring-boot-starter-jdbc` and `JdbcTemplate`. There is no JPA, no
entity, no schema and no migration tooling, and the `workshop` database is empty.
Adding an ORM is a deliberate step, not a prerequisite.

## Failure reporting is deliberate

`HealthController` catches the exception from its `select 1` probe and reports
`database: "down"` rather than propagating, and
`spring.datasource.hikari.initialization-fail-timeout=-1` lets the app boot with
MySQL stopped. Both look like bugs and are not: together they make a broken link
in the chain self-diagnosing. Leave them alone.
