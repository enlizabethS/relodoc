# Relodoc architecture

Relodoc is a relocation workspace for personal document checklists, private file storage and expert review. The backend is a modular monolith; Next.js provides the web application and a narrow backend-for-frontend (BFF). PostgreSQL owns application state. Local storage owns file bytes.

This document defines the implementation contract for the seven development stages. All seven stages are delivered: backend business/auth modules, permanent backend tests, the typed Next.js/BFF foundation, workspace UI and GitHub documentation with screenshots. The complete planned repository is recorded in `repository-tree.txt`; those future paths are not empty source files.

## Runtime topology

```mermaid
flowchart TB
    Browser["Browser"] -->|"Same-origin HTTP; secure cookies over HTTPS"| Web["Next.js App Router and BFF"]
    Web -->|"Bearer access JWT; refresh JWT in HttpOnly auth cookie"| Api["Spring Boot REST API"]
    Api -->|"JPA; application database role"| Database[("PostgreSQL 17")]
    Api -->|"StorageService"| Files[("Private document volume")]
    Api -->|"Flyway; migration database role at startup"| Database
    Api -->|"Scheduled expiry checks and deletion retries"| Database
```

Only Next.js and the backend development/API port are published, both on loopback by default. PostgreSQL has no host port and joins an internal database network. The frontend cannot connect directly to PostgreSQL or mount document storage. A public deployment terminates HTTPS at an ingress or reverse proxy and sets `APP_BASE_URL` to that HTTPS origin and `AUTH_COOKIE_SECURE=true`.

## Technology decisions

| Area | Decision |
| --- | --- |
| Backend | Java 21, Spring Boot 3.5.x, Maven 3.9, Spring Web, Security, Data JPA and Validation |
| Database | PostgreSQL 17, Flyway SQL migrations; Hibernate validates rather than modifies the schema |
| API | `/api/v1`, JSON DTO records, explicit mappers, RFC 9457 Problem Details errors |
| Authentication | Signed JWT access and refresh tokens, refresh rotation, server-side revocation records |
| Files | Local disk behind `StorageService`, Apache Tika for content detection, streaming reads |
| Frontend | Next.js 16 App Router, TypeScript strict mode, Tailwind CSS 4, Node.js 24 LTS |
| Client state | TanStack Query for server state; typed Fetch client and auth context |
| API documentation | springdoc OpenAPI 3 and Swagger UI; enabled locally, configurable per deployment |
| Testing | JUnit 5, Mockito, MockMvc and real PostgreSQL through Testcontainers |
| Delivery | Multi-stage non-root images, Docker Compose, GitHub Actions |

Exact Java and npm dependency versions are fixed in the respective manifests when introduced. `package-lock.json` is committed and installations use `npm ci`. Base image tags deliberately select maintained major/OS lines rather than `latest`; an immutable release must additionally record resolved image digests.

## Backend boundaries

| Package | Responsibility |
| --- | --- |
| `auth` | Registration, authentication, token rotation, logout and optional first administrator |
| `security` | JWT validation, principal, method/route access rules and authentication failures |
| `user` | User identity and the `USER` / `ADMIN` role |
| `template` | Country requirement templates, publication, item ordering and archival |
| `cases` | Owner-scoped relocation cases and creation from template snapshots |
| `checklist` | Case checklist items and manual completion of steps without documents |
| `document` | Document metadata, submission, review decisions and authorized file responses |
| `storage` | Bounded streaming, content verification, safe keys and durable deletion retries |
| `dashboard` | Readiness totals, status counts and expiry warnings |
| `notification` | Persistent user inbox, read state and idempotent expiry notifications |
| `common` | Shared configuration, pagination, application errors and HTTP error mapping |

Controllers validate input and call services. Services own transactions and ownership checks. Repositories provide owner-scoped queries and persistence. Entities never cross the API boundary. Request DTOs never accept user IDs, database roles or arbitrary document statuses where the authenticated principal or a transition endpoint determines them.

Database access uses three distinct accounts: the PostgreSQL bootstrap account, the Flyway schema owner and a restricted application login. The application login has no superuser, database creation or schema creation rights. The V1 migration must revoke application access to Flyway's history table after default table grants and use its configured application-role placeholder. A single backend process runs migrations at startup; runtime JPA queries use the application login.

## Authentication and authorization

