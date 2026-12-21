# План публикации Relodoc в Git

Это план разбиения **готового финального снимка** на логические коммиты. Он не утверждает, что разработка исторически проходила в эти даты. Не подделывайте даты, результаты CI или авторство. Для воспроизведения точных промежуточных версий используйте сохранённые архивы этапов; финальные файлы не равны их прежним версиям.

Команды ниже рассчитаны на Bash, новый локальный репозиторий в распакованном каталоге relodoc и полный финальный снимок. Весь набор из 223 файлов распределён ровно один раз. Секреты, .env, node_modules, target, .next и загруженные документы не добавляются. GitHub-публикация этими командами не выполняется.

## Подготовка

Выполняйте в каталоге relodoc. Если репозиторий уже существует, не запускайте git init и не переписывайте существующую историю; применяйте только нужные изменения обычными новыми коммитами.

```bash
git init --initial-branch=main
read -r -p 'Your Git author name: ' relodoc_author_name
read -r -p 'Your Git author email: ' relodoc_author_email
git config user.name "$relodoc_author_name"
git config user.email "$relodoc_author_email"
unset relodoc_author_name relodoc_author_email
git status --short
```

Сначала составьте историю локально и отправляйте законченный main после проверок. Этот план — decomposition финального кода, не гарантия функциональной полноты каждого промежуточного коммита: ссылки на ещё не добавленные экраны могут временно отсутствовать. CI-пайплайн может включаться по мере появления модулей. Для гарантированно bisectable истории нужны отдельно проверенные промежуточные реализации, а не только иное распределение git add.

## 1. chore(infra): add secure local stack and CI configuration

Compose изолирует PostgreSQL и приватное хранилище; генератор создаёт секреты. CI описан заранее и обнаруживает присутствующие приложения.

Файлов: 10.

```bash
git add -- \
  .editorconfig \
  .env.example \
  .gitattributes \
  .gitignore \
  .github/workflows/ci.yml \
  docker-compose.yml \
  docker/postgres/01-init-roles.sh \
  scripts/init-env.mjs \
  frontend/Dockerfile \
  frontend/.dockerignore
git diff --cached --stat
git diff --cached --check
git commit -m 'chore(infra): add secure local stack and CI configuration'
```

## 2. feat(api): implement relocation workflows with regression coverage

Auth, RBAC, snapshot-кейсы, storage, уведомления и их постоянные backend-тесты добавляются вместе: финальный pom требует непустые test suites.

Файлов: 111.

