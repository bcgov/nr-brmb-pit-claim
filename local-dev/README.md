# Local Docker setup

Runs the Claims API (`cirras-claims-api`) and the Claims UI (`pit-claim-ui`) in local Docker containers, built from the same Dockerfiles that the GitHub workflows use for OpenShift. The API connects to the dev database in OpenShift through a port-forward.

| Component | Address |
|---|---|
| API | `http://localhost:8443/cirras-claims-api/v1` |
| UI | `http://localhost:11200/pub/pit-claim/` |

Both ports are bound to `127.0.0.1`, so only this machine can reach them; other computers on your network cannot.

All commands below run in PowerShell from the repository root.

## Part 1: One-time preparation

**Step 1. Check the tools.** Make sure Docker Desktop is running, then run:

```powershell
docker version
docker compose version
mvn -v
npm -v
```

Each command should print a version. `docker version` should show both a Client and a Server section. If the Server section is missing, Docker Desktop is not running.

**Step 2. Set the Maven credentials.** The script builds the API online with `settings.xml`, so Maven downloads missing dependencies and newer `pit-common-*` SNAPSHOT versions, as the GitHub workflow does. It reads the credentials from six environment variables. Set them once as Windows user environment variables, so that every new PowerShell window has them:

```powershell
setx REPO_LOGIN '...'
setx REPO_PASSWORD '...'
setx OPENSHIFT_REPO_LOGIN '...'
setx OPENSHIFT_REPO_PASSWORD '...'
setx GH_PKG_REPO_LOGIN '...'
setx GH_PKG_REPO_PASSWORD '...'
```

`setx` affects only windows opened afterward, so open a new PowerShell window after running it. To set them for the current window only, use `$env:REPO_LOGIN = '...'` and so on.

If any of the six is not set, the script prints a warning and builds offline instead, which works only if all dependencies are already in your local Maven repository.

**Step 3. Set up the npm credentials.** The UI downloads its packages from two private registries: the NRS Artifactory (`nrs-virtual-npm`, including `@cirras/cirras-claims-api`) and GitHub Packages (the `@bcgov/pit-common-*` libraries). npm needs credentials for both in an `.npmrc` file. The GitHub workflow uses the `NPMRC` repository secret for this. Create `pit-claim-ui\angular\.npmrc` (ignored by git) or `%USERPROFILE%\.npmrc` with this content:

```
registry=https://bwa.nrs.gov.bc.ca/int/artifactory/api/npm/nrs-virtual-npm/
//bwa.nrs.gov.bc.ca/int/artifactory/api/npm/nrs-virtual-npm/:_auth=<base64 of artifactory-user:password>
@bcgov:registry=https://npm.pkg.github.com
//npm.pkg.github.com/:_authToken=<GitHub classic personal access token>
```

- `_auth` is the Base64 encoding of `user:password` for your Artifactory account. To produce it in PowerShell: `[Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes('user:password'))`.
- The GitHub token must be a **classic** personal access token (it starts with `ghp_`) with the `read:packages` scope. GitHub Packages does not accept fine-grained tokens (`github_pat_...`) for npm. If the `bcgov` organization uses single sign-on, authorize the token for `bcgov` on the GitHub token page.

Test both registries from `pit-claim-ui\angular`. Each command must print a version number, not `E401`:

```powershell
npm view @cirras/cirras-claims-api version
npm view @bcgov/pit-common-core-lib version
```