1. Registration always creates `USER`; the request has no role field. Emails are trimmed and stored in normalized lowercase form. BCrypt uses a calibrated cost of at least 12; passwords are validated before hashing, including BCrypt's 72-byte input limit.
2. Both JWT types carry `iss`, `aud`, `sub`, `jti`, `iat`, `exp` and an explicit token-purpose claim. Access and refresh have different audiences and purposes. The verifier accepts a configured algorithm only and rejects refresh JWTs as API access credentials.
3. Access tokens live for 15 minutes by default. Refresh tokens live for seven days. The HMAC signing secret is decoded from Base64 and must contain at least 64 random bytes. Tokens, passwords and complete authorization headers are never logged.
4. Only the refresh token's SHA-256 hash is stored. Rotation locks the existing row, marks it revoked, creates the replacement and links both in one transaction. Reuse of a revoked token revokes the family. That revocation must commit before an HTTP authentication error is produced; throwing a rollback-triggering exception inside the revocation transaction would be incorrect.
5. Rotation inherits the family's original expiry rather than silently extending it forever. Logout revokes the current family. Existing access tokens remain valid for their short lifetime unless account state invalidates them; there is no misleading claim of immediate stateless-token revocation.
6. Business endpoints consume bearer access JWTs. Following the stage-2 requirement, AuthController transports the refresh JWT exclusively through the host-only HttpOnly `relodoc_refresh` cookie, with `Path=/api/v1/auth`, `SameSite=Lax` and configurable `Secure`. The refresh JWT is absent from JSON responses and is not accepted from request bodies. Spring sessions remain stateless. Cookie-authenticated auth mutations have CSRF protection enabled.
7. Stage 5 Next.js auth route handlers store the access token in a host-only HttpOnly cookie and translate the backend refresh Set-Cookie path to `/api/auth`, preserving HttpOnly, SameSite and Secure. The backend returns an access-token DTO for API/BFF consumption; the BFF returns only user/session data to browser JavaScript. No token is stored in localStorage, sessionStorage or public environment variables.
8. Every backend auth mutation requires both an allowlisted exact Origin and double-submit CSRF validation. `GET /api/v1/auth/csrf` issues the XSRF-TOKEN cookie at Path=/ and returns its token/header name. Clients obtain a fresh handshake before each auth mutation; authentication may invalidate a previous CSRF token. Stage 5 BFF handlers perform this handshake server-side, forward the XSRF cookie/header and refresh cookie to the fixed backend, and forward the new refresh cookie with its translated path. Every mutating BFF route, including login, registration, refresh, logout and multipart upload, also validates the exact `Origin` against the configured `APP_BASE_URL`. Missing or mismatched origins are rejected. The generic BFF proxy uses a fixed backend origin, filters forwarded headers, never forwards browser cookies on business routes, never follows backend redirects, preserves streaming and cancellation, and enforces a bounded multipart request size. It cannot become an arbitrary URL proxy.
9. A browser Fetch interceptor retries an authorized request at most once after successful refresh. Refresh uses a separate request path to prevent recursion. A shared promise serializes refresh inside a tab; the Web Locks API serializes it across supported tabs. Browsers without cross-tab locks must fail closed on a refresh race and require login rather than relaxing replay detection.
10. Next.js `proxy.ts` improves navigation by checking cookie presence. It is not an authorization boundary. The backend validates every protected request and its current user, role and resource ownership.

`ADMIN` includes the expert workflow. There is no separate, partially implemented `EXPERT` role. Authorities use the Spring names `ROLE_USER` and `ROLE_ADMIN`. An administrator may use ordinary case functionality for their own cases, but cannot edit another person's checklist or delete their files merely because they are an administrator.

| Operation | USER | ADMIN |
| --- | --- | --- |
| Read published templates | Yes | Yes |
| Create, edit and archive cases | Own cases | Own cases |
| Complete manual steps | Own cases | Own cases |
| Upload, download, preview and delete documents | Own documents | Own documents |
| Read review queue and submitted document bytes | No | Yes |
| Approve or reject a submitted document | No | Yes, except the administrator's own documents |
| Create, edit, publish and archive templates | No | Yes |
| Read dashboard and notifications | Own data | Own data |

Foreign owner resources return 404 on owner endpoints. Draft files never appear in expert endpoints. Reading submitted files for expert review uses an explicit admin route. Disabled users cannot authenticate or refresh, and the JWT filter checks the user still exists and is enabled.

## Template snapshots and readiness

A published template must contain at least one required item. Creating a case copies all item titles, instructions, order and requirement flags into `checklist_items` in one transaction. The case records its source template and version. Later template edits affect only new cases. Archiving a template prevents new cases without breaking existing ones.

For a document step, completion means at least one non-deleted `APPROVED` document with a valid expiry date when required. An optional expiry date, when supplied, also affects validity. For a step without a document, completion is the manual flag. Users cannot manually bypass a document requirement.

Readiness is `floor(100 × completed required items / total required items)`. Optional items do not change the denominator. The defensive result for an empty required set is 0, although published templates cannot create that state. Readiness is calculated from current data rather than persisted as a second source of truth.

Case status is `ACTIVE` or `ARCHIVED`; 100% readiness is a derived condition rather than a second case-status state machine. Archival retains metadata and files and removes the case from active review queues, dashboard warnings and new expiry notifications. Cases have no destructive hard-delete endpoint in this MVP.

