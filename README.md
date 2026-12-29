# BankReconcile
Automated financial transaction reconciliation system built using Java, Spring Boot, PostgreSQL and REST APIs.

## Phase 14 web client

Start PostgreSQL and the Spring API, then run the following in a second terminal
with Node 22.12+ or 24 installed.

```powershell
Set-Location frontend
npm ci
npm run dev
```

Open the local URL printed by Vite and sign in or choose **Create account**
to register as an Analyst.
The development server proxies `/api` to `http://localhost:8080`. Set
`API_TARGET` in the shell before starting Vite to change the backend.
The browser stores your login in session storage. Sign out to clear it.

Analysts and admins can upload CSV or XLSX files with columns
`referenceId` and `amount` under **Imports**. Choose one bank file and one
gateway file under **Reconcile** to run a comparison. Select a mismatch to
raise a dispute, then investigate it under **Disputes**. Managers and admins
can resolve or reject investigations and review **Audit log**. Open a run's
financial report to print it or save it as a PDF through the browser.

Run `npm run build` to type-check and build into `frontend/dist`. Serve these
files with an index.html fallback for browser routes and proxy `/api` to Spring.
Run `npx playwright install chromium` and `npm test` for mocked browser tests.
To use installed Chrome instead, set `$env:PW_CHANNEL='chrome'`.
The live test creates a user, imports, transactions, a run and a dispute.
Enable it only with an isolated test server by setting both `API_TARGET`
and `LIVE_TEST=1` before running the tests.

## Phase 15 accounts and access

Use **My account** to change your own password. Enter your current password
and confirm the new one. Sign in again after changing it.

For the first local admin, stop the API on port 8080 and run
`./Start-WithAdmin.ps1` from PowerShell in the project root. Choose an unused
username and enter the password at the masked prompt. The script starts the
API with the existing `ADMIN_USERNAME` and `ADMIN_PASSWORD` initializer.
It skips existing usernames. Subsequent starts can use the normal command.

Sign in as an admin and open **User management**. Search by username or
filter by role. Choose **Add user** to create an account or **Manage** to
assign an Analyst, Manager or Admin role and change active status.
Admins cannot change their own access. Inactive accounts retain their history.
Access and password changes invalidate previous tokens on the next API request.
Pre-upgrade tokens also require a fresh login. Review changes in **Audit log**
under UPDATE USER or CHANGE PASSWORD.

The admin browser test uses the same disposable server settings as the
analyst workflow plus `LIVE_ADMIN_USER` and `LIVE_ADMIN_PASSWORD`.
It creates an account, changes its role and status, then changes its password.

## Phase 16 reconciliation workspace

In **Overview**, hover over a result category or focus it with the keyboard
to see its share of the run. Select a category to open the corresponding
results. The URL retains the selected status and page. In **Reconcile**,
the balance summary shows bank total minus gateway total. Check the
discrepancy count even when differences offset each other.

In **Transactions**, combine reference search, source, status and inclusive
amount bounds. Sort by reference or amount and use **Clear filters** to
restore the full list. Filters apply to the current import when opened from
**Imports**.

## Scheduled reconciliation

Upload one BANK and one GATEWAY file. An ADMIN or ANALYST can queue an explicit
pair with a Bearer token. File upload alone never chooses a counterpart.

```http
POST /api/reconciliation/batches
Content-Type: application/json
Authorization: Bearer <token>

{"bankImportId":10,"gatewayImportId":11}
```

The response includes the batch `id`. Poll `GET /api/reconciliation/batches/{id}`
as ADMIN, ANALYST or MANAGER. The batch stays `QUEUED` until the tasklet commits
or fails. A completed batch has a separate `runId` for
`GET /api/reconciliation/history/{runId}` and the dashboard.

* New or pending pairs return 202. Reposting a completed pair returns 200 and
  the same run. To intentionally run again use the existing manual
  `POST /api/reconciliation/run` endpoint, which has independent history.
* After a `FAILED` execution, check the server logs, correct the cause and
  repost the same pair to retry. Spring Batch records attempts in PostgreSQL.
  A process killed during execution can leave a STARTED execution requiring
  operator review before restart.
* The scheduler processes up to ten queued pairs per poll, oldest first.
  Set `RECONCILIATION_CRON` to a Spring six-field cron expression (default
  `0 * * * * *`, once per minute) or `-` to disable polling.