```bash
git add -- \
  backend/Dockerfile \
  backend/.dockerignore \
  backend/pom.xml \
  backend/src/main/resources/application.yml \
  backend/src/main/resources/db/migration/V1__create_relodoc_schema.sql \
  backend/src/main/resources/db/migration/V2__seed_demo_templates.sql \
  backend/src/main/java/com/relodoc/RelodocApplication.java \
  backend/src/main/java/com/relodoc/common/config/TimeConfig.java \
  backend/src/main/java/com/relodoc/common/persistence/AuditableEntity.java \
  backend/src/main/java/com/relodoc/common/exception/ErrorCode.java \
  backend/src/main/java/com/relodoc/common/exception/ApplicationException.java \
  backend/src/main/java/com/relodoc/common/web/ProblemResponseWriter.java \
  backend/src/main/java/com/relodoc/security/SecurityConfig.java \
  backend/src/main/java/com/relodoc/security/JwtProperties.java \
  backend/src/main/java/com/relodoc/security/CorsProperties.java \
  backend/src/main/java/com/relodoc/security/JwtService.java \
  backend/src/main/java/com/relodoc/security/JwtAuthenticationFilter.java \
  backend/src/main/java/com/relodoc/security/RelodocPrincipal.java \
  backend/src/main/java/com/relodoc/security/CurrentUser.java \
  backend/src/main/java/com/relodoc/security/RestAuthenticationEntryPoint.java \
  backend/src/main/java/com/relodoc/security/RestAccessDeniedHandler.java \
  backend/src/main/java/com/relodoc/user/User.java \
  backend/src/main/java/com/relodoc/user/UserRole.java \
  backend/src/main/java/com/relodoc/user/UserRepository.java \
  backend/src/main/java/com/relodoc/auth/AuthController.java \
  backend/src/main/java/com/relodoc/auth/AuthService.java \
  backend/src/main/java/com/relodoc/auth/RefreshTokenService.java \
  backend/src/main/java/com/relodoc/auth/RefreshToken.java \
  backend/src/main/java/com/relodoc/auth/RefreshTokenRepository.java \
  backend/src/main/java/com/relodoc/auth/AdminBootstrap.java \
  backend/src/main/java/com/relodoc/auth/BootstrapAdminProperties.java \
  backend/src/main/java/com/relodoc/auth/dto/RegisterRequest.java \
  backend/src/main/java/com/relodoc/auth/dto/LoginRequest.java \
  backend/src/main/java/com/relodoc/auth/dto/RefreshRequest.java \
  backend/src/main/java/com/relodoc/auth/dto/TokenResponse.java \
  backend/src/main/java/com/relodoc/auth/dto/CurrentUserResponse.java \
  backend/src/main/java/com/relodoc/template/RequirementTemplate.java \
  backend/src/main/java/com/relodoc/template/TemplateItem.java \
  backend/src/main/java/com/relodoc/template/RequirementTemplateRepository.java \
  backend/src/main/java/com/relodoc/template/TemplateItemRepository.java \
  backend/src/main/java/com/relodoc/cases/RelocationCase.java \
  backend/src/main/java/com/relodoc/cases/CaseStatus.java \
  backend/src/main/java/com/relodoc/cases/RelocationCaseRepository.java \
  backend/src/main/java/com/relodoc/checklist/ChecklistItem.java \
  backend/src/main/java/com/relodoc/checklist/ChecklistItemRepository.java \
  backend/src/main/java/com/relodoc/document/Document.java \
  backend/src/main/java/com/relodoc/document/DocumentStatus.java \
  backend/src/main/java/com/relodoc/document/DocumentRepository.java \
  backend/src/main/java/com/relodoc/document/DocumentReview.java \
  backend/src/main/java/com/relodoc/document/ReviewDecision.java \
  backend/src/main/java/com/relodoc/document/DocumentReviewRepository.java \
  backend/src/main/java/com/relodoc/storage/StorageDeletionTask.java \
  backend/src/main/java/com/relodoc/storage/StorageDeletionTaskRepository.java \
  backend/src/main/java/com/relodoc/notification/Notification.java \
  backend/src/main/java/com/relodoc/notification/NotificationKind.java \
  backend/src/main/java/com/relodoc/notification/NotificationRepository.java \
  backend/src/main/java/com/relodoc/common/config/OpenApiConfig.java \
  backend/src/main/java/com/relodoc/common/config/SchedulingConfig.java \
  backend/src/main/java/com/relodoc/common/dto/PageResponse.java \
  backend/src/main/java/com/relodoc/common/dto/FieldViolation.java \
  backend/src/main/java/com/relodoc/common/exception/GlobalExceptionHandler.java \
  backend/src/main/java/com/relodoc/template/TemplateService.java \
  backend/src/main/java/com/relodoc/template/TemplateController.java \
  backend/src/main/java/com/relodoc/template/AdminTemplateController.java \
  backend/src/main/java/com/relodoc/template/TemplateDtos.java \
  backend/src/main/java/com/relodoc/template/TemplateMapper.java \
  backend/src/main/java/com/relodoc/cases/RelocationCaseService.java \
  backend/src/main/java/com/relodoc/cases/RelocationCaseController.java \
  backend/src/main/java/com/relodoc/cases/CaseDtos.java \
  backend/src/main/java/com/relodoc/cases/CaseMapper.java \
  backend/src/main/java/com/relodoc/checklist/ChecklistService.java \
  backend/src/main/java/com/relodoc/checklist/ChecklistController.java \
  backend/src/main/java/com/relodoc/checklist/ChecklistDtos.java \
  backend/src/main/java/com/relodoc/document/DocumentService.java \
  backend/src/main/java/com/relodoc/document/DocumentController.java \
  backend/src/main/java/com/relodoc/document/AdminDocumentController.java \
  backend/src/main/java/com/relodoc/document/DocumentDtos.java \
  backend/src/main/java/com/relodoc/document/DocumentMapper.java \
  backend/src/main/java/com/relodoc/storage/StorageService.java \
  backend/src/main/java/com/relodoc/storage/LocalStorageService.java \
  backend/src/main/java/com/relodoc/storage/StoredFile.java \
  backend/src/main/java/com/relodoc/storage/StorageProperties.java \
  backend/src/main/java/com/relodoc/storage/FileValidationService.java \
  backend/src/main/java/com/relodoc/storage/StorageDeletionService.java \
  backend/src/main/java/com/relodoc/storage/StorageCleanupJob.java \
  backend/src/main/java/com/relodoc/storage/StorageReconciliationJob.java \
  backend/src/main/java/com/relodoc/dashboard/DashboardController.java \
  backend/src/main/java/com/relodoc/dashboard/DashboardService.java \
  backend/src/main/java/com/relodoc/dashboard/DashboardDtos.java \
  backend/src/main/java/com/relodoc/notification/NotificationService.java \
  backend/src/main/java/com/relodoc/notification/NotificationController.java \
  backend/src/main/java/com/relodoc/notification/NotificationDtos.java \
  backend/src/main/java/com/relodoc/notification/DocumentExpiryJob.java \
  backend/src/main/resources/db/migration/V3__add_document_status_notifications.sql \
  backend/src/test/resources/application-test.yml \
  backend/src/test/java/com/relodoc/support/IntegrationTestSupport.java \
  backend/src/test/java/com/relodoc/auth/AuthServiceTest.java \
  backend/src/test/java/com/relodoc/auth/AuthControllerIT.java \
  backend/src/test/java/com/relodoc/auth/RefreshTokenRotationIT.java \
  backend/src/test/java/com/relodoc/security/AccessControlIT.java \
  backend/src/test/java/com/relodoc/template/TemplateServiceTest.java \
  backend/src/test/java/com/relodoc/template/TemplateControllerIT.java \
  backend/src/test/java/com/relodoc/cases/RelocationCaseServiceTest.java \
  backend/src/test/java/com/relodoc/cases/RelocationCaseControllerIT.java \
  backend/src/test/java/com/relodoc/document/DocumentServiceTest.java \
  backend/src/test/java/com/relodoc/document/DocumentControllerIT.java \
  backend/src/test/java/com/relodoc/storage/FileValidationServiceTest.java \
  backend/src/test/java/com/relodoc/storage/LocalStorageServiceTest.java \
  backend/src/test/java/com/relodoc/storage/StorageCleanupJobTest.java \
  backend/src/test/java/com/relodoc/notification/NotificationServiceTest.java \
  backend/src/test/java/com/relodoc/dashboard/DashboardServiceTest.java
git diff --cached --stat
git diff --cached --check
git commit -m 'feat(api): implement relocation workflows with regression coverage'
```