## Document lifecycle and storage consistency

```mermaid
stateDiagram-v2
    [*] --> DRAFT: Upload by owner
    DRAFT --> UNDER_REVIEW: Submit by owner
    UNDER_REVIEW --> APPROVED: Expert approves
    UNDER_REVIEW --> REJECTED: Expert rejects with comment
```

Each upload is an immutable file revision. Correcting a rejected scan means uploading a new document to the same checklist item and submitting it. The previous decision remains in history. Owners may soft-delete a document in any state; it immediately stops contributing to readiness and cannot be served. A review is allowed only from `UNDER_REVIEW`. Approval validates required expiry and rejects documents already expired at decision time. Later expiration changes readiness without rewriting the historical review decision. Review decisions and document state are committed together, and concurrent decisions use database locking and version checks. Experts cannot approve their own uploads.

Uploads accept exactly PDF, JPEG and PNG. The maximum file size is 10 MiB and the maximum multipart request is 12 MiB. Both HTTP limits and counted streaming limits are enforced. The server verifies detected content against the allowlist and rejects a claimed MIME type that does not match the detected file. Original names are sanitized display metadata, not disk paths. Storage keys are server-generated UUID-based keys. The service records detected type, actual byte count and SHA-256.

Files are written to a staging directory and moved into place on the same filesystem. A metadata transaction follows successful storage. On metadata failure the service attempts compensating deletion. A reconciliation job removes sufficiently old staging files and unreferenced blobs after a 24-hour grace period, covering process crashes and database outages during compensation.

Deleting a document sets `deleted_at` and inserts a unique `storage_deletion_tasks` record in the same database transaction. A scheduled worker retries physical deletion with capped exponential backoff; successful deletion removes the task. Deletion is idempotent: a missing file is already deleted. Workers use row locks and `SKIP LOCKED` when claiming tasks. A database rollback after physical deletion is safe because the task can be retried and the document was already unavailable to users.

Preview and download always pass authorization before opening the file. The API sets a trusted detected `Content-Type`, safe `Content-Disposition`, `X-Content-Type-Options: nosniff` and `Cache-Control: private, no-store`; preview responses also use a sandbox policy. The frontend uses an authorized request and a short-lived object URL for previews, revoking it when closed. No upload directory is served as a public static directory.

## Expiry notifications and date rules

All instants use UTC. Expiry is a calendar `DATE`, valid through the end of that date in UTC. A document is expired only when `expires_on` is earlier than the current UTC date. A configurable `Clock` makes services and tests deterministic.

The expiry job runs on startup and hourly. It selects active, non-deleted documents with expiry dates. Remaining life of 8–30 days creates an `EXPIRING_30_DAYS` notification; 0–7 days creates `EXPIRING_7_DAYS`; negative days create `EXPIRED`. It selects the current bucket, so a period of downtime does not cause warnings for every missed day. A unique database key on document, expiry date and notification kind prevents duplicates across runs or concurrent workers. Inserts use a conflict-safe operation rather than catching a uniqueness error inside an already failed JPA transaction.

The MVP delivers notifications in the application inbox and dashboard. It does not claim email or push delivery without the corresponding transport. Read and unread queries are scoped to the current user and hide deleted documents and archived cases.

## API surface

| Prefix or endpoint | Contract |
| --- | --- |
| `GET /api/v1/auth/csrf` | Issue CSRF cookie and return token/header name |
| `POST /api/v1/auth/register` | Register USER; return access DTO and set HttpOnly refresh cookie |
| `POST /api/v1/auth/login` | Authenticate; return access DTO and set HttpOnly refresh cookie |
| `POST /api/v1/auth/refresh` | Rotate refresh JWT from its HttpOnly cookie; issue access JWT |
| `POST /api/v1/auth/logout` | Revoke cookie refresh family and clear the cookie; idempotent |
| `GET /api/v1/auth/me` | Resolve the current account and role |
| `GET /api/v1/templates` | List published, non-archived templates |
| `GET /api/v1/templates/{id}` | Read a published template |
| `/api/v1/cases` | List and create owner cases |
| `/api/v1/cases/{id}` | Read and update owner case metadata, including archival |
| `PATCH /api/v1/checklist-items/{id}` | Set a manual step's completion flag |
| `POST /api/v1/checklist-items/{id}/documents` | Multipart upload to an owner step |
| `GET /api/v1/documents` | Paginated owner documents and filters |
| `GET /api/v1/documents/{id}` | Owner document metadata |
| `POST /api/v1/documents/{id}/submit` | Owner submission for expert review |
| `GET /api/v1/documents/{id}/content` | Owner preview or attachment response |
| `DELETE /api/v1/documents/{id}` | Owner soft-delete and durable cleanup |
| `GET /api/v1/dashboard` | Owner readiness and expiry aggregates |
| `GET /api/v1/notifications` | Paginated owner inbox |
| `PATCH /api/v1/notifications/{id}/read` | Idempotent owner read acknowledgement |
| `/api/v1/admin/templates` | Administrator list and creation |
| `/api/v1/admin/templates/{id}` | Administrator read, update, publish and archive |
| `GET /api/v1/admin/documents` | Paginated review queue |
| `GET /api/v1/admin/documents/{id}/content` | Authorized expert preview |
| `POST /api/v1/admin/documents/{id}/review` | APPROVED or REJECTED; comment required for rejection |

