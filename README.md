# Relodoc

**Your relocation documents, organised and ready.**

**Stage 13:** optional Telegram Mini App and private-chat assistant, added over the complete Stage 12 browser product. See [Telegram setup](docs/telegram-bot-setup.md), [Stage 13](docs/stage-13.md) and [Stage 12](docs/stage-12.md) for security boundaries, compatibility and verification.

Relodoc brings relocation checklists, private document storage, expert feedback and expiry reminders into one workspace. It is a full-stack portfolio application built with Java 21 / Spring Boot and Next.js, with an explicit BFF security boundary and PostgreSQL-backed workflows.

## Why it exists

A relocation plan often lives across folders, messages and spreadsheets. That makes it hard to know which copy was approved, what is still missing, and which document will expire soon. Relodoc ties each document to a concrete checklist requirement and keeps its review history next to the file.

The five source-linked relocation routes contain 37 planning steps for Austria, Germany, Spain, Portugal and the UAE. Each step records instructions, its official source, verification date, validity guidance and prerequisites. An administrator can adapt them to an individual workflow. See [Stage 9: personal plan and languages](docs/stage-9.md) for the route catalogue, evidence and demo boundaries.

## Self-service first

Required actions, current technically usable files, their dates and applicable apostille/translation marks drive **Self-Prepared** readiness. Expert approval has a separate bar covering required documents. A user can reach 100% and export a self-prepared PDF/ZIP without asking an administrator. The PDF explicitly uses PREPARED and reports the file's expert status separately. The original APPROVED-only exports remain available.

New uploads get a local report from PDFBox / ImageIO. It checks PDF structure/text, blank scans, dimensions, entered expiry metadata and expected markers where available. It is a rule-based pre-check, with no image OCR or authenticity guarantee. Optional OpenAI semantic observations require both a server key and the owner's explicit consent; demo accounts stay local. Model failures fall back to the local report. No API key is needed for the default experience.

See the [new landing page](docs/images/landing-stage12.png) and [375px mobile capture](docs/images/landing-mobile-stage12.png), both using the public product interface.

## Product tour

### Relocant — USER

- Register and sign in; create a case from a published country template.
- Follow a personal snapshot of the requirements. Later template edits leave existing cases intact.
- Complete manual steps and upload PDF, JPEG or PNG copies, with expiry dates where required.
- Preview or download an authorised file, submit it for review and read the expert’s decision and comments.
- Upload a corrected copy as v2, v3 and later revisions; expand earlier uploads and their expert comments.
- Set a planned authority submission date and see when a certificate can safely be obtained.
- Download a bilingual self-prepared PDF inventory and ZIP without mandatory expert approval, or use the additional approved-only export.
- Calculate route-specific funds or income in the case or the public knowledge base, with dated official sources.
- Track readiness, document status counts, upcoming expiries and persistent inbox notifications.
- Rename, archive and restore cases; delete documents through a durable storage-cleanup workflow.

### Expert — ADMIN

- Create and edit country templates, reorder requirements, publish or archive them.
- Review submitted documents with the owner, case and original requirement in context.
- Approve a copy or reject it with a mandatory explanation.

There are two persisted roles: `USER` and `ADMIN`. “Expert” is the product name for an ADMIN workflow; it is not a third database role. Registration always creates USER. There is no public role-management endpoint.

## Screenshots

These Stage 10 screenshots show the running Next.js / Spring Boot application with native PostgreSQL, using isolated demo workspaces. Names, PDFs, metadata and counts are fictional; no personal documents are included.

### Dashboard

![Relodoc dashboard: progress, document counters and expiry warnings](docs/images/dashboard.png)

### Relocation case

![Relocation case: readiness, checklist and document actions](docs/images/case.png)

### Expert review

![Expert queue: document context, preview and review decisions](docs/images/expert-review.png)

## Family and guest collaboration

These Stage 11 captures use isolated fictional demo data after editing travel dates and removing a test partner. No real documents or active share tokens are shown.

![Family settings and travel preparation](docs/images/family-timeline.png)

![Signed-out guest case view](docs/images/guest.png)

## Architecture

```mermaid
flowchart TD
    Browser["Browser"] -->|"Same-origin requests and HttpOnly cookies"| BFF["Next.js App Router and BFF"]
    BFF -->|"Bearer access JWT; refresh and CSRF handshake"| API["Spring Boot modular monolith"]
    API -->|"Transactions and Flyway migrations"| DB[("PostgreSQL 17")]
    API -->|"StorageService interface"| Storage[("Private local file volume")]
    API -->|"Expiry scans and durable deletion retries"| DB
```