## 3. feat(web): add BFF, session handling and public account flows

Typed DTO, API-клиент, BFF, cookie/CSRF, базовые UI-примитивы и настоящие login/register составляют общий фундамент. Toast-провайдеру уже доступны его UI-зависимости.

Файлов: 62.

```bash
git add -- \
  frontend/public/logo.svg \
  frontend/package.json \
  frontend/package-lock.json \
  frontend/next-env.d.ts \
  frontend/next.config.ts \
  frontend/tsconfig.json \
  frontend/eslint.config.mjs \
  frontend/postcss.config.mjs \
  frontend/src/proxy.ts \
  frontend/src/app/layout.tsx \
  frontend/src/app/globals.css \
  frontend/src/app/page.tsx \
  frontend/src/app/api/health/route.ts \
  frontend/src/app/api/auth/login/route.ts \
  frontend/src/app/api/auth/register/route.ts \
  frontend/src/app/api/auth/refresh/route.ts \
  frontend/src/app/api/auth/logout/route.ts \
  frontend/src/app/api/auth/session/route.ts \
  'frontend/src/app/api/backend/[...path]/route.ts' \
  frontend/src/components/providers/AppProviders.tsx \
  frontend/src/components/auth/AuthProvider.tsx \
  frontend/src/lib/api/http-client.ts \
  frontend/src/lib/api/api-error.ts \
  frontend/src/lib/api/query-keys.ts \
  frontend/src/lib/server/backend-client.ts \
  frontend/src/lib/server/cookies.ts \
  frontend/src/lib/server/csrf.ts \
  frontend/src/lib/server/session.ts \
  frontend/src/lib/server/env.ts \
  frontend/src/lib/format.ts \
  frontend/src/lib/validators.ts \
  frontend/src/types/api.ts \
  frontend/src/types/auth.ts \
  frontend/src/types/relocation.ts \
  frontend/src/types/document.ts \
  frontend/src/types/template.ts \
  frontend/src/types/dashboard.ts \
  frontend/src/types/notification.ts \
  frontend/src/hooks/useAuth.ts \
  frontend/src/hooks/useCases.ts \
  frontend/src/hooks/useDocuments.ts \
  frontend/src/hooks/useTemplates.ts \
  frontend/src/hooks/useDashboard.ts \
  frontend/src/hooks/useNotifications.ts \
  'frontend/src/app/(auth)/layout.tsx' \
  'frontend/src/app/(auth)/login/page.tsx' \
  'frontend/src/app/(auth)/register/page.tsx' \
  frontend/src/components/ui/Button.tsx \
  frontend/src/components/ui/Input.tsx \
  frontend/src/components/ui/Textarea.tsx \
  frontend/src/components/ui/Select.tsx \
  frontend/src/components/ui/Badge.tsx \
  frontend/src/components/ui/Card.tsx \
  frontend/src/components/ui/Dialog.tsx \
  frontend/src/components/ui/Progress.tsx \
  frontend/src/components/ui/Skeleton.tsx \
  frontend/src/components/ui/Alert.tsx \
  frontend/src/components/ui/EmptyState.tsx \
  frontend/src/components/auth/AuthForm.tsx \
  frontend/src/app/loading.tsx \
  frontend/src/app/error.tsx \
  frontend/src/app/not-found.tsx
git diff --cached --stat
git diff --cached --check
git commit -m 'feat(web): add BFF, session handling and public account flows'
```