List endpoints use bounded pagination with a maximum size of 100 and allowlisted sort fields. The BFF maps application requests beneath `/api/backend` to the fixed Spring `/api/v1` root, excluding backend auth paths. Separate `/api/auth` handlers manage auth cookies and never return token DTOs to browser code. Auth/session responses and protected application data use `no-store`.

Errors use `application/problem+json` with standard Problem Details fields plus an application `code` and validation `fieldErrors`. Expected responses include 400 for invalid input, 401 for invalid credentials, 403 for forbidden roles, 404 for inaccessible/missing resources, 409 for conflicting transitions or concurrent updates, 413 for excessive size and 415 for unsupported file types. Internal stack traces, SQL and filesystem paths are not returned.

## Infrastructure and implementation contracts

- The backend Maven build sets `finalName` to `relodoc`, producing `target/relodoc.jar` for its Dockerfile. Surefire runs `*Test`; Failsafe runs `*IT` during `verify`. JaCoCo reports are generated during verification.
- `application.yml` consumes the Compose property names, enables health probes, includes `db` in the readiness group, exposes only the health actuator endpoint and allows unauthenticated access to the exact readiness path. A separate `docker` profile need not duplicate these settings.
- JPA sets `open-in-view=false` and `ddl-auto=validate`. Flyway owns schema creation and ordered SQL migrations. V1 receives the validated application-role placeholder for privilege hardening. Spring enables graceful shutdown with a timeout shorter than the Compose stop grace period.
- Next.js config enables `output: 'standalone'`. Its production build must not fetch private data or require a running backend. Runtime BFF configuration comes from server-only environment variables. Stage 5 includes the real public logo and global stylesheet required by its layout and Dockerfile.
- `/api/health` is a public process-liveness endpoint. Compose separately waits for backend database-aware readiness before starting the frontend. The frontend health route does not recursively call itself or expose configuration.
- Backend and frontend images run as UID 10001 and UID 1000 respectively. Their root filesystems are read-only in Compose; temp/cache paths are explicitly writable. The backend storage directory is created with the correct ownership before its named volume is initialized.
- `scripts/init-env.mjs` generates three independent database passwords and a 64-byte JWT key, writes a new `.env` with restrictive permissions and refuses to overwrite an existing one. It never prints secrets. Admin bootstrap is opt-in and must never reset an existing user's password or elevate an existing USER account.
- Database initialization runs only for a new PostgreSQL volume. Editing `.env` later does not rotate existing database roles; deliberate SQL credential rotation and configuration updates must be coordinated.
- Base images, service health dependencies, network isolation and volume definitions are checked by Compose. A health status does not by itself restart a running but unhealthy container; restart policies react to process exit.

## CI behavior by stage

Every push and pull request validates the scripts and Compose model using generated, ephemeral secrets. Actions are pinned to verified full commit SHAs, run with read-only repository permissions and do not preserve checkout credentials. The backend manifest enables Java compilation and packaging. Surefire and Failsafe run the unit and PostgreSQL integration suites once they are added in stage 4 on a Docker-capable GitHub runner. A frontend manifest enables locked install, lint, type checking and production build. With both modules present, a fresh stack is built, readiness is awaited, HTTP probes are checked and isolated containers/volumes are removed even on failure.

The stage-5 frontend manifest now enables the existing frontend and full-stack CI jobs. They run npm ci, ESLint, route type generation, tsc, the production build and Docker readiness checks. Stage 4 introduces the promised JUnit/Mockito/Testcontainers suites. Stage-2 runtime verification uses an isolated PostgreSQL 17 instance and actual HTTP requests, without claiming the future suites have run. Nothing uses `continue-on-error` or a fake test command to conceal failed builds.

The project is a single-instance deployment with a local document volume. Running multiple backend instances on separate hosts requires a shared `StorageService` implementation such as S3 or MinIO. Deployment-specific TLS, backups and secrets delivery must be configured for the chosen host; the provided Compose defaults are a local production-build environment.

## Primary references

