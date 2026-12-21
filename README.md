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