## 4. feat(workspace): add cases, document library and notification UI

Кабинет, dashboard, кейсы, чек-листы, файлы и уведомления образуют пользовательский сценарий. Ссылки ADMIN получат экраны следующим коммитом.

Файлов: 23.

```bash
git add -- \
  'frontend/src/app/(workspace)/layout.tsx' \
  'frontend/src/app/(workspace)/dashboard/page.tsx' \
  'frontend/src/app/(workspace)/cases/page.tsx' \
  'frontend/src/app/(workspace)/cases/new/page.tsx' \
  'frontend/src/app/(workspace)/cases/[caseId]/page.tsx' \
  'frontend/src/app/(workspace)/documents/page.tsx' \
  'frontend/src/app/(workspace)/notifications/page.tsx' \
  frontend/src/components/layout/AppShell.tsx \
  frontend/src/components/layout/Sidebar.tsx \
  frontend/src/components/layout/Header.tsx \
  frontend/src/components/layout/MobileNavigation.tsx \
  frontend/src/components/cases/CaseCard.tsx \
  frontend/src/components/cases/CaseForm.tsx \
  frontend/src/components/cases/CaseHeader.tsx \
  frontend/src/components/checklist/ChecklistItemCard.tsx \
  frontend/src/components/checklist/ChecklistList.tsx \
  frontend/src/components/documents/DocumentUpload.tsx \
  frontend/src/components/documents/DocumentCard.tsx \
  frontend/src/components/documents/DocumentPreview.tsx \
  frontend/src/components/documents/ReviewStatusBadge.tsx \
  frontend/src/components/dashboard/ReadinessCard.tsx \
  frontend/src/components/dashboard/ExpiryAlerts.tsx \
  frontend/src/components/notifications/NotificationList.tsx
git diff --cached --stat
git diff --cached --check
git commit -m 'feat(workspace): add cases, document library and notification UI'
```

