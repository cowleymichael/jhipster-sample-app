# Java runtime and deployment

Use JDK 21 for development and deployment. The application targets Java 17 or later; the Maven wrapper supplies Maven 3.9.16. The Java components are JHipster Framework 9.5.0 on the Spring Boot 4.2.0 platform. Node and npm for the Maven build come from the pins in `pom.xml`.

## Before upgrading

- Back up the database and keep a restorable copy of the old application and configuration. The existing Liquibase changelogs, shared `sequence_generator`, table names and UTC timestamp columns are retained. Liquibase upgrades its stored changeset checksums from version 8 to 9. Do not edit the original changesets or clear checksums.
- The Compose and Testcontainers PostgreSQL images move from 14 to 16. Never point a PostgreSQL 16 container at a 14 data directory. Use the [PostgreSQL major upgrade procedure](https://www.postgresql.org/docs/16/upgrading.html) or restore a tested dump into a fresh 16 cluster before switching.
- Review the [Liquibase 5 license](https://fsl.software/FSL-1.1-ALv2.template.md). The runtime and Hibernate 7 diff tooling use Liquibase 5.0.4. Its Functional Source License restricts competing use and changes to Apache 2.0 after two years for each release. This is not the immediately permissive Apache license of the earlier runtime.
- Servlet applications now use Jakarta APIs. The embedded server is Tomcat 11, not Undertow. WAR deployments require a Servlet 6.1+ container, such as Tomcat 11. Replace Undertow-specific server tuning and any external `javax.servlet` integrations before deployment.

## Configuration

Use UTC for database sessions and the JVM. Preserve the existing application signing key and other deployment secrets in your external configuration. Spring Security still accepts the existing API token format and uses the same role and URL rules. JSON uses Jackson 3 in Spring MVC; Jackson 2 remains a separate, platform-managed dependency of libraries that require it.

Set `jhipster.logging.logstash.ring-buffer-size` instead of `jhipster.logging.logstash.queue-size`. Set `management.prometheus.metrics.export.enabled` instead of `management.metrics.export.prometheus.enabled`. The production profile still disables Prometheus export unless explicitly enabled. API documentation remains profile-controlled. Liquibase analytics are off by default.

## Verify

```sh
TZ=UTC ./mvnw -Pdev clean verify
TZ=UTC ./mvnw -Pprod clean verify
TZ=UTC ./mvnw -Pprod,war clean verify
```

The first command runs Java tests on H2. Both production commands build and test the web app and run Java tests on PostgreSQL. The production integration tests use Testcontainers by default. Without a container runtime, provision an empty, disposable PostgreSQL database named `jhipster_test` on `127.0.0.1`. Set `TEST_POSTGRES_PORT`, `SPRING_DATASOURCE_USERNAME` and `SPRING_DATASOURCE_PASSWORD` for that test process only. This option changes only how the test database is supplied, not the migrations, schema validation or assertions. Do not reuse a production or development database.

Production packaging also requires Testcontainers or the disposable PostgreSQL database above. In particular, `npm run java:jar:prod` passes `-DskipTests`, but Maven Failsafe still runs the integration tests.

Both production artifacts support `java -jar`. For an external WAR, the embedded Tomcat libraries are in `WEB-INF/lib-provided`. The external deployment was tested on Tomcat 11 as `ROOT.war` at `/`, not at a subpath. Tomcat reported thread-local cleanup problems at shutdown. Replace the entire server process rather than hot-redeploying the WAR.

After deployment check the health endpoint, client routes, login, data from before the upgrade, and the management pages.

## Back out

Stop writes. Restore the pre-upgrade database snapshot with its matching PostgreSQL major version, then restore the previous application, server and configuration as a unit. Reconcile any later writes before reopening traffic.