- Spring Boot 3.5 system requirements: https://docs.spring.io/spring-boot/3.5/system-requirements.html
- Docker Compose readiness and dependency ordering: https://docs.docker.com/compose/how-tos/startup-order/
- PostgreSQL image data directory rules: https://github.com/docker-library/docs/blob/master/postgres/README.md
- Next.js self-hosting: https://nextjs.org/docs/app/guides/self-hosting
- Node.js LTS release policy: https://nodejs.org/en/about/previous-releases
- GitHub Actions Maven builds: https://docs.github.com/en/actions/tutorials/build-and-test-code/java-with-maven

## Stage 3 implementation details

The approved V3 migration extends notification kinds with document transitions and deduplicates them by document version. Its new path is the sole addition to the original target manifest (now 223 paths).

Template mutations use ADMIN POST/PUT; publication and archival are explicit boolean fields in the write DTO. Existing country codes are immutable. Case PATCH requests carry title, status and expected version. Manual completion and expert decisions also carry an expected version. Rejected files are replaced by new immutable uploads, not overwritten.

The `download` query parameter on document content selects attachment versus inline disposition. Both modes stream authenticated bytes with trusted MIME, Content-Length, nosniff, no-store and sandbox headers. Multipart input uses `file` and optional ISO `expiresOn`.

The expiry job runs on application readiness and hourly. Physical deletion scans run every minute by default; reconciliation runs hourly with a 24-hour grace period. `app.scheduling.enabled=false` disables periodic scheduling; application-ready expiry scanning remains a one-time lifecycle operation. Storage properties are `app.storage.root` and `app.storage.max-file-size` (at most 10 MiB).

CORS_ALLOWED_ORIGINS optionally lists explicit API origins. Local Swagger auth needs http://localhost:8080 in addition to the frontend origin. New .env templates include both. Existing .env files are preserved and may add that variable manually. Refresh cookies remain scoped to /api/v1/auth and HttpOnly; the readable anti-CSRF cookie is scoped to / so Swagger can send its header. Named DTO schemas prevent nested record name collisions in OpenAPI.

Native PostgreSQL and HTTP verification is recorded in the stage-3 delivery document. Stage 4 now includes permanent JUnit 5/Mockito service tests and SpringBootTest/MockMvc integration tests. IntegrationTestSupport starts a singleton PostgreSQL 17 Testcontainer by default or uses an explicitly supplied relodoc.test.jdbc-url for a dedicated external test database. Both modes use separate migration and application logins. Frontend remains stages 5–6. Docker images were not executed in this environment.

## Stage 4 verification

Surefire runs *Test and Failsafe runs *IT during verify; both fail if no matching tests are found. Mockito runs as a startup Java agent for Java 21 and JaCoCo generates the combined verification report. The test profile contains only fixture credentials and disables periodic scheduling. Fixtures use unique account identifiers and do not truncate unrelated data.

mvn test runs 26 unit cases without a database or Docker. mvn verify additionally runs 15 SpringBootTest/MockMvc integration cases. With Docker available, the fixture starts postgres:17-bookworm and runs the same role initialization script as Compose. Without Docker, pass -Drelodoc.test.jdbc-url=jdbc:postgresql://localhost:5432/relodoc_test and provide the separate test application/migration credentials when they differ from the documented fixture defaults. A missing Docker daemon without an external URL causes a visible failure, never a skipped integration suite. The external database name must contain test.

The local verification completed with PostgreSQL 17 in external mode: 41 cases, zero failures/errors/skips. Docker/Testcontainers execution itself and GitHub Actions execution were not available in this environment. The existing CI backend job runs verify on a Docker-capable Ubuntu runner; no integration-skip flag is configured.

## Stage 5 frontend foundation

The delivered snapshot contains 170 implemented paths from the 223-path target: 126 inherited files and 44 stage-5 frontend files. The planned stage-6 and stage-7 paths remain in the manifest without empty source files. Next.js 16 uses src/proxy.ts, not the older middleware.ts convention. Tailwind 4 uses @theme in globals.css with @tailwindcss/postcss; a second Tailwind config is unnecessary.

| Browser endpoint | BFF responsibility |
| --- | --- |
| POST /api/auth/register and /login | Validate bounded JSON, perform backend CSRF handshake, set HttpOnly cookies, return only {user} |
| POST /api/auth/refresh | Rotate the cookie refresh token, replace both cookies and return only {user} |
| POST /api/auth/logout | Revoke the backend family before clearing both cookie paths |
| GET /api/auth/session | Resolve current account through backend /auth/me; expose no tokens |
| /api/backend/{path} | Fixed backend origin, resource allowlist, bearer insertion, streaming bodies and responses |
| GET /api/health | Process liveness without database/configuration disclosure |