## 5. feat(expert): add requirement editing and document review screens

Шаблоны и review queue используют уже добавленные DTO, BFF и UI-примитивы.

Файлов: 7.

```bash
git add -- \
  'frontend/src/app/(workspace)/admin/reviews/page.tsx' \
  'frontend/src/app/(workspace)/admin/templates/page.tsx' \
  'frontend/src/app/(workspace)/admin/templates/new/page.tsx' \
  'frontend/src/app/(workspace)/admin/templates/[templateId]/page.tsx' \
  frontend/src/components/admin/ReviewQueue.tsx \
  frontend/src/components/admin/ReviewForm.tsx \
  frontend/src/components/admin/TemplateEditor.tsx
git diff --cached --stat
git diff --cached --check
git commit -m 'feat(expert): add requirement editing and document review screens'
```

## 6. docs: document architecture, setup and product workflows

README, архитектура, схема БД, манифест, этот план и три UI-скриншота описывают завершённый продукт.

Файлов: 10.

```bash
git add -- \
  docs/architecture.md \
  docs/database.md \
  docs/repository-plan.json \
  docs/repository-tree.txt \
  docs/stage-1.md \
  README.md \
  docs/commit-plan.md \
  docs/images/dashboard.png \
  docs/images/case.png \
  docs/images/expert-review.png
git diff --cached --stat
git diff --cached --check
git commit -m 'docs: document architecture, setup and product workflows'
```

## Итоговая проверка

```bash
git status --short
git ls-files | wc -l
git log --oneline --reverse
git ls-files --error-unmatch .env.example
```

Ожидается 223 tracked files и отсутствие незакоммиченных исходников. Сгенерированный .env должен оставаться ignored; проверьте это после запуска init-env:

```bash
git check-ignore .env
```

Из backend выполните mvn verify с работающим Docker либо явно заданной отдельной PostgreSQL test-базой. Из frontend выполните npm ci, npm run lint, npm run typecheck и npm run build. Команды и условия приведены в README. Затем создайте пустой GitHub-репозиторий без автоматически сгенерированных файлов, свяжите его через указанный GitHub URL и отправьте main. URL репозитория не известен заранее, поэтому здесь нет вымышленного remote или команды push на чужой адрес.

Команды git add / git commit были проверены на отдельной временной копии финального снимка. Такая проверка не создаёт историю в вашем исходном каталоге и не публикует проект.


## Stage 8 follow-up commit

After the preceding seven stages have been committed, stage the cumulative Stage 8 changes. Inspect the index before committing; the generated private `.env`, storage and build outputs must remain ignored.

```bash
git add backend/src/main backend/src/test frontend/src .env.example docker-compose.yml README.md docs
git diff --cached --stat
git commit -m "feat: add relocation knowledge, isolated demos and public origin support"
```

This records the actual extension as a follow-up commit. Use current commit timestamps and describe the delivered work accurately.


## Stage 9 follow-up

```bash
git add backend/src frontend/src frontend/scripts frontend/package.json .github/workflows/ci.yml README.md docs
git diff --cached --stat
git commit -m "feat: add smart intake, phased checklists and Russian-English UI"
```

Keep applied V1–V4 unchanged. V5 is the additive migration for this actual follow-up; do not rewrite previous commits to present generated timestamps as historical work.


## Stage 10 follow-up

Apply this as a real new commit after Stage 9. The original 223-file grouping above describes the historical base; use the current repository manifest for the complete delivered file count. Do not rewrite old migrations or commit timestamps.