The frontend has no database credentials or storage-volume access. The browser calls `/api/auth` for sessions and `/api/backend` for business resources; the BFF translates to the fixed Spring `/api/v1` root. Backend auth routes cannot be reached through the business gateway.

| Area | Implementation |
| --- | --- |
| Backend | Java 21, Spring Boot 3.5.16, Spring Web, Security, Data JPA, Validation |
| Database | PostgreSQL 17; Flyway V1–V8; Hibernate schema validation |
| Auth | Signed access/refresh JWTs, BCrypt, RBAC, transactional token rotation |
| Storage | Bounded local streaming behind StorageService; Apache Tika MIME detection |
| API | DTO records, explicit mappers, RFC 9457 Problem Details, springdoc OpenAPI |
| Frontend | Next.js 16.5.3 App Router, React 19.3.1, TypeScript strict, Tailwind CSS 4 |
| Client state | TanStack Query, typed Fetch client, Zod forms, auth context |
| Tests | JUnit 5, Mockito, SpringBootTest / MockMvc, PostgreSQL Testcontainers |
| Delivery | Non-root Docker images, Compose, GitHub Actions |

Exact dependency versions are in [pom.xml](backend/pom.xml) and [package.json](frontend/package.json); the npm lockfile is committed. See [architecture](docs/architecture.md), [database design](docs/database.md), [target tree](docs/repository-tree.txt) and [publication commit plan](docs/commit-plan.md).

### Authentication and replay detection

Spring issues an access-token DTO and a refresh JWT in a host-only HttpOnly cookie. The BFF stores access at `Path=/` and rewrites refresh to `Path=/api/auth`; browser JavaScript receives only public user/session data. Cookies use SameSite=Lax and configurable Secure. Public deployment requires HTTPS and Secure cookies. Tokens are never stored in localStorage or public environment variables.

Every cookie-authenticated BFF mutation requires the exact configured Origin. Before each backend auth mutation, the BFF obtains a fresh CSRF cookie/token pair and forwards the matching cookie, header and permitted Origin to Spring. Business requests carry a bearer token inserted by the BFF.

Only refresh-token hashes are persisted. Rotation locks the user/token records, revokes the predecessor and creates its replacement. Reusing an old token revokes its entire family in an independently committed transaction before returning 401. Replacement tokens inherit the family’s original expiry. The browser client serialises auth writes, coalesces refresh within a tab, uses Web Locks across supported tabs and retries a business request at most once after successful refresh.

Logout revokes the refresh family. Previously issued access JWTs can remain valid until their short expiry unless account state invalidates them; the system does not promise immediate stateless-token revocation. Route guards improve navigation, while Spring enforces roles and resource ownership on every API operation.

### Requirement snapshots and concurrency

Creating a case copies template requirements and captures the template version. Manual checklist completion and expert decisions follow explicit state transitions. Update/review DTOs carry the expected version; a stale update returns 409. A rejected file is replaced with a new upload rather than silently overwritten.

### Storage and failure recovery

PDF, JPEG and PNG files are capped at 10 MiB. The backend checks actual content as well as the claimed MIME type; filenames never become filesystem paths. Generated storage keys remain inside a private directory. Preview/download checks authorisation before opening a file and returns trusted content headers with no-store caching.

Deleting a document soft-deletes metadata and inserts a `storage_deletion_tasks` row in the same transaction. The worker retries physical deletion with capped backoff; missing files count as already deleted. A reconciliation job handles orphaned bytes after interrupted uploads or failed compensation. This avoids pretending that PostgreSQL and a local filesystem share one atomic transaction.

Expiry uses UTC calendar dates, valid through the end of the given date. The inbox records expiry buckets and review transitions idempotently. Notifications are in-app; there is no email or push delivery service.

## Family, legalisation and guest review

Each case has one primary applicant. Add a spouse/partner or child under family settings to generate three member-linked documents: passport, relationship certificate and health insurance. Certificate and insurance depend on that member's passport. Family eligibility depends on the route and personal circumstances; generating a plan does not grant residence rights. Removing a member preserves their files and comments as optional history, so uploaded evidence is not silently discarded.

Relevant document cards have separate apostille and translation checkboxes with localized guidance. These are personal preparation marks, independent of expert approval and upload revision. The application does not infer a universal apostille requirement regardless of the issuing country: check treaty exemptions, the accepted translator and the authority's requested form.