Every cookie-authenticated BFF mutation requires Origin exactly equal to APP_BASE_URL and rejects Sec-Fetch-Site: cross-site. The BFF obtains a fresh backend XSRF-TOKEN cookie plus token/header pair before each auth POST, and supplies that pair with the configured Origin. Backend anti-CSRF cookies remain server-side; only relodoc_access (Path=/) and relodoc_refresh (Path=/api/auth) are set in the browser. Both cookies are host-only, HttpOnly and SameSite=Lax. Secure is mandatory for HTTPS, and a public HTTP origin is rejected. HTTPS termination must preserve the browser Origin; BACKEND_INTERNAL_URL is server-only and has no NEXT_PUBLIC alias.

The browser Fetch client sends same-origin credentials, uses a single in-flight refresh promise and retries a failed business request once after a successful refresh. Auth mutations additionally share a Web Lock across tabs when available. Repeated 401 or refresh denial emits an unauthorized event; transient upstream failures do not silently sign the user out. Login/register/logout join the same queue. Replayable FormData uploads preserve their body across the retry and let Fetch generate the multipart boundary.

AuthProvider synchronizes account changes through BroadcastChannel, discards stale session lookups after an auth change and clears private query caches. RequireAuth provides the client guard. Server components use requireUser, which checks the current account and role against Spring. proxy.ts performs only optimistic cookie-presence redirects and never authorizes data by trusting an unsigned cookie. ADMIN APIs independently resolve the current role in the BFF, while Spring remains authoritative for all roles and resource ownership.

The gateway never accepts a caller-selected upstream host or forwards browser Cookie, Authorization, Set-Cookie or Origin headers directly. JSON auth bodies are bounded to 16 KiB, business request streams to 12 MiB, and the backend enforces the 10 MiB file and MIME limits. Downloads preserve trusted content headers, stream bytes, and disable caching. Backend redirects are rejected. Upstream calls have a 30-second timeout and honor request cancellation.

All TypeScript DTO names map to the existing Java records. Nullable dates/versions/comments are explicit; documentCounts preserves the backend Map<String,Long> shape. Auth validation getters are hidden from OpenAPI with @Schema(hidden=true), preserving their Bean Validation behavior and the request record components. No schema migration or endpoint signature changed.

The root page implements working registration, login and sign-out to exercise the foundation. The dedicated login/register pages, protected workspace layouts, dashboards, document viewers and expert UI remain stage 6. The current root restores an existing session before following a validated same-origin next path.

For a clean local frontend check, use Node.js 24 and run npm ci, npm run lint, npm run typecheck and npm run build in frontend. The typecheck script runs next typegen before tsc --noEmit, so a fresh clone does not depend on existing .next files. npm run dev uses runtime BACKEND_INTERNAL_URL, APP_BASE_URL and AUTH_COOKIE_SECURE. Standalone output is consumed by the existing Dockerfile; public and .next/static are copied into the runtime image. A running backend is unnecessary during build.

## Stage 6 workspace UI

All 48 stage-6 paths are implemented. The cumulative source snapshot contains 218 files; the remaining five target paths belong to stage 7. Backend DTOs, migrations, dependency versions and the BFF endpoint contracts are unchanged.

The public root is a platform overview. Dedicated /login and /register forms use the existing Zod validation and expose API field errors. Successful sign-in restores a validated local next path or opens /dashboard. Guest redirects now target /login. Proxy overwrites x-relodoc-return-to with the real matched URL; the server layout checks the live account and ADMIN role before rendering admin pages. Client role guards also protect navigation after session changes. No caller-supplied role controls backend permissions.

AppShell provides a desktop sidebar, header and horizontally scrollable mobile navigation. Pages include dashboard readiness, document counts and expiry warnings; paginated active/archived cases; template-based case creation; detailed checklists and manual completion; document upload, submission, review history, authenticated preview/download and deletion confirmation; a paginated document library and notification inbox. Case management supports renaming, archival and restoration with the expected version.

ADMIN screens expose the review queue, file preview and versioned decisions. Rejection requires a nonblank comment. Corrected copies are uploaded as new documents. Template editing supports ordered requirements, adding/removing/reordering steps, required/document/expiry flags, publication and permanent archival. Country codes remain immutable for existing templates; archived templates are read-only.

All lists use the backend pagination contracts. A case displays up to 100 documents per document page and keeps its checklist visible while paging. Expiry dates use the existing UTC calendar rules. The read-only archived-case view disables mutations. Backend ownership and version conflicts remain authoritative and are surfaced as errors instead of fabricated optimistic success.

Shared components provide loading skeletons, empty states, retryable API errors, progress, status badges and toast feedback. ToastProvider and Pagination are exported from the existing Alert module to preserve the approved file tree. Toast timers are cleaned up. Native dialog provides modal keyboard focus and Escape handling with focus restoration. Form controls have explicit accessible labels and error associations. Preview object URLs are revoked when closed; image URLs bypass the public Next image optimiser. PDF preview uses the browser viewer with a trusted MIME type from the validated backend download; browsers without PDF viewing can download the file. No uploaded HTML or arbitrary external URL is embedded.

