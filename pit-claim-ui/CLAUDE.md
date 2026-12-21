# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Context

This is the front end of the PIT Claims Calculator. See `../CLAUDE.md` for how it connects to the Claims API and the generated Angular client library.

The folder holds two parts that ship in one container image:

- `angular/`: The Angular 21 application (NgModule-based, NgRx store and effects, Angular Material, service worker).
- `express-server/`: A small Express 5 server that serves the built application in production.

## Commands (`angular/`)

- `npm start`: Dev server on `http://localhost:4200/`. It loads `src/assets/data/appConfig.local.json`.
- `npm run build`: Development build.
- `npm run build.prod`: Production build to `dist/pit-claim/browser` with base href `/pub/pit-claim/`. It also rewrites the service worker cache prefix in `ngsw-worker.js`, so the PIT applications that share a host do not overwrite each other's caches.

There are no working test or lint commands. `angular.json` defines no `test` or `lint` target, `package.json` has no Karma or Jasmine dependencies, and the project contains no `*.spec.ts` files. `npm run lint` and `ng test` therefore fail. `eslint.config.mjs` and the `@angular-eslint` packages exist, but the `lint` target that `ng lint` needs is missing from `angular.json`.

Dependencies include `@cirras/cirras-claims-api` (the generated Claims API client) and the `@bcgov/pit-common-*` libraries, which come from private npm registries. `npm install` needs an `.npmrc` with access to those registries; CI writes one from a secret.

## Architecture (`angular/src/app`)

- `containers/`: Routed page components (`calculations`, `calculation-detail`, `claims`, `application-root`). Each connects to the store and passes data to presentational components.
- `components/`: Presentational components. `components/calculation-detail/` has one folder per insurance plan (grapes, berries, blueberries and strawberries plant, grain basket, grain quantity, grain spot loss, grain unseeded), matching the commodity-specific calculation types in the Claims API.
- `store/`: One NgRx feature per area (`application`, `calculations`, `calculation-detail`, `claims`, `common`), each with actions, effects, reducer, selectors and state. Effects call the generated client (`DefaultService` from `@cirras/cirras-claims-api`).
- `conversion/`: `conversion-from-rest.ts` and `conversion-to-rest.ts` map between the generated REST types and the UI models in `models.ts`. A new field in a Claims API resource must be added here before the UI can use it.
- `app-routing.module.ts`: Routes, one detail route per calculation type. Each route declares the OAuth2 scopes it requires in `data.scopes`.
- `interceptors/`, `services/`: The HTTP interceptor and application services. Authentication and shared base classes come from `@bcgov/pit-common-application-lib`.

Components are declared in `app.module.ts` (`standalone: false`); follow that pattern rather than adding standalone components.

## Runtime configuration

The application reads its settings from `assets/data/appConfig.json`, which contains `#{NAME}#` placeholders. At startup, `express-server/server.js` replaces them with environment variables (`BASE_URL`, `APPLICATION_ENVIRONMENT_NAME`, `CIRRAS_CLAIMS_REST_URI`, `PIT_UNDERWRITING_UI_URL`, `WEBADE_OAUTH2_*`, `UI_CHECKTOKEN_ENDPOINT`) and serves the result. A new configuration value must therefore be added in three places: `appConfig.json`, `appConfig.local.json` and the `replace` chain in `server.js`, plus the OpenShift manifest that sets the variable.

The server serves the application under `/pub/pit-claim` and returns `index.html` for any other path below it, so Angular routing works on reload. It listens on `TOMCAT_PORT` (default 8080).

## Versioning

The version appears in `angular/package.json` (the `@cirras/cirras-claims-api` dependency) and in `application.version` in both `appConfig.json` and `appConfig.local.json`. Update all of them in a version bump.

## Deployment

The `Dockerfile` (Node 24) copies `express-server/` and the prebuilt `angular/dist/pit-claim`, so `npm run build.prod` must run before the image is built. CI does this in `.github/workflows/build-ui-angular.yml`.