A case owner can issue a guest link for 1–720 hours, capped by demo expiry. Creation explicitly discloses access to the whole case, family names, comments and current documents of all statuses. The random 256-bit bearer token is shown only once and stored only as a SHA-256 hash. A separate GET-only security chain and new public read gateway handle guests; the existing Auth/JWT/refresh/CSRF/BFF files are unchanged. Revoke a link to block new metadata/file requests. Downloaded copies cannot be recalled. Keep shared URLs and token headers out of access logs, analytics and screenshots containing real data.

Set planned arrival and, if different, planned move-in dates to populate the timeline. Registration is based on taking up accommodation. The conservative planning date is move-in +3 calendar days in Austria and +14 days in Germany; it does not claim three working days or apply holiday extensions. A blank move-in date explicitly assumes arrival. Other routes show no invented universal registration period. Safe certificate windows reuse the existing per-requirement freshness rules.

## Filing preparation and exports

In **Manage case**, set the planned authority submission date. Each time-limited requirement shows its earliest safe issue date and countdown. Uploading an issue date caps validity at the requirement's configured days or calendar months; a manually entered earlier expiry remains valid. Unknown legacy issue dates stay unknown. A document expiring before filing is flagged both in the case and on the dashboard. No universal 90-day rule is invented for every document.

The case header exports the inventory in the currently selected language, including all steps, DONE / APPROVED / PENDING states, file review status, expiry dates and expert comments. See fictional examples: [Russian PDF](docs/examples/inventory-ru.pdf) and [English PDF](docs/examples/inventory-en.pdf). PDFs include the licensed DejaVu Sans font for Cyrillic rendering; PDFBox 3.0.8 is used server-side.

ZIP export takes only the latest non-deleted copy of each step, approved and valid on the later of today and the planned filing date. An older approved copy cannot conceal a new draft. Empty sets and limits return 409 before a download begins. Limits are 100 files, 25 MiB total uncompressed bytes and two concurrent ZIP builders per application instance. Temporary files are cleaned when the response stream closes. PDF inventories can be produced for incomplete cases; they are preparation records, not authority approvals.

## Financial planning

