# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Context

This is the main REST API of the `nr-brmb-pit-claim` monorepo. See `../CLAUDE.md` for how it connects to the listener, the Angular client library, the UI and the Liquibase schema.

The tech stack is Java 21, Spring 6 Java config (no Spring Boot), Jersey (JAX-RS, `jakarta.*`), MyBatis, PostgreSQL, and JUnit 4. The application is packaged as a WAR and deployed on Tomcat 10.1 under the context path `/cirras-claims-api/v1`.

## Build

Dependencies come from private repositories; see "Maven setup" in `../CLAUDE.md` for the full command with credentials. From this directory, pass `--settings=../settings.xml`. Build a single module with `-pl cirras-claims-api-server -am`.

The server build produces `cirras-claims-api-server/target/swagger.json` (via the swagger Maven plugin) and attaches it as a `swagger` classifier artifact. Endpoint signature changes therefore alter the generated Angular client in `cirras-claims-ngclient-lib`.

The `Dockerfile` copies the WAR by its exact versioned name (`cirras-claims-api-server-2.5.3-SNAPSHOT.war`). When bumping the version in the POMs, update the `Dockerfile` as well.

## Tests

`maven-surefire-plugin` in `cirras-claims-api-server/pom.xml` sets `<skipTests>true</skipTests>` as a literal, so `mvn test` never runs tests and `-DskipTests=false` does not override it. Tests are run from the IDE (`.vscode/settings.json` sets the Java test working directory to `cirras-claims-api-server`, which the tests rely on for relative paths such as `src/test/resources`).

All tests are integration tests against a real PostgreSQL database:

- `src/test/resources/test.properties` is Maven-filtered and reads `${cirras_claims.datasource.url}`, `${cirras_claims.datasource.username}` and `${cirras_claims.datasource.password}`. These are not defined in the repository; they must be supplied by a local Maven profile or `-D` properties before the test resources are processed.
- DAO tests (`data/repositories/*DaoTest`) load `TestConfig` plus `PersistenceSpringConfig` and write real rows, cleaning up in `@Before`/`@After` by fixed test claim numbers.
- Endpoint tests extend `test/EndpointsTest`, which starts an embedded server on port 8889, swaps the OAuth2 token service for a stub (`TokenServiceStub`), and calls the API through `cirras-claims-api-client`. Asynchronous processes (outbox polling and NATS publishing) are stopped unless `enableAsyncProcs` is set to true. Scopes requested per test come from `controllers/scopes/Scopes`.

## Architecture

### Modules

- `cirras-claims-api-common`: Resource classes (`*Rsrc`) and model interfaces shared by server and client. These are the wire types.
- `cirras-claims-api-client`: `CirrasClaimService`, a HATEOAS-style REST client that navigates from the top-level endpoints resource (`getTopLevelEndpoints()`) through links.
- `cirras-claims-api-server`: The WAR.

### Server layering (`ca.bc.gov.mal.cirras.claims`)

A request flows through these layers:

1. `controllers/*Endpoint`: JAX-RS resources extending `BaseEndpointsImpl` from `pit-common`. Authorization is scope-based (`controllers/scopes/Scopes`).
2. `services/CirrasClaimService`, `CirrasDataSyncService`, `CirrasClaimsOutboxService`: transactional business logic.
3. `data/assemblers/*RsrcFactory`: convert between DTOs and `*Rsrc` resources and build hypermedia links.
4. `data/repositories/*Dao`: thin DAO classes, each wrapping a MyBatis mapper interface in `data/repositories/mapper`. The SQL lives in matching XML files under `src/main/resources/ca/bc/gov/mal/cirras/claims/data/repositories/mapper/`. Adding a query requires editing both the mapper interface and its XML.
5. `data/entities/*Dto`: persistence objects.

Wiring is entirely Java config in `spring/`. `ApplicationInitializer` registers the Jersey servlet and filters and boots `EndpointsSpringConfig`, which imports the other configs. Every DAO is declared as an explicit `@Bean` in `PersistenceSpringConfig`, so a new DAO must be registered there. The datasource is looked up via JNDI as `jdbc/cirras_claims_rest` (defined in `deploy-tools/context.xml` in deployment). Application properties are loaded from `static.properties` (Maven-filtered).

### Claim calculations

A `ClaimCalculation` is the core aggregate. It has one commodity-specific child per insurance plan (Grapes, Berries, Plant Acres, Plant Units, Grain Unseeded, Grain Spot Loss, Grain Quantity, Grain Basket), each with its own DTO, DAO, mapper and XML. Grain Quantity calculations can span multiple claims and link through `ClaimCalculationGrainQuantity` and its detail table; Grain Basket calculations aggregate products.

### Data sync

The `Sync*Endpoint` controllers receive pushes of reference and claim data (claims, codes, commodities and varieties, coverage perils, declared yield contracts) from upstream CIRRAS systems, normally via `cirras-claims-listener-api`. `CirrasDataSyncService` upserts these into local tables.

### Outbox and event publishing

Certain changes (currently Berries claim calculations) are written to an outbox table (`ClaimCalculationBerriesOutbox`). Publishing to NATS runs on background timers:

- `AsyncMasterTask` runs on every node and uses `FailOverService` with the `SyncOwnership` table to elect a single master node per process (`CLAIMS_EVENT_PUBLISHER`), with a node-expiry timeout.
- Only the master node schedules `FetchOutboxTask`, which runs registered `OutboxProcessor` subclasses (for example `ClaimCalculationBerriesOutboxProcessor`) that read outbox rows and publish them through `controllers/publisher/EventPublisher` (jnats).
- Polling is controlled by properties `POLLING_OUTBOX_ENABLED`, `POLLING_OUTBOX_TIME`, `POLLING_OUTBOX_SECONDS_FREQUENCY`, `POLLING_OUTBOX_MAX_RECORDS` and `POLLING_OUTBOX_MAX_ITERATIONS`.

To add a new outbox-published entity, add an outbox table, DTO, DAO, mapper and XML, an `OutboxProcessor` subclass, and register them in the Spring config.

## Deployment

`deploy-tools/` holds the Tomcat `context.xml`, `server.xml`, `setenv.sh` and `log4j2.xml` copied into the image by the `Dockerfile`. The OpenShift manifests are `../openshift/cirras-claims-api-*.yaml`.
