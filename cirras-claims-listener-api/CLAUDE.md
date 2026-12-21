# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Context

This component subscribes to CIRRAS Policies and Underwriting events on NATS JetStream and pushes the changes into the Claims API through its Sync endpoints. See `../CLAUDE.md` for how it connects to the other components of the `nr-brmb-pit-claim` monorepo.

The tech stack is Java 21, Spring 6 Java config (no Spring Boot), Jersey (JAX-RS, `jakarta.*`), jnats, MyBatis (for the failover table only) and JUnit 4. The application is packaged as a WAR and deployed on Tomcat 10.1 under the context path `/cirras-claims-listener-api/v1`. It has no database of its own apart from the `SyncOwnership` table in the Claims database.

## Build

Dependencies come from private repositories; see "Maven setup" in `../CLAUDE.md` for the full command with credentials. From this directory, pass `--settings=../settings.xml`.

The parent POM pins the versions of the upstream clients: `cirras-claims-api-client` (must match the Claims API version), `cirras-policies-api-rest-client` and `cirras-underwriting-api-client`. A change to the Claims API Sync endpoints or to `cirras-claims-api-common` requires a Claims API build before this component builds against it.

The `Dockerfile` copies the WAR by its exact versioned name (`cirras-claims-listener-api-rest-endpoints-2.5.3-SNAPSHOT.war`). When bumping the version in the POMs, update the `Dockerfile` as well.

## Tests

`maven-surefire-plugin` sets `<skipTests>true</skipTests>` as a literal in `cirras-claims-listener-api-rest-endpoints/pom.xml` and `cirras-claims-listener-failover-service/pom.xml`, so `mvn test` never runs tests in those modules and `-DskipTests=false` does not override it. Tests are run from the IDE.

The tests are integration tests that need external systems:

- Each tested module has a `src/test/resources/test-spring-config.xml` that expects PostgreSQL connection properties (`POSTGRES_URL`, `POSTGRES_USERNAME`, `POSTGRES_PASSWORD`). These values are not in the repository.
- Endpoint tests extend `test/EndpointsTest`, which loads that Spring XML, starts an embedded Jetty server, and swaps the OAuth2 token service for `TokenServiceStub`. The endpoints module's XML also defines an Oracle WebADE datasource (`webade.datasource.*`), and its `test.properties` holds Maven-filtered `failover.datasource.*` placeholders.
- `ClaimPoliciesEndpointsTest` and `ClaimUnderwritingListenerTest` call the real Claims, Policies and Underwriting APIs.
- `ClaimsListenerFailoverDaoTest` writes to the `SyncOwnership` table.

## Architecture

### Modules

- `cirras-claims-listener-model`: Shared enums and model types.
- `cirras-claims-listener-service-api`: The business logic. `CirrasClaimsPoliciesListenerServiceImpl` and `CirrasClaimsUnderwritingListenerServiceImpl` parse an event message, switch on its `eventType`, build `Sync*Rsrc` resources through `SyncClaimsPoliciesFactory` or `SyncClaimsUnderwritingFactory`, and call the Claims API through `CirrasClaimService`.
- `cirras-claims-listener-policies-event-listener` and `cirras-claims-listener-underwriting-event-listener`: The NATS consumers and their Spring config. The two modules are near copies of each other; a fix in one usually belongs in the other.
- `cirras-claims-listener-failover-service`: `FailOverService` and the MyBatis DAO for the `SyncOwnership` table.
- `cirras-claims-listener-api-rest-endpoints`: The WAR. It has no business endpoints, only the health check and Swagger. It wires everything together in `spring/EndpointsSpringConfig`.
- `cirras-claims-listener-api-rest-common` and `cirras-claims-listener-api-rest-client`: Resource types and a client for the listener's own REST API.

### Event flow

1. `FailoverEventListener` starts a timer when the Spring context is refreshed. Every 5 minutes, `FailoverTask` calls `FailOverService.asyncCheckForMaster` with the listener's process name. Only the node that owns the process in `SyncOwnership` (10-minute node expiry) starts listening; other nodes stop.
2. The event listener (`CirrasClaims*EventListenerImpl`) creates a JetStream pull subscription on the `claims_sync_rest_consumer` consumer and fetches one message at a time.
3. The message is passed to the matching listener service. On success the message is acknowledged; on any exception it is negatively acknowledged with `nakWithDelay`, so NATS redelivers it.
4. Errors are collected and emailed to `EMAIL_ADMIN_ADDRESS`, at most once every `EMAIL_ERROR_SEND_FREQUENCY` minutes.

| Listener | Stream | Process name in `SyncOwnership` | Events handled |
|---|---|---|---|
| Policies | `policies-event-channel` | `CLAIMS_CALCULATOR_POLICIES_EVENT_PROCESSOR` | Claim created, updated and deleted; policy and grower updates; commodity variety, code and coverage peril changes |
| Underwriting | `underwriting-event-channel` | `CLAIMS_CALCULATOR_UNDERWRITING_EVENT_PROCESSOR` | Berries DOP yield contract commodity created, updated and deleted |

Event types not listed in the service's `switch` are logged and ignored. To handle a new event type, add a `case` in the listener service, a factory method for the `Sync*Rsrc`, and, if needed, a new Sync endpoint in the Claims API.

### Configuration

Spring reads all settings as `${...}` placeholders: the NATS URL and NKey seed (`MESSAGE_QUEUE_URL`, `MESSAGE_QUEUE_CLAIMS_SYNC_REST_NKEY_SEED`), the Claims API URL and client credentials (`CIRRAS_CLAIMS_API_URL`, `CIRRAS_CLAIMS_REST_CLIENT_ID`, `CIRRAS_CLAIMS_REST_SECRET`, `WEBADE_GET_TOKEN_URL`), and the email settings (`EMAIL_*`). In OpenShift they come from `../openshift/cirras-claims-listener-api-configmap.yaml` and secrets. The failover datasource is looked up through JNDI as `java:comp/env/jdbc/cirras_claims_rest`, defined in `deploy-tools/context.xml`.

## Deployment

`deploy-tools/` holds the Tomcat `context.xml`, `server.xml`, `setenv.sh` and `log4j2.xml` copied into the image by the `Dockerfile`. The listener runs as an OpenShift StatefulSet with one replica (`../openshift/cirras-claims-listener-api-statefulset.yaml`); the `SyncOwnership` failover still protects against two nodes consuming at once during a rollout or scale-up.