**Step 4. Check the properties file.** Confirm that `cirras-claims-api\cirras-claims-api-server\src\test\resources\static.properties` exists and contains every required setting listed in [API settings](#api-settings). The file is ignored by git; get a copy from a team member if you do not have one.

**Step 5. Allow the script to run.** If PowerShell blocks scripts, allow them for the current window only:

```powershell
Set-ExecutionPolicy -Scope Process -ExecutionPolicy Bypass
```

## Part 2: Start the environment

**Step 6. Open the database tunnel.** In a separate PowerShell window, log in to OpenShift and forward local port 5433 to the dev Postgres. Leave this window open while you work.

```powershell
oc login ...
oc port-forward svc/crunchy-postgres-dev-pgbouncer 5433:5432 -n <namespace>
```

The service name comes from the dev config map. Use the namespace and port you normally use for this tunnel. If you already have a working port-forward on 5433, keep using it.

**Step 7. Run the script.** In your main window:

```powershell
.\local-dev\start-local.ps1
```

The script prints a line for each stage, in this order:

1. **Reading API settings:** the number of settings read from `static.properties`, and the names of the local overrides from `claims-api.env`. `WEBADE_PASSWORD` shows as "Not set (optional)", which is expected. No value is printed.
2. **Maven build:** first prints `Maven mode: online (settings.xml)`, or a warning followed by `Maven mode: offline` if a credential is missing. Ends with `BUILD SUCCESS`.
3. **Angular build:** `npm run build.prod` completes without errors. The first run also runs `npm ci`, which takes several minutes.
4. **Images and containers:** `docker compose up` builds both images, then prints a table of the containers.
5. **Summary:** the API and UI addresses.

On the first run, the script also creates `local-config\claims-api.env` and says so. If any step fails, the script stops and names the failing step.

## Part 3: Test it

**Step 8. Check that both containers are running.**

```powershell
docker ps --filter "name=-local"
```

Expect `cirras-claims-api-local` on port 8443 and `pit-claim-ui-local` on port 11200, both with status `Up`.

**Step 9. Check the API log.**

```powershell
docker logs -f cirras-claims-api-local
```

Wait for Tomcat's `Server startup in [...] milliseconds` line. There must be no `Connection refused`, `PSQLException` or `password authentication failed` errors. Press Ctrl+C to stop following the log; the container keeps running.

**Step 10. Check the API health.** Open `http://localhost:8443/cirras-claims-api/v1/checkHealth?callstack=test` in your browser. This endpoint needs no login, and it also checks the database connection; OpenShift uses it as its health probe. A healthy result shows that the API started and reaches the dev database through the port-forward. The API uses plain HTTP locally: its Tomcat connector has no TLS, because in OpenShift the route terminates TLS in front of the pod. Use `http://`, not `https://`; an HTTPS request to port 8443 fails and logs `Invalid character found in method name` in the API log.

Other API addresses need an OAuth token, which the UI sends after you log in. Opened directly in a browser, they return 401, and the browser shows a username and password dialog, because the API also accepts HTTP Basic authentication for service clients. Cancel the dialog; it is not a login for developers.

**Step 11. Check the UI log.**

```powershell
docker logs pit-claim-ui-local
```

Expect `Updating appConfig.json` and `angular app running on http://0.0.0.0:8080`.

**Step 12. Check the UI configuration.** Open `http://localhost:11200/pub/pit-claim/assets/data/appConfig.json`. Confirm that `baseUrl` is `http://localhost:11200/pub/pit-claim/` and that `cirras_claims` is `http://localhost:8443/cirras-claims-api/v1`. No `#{...}#` placeholders should remain.

**Step 13. Test the application from end to end.**

1. Open `http://localhost:11200/pub/pit-claim/`.
2. You should be redirected to the WebADE login page and, after logging in, back to the application.
3. Run a claim search. Results show that the UI, the API and the dev database are all connected.
4. Keep the browser developer tools (F12) open on the Network tab and watch for failed calls to `localhost:8443`.

## Part 4: Day-to-day use

| Task | Command |
|---|---|
| Rebuild and restart after a code change | `.\local-dev\start-local.ps1` |
| Force an offline Maven build (faster, or when Artifactory is unreachable) | `.\local-dev\start-local.ps1 -Offline` |
| Read the API settings from a different file | `.\local-dev\start-local.ps1 -PropertiesFile <path>` |
| Follow both containers' logs | `.\local-dev\start-local.ps1 -Logs` |
| Stop and remove the containers | `.\local-dev\start-local.ps1 -Down` |
| Give an API setting a different local value (log level, outbox polling, and so on) | Add `KEY=value` to `local-config\claims-api.env`, then rerun the script |

## API settings

### Where the values come from

The `claims-api` service in `docker-compose.local.yml` lists the names of all settings the API container receives; it is the only list to maintain. For each name, the script takes the value from the first of these that has it:

1. A shell environment variable of the same name, set before running the script.
2. The local overrides in `local-config\claims-api.env` (ignored by git). The script creates this file from `local-dev\claims-api.env.template` on the first run. It holds only the settings whose local value must differ from `static.properties`.
3. `cirras-claims-api\cirras-claims-api-server\src\test\resources\static.properties` (ignored by git), or the file given with `-PropertiesFile`.

The script passes the values to Docker Compose as environment variables of its own process and removes them when it ends. No value is written to another file or printed. If a required setting is missing from all three, the script stops before building and names it.

`static.properties` accepts both `KEY=value` and `KEY: value` lines, with or without quotes around the value.

### Local overrides

| Setting | Local value | Reason |
|---|---|---|
| `POSTGRES_URL` | `jdbc:postgresql://host.docker.internal:5433/pitccdev` | Inside the container, `127.0.0.1` is the container itself. `host.docker.internal` reaches the port-forward on Windows. |
| `APPLICATION_ENVIRONMENT_NAME` | `local` | Marks error emails from the local API as local (`%environment%` in the email subjects). |
| `POLLING_OUTBOX_ENABLED` | `false` | The local API shares the dev database with the dev pods, which already process the outbox. With polling off, the local API neither polls the outbox nor takes part in the master election for it. |

The outbox setting protects the dev pods only with an API build that contains the election fix in `AsynchronousProcessesService`. An older build still takes part in the master election even with polling off: it can win the election while a dev pod restarts, and dev outbox processing then stops until the local container is stopped and its lease in `SyncOwnership` expires.

### Settings needed in static.properties

All settings are required unless marked optional. The list matches `openshift/cirras-claims-api-configmap.yaml` plus the secrets that OpenShift takes from Vault.

| Setting | Secret | Purpose |
|---|---|---|
| **Database** | | |
| `POSTGRES_URL` | | JDBC address of the database (overridden locally) |
| `POSTGRES_USERNAME` | | Database user |
| `POSTGRES_PASSWORD` | Yes | Database password |
| `POSTGRES_RESOURCE_NAME` | | Name of the JNDI data source in Tomcat |
| `POSTGRES_MAXACTIVE` | | Maximum connections in the pool |
| **Tomcat** | | |
| `TOMCAT_PORT` | | Port setting from the OpenShift config map |
| `TOMCAT_MAX_THREADS` | | Maximum request threads |
| `CONNECTION_TIMEOUT` | | Connection timeout in milliseconds |
| `LOG_LEVEL` | | Application log level |
| `TIME_ZONE` | | Optional; container time zone (`TZ`), default `America/Vancouver` |
| **WebADE and OAuth2** | | |
| `WEBADE_USERNAME` | | WebADE proxy user |
| `WEBADE_PASSWORD` | Yes | Optional; only passed on by `deploy-tools/setenv.sh`, not read by the API code |
| `WEBADE_MAXACTIVE` | | Maximum WebADE connections |
| `WEBADE_GET_TOKEN_URL` | | Address to obtain OAuth tokens |
| `WEBADE_CHECK_TOKEN_URL` | | Address to validate OAuth tokens |
| `WEBADE_OAUTH2_AUTHORIZE_URL` | | OAuth authorization address |
| `CIRRAS_CLAIMS_REST_CLIENT_ID` | | OAuth client of the API |
| `CIRRAS_CLAIMS_REST_SECRET` | Yes | Secret of that OAuth client |
| **Other APIs** | | |
| `CIRRAS_POLICIES_API_URL` | | CIRRAS Policies API |
| `CIRRAS_UNDERWRITING_API_URL` | | CIRRAS Underwriting API |
| **Messaging** | | |
| `MESSAGE_QUEUE_URL` | | NATS message queue address |
| `MESSAGE_QUEUE_CLAIMS_REST_NKEY_SEED` | Yes | NATS credential of the API |
| **Email** | | |
| `EMAIL_HOST_NAME` | | Mail server |
| `EMAIL_PORT` | | Mail server port |
| `EMAIL_FROM_ADDRESS` | | Sender of error emails |
| `EMAIL_ADMIN_ADDRESS` | | Recipient of error emails from the background tasks |
| `EMAIL_ERROR_SEND_FREQUENCY` | | How often error emails are sent |
| `EMAIL_MASTER_TASK_SYNCH_ERROR_SUBJECT` | | Subject of master task error emails |
| `EMAIL_OUTBOX_SYNCH_ERROR_SUBJECT` | | Subject of outbox error emails |
| `APPLICATION_ENVIRONMENT_NAME` | | Environment name in email subjects (overridden locally) |
| **Outbox polling** | | |
| `POLLING_OUTBOX_ENABLED` | | Turns outbox polling on or off (overridden locally) |
| `POLLING_OUTBOX_SECONDS_FREQUENCY` | | Seconds between polls |
| `POLLING_OUTBOX_MAX_RECORDS` | | Records per poll |
| `POLLING_OUTBOX_MAX_ITERATIONS` | | Polls per run |

`static.properties` can contain other keys, for example the test credentials `TENANT_ID`, `CLIENT_ID` and `CLIENT_SECRET`. The script does not pass them to the container.

To add a setting for the API, add its name to the `claims-api` environment list in `docker-compose.local.yml` and its value to `static.properties`.

## UI settings

The UI settings are in the `claims-ui` service in `docker-compose.local.yml`. Each value can be overridden by setting an environment variable of the same name before running the script.

## Troubleshooting

| Symptom | Likely cause and fix |
|---|---|
| "Missing API settings: ..." | The setting is missing or empty in `static.properties`. Add it; see [API settings](#api-settings). |
| "Maven credentials not set" warning | One or more of the six credential variables is missing in this window. Set them (Step 2) and open a new PowerShell window. |
| Maven fails with dependencies it cannot resolve | Offline build without the dependencies in the local repository. Set the credentials (Step 2) so the build runs online. |
| Maven fails with 401 or 403 from a repository | A credential is wrong or expired. Check the six variables from Step 2. |
| API container exits at once; log shows `Could not find or load main class` | `deploy-tools/setenv.sh` was checked out with Windows (CRLF) line endings. The root `.gitattributes` keeps `*.sh` files LF; if the file was checked out before that rule existed, delete it, run `git checkout -- cirras-claims-api/deploy-tools/setenv.sh`, and rerun the script. |
| "Empty settings in ...claims-api.env" | A local override has no value. Give it a value, or remove the line to use the value from `static.properties`. |
| `Missing property` in the API log | The API needs a setting that the container did not receive. Add its name to the `claims-api` environment list in `docker-compose.local.yml` and its value to `static.properties`. |
| Settings from an earlier run seem to be used, or the script reports settings "from the shell environment" that you did not set | A version of the script before the settings rework left them in your PowerShell window. Open a new PowerShell window and rerun the script. |
| `Connection refused` to `host.docker.internal:5433` in the API log | The port-forward is not running, or it only accepts local connections. Restart it with `--address 0.0.0.0` added. |
| `password authentication failed` in the API log | The password in `static.properties` does not match the dev database user `proxy_ccs_rest`. |
| `npm error code E401` during `npm ci` | npm has no valid credentials for a registry. Check the `.npmrc` and run the two test commands from Step 3; the error names the registry that refused. |
| `E403` from `npm.pkg.github.com` with "Resource protected by organization SAML enforcement" | The GitHub token is valid but not authorized for the `bcgov` organization. On the GitHub token page, choose **Configure SSO** next to the token and authorize it for `bcgov` (sign in at `https://github.com/orgs/bcgov/sso` first if `bcgov` is not listed). The `.npmrc` does not change. |
| `EPERM ... rmdir` warnings from npm | Cleanup after a failed install, usually caused by antivirus or an editor holding a file open. Fix the real error below them; the warnings are harmless. |
| "Port is already allocated" for 8443 or 11200 | Another process is using that port. Stop it, or change the left-hand port in `docker-compose.local.yml`. |
| Browser asks for a username and password on an API address | Expected: the address needs an OAuth token. Cancel, and test with `/checkHealth` (Step 10) or through the UI. |
| The UI loads, but data calls fail | Check that the API container is running (Step 8) and responds (Step 10), and look for the failing call in the browser Network tab. |
| Login fails or WebADE reports an invalid redirect | `http://localhost:11200/pub/pit-claim/` is not registered as a redirect address for the `CIRRAS_CLAIMS_UI` client. It has to be registered in WebADE; no code change fixes this. |
