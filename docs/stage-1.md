# Stage 1: architecture and infrastructure

This checkpoint contains complete infrastructure files and the agreed application design. Backend and frontend source code is intentionally introduced in subsequent stages; no empty Java classes, fake API implementations or placeholder pages are included.

## Delivered files

| Path | Purpose |
| --- | --- |
| `docker-compose.yml` | PostgreSQL, backend, frontend, health ordering, private networks and persistent volumes |
| `.env.example` | Committable configuration contract without real secrets |
| `scripts/init-env.mjs` | Safe first-run random secret generation without overwriting existing configuration |
| `docker/postgres/01-init-roles.sh` | Separate bootstrap, migration and restricted application roles |
| `backend/Dockerfile` | Java 21 multi-stage build and non-root runtime |
| `frontend/Dockerfile` | Locked npm install, standalone Next.js build and non-root runtime |
| `.github/workflows/ci.yml` | Infrastructure validation, Java tests, frontend checks and full-stack smoke job |
| `backend/.dockerignore` | Exclude generated, local and secret backend files from build context |
| `frontend/.dockerignore` | Exclude generated, local and secret frontend files from build context |
| `.gitignore` | Prevent local secrets, generated files and private documents entering Git |
| `.gitattributes` | Consistent line endings and binary asset handling |
| `.editorconfig` | Consistent source formatting |
| `docs/architecture.md` | Security, ownership, business rules, API boundaries and runtime contracts |
| `docs/database.md` | Complete ten-table schema, relationships, indexes and transaction invariants |
| `docs/repository-plan.json` | Explicit file manifest by development stage |
| `docs/repository-tree.txt` | Complete target repository tree generated from that manifest |
| `docs/stage-1.md` | Checkpoint scope, preparation and validation evidence |

## Preparation

From the repository root, use Node.js 24 to create the private environment file:

```bash
node scripts/init-env.mjs
```

Alternatively, copy `.env.example` to `.env` and supply three independent random database passwords and a Base64-encoded random JWT key of at least 64 bytes. Blank required secrets deliberately cause Compose validation to fail. The optional administrator is disabled by default; enabling it requires a real email and strong password. Registration never grants administrative access.

Validate configuration with Docker Compose v2.20 or newer:

```bash
docker compose config --quiet
```

The following command is the final full-stack launch command after the backend and frontend are implemented:

```bash
docker compose up --build --detach --wait --wait-timeout 240
```

It is not a working-application claim for stage 1: `pom.xml`, application sources and the frontend manifest do not exist yet. The infrastructure CI job runs now; application jobs are explicitly skipped until their manifests are introduced. Backend tests are delivered in stage 4. User-facing pages are delivered in stage 6.

Default frontend URL after completion: http://localhost:3000. Default backend Swagger URL after completion: http://localhost:8080/swagger-ui/index.html. PostgreSQL is not published to a host port.

## Development sequence

1. Architecture, schema design, Docker and CI.
2. Maven dependencies, configuration, Flyway SQL, JPA entities/repositories, JWT security and auth.
3. Case/checklist/template/document services and APIs, local storage, error mapping, Swagger, dashboard and notifications.
4. Service unit tests, storage tests and PostgreSQL API integration tests.
5. Next.js configuration, locked dependencies, types, auth BFF, Fetch client and route protection.
6. Login/registration, owner dashboard, cases and documents, notifications and expert/template interfaces.
7. Final README, actual UI screenshots, API examples and a truthful commit plan.

The final commit plan will group actual implementation work into reviewable units.

## Validation evidence

The following checks passed for this checkpoint:

- Official Docker Compose CLI: `config --quiet` and resolved JSON model inspection, using an isolated generated `.env`.
- Official Compose Specification JSON Schema: the complete YAML model validates.
- actionlint: the complete GitHub Actions workflow validates, including its expressions and job dependencies.
- Node.js `--check` and Bash `-n`: both infrastructure scripts parse.
- Environment generation: four independent secrets, a decoded 64-byte JWT key, mode 0600, no secret output and correct operation from a different working directory.
- Existing configuration preservation: a repeated invocation fails without changing existing bytes.
- Malformed template rejection: a duplicated secret assignment fails before any `.env` is written.
- Network and volume inspection: no PostgreSQL host port, an internal database network, separated application/migration identities, persistent data volumes and read-only application root filesystems.
- Required secret validation: an unchanged `.env.example` causes Compose to fail rather than starting with blank passwords.
- Repository integrity: all 17 stage-1 files are present, all 222 target paths are unique, line endings are LF, and generated secrets are absent from source and deliverables.

No Docker daemon was available for starting containers in this checkpoint environment. No Java or Next.js source build, database bootstrap execution or full-stack runtime test is claimed. Configuration validation does not establish that future application code compiles or that migrations have run; those checks belong to the corresponding implementation stages and Docker-capable CI runs.