The existing frontend CI commands continue to run npm ci, lint, typecheck and production build. Stage-6 verification uses an isolated PostgreSQL 17.12 and the accepted backend executable with production standalone Next.js; browser scenario results are recorded in the stage-6 delivery document. No Docker or GitHub Actions execution is claimed for this environment.

## Stage 7 finalisation

The complete source manifest now contains all 223 non-empty files. README provides the product overview, Mermaid topology, security/storage decisions, exact startup and development instructions, administrator bootstrap, API surface and test commands. docs/commit-plan.md partitions the finished snapshot into six explicit publication commits without claiming fabricated historical dates. Three screenshots capture the implemented UI with fictional demonstration API data; they are illustrative, not evidence of another live backend test run. Previous stage-specific file counts above describe their historical delivery boundaries.

The final archive excludes dependency caches, build output, secrets, private documents and .git metadata. Documentation links, screenshot image integrity, manifest/archive equality and publication staging commands are checked during final packaging. Finalisation does not publish to GitHub or claim Docker/GitHub Actions execution in the delivery environment.

The final publication audit corrected the unanchored storage/ ignore rule to /storage/. Runtime file storage remains ignored, while backend/src/main/java/com/relodoc/storage and its tests are tracked normally.


## Stage 8 additions

Knowledge is a typed JSONB value in template and checklist items, copied when the case is created. Dependencies are positions inside that snapshot, must refer to earlier items and are evaluated in sorted order. A required document is ready only when an approved copy is valid at the later of today and the planned filing date. The result is a planning indicator; it is not an immigration decision.

One-click demo provisioning creates a fresh USER/ADMIN pair sharing an unpredictable group UUID. A transaction-level advisory lock bounds global demo creation. Authentication uses the existing CSRF, HttpOnly cookie and refresh-rotation path; no shared demo password or privileged token is sent to browser JavaScript. Document review queues and direct content/review actions are scoped to either the actor's demo group or normal non-demo users. Demo administrators cannot change templates. Live file/case quotas bound each workspace. A SQL SECURITY DEFINER function has a fixed pg_catalog search path, fully qualified table names and EXECUTE restricted to the application role. It can remove only expired demo data; the runtime role still has no DELETE or UPDATE privilege on audit reviews.

`PUBLIC_APP_URL` is explicit server configuration in both BFF and backend. External HTTPS enables Secure cookies automatically. Foreign Origin values remain forbidden. Redirects use the configured public origin rather than trusting arbitrary forwarded hosts. Upload bytes and database credentials are never exposed by the tunnel to Next.js.


## Stage 9: deterministic planning and bilingual snapshots

The intake DTO records location and existing arrangements. CasePlanner creates a phase-aware DAG from semantic template keys, adds applicable preparation/filing/entry actions, and topologically sorts it. Claims complete preparation actions but never approve evidence. Optional accommodation planning is not a visa condition. Upload dependencies are checked before storage and again in the metadata transaction. The API exposes snapshot UUID dependencies; template position links remain a compatibility detail.

Typed JSONB LocalizedContent stores RU/EN titles, bodies and validity notes in templates and checklist snapshots. The BFF transports both languages without mutating auth or resource contracts. A cookie-selected React language context avoids a shared server locale and preserves form/session state during switching. User-authored content is retained verbatim. See stage-9.md for boundaries and verification.


## Stage 10: revisions, time and bounded exports

`Freshness` computes countdowns on UTC dates from one stored planned filing date. Days and calendar months remain distinct; inverse month arithmetic advances a clamped end-of-month result until adding the configured duration covers filing. May 31 with a three-month certificate has March 1 as the safe issue boundary. Issued-on metadata constrains expiry at ingestion. Existing files are not retroactively assigned guessed issue dates.

`DocumentVersions` selects the highest live upload revision for each checklist item. A pessimistic item-row lock allocates a monotonically increasing counter in the upload commit; the database unique constraint is a final guard. JPA optimistic versions still protect metadata and review mutations. Prior file bytes and reviews remain accessible through an owner-scoped, paginated history. Old copies cannot be submitted or reviewed; explicit deletion remains authorised and uses the existing durable cleanup queue. Removing a current copy can reveal the previous live revision, while revision counters never rewind. Readiness, queues, dashboard counters and scheduled expiry scans use the same current-copy policy.

`CaseExportService` checks ownership before fetching metadata or bytes. The PDF generator embeds a licensed font and wraps measured text across numbered A4 pages; it uses the case's localized route snapshot. ZIP export filters current copies by approval and validity on max(today, target), then builds a bounded temporary ZIP before returning success. At most two ZIPs build concurrently per process, with 100-file / 25-MiB uncompressed limits. Stream close releases the semaphore and temporary file, including client disconnect. These limits suit the documented single-instance deployment; multi-instance deployments need shared admission control and storage. The BFF keeps the fixed origin, session refresh and owner checks, with a 120-second export timeout.