The calculator is available on `/info` and inside every case. All amounts are explicitly **2026 rules, checked on 18 December 2026**. A different filing year triggers a recheck notice; the application does not fabricate 2027 thresholds. Austria calculates maintenance funds with the age-24 boundary, household, excess rent and insurance. Germany shows gross salary criteria for the EU Blue Card. Spain and Portugal estimate income/resources with family supplements. The UAE calculation covers Dubai Virtual Work; freelance licensing and family sponsorship have separate criteria and are outside that calculation. Annual salary or income is not presented as a required bank balance. Sources, assumptions and acceptable evidence appear next to each result; see [the detailed table](docs/stage-10.md#financial-rules-and-official-sources).

## Quick start with Docker Compose

### Prerequisites

- Docker Engine/Desktop with a working daemon and Compose v2 (`docker compose`).
- Node.js 24 to generate local secrets. Java and Maven are not needed on the host for the Docker build.
- Free local ports 3000 and 8080. PostgreSQL is not published to the host by the default stack.

Run from the repository root, after extracting this project or cloning your published repository:

```bash
node scripts/init-env.mjs && docker compose up --build --detach --wait
```

This is the first-run command. The generator creates a private `.env` with three independent database passwords and a 64-byte signing key, mode 0600, and refuses to overwrite an existing file. If `.env` already exists, preserve it and run only:

```bash
docker compose up --build --detach --wait
```

| Service | Local URL |
| --- | --- |
| Web app | http://localhost:3000 |
| Swagger UI | http://localhost:8080/swagger-ui/index.html |
| OpenAPI JSON | http://localhost:8080/v3/api-docs |
| Backend readiness | http://localhost:8080/actuator/health/readiness |
| Frontend liveness | http://localhost:3000/api/health |

Use the configured hostname consistently: `localhost` and `127.0.0.1` are different Origins and cookie hosts. The default configuration permits localhost. Use **Демо: Релокант** or **Демо: Эксперт** on the login screen for an isolated, prefilled two-hour workspace. No demo password is needed. Alternatively, register a USER and create a case from one of the five published routes. Each new demo entry creates independent fictional data; an expert demo cannot access real users or other demo sessions.

Inspect or stop the stack without deleting persistent volumes:

```bash
docker compose ps
docker compose logs --tail 100 backend frontend
docker compose down
```

The PostgreSQL and document volumes persist across restarts. Database role initialisation runs only on a fresh PostgreSQL volume. Editing passwords in `.env` later does not rotate existing database roles; coordinate actual database credential changes with configuration updates. A database backup alone is not a backup of the file volume.

### Create the first administrator

1. Generate `.env` as above, before starting the backend for the first time.
2. Edit these existing assignments in your private `.env`: enable `BOOTSTRAP_ADMIN_ENABLED=true`, set `BOOTSTRAP_ADMIN_EMAIL` to an unused email, and set `BOOTSTRAP_ADMIN_PASSWORD` to a unique password of 12–72 characters within 72 UTF-8 bytes. Quote values as required by dotenv syntax.
3. Start the stack with `docker compose up --build --detach --wait`. Sign in with that account; the navigation now includes Review queue and Templates.
4. Set `BOOTSTRAP_ADMIN_ENABLED=false` and clear the bootstrap email/password from `.env`. Apply that configuration:

```bash
docker compose up --detach --no-deps --force-recreate backend
```

If the stack was already running before bootstrap was enabled, recreate backend after editing `.env`, then disable bootstrap and recreate it again. The bootstrap process creates a new ADMIN only. It refuses to elevate/re-enable an existing USER or disabled account and never resets an existing administrator’s password.

### Environment reference

| Variable | Purpose / default |
| --- | --- |
| POSTGRES_DB | Database name; relodoc |
| POSTGRES_USER / POSTGRES_PASSWORD | Database bootstrap login; generated password |
| DB_MIGRATION_USER / DB_MIGRATION_PASSWORD | Schema owner used by Flyway |
| DB_APP_USER / DB_APP_PASSWORD | Restricted application login |
| JWT_SECRET_BASE64 | At least 64 random decoded bytes; generated locally |
| JWT_ISSUER | relodoc |
| JWT_ACCESS_TOKEN_TTL | PT15M, supported range 1–30 minutes, in whole seconds |
| JWT_REFRESH_TOKEN_TTL | P7D; longer than access TTL, at most 30 days |
| PUBLIC_APP_URL | Optional external HTTPS origin; blank for local use |
| DEMO_ENABLED | Enable independent two-hour demo workspaces; Compose defaults to true |
| APP_BASE_URL | Exact browser origin; http://localhost:3000 |
| CORS_ALLOWED_ORIGINS | Explicit API origins, including local Swagger |
| AUTH_COOKIE_SECURE | false locally; true with HTTPS |
| OPENAPI_ENABLED | true locally; configurable per deployment |
| FRONTEND_PORT / BACKEND_PORT | Published host ports; 3000 / 8080 |
| FRONTEND_BIND_ADDRESS / BACKEND_BIND_ADDRESS | 127.0.0.1 by default |
| BOOTSTRAP_ADMIN_* | Opt-in initial administrator only |

`BACKEND_INTERNAL_URL` is server-only: Compose sets it to `http://backend:8080`; local Next.js defaults to `http://localhost:8080`. It must be an origin without `/api/v1`. Never expose it with a NEXT_PUBLIC prefix. For public hosting set `PUBLIC_APP_URL` to the exact external HTTPS origin. It overrides the BFF browser origin, is added to the backend Origin allowlist and automatically enables Secure cookies in both layers. Keep the backend internal URL unchanged. `APP_BASE_URL` remains the fallback when the new variable is empty. TLS termination, secrets delivery, backups and resource sizing belong to the deployment environment. The provided Compose configuration is a local production-build stack, not a hosted service.

## Optional cloud analysis, contacts and PWA

Add `AI_API_KEY` and optional `AI_MODEL=gpt-5.4-mini` to backend configuration only. With no key, local analysis works out of the box. Even with a key, document text is sent only after explicit consent; demo users cannot invoke paid analysis. No real paid provider call was made during delivery. See the [privacy and fallback details](docs/stage-12.md).

Public contacts are configurable at frontend runtime through `NEXT_PUBLIC_CONTACT_EMAIL`, `NEXT_PUBLIC_CONTACT_GITHUB`, `NEXT_PUBLIC_CONTACT_LINKEDIN` and optional `NEXT_PUBLIC_CONTACT_TELEGRAM`. Defaults use the author's supplied email/GitHub/LinkedIn; Telegram remains hidden until a real URL is configured. These variables are wired through Compose; recreate frontend after changing `.env`.

For installation, open the real HTTPS site in Safari/Chrome and choose Add to Home Screen / Install app. Manifest uses standalone mode and theme `#0f5132`; Apple and PNG install icons are included. The service worker caches only a generic offline screen and public icons. Private API responses, documents and case pages never enter Cache Storage. A connection is required to work with private data. Physical iOS/Android installation was not tested; Chromium manifest, service-worker and offline/cache flows were verified.

## One-click portfolio demo

Open `/login` and choose **Демо: Релокант** or **Демо: Эксперт**. Each entry creates a new owner/expert pair and an Austrian case with six generated PDF files: five current copies (three approved, one rejected v2 with an apostille comment and one under review), plus the rejected v1 in upload history. The planned filing date is 21 days ahead; the current police certificate expires in 10 days, while insurance remains valid. The dashboard therefore shows one certificate warning. All PDFs are clearly marked fictional. New demos also have stored local pre-checks, two progress scales, a child profile and an arrival timeline. The expert queue contains only documents explicitly submitted in the fictional fixture; new uploads remain DRAFT.

The header displays the session expiry and offers **Новый демо-кейс**. Demo sessions last two hours, have a maximum of three cases, twenty live files and 25 MiB of live file data. At most 100 unexpired workspaces are admitted. Demo experts can review only their own generated group; changing global templates is forbidden. Expired demo data is removed every ten minutes and before demo creation. File bytes use the existing durable deletion queue and retry worker. Normal review history remains immutable to the runtime database role.

## Share through an HTTPS tunnel

Docker runs the application but does not allocate a public website URL. To share the running frontend temporarily, install [cloudflared](https://developers.cloudflare.com/tunnel/get-started/quick-tunnels/) and, in a separate terminal, run:

```powershell
cloudflared tunnel --url http://localhost:3000
```

Keep this terminal open. Copy the actual HTTPS URL printed by cloudflared into `PUBLIC_APP_URL` in the existing `.env` file. Use only its origin, with no route, query or fragment. Recreate the two application containers from the project directory:

```powershell
docker compose up --build -d backend frontend
```

Open the printed HTTPS URL and sign in again. Cookies for localhost are separate from cookies for the public hostname. Backend/DB ports should remain bound to loopback; the tunnel targets only Next.js. The hostname of a Quick Tunnel can change after restarting it: update `PUBLIC_APP_URL` and recreate the containers again. For a stable portfolio URL, configure a named tunnel/domain or deploy the same containers to a server. The local computer and tunnel must stay running while sharing.

For local-only use, clear `PUBLIC_APP_URL`, recreate the application containers and open `http://localhost:3000`. Preserve `.env` and the named database/storage volumes when upgrading; do not run `docker compose down -v`. Flyway applies V8 automatically without editing V1–V7 or rebuilding existing case plans. V6 upload revisions and unknown issue dates remain intact. V7 primary/family metadata is preserved. V8 adds nullable pre-check reports without rewriting old plans or review states.

## Local development

Use Java 21 JDK, Maven 3.9+, Node.js 24, and PostgreSQL 17. Spring Boot does not load the repository `.env` automatically. The launcher below uses Node’s dotenv support to pass the generated environment to Maven.

### 1. Start a dedicated development database

Generate `.env` once if it does not exist. Keep the full application stack stopped to leave ports 3000/8080 free. From the repository root:

```bash
docker compose -p relodoc-dev run --detach --rm --name relodoc-dev-postgres --publish 127.0.0.1:5432:5432 postgres
docker exec relodoc-dev-postgres pg_isready -h 127.0.0.1 -U relodoc_bootstrap
```

Wait for `accepting connections`. The separate Compose project keeps development volumes separate from the default stack. This command publishes PostgreSQL explicitly; `docker compose up postgres` alone does not publish a database port.

### 2. Run Spring Boot

From the repository root, in a terminal kept open:

```bash
node --env-file=.env <<'NODE'
const { spawnSync } = require('node:child_process');
const { resolve } = require('node:path');
const result = spawnSync('mvn', ['spring-boot:run'], {
  cwd: 'backend',
  stdio: 'inherit',
  env: {
    ...process.env,
    DB_URL: `jdbc:postgresql://localhost:5432/${process.env.POSTGRES_DB || 'relodoc'}`,
    APP_STORAGE_ROOT: resolve('backend/storage'),
  },
});
if (result.error) throw result.error;
process.exit(result.status ?? 1);
NODE
```

Flyway applies migrations using the migration login; runtime queries use the restricted application login. Hibernate validates the schema. For a native PostgreSQL installation, create the database and initialise the same roles/grants with [01-init-roles.sh](docker/postgres/01-init-roles.sh), supplying its required POSTGRES/DB environment variables; then use the same backend launcher.

### 3. Run Next.js

In another terminal:

```bash
cd frontend
npm ci
BACKEND_INTERNAL_URL=http://localhost:8080 node --env-file=../.env node_modules/next/dist/bin/next dev
```

Open http://localhost:3000. Use the same APP_BASE_URL and Origin allowlist as the backend. Stop both development processes with Ctrl+C; stop the database when finished:

```bash
docker stop relodoc-dev-postgres
```

For a frontend production compilation, with no running backend required:

```bash
cd frontend
npm ci
npm run test:i18n
npm run test:finance
npm run lint
npm run typecheck
npm run build
```

The Dockerfile copies standalone server output, public assets and .next/static into the runtime image. `npm run dev` also works when the server environment has already been exported; npm itself does not import the root `.env`.

## API reference

Spring API base: `/api/v1`. Browser API base: `/api/backend`, except session operations under `/api/auth`. Swagger documents the Spring surface, which returns an access-token DTO; the BFF returns only `{user}` and sets HttpOnly cookies.

| Spring endpoint | Method | Purpose |
| --- | --- | --- |
| /auth/csrf | GET | Obtain anti-CSRF cookie and header token |
| /auth/register, /auth/login | POST | Register USER / authenticate |
| /auth/refresh, /auth/logout | POST | Rotate refresh cookie / revoke family |
| /auth/me | GET | Current authenticated account |
| /templates, /templates/{id} | GET | Published country requirements |
| /cases | GET / POST | List owner cases / create snapshot |
| /cases/{id} | GET / PATCH | Read / rename, archive or restore |
| /cases/{id}/preparation | GET | Self-prepared projection and separate expert approval percentage |
| /dashboard/preparation | GET | Active owner preparation summaries |
| /documents/{id}/pre-check | GET / POST | Owner report / rerun; explicit cloud consent |
| /cases/{id}/export/prepared-inventory.pdf | GET | Bilingual self-prepared inventory |
| /cases/{id}/export/prepared-documents.zip | GET | Self-prepared current files |
| /cases/{id}/workspace | GET | Family, legalisation and timeline data |
| /cases/{id}/members | POST | Add spouse/child and dependent steps |
| /cases/{id}/members/{memberId} | DELETE | Remove from active family; retain history |
| /cases/{id}/travel-dates | PATCH | Update arrival/move-in dates with expected case version |
| /checklist-items/{id}/legalization | PATCH | Persist personal apostille/translation marks |
| /cases/{id}/shares | GET / POST | List safe link metadata / issue a private link |
| /cases/{id}/shares/{shareId} | DELETE | Revoke guest access |
| /shared/case | GET + X-Share-Token | Token-scoped read-only snapshot |
| /shared/documents/{id}/content | GET + X-Share-Token | Token-scoped current file |
| /checklist-items/{id} | PATCH | Update a manual step with expected version |
| /checklist-items/{id}/documents | GET / POST multipart | Owner upload history / upload file, expiresOn and issuedOn |
| /cases/{id}/export/inventory.pdf?lang=ru | GET | Owner PDF inventory, ru or en |
| /cases/{id}/export/documents.zip | GET | Owner ZIP of current approved, valid files |
| /documents, /documents/{id} | GET | Owner document list / metadata |
| /documents/{id}/submit | POST | Submit a draft for review |
| /documents/{id}/content | GET | Preview; download=true selects attachment |
| /documents/{id} | DELETE | Soft-delete and schedule physical cleanup |
| /dashboard | GET | Readiness, counts, expiry warnings, unread count |
| /notifications | GET | Paginated owner inbox |
| /notifications/{id}/read | PATCH | Mark read idempotently |
| /admin/templates, /admin/templates/{id} | GET; POST / PUT | Manage templates |
| /admin/documents | GET | Review queue |
| /admin/documents/{id}/content | GET | Expert preview |
| /admin/documents/{id}/review | POST | Versioned APPROVED / REJECTED decision |

Lists use page/size with maximum size 100. Case lists default to ACTIVE; document lists support caseId/status. Error responses use application/problem+json with status, detail, code and optional fieldErrors. Typical statuses: 400 invalid input, 401 authentication, 403 role/CSRF denial, 404 missing or inaccessible owner resource, 409 transition/version conflict, 413 size and 415 unsupported content.

### Reproducible BFF example

With the local stack running, these Bash commands register a unique demo account and list templates. The cookie jar is temporary and contains secrets; no JWT is printed or placed in a command argument.

```bash
DEMO_DIR=$(mktemp -d)
chmod 700 "$DEMO_DIR"
export DEMO_DIR
node <<'NODE'
const fs = require('node:fs');
const { randomUUID, randomBytes } = require('node:crypto');
fs.writeFileSync(process.env.DEMO_DIR + '/register.json', JSON.stringify({
  email: `demo-${randomUUID()}@example.test`,
  password: randomBytes(24).toString('base64url'),
  displayName: 'Portfolio demo',
}), { mode: 0o600 });
NODE
curl --fail-with-body --silent --show-error \
  --cookie-jar "$DEMO_DIR/cookies.txt" \
  --header 'Origin: http://localhost:3000' \
  --header 'Content-Type: application/json' \
  --data-binary "@$DEMO_DIR/register.json" \
  http://localhost:3000/api/auth/register