```bash
git add -- backend/pom.xml backend/src frontend/src frontend/scripts frontend/package.json .github/workflows/ci.yml README.md docs
git diff --cached --stat
git diff --cached --check
git commit -m "feat: add filing freshness, case exports, financial planning and upload revisions"
```

This path set includes V6, the embedded font and its license, regression tests, UI translations and the fictional PDF examples. Keep `.env`, storage and build outputs ignored. Run `mvn verify` from backend, and `npm run test:i18n`, `npm run test:finance`, `npm run lint`, `npm run typecheck`, `npm run build` from frontend before publishing.


## Stage 11 follow-up

This is a new extension commit after accepted Stage 10, with V7 explicitly approved because V6 is already applied. Do not edit V1–V6, old Auth/BFF/storage code or the existing test files.

```bash
git add -- backend/src/main/java/com/relodoc/workspace backend/src/main/java/com/relodoc/cases/RelocationCase.java backend/src/main/java/com/relodoc/checklist/ChecklistItem.java backend/src/main/java/com/relodoc/auth/DemoService.java backend/src/main/resources/db/migration/V7__family_legalization_sharing_and_timeline.sql backend/src/test/java/com/relodoc/workspace frontend/src/components/workspace frontend/src/hooks/useCaseWorkspace.ts frontend/src/types/workspace.ts frontend/src/app/shared frontend/src/app/api/shared frontend/src/lib/i18n/messages.json frontend/src/components/checklist/ChecklistItemCard.tsx 'frontend/src/app/(workspace)/cases/[caseId]/page.tsx' frontend/next.config.ts README.md docs
git diff --cached --stat
git diff --cached --check
git commit -m "feat: add family cases, legalisation tracking, guest links and travel timeline"
```

Run the full backend verify and frontend finance/i18n/lint/typecheck/build checks before publishing. See the Stage 10 protected-file SHA manifest and Stage 11 report for byte-preservation evidence. Do not fabricate previous commit dates or rewrite an existing history.


## Stage 12 follow-up

Apply as a new extension commit, with the approved V8 and all previous migrations/tests preserved. Auth, cookie/CSRF/JWT, private/guest BFF gateways and LocalStorageService source files stay unchanged.

```bash
git add -- .env.example docker-compose.yml backend/Dockerfile backend/src/main backend/src/test/java/com/relodoc/preparation frontend/src frontend/public README.md docs
git diff --cached --stat
git diff --cached --check
git commit -m "feat: add self-service readiness, document pre-checks and installable PWA"
```

Do not add `.env`, storage, node_modules, target, .next or provider credentials. Keep real commit timestamps. Run the full verify/finance/i18n/lint/typecheck/build suite before publishing.

## Stage 13 — incremental Telegram channel

Keep these as honest logical commits of the actual changes; do not fabricate historical timestamps. Existing authentication, private gateway and storage files are deliberately absent from the add commands.

```bash
git add backend/src/main/resources/db/migration/V9__telegram_accounts_bot_and_deliveries.sql backend/src/main/java/com/relodoc/telegram backend/src/main/java/com/relodoc/auth/TelegramAuthController.java backend/src/test/java/com/relodoc/telegram
git commit -m "feat(telegram): add verified login, confirmed imports and opt-in bot alerts"
git add frontend/src/lib/server/telegram.ts frontend/src/lib/telegram frontend/src/app/api/auth/telegram frontend/src/app/telegram frontend/src/components/telegram frontend/src/app/layout.tsx frontend/next.config.ts frontend/src/components/finance/FinanceCalculator.tsx frontend/src/lib/i18n/messages.json
git commit -m "feat(miniapp): add conditional SDK, native navigation and bilingual entry"
git add .env.example docker-compose.yml scripts/setup-telegram.mjs frontend/public/telegram docs/images/tg-welcome-banner.png docs/images/tg-avatar.png docs/telegram-bot-setup.md docs/stage-13.md README.md docs/architecture.md docs/database.md docs/commit-plan.md docs/repository-plan.json docs/repository-tree.txt docs/stage-12-protected-sha256.json
git commit -m "docs(telegram): ship BotFather assets, setup guide and verified release manifest"
```