The pure client financial calculator uses integer cents and versioned, explicitly dated constants. Each route declares whether its result means maintenance funds, recurring income or gross salary. No external financial service, exchange-rate feed or automated legal eligibility decision is implied. A future filing year displays a warning; updating rates requires a reviewed source change and regression tests.

See [Stage 10](stage-10.md) for API details and actual validation evidence.


## Stage 11: additive case collaboration

A new `workspace` module manages family members, personal legalisation marks, travel dates and guest shares. Existing authentication, security configuration, cookies, CSRF handshake, private BFF gateway, file storage and regression-test source files remain byte-identical to Stage 10. Only demo fixture data is appended to DemoService; authentication issuance and cleanup logic are unchanged.

The new guest filter chain has higher priority only for `/api/v1/shared/**`, permits two GET resource patterns and denies all mutations. It neither consumes nor issues JWT/refresh cookies. Every read resolves a hashed 256-bit token, checks expiry/revocation and the owner's active account, and restricts files to current live copies in the same case. A separate Next read gateway uses a fixed backend origin, validates the path, forwards only the token header and returns no auth cookies. Existing private BFF files are untouched. Guest HTML/API use no-referrer, no-store and noindex headers. Operators should redact shared URLs and X-Share-Token in proxy/access logs. Revocation is enforced at each new request; already downloaded/opened bytes cannot be revoked remotely.

Member generation and link admission lock the owner case row. Family documents retain positions and explicit prerequisites. A composite foreign key forbids assigning an item to another case's member. Removing a member is soft removal; their steps become optional and all evidence remains available to the owner. Guest disclosure explicitly includes this historical context and current files of every status. Personal legalisation marks use checklist optimistic versions; they never replace expert approval. New workspace queries track case/item revisions so older UI metadata does not survive a fresh upload or case edit.

The timeline adds separate arrival and move-in dates without changing the existing filing-date API. It uses UTC calendar dates, the Stage 10 freshness calculation, and explicitly conservative registration targets. Weekend/holiday extensions and eligibility decisions are not inferred. See Stage 11 documentation for checked official sources.


## Stage 12: independent readiness and bounded pre-checks

PreparationService is a separate projection with its own owner mutation endpoints. Original expert-oriented DTO semantics and endpoints remain compatible. The main client uses the self-prepared projection; guest snapshots are extended with both metrics while token ownership, expiry and read-only policies remain intact. DocumentService shares the established upload transaction, compensations and revision allocator and selects only a different dependency policy for the new route. Auto pre-check metadata is stored before upload commit; legacy auth, BFF and LocalStorageService files remain byte-identical.

DocumentPreCheckService reads at most 10 MiB through StorageService and allows two concurrent analyses. Local rules use PDFBox text and low-resolution blank-page checks or ImageIO dimensions/variance. Findings are bilingual and disclose OCR/authenticity limits. Only reports are persisted, not a second raw-text copy. Cloud analysis uses a fixed OpenAI HTTPS endpoint, explicit owner consent, structured RU/EN output and local fallback. LLM output never changes expert status or technical usability. Demo accounts cannot consume the paid key. A generic PWA offline page and icon allowlist are the only Cache Storage entries; all private navigation and API traffic remain network-dependent.

## Stage 13 — optional Telegram adapter

The accepted browser authentication, private BFF, cookie/CSRF helpers, storage and demo code remain byte-identical. A new /telegram entry and conditional SDK bridge add native appearance and supported device methods. Telegram POST /api/auth/telegram is a new bounded same-origin BFF handler; it performs the existing CSRF handshake and uses the existing cookie helpers. A narrowly matched additional Spring security chain admits only this new signed login. TelegramAccountService verifies fresh, single-use initData, associates a separate telegram_accounts identity, and obtains grants from the original refresh/JWT services. It never trusts initDataUnsafe, names or usernames for authorization.

A long-polling worker coordinates replicas with a PostgreSQL session advisory lock. Incoming private-chat attachments are offered, dated and explicitly confirmed before the original uploadPrepared/storage/version/pre-check workflow is invoked. Optional alerts use an independent delivery journal over existing notifications; the original expiry/review notification service is unchanged. The bot does not request expert review or paid LLM analysis automatically. No public webhook or arbitrary download origin is introduced.

Native-client tests require a real bot and device. Automated browser tests mock only the Telegram host SDK while retaining real HTTPS BFF, Spring Boot and PostgreSQL. Classic SameSite=Lax sessions remain unchanged, so browser-hosted Telegram Web third-party-cookie restrictions are documented rather than bypassed.
