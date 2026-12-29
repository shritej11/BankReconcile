# BankReconcile
Automated financial transaction reconciliation system built using Java, Spring Boot, PostgreSQL and REST APIs.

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