curl --fail-with-body --silent --show-error \
  --cookie "$DEMO_DIR/cookies.txt" \
  http://localhost:3000/api/backend/templates
curl --fail-with-body --silent --show-error \
  --cookie "$DEMO_DIR/cookies.txt" --cookie-jar "$DEMO_DIR/cookies.txt" \
  --header 'Origin: http://localhost:3000' --request POST \
  http://localhost:3000/api/auth/refresh
curl --fail-with-body --silent --show-error \
  --cookie "$DEMO_DIR/cookies.txt" --cookie-jar "$DEMO_DIR/cookies.txt" \
  --header 'Origin: http://localhost:3000' --request POST \
  http://localhost:3000/api/auth/logout
rm -r -- "$DEMO_DIR"
unset DEMO_DIR
```

For direct Spring auth in Swagger, first execute GET /api/v1/auth/csrf, then register/login; Swagger is configured to send the CSRF cookie/header. Paste the returned accessToken into the bearer authorisation dialog for business endpoints. Include http://localhost:8080 in CORS_ALLOWED_ORIGINS for local Swagger auth. Get a fresh CSRF token before each auth mutation. Browser BFF callers do not need to manage Spring’s CSRF cookie themselves.

## Tests and CI

### Backend

From backend:

```bash
mvn --batch-mode --no-transfer-progress test
mvn --batch-mode --no-transfer-progress verify
```

Surefire runs 75 unit cases; Failsafe adds 54 integration cases during verify (129 total), including all 96 tests from Stage 12 unchanged. Mockito uses a startup Java agent, and JaCoCo writes the combined report under target/site/jacoco. Integration tests use SpringBootTest, MockMvc and a real PostgreSQL 17 Testcontainer. Docker must be running for the default verify command. A missing daemon fails visibly rather than skipping integration coverage.

For a dedicated, already provisioned PostgreSQL database without Docker, pass the explicit external configuration:

```bash
mvn --batch-mode --no-transfer-progress verify \
  -Drelodoc.test.jdbc-url=jdbc:postgresql://localhost:5432/relodoc_test \
  -Drelodoc.test.user=relodoc_test_app \
  -Drelodoc.test.password=test-app-password \
  -Drelodoc.test.migration-user=relodoc_test_migrator \
  -Drelodoc.test.migration-password=test-migration-password
