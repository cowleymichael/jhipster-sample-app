# AGENTS.md — JHipster Sample Application (`v7.9.3` Baseline)

Operational guide for coding agents and engineers working in this repository during CVE remediation and Spring Boot modernization.

## 1. Repository & Stack Baseline

- **Origin:** `jhipster/jhipster-sample-app` pinned to tag `v7.9.3` (commit `7d39dfaa9edeae5ba8322bb44b7d7487764ef934`, Apache-2.0).
- **Backend (`pom.xml`):** Spring Boot `2.7.3`, JHipster `7.9.3` (`tech.jhipster:jhipster-dependencies`), Java `11`, Undertow `2.2.19.Final`, Hibernate `5.6.10.Final`, Liquibase `4.15.0`, Ehcache 3 (JSR-107), MapStruct `1.5.2.Final`, Springdoc OpenAPI.
- **Frontend (`package.json`):** Angular `14.2.0`, TypeScript `4.8.2`, Bootstrap `5.2.0`, Webpack `5.74.0`, Node `16.17.0` (`>=16.17.0`), npm `8.19.1`.
- **Source & test surface:**
  - `src/main/java/`: 78 Java files
  - `src/test/java/`: 38 Java test files — **191 `@Test` methods** (`51` Surefire unit + `140` Failsafe `*IT` integration tests) + **1 `@ArchTest`** (`TechnicalStructureTest`)
  - `src/main/webapp/`: 172 Angular TypeScript files, 50 HTML templates, 9 stylesheets
  - `src/main/webapp/**/*.spec.ts`: 71 Jest specs (**324** test cases)
  - `src/test/javascript/cypress/`: 9 Cypress E2E specs (**54** test cases)

## 2. Build, Test & Static Check Commands

### Backend — Fast Loop (In-Memory H2, Zero Docker Required)

The default Maven `dev` profile (`pom.xml`, `<activeByDefault>true</activeByDefault>`) runs all 191 Java tests and ArchUnit on in-memory H2 (`testdev`) and excludes `PostgreSqlTestContainer.java` from compilation:

```bash
# Unit tests only (51 Surefire tests + 1 ArchUnit test)
./mvnw -ntp test --batch-mode

# Full backend verification on H2 (all 191 Java tests + ArchUnit, no Docker)
./mvnw -ntp -Dskip.installnodenpm -Dskip.npm verify -Pdev --batch-mode

# Static checks (Maven Enforcer, Checkstyle nohttp, Javadoc)
./mvnw -ntp enforcer:display-info checkstyle:check javadoc:javadoc --batch-mode
```

### Backend — Production-Parity Integration Tests (Requires Docker)

`package.json` sets `"config.default_environment": "prod"`, so `npm run ci:backend:test` activates `-Pprod` (`testprod`) and starts a `postgres:14.5` Testcontainer via Docker:

```bash
npm run ci:backend:test
```

### Frontend — Build, Lint & Jest (Zero Docker Required)

Use `npm ci` (never bare `npm install`) so `package-lock.json` is not silently mutated:

```bash
npm ci
npm run ci:frontend:test   # runs webapp:build:prod, ESLint (pretest), and 324 Jest specs
npm run lint               # ESLint only
npm run prettier:check     # check formatting (run scoped to modified files if needed)
```

### Legacy Cypress E2E (Requires Docker)

Cypress E2E (`src/test/javascript/cypress/`) is isolated to the manual `e2e-cypress` workflow job in `.github/workflows/github-actions.yml`. Note that `package.json` `docker:db:*` scripts invoke removed `docker-compose` v1; use `docker compose` (v2) when running locally.

## 3. Vulnerability Scanning (`osv-scanner`) & Intake

Baseline and post-PR scans use `osv-scanner v2.7.1` across both `pom.xml` (Maven) and `package-lock.json` (npm):

```bash
osv-scanner scan source -r --format json --output-file osv-report.json .
```

GitHub Actions runs this scan in the `osv-scan` job and attaches `osv-report.json` as a build artifact on every push and pull request so every remediation PR has reproducible before/after CVE delta proof.

## 4. CVE Remediation & PR Discipline

1. **Keep readiness fixes separate from dependency remediation.** Never bundle CI/tooling/doc changes with CVE version bumps.
2. **Group PRs logically — never open one PR per CVE or per transitive package:**
   - **PR 1 (npm lockfile patches):** Safe same-major/minor npm lockfile upgrades and targeted `overrides` while keeping Angular 14 green.
   - **PR 2 (Spring Boot 2.7.18 ceiling proof):** Same-major Spring Boot patch bump (`2.7.3 -> 2.7.18`) to prove the non-breaking Java 11 ceiling cleanly before the major jump.
   - **PR 3 (Spring Boot 3.5.16 + Java 21 headline migration):** `javax.* -> jakarta.*` (32 files), Spring Security 6 Lambda DSL, native RFC 7807 `ProblemDetail` replacing Zalando `problem-spring-web`, Hibernate 6 / Springdoc v2, and Java 21 toolchain updates.
3. **Never weaken verification to make CI green.** Do not skip tests, disable ArchUnit/Checkstyle/Javadoc, or remove existing assertions.
4. **No force-push, no auto-merge.** Every PR requires green CI checks (`backend-h2`, `backend-prod-docker`, `frontend`, `osv-scan`), a before/after `osv-scanner` delta table in the PR body, explicit reachability notes for any residual CVEs, and human review before merge.

## 5. Known Codebase Gotchas

- **Java Enforcer & JaCoCo on Java 21 (PR 3):** `pom.xml` `maven-enforcer-plugin` hard-caps Java at `[11,19)` and `jacoco-maven-plugin` is pinned at `0.8.8` (must upgrade to `0.8.11+` for Java 21 bytecode). Update `java-version` in `.github/workflows/github-actions.yml` and `.github/workflows/codeql.yml` in the same PR.
- **`javax.*` packages that do NOT move to `jakarta.*`:**
  - `javax.sql.DataSource` in `src/main/java/io/github/jhipster/sample/config/LiquibaseConfiguration.java` stays `javax.sql.*`.
  - `javax.cache.*` (JSR-107) in `src/main/java/io/github/jhipster/sample/config/CacheConfiguration.java` stays `javax.cache.*` (add `<classifier>jakarta</classifier>` to Ehcache 3 on Spring Boot 3).
- **Path matcher on Spring Boot 3:** `spring.mvc.pathmatch.matching-strategy: ant_path_matcher` in `application.yml` is deprecated in Boot 3 and conflicts with Springdoc v2; migrate to the default `path_pattern_parser`.
- **Committed JHipster demo JWT placeholders (Secret Scanning / Droid Shield):** Four config files contain JHipster-generated sample `base64-secret` values used only for local dev/test fixtures:
  - `src/main/resources/config/application-dev.yml` (line 88)
  - `src/main/resources/config/application-prod.yml` (line 104)
  - `src/test/resources/config/application.yml` (line 75)
  - `src/main/docker/jhipster-control-center.yml` (line 46)
  Do not replace them with real credentials, do not copy their values into PR bodies or logs, and never commit real secrets, tokens, or `.env` files.