* Keep the existing local datasource, authentication and JPA settings.
  The checked-in YAML adds Spring Batch JDBC initialization and disables
  automatic job launch at startup. Local schema creation needs DDL privileges.
  For managed schemas provision the batch tables separately and set
  `SPRING_BATCH_JDBC_INITIALIZE_SCHEMA=never`.

### Postman checks

Use an isolated test database with no imports or runs. The collection uploads
CSV fixtures and creates both scheduled and manual history. Set the working
directory to the repository root. Supply `baseUrl` (without trailing slash),
`adminToken`, `analystToken` and `managerToken` as local Postman environment
variables with fresh JWTs and no Bearer prefix. Run
[`batch.postman_collection.json`](postman/phase11/batch.postman_collection.json)
in order with Postman or Newman. Leave polling enabled and use an interval
under 75 seconds. Reset the disposable database before repeating the collection.

## Audit history and API documentation

Open [Swagger UI](http://localhost:8080/swagger-ui/index.html) with the application
running. Execute `POST /api/auth/login`, copy the returned token, and paste it
into **Authorize** without the Bearer prefix. The UI and
[`/v3/api-docs`](http://localhost:8080/v3/api-docs) are public by default.
To disable them set both `springdoc.api-docs.enabled=false` and
`springdoc.swagger-ui.enabled=false`.

ADMIN and MANAGER can read `GET /api/audit-logs`. Combine optional exact
`username`, `action` and `status` filters with inclusive ISO-8601 timestamps.
Results are newest first, with zero-based pages and a maximum size of 100.

```http
GET /api/audit-logs?action=BATCH_EXECUTION&status=FAILED&from=2026-12-01T00:00:00Z&page=0&size=20
Authorization: Bearer <token>
```

The service layer records registration, login, user creation, file imports,
transaction changes, manual and scheduled reconciliation, batch submissions
and dispute changes. The action identifies the resource type. For example,
`BATCH_EXECUTION` refers to a batch ID and `RECONCILIATION_RUN` to a run ID.
The actor field distinguishes users, anonymous requests and system jobs.
Failed logins have no verified identity. The audit table contains no DTOs,
tokens, financial amounts, file contents or raw exception messages.

Spring AOP times public service calls through Spring proxies. Only methods
marked with `@Auditable` create history. Calls rejected by security or
validation before service entry are outside that scope. The aspect waits
for an enclosing transaction to finish before reporting success. A separate
`REQUIRES_NEW` transaction lets failure records survive business rollbacks.
If audit persistence itself fails, the server logs an error and preserves the
business outcome. This can leave gaps. There is no audit edit or delete API.

Run the [Phase 12 Postman collection](postman/phase12/audit.postman_collection.json)
using the Phase 11 environment variables on an isolated database. It creates,
updates and deletes a synthetic transaction, then attempts a second delete
to verify rollback logging. It also checks permissions, filters and OpenAPI.

## Automated tests and coverage

Use Java 21 and a running Docker engine. From the project root run
`mvn clean verify` (or `.\mvnw.cmd clean verify` on Windows). Testcontainers
starts PostgreSQL 16 and removes it after the test JVM exits. The first run
may pull PostgreSQL and the Testcontainers cleanup image. No local database,
Postman token or running application is needed.

* `mvn clean test` runs the suite and builds the HTML report at
  `target/site/jacoco/index.html`. Open the service package to inspect
  individual classes and uncovered lines.
* `mvn clean verify` also checks the aggregate line coverage of
  `com.bankreconcile.service` against an 80% minimum.
* For a quick Mockito-only run without Docker use
  `mvn "-Dtest=TransactionServiceTests,AuditAspectTests" test`.
  Run the full clean build before using the coverage figures.

The integration tests share a disposable PostgreSQL database and run
sequentially. They reset business data between cases and keep the batch
sequences increasing. Maven uses UTC for tests. Scheduled polling is disabled
in the test context, and batch tests invoke the scheduler directly to exercise
real jobs and retries without waiting for a timer. MockMvc exercises the
security filter chain using tokens issued by the application's login service.
The rollback and audit-outage cases intentionally produce error logs.
See `target/surefire-reports` for individual results.