```

The external database name must contain test. Provision the separate logins and grants first; these example test credentials belong only in an isolated test database. The test application login needs the grants established by the role-initialisation script, and Flyway must own the schema. The test fixture uses temporary file storage and unique account identifiers; it does not truncate unrelated data. Do not point it at a development or production database.

### Frontend

From frontend:

```bash
npm ci
npm run test:i18n
npm run test:finance
npm run lint
npm run typecheck
npx tsc --noEmit
npm run build
```

Typecheck first generates Next.js route types so a clean checkout does not require existing .next output. ESLint uses --max-warnings=0. Runtime UI smoke scenarios were additionally exercised with Chromium against Spring Boot and PostgreSQL during delivery; a permanent Playwright suite is not included in this repository.

### GitHub Actions

[ci.yml](.github/workflows/ci.yml) validates scripts and Compose, runs Maven verify, checks frontend lint/types/build, then builds the Docker stack and probes readiness. Actions are pinned to full SHAs with read-only repository permissions. Reports are uploaded and isolated CI containers/volumes are removed even on failure. There are no continue-on-error or integration-skip switches.

Stage 13 verification and reproducible commands are recorded in [docs/stage-13.md](docs/stage-13.md). The finance suite has eight Node regression tests. Delivery verification covers the 36 earlier browser scenarios plus Telegram SDK/BFF scenarios, and a V8-to-V9 upgrade. Backend tests use real PostgreSQL in either Testcontainers or the documented external-database mode. Docker image builds, a real Telegram bot/device and a live Cloudflare tunnel require the deployment environment; delivery checks use native PostgreSQL, a local HTTPS reverse proxy and a mocked Telegram host/transport. All classic authentication, BFF, storage and previous test files remain byte-identical.

## Repository and publication

The cumulative Stage 13 manifest contains **361 files**, preserving all 330 Stage 12 paths. It includes backend, frontend, Docker/CI, documentation and UI screenshots. Build output, node_modules, .env, private storage and Git metadata are intentionally excluded from the source snapshot. Start with [commit-plan.md](docs/commit-plan.md) to publish the final snapshot in logical commits with explicit path staging.

This MVP targets a single application instance with a local document volume. Multi-host deployment requires shared object storage behind StorageService. Outbound notifications, antivirus/quarantine, password recovery, MFA, audit administration and cloud storage are future extensions, not implemented features. Keep these boundaries explicit when presenting the project.

## Этап 13: Telegram-бот и Mini App

Опциональный Telegram-канал использует существующий веб-продукт: кейсы, версии файлов, локальную автопроверку, экспорт, семейный профиль и RU/EN. С пустым токеном сохраняется обычный веб-режим. С согласия владельца добавлена **V9**; **V1–V8, классический Auth, BFF и прежние тесты не изменялись**.

### Быстрый запуск

1. Откройте проверенный [@BotFather](https://t.me/BotFather), отправьте `/newbot`, выберите имя и свободный username с окончанием `bot`.
2. Сохраните выданный токен в существующем `.env`. Не публикуйте его и не заменяйте прежние секреты:

```dotenv
TELEGRAM_BOT_TOKEN=
TELEGRAM_BOT_USERNAME=
PUBLIC_APP_URL=https://your-real-domain.example
```

3. Впишите реальное имя бота без `@` и доступный HTTPS-origin приложения. Docker сам публичную ссылку не создаёт; подойдёт хостинг или HTTPS-туннель к frontend:3000.
4. Выполните `docker compose up --build -d`, дождитесь healthy backend.
5. В BotFather `/setdescription` задайте описание, `/setabouttext` — короткий текст профиля, `/setuserpic` — [аватар 512×512](docs/images/tg-avatar.png). Для Description Picture используйте [обложку 640×360](docs/images/tg-welcome-banner.png).
6. `/setmenubutton` → ваш бот → `https://ваш-домен/telegram` → `Relodoc`. В `/mybots` → Bot Settings → Configure Mini App включите Main Mini App с тем же адресом.
7. Отправьте своему боту `/start`, нажмите «Открыть Relodoc». На поддерживающем клиенте приложение запросит fullscreen; `expand()` работает как базовый режим. «На главный экран» вызывает нативный API по нажатию пользователя.
8. Для уже существующего email-аккаунта **до первого автоматического Telegram-входа** выберите отдельную кнопку «Привязать веб-аккаунт», войдите обычным способом и подтвердите связь. Аккаунты не объединяются по имени или username.

