# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Overview

`nr-brmb-pit-claim` is the PIT Claims Calculator (CIRRAS Claims) monorepo. Each top-level directory is an independently built component; there is no root build file. Component-specific guidance lives in a `CLAUDE.md` inside the component directory where one exists.

| Directory | What it is | Build |
|---|---|---|
| `cirras-claims-api` | Main REST API (Java 21, Spring 6, Jersey, MyBatis, PostgreSQL), deployed as a WAR on Tomcat | Maven |
| `cirras-claims-listener-api` | Subscribes to CIRRAS policies and underwriting events on NATS JetStream and pushes the changes into the Claims API through its Sync endpoints | Maven |
| `cirras-claims-ngclient-lib` | Angular client library generated from the Claims API `swagger.json`, published to npm as `@cirras/cirras-claims-api` | Maven wrapping npm |
| `pit-claim-ui/angular` | Angular front end | npm |
| `pit-claim-ui/express-server` | Express server that serves the built Angular app and fills `assets/data/appConfig.json` from environment variables at startup | npm |
| `pit-claim-liquibase` | Database schema and reference data for the Claims database | Liquibase (Docker image) |
| `openshift` | OpenShift manifests for every deployed component | n/a |
| `crunchy-postgres` | Helm charts for the Crunchy Postgres cluster | Helm |
| `load-tests` | JMeter load tests (`.jmx`) with Windows launch scripts | JMeter |
| `pit-claim-war` | Deprecated former Tomcat-hosted front end, replaced by `pit-claim-ui`. Do not modify. | n/a |

## How the components connect

```
CIRRAS Policies / Underwriting --NATS--> cirras-claims-listener-api --REST (Sync endpoints)--> cirras-claims-api --> PostgreSQL
                                                                                                  |   (schema: pit-claim-liquibase)
                                                                                                  +--NATS--> outbox events
cirras-claims-api build --> swagger.json --> cirras-claims-ngclient-lib --> @cirras/cirras-claims-api --> pit-claim-ui
```

Consequences of this chain:

- A change to a Claims API endpoint or resource class changes the generated `swagger.json`. The UI only sees the change after `cirras-claims-ngclient-lib` is rebuilt and republished.
- The listener depends on `cirras-claims-api-client`, so changes to the Sync endpoints or shared resource classes in `cirras-claims-api-common` must be reflected in the listener.
- Schema changes belong in `pit-claim-liquibase`, never in the Java components. MyBatis mapper XML in the API must be updated to match.
- Both Java components implement single-active-node failover through a `SyncOwnership` table. The listener runs as an OpenShift StatefulSet (`openshift/cirras-claims-listener-api-statefulset.yaml`); the API runs as a Deployment.

## Versioning

All components share one version (currently `2.5.3-SNAPSHOT`), set in each component's POM, in `pit-claim-ui/angular/package.json` (as the `@cirras/cirras-claims-api` dependency version), and in the Dockerfiles that copy WAR files by exact name. A version bump must update all of these together. Release work is integrated on `feature/<version>` branches (for example `feature/2.5.3`).

## Maven setup

`settings.xml` at the repository root defines all required repositories: the NRS Artifactory, the OpenShift Artifactory, and GitHub Packages for `bcgov/nr-brmb-pit-common` (the shared `pit-common-*` libraries) and `bcgov/nr-brmb-pit-policies`. Credentials are passed as properties. Build any Java component with:

```
mvn --settings=settings.xml -f <component>/pom.xml \
  -Drepo.login=... -Drepo.password=... \
  -DopenshiftRepo.login=... -DopenshiftRepo.password=... \
  -DghPkgRepo.login=... -DghPkgRepo.password=... \
  clean install
```

Both Java components set `<skipTests>true</skipTests>` in surefire, so `mvn test` does not run tests; run them from the IDE (see `cirras-claims-api/CLAUDE.md`). `mvn -o -f <component>/pom.xml test-compile` checks that the tests compile. Offline mode (`-o`) needs no credentials, but requires the dependencies to be in the local Maven repository already, from an earlier build run with credentials.

## UI commands (`pit-claim-ui/angular`)

- `npm start`: dev server on `http://localhost:4200/`
- `npm run build.prod`: production build with base href `/pub/pit-claim/`; also rewrites the service worker cache prefix

The UI has no working test or lint commands; see `pit-claim-ui/CLAUDE.md`.

## Database migrations (`pit-claim-liquibase`)

`changelog.json` lists changesets in order. Each release adds a folder `scripts/02_00_xx/<MM_mm_pp>/<nn>/` containing `cirras.ccs.<version>_<nn>.ddl.json` (and `.dml.json` for data), and a matching `include` line is appended to `changelog.json`. `db_preconditions/` holds one-time database, role, login and schema setup that Liquibase does not manage.

## CI/CD

All GitHub Actions workflows in `.github/workflows/` are manually triggered (`workflow_dispatch`):

- `build-one.yml`: build one chosen component (calls `build-package.yml` for Java, `build-npm.yml` for the client library, `build-ui-angular.yml` for the UI)
- `build-dev.yml`: build the API, client library and UI together
- `liquibase-ddl.yml`: build the Liquibase image and apply it through `openshift-deploy.yml`
- `openshift-deploy.yml`, `openshift-create-update-db.yml`: deploy components and the database to OpenShift

## Conventions

Work is tracked in Jira project `PIM`. Branches are named `feature/PIM-<number>-<short-description>`, and commit messages start with `PIM-<number>: `.

## Claude Code project settings

`.claude/settings.json` denies `git push`, `git reset --hard`, `rm -rf`, `curl`, `wget`, `oc`, `kubectl`, `npm publish` and any `mvn` command that runs the `deploy` phase (`mvn deploy` or `mvn <options> deploy`), and denies reading secrets, `.env` files, the OpenShift login in `~/.kube`, the `static.properties` files under `src/test/resources` (which hold the dev secrets) and the local Docker settings in `local-config/`. Maven commands are not pre-approved: an allow rule for `mvn ... test` would also allow any other goal added to the command. Pushing, publishing artifacts and deploying to OpenShift are left to the developer. Edit and Write calls run `.claude/hooks/protect-tests.sh` first, which blocks edits to test files when `TDD_PHASE=green`.