[Полная инструкция на русском](docs/telegram-bot-setup.md) содержит готовые RU/EN Description до 512 символов и About до 120 символов, команды, privacy-ограничения и проверку на устройстве. Дополнительно можно проверить настройки `node --env-file=.env scripts/setup-telegram.mjs`; флаг `--apply` явно применяет мультиязычные описания, команды и Menu Button к вашему боту. Main Mini App и картинки настраиваются отдельно в BotFather.

### Что умеет бот

- Приветствие с обложкой, web_app-кнопкой и startapp-переходами в кейсы, Инфо и калькулятор.
- PDF/JPG/PNG из приватного чата: выбор своего доступного шага, ввод дат и отдельное подтверждение; затем прежний безопасный upload/version/pre-check pipeline. Файл не прикрепляется автоматически по одному сообщению.
- `/notify_on` включает общие уведомления о сроках и решениях эксперта; `/notify_off` отключает. Реквизиты документов и комментарии эксперта остаются в приложении.
- `/cancel` отменяет незавершённое прикрепление. Long polling не требует публичного webhook; один токен нельзя одновременно использовать в независимых dev/prod.

Файлы из чата проходят через Telegram: для чувствительных документов предпочтительна обычная загрузка в Relodoc. Классические SameSite=Lax cookies сохранены; ограничения iframe в Telegram Web могут потребовать нативного мобильного/desktop-клиента. Поддержка fullscreen/ярлыка зависит от версии клиента. Реальные BotFather-настройки и установка на физических устройствах отделены от автоматических SDK-моков; точные результаты — в [отчёте этапа](docs/stage-13.md).
