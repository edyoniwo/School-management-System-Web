# CampusCore

CampusCore is a campus user-management and student-services application with administrator, teacher, and student portals.

## Architecture

- **Frontend:** React, TypeScript, Vite, and Tailwind CSS in `frontend/`
- **Spring API:** Java 21 / Spring Boot with PostgreSQL and Flyway in `backend-springboot/`
- **FastAPI:** Python 3.12 / FastAPI with SQLAlchemy and PostgreSQL in `backend-fastapi/`
- **Deployment:** Google Cloud Run with Cloud SQL for PostgreSQL

The UI can use either API. Both backends expose matching authentication, directory, billing, LMS, and messaging routes.

## Features

- Role-based student, teacher, and administrator accounts; teacher applications require administrator approval.
- Administrator-managed admissions leads and student billing ledger.
- Billing records invoices, payments, scholarships, discounts, and adjustments. It is a ledger only; payment methods are not charged.
- LMS course links for Canvas, Moodle, Schoology, Google Classroom, and other providers.
- LMS grade sync through normalized CSV exports. Administrators upload grades; students can view their own synced grades. Re-imports update a record using its provider and external grade ID.
- Administrator-to-user in-app messages with inbox and read status.
- Optional email and SMS delivery through provider-neutral HTTPS webhooks. Delivery remains `UNCONFIGURED` until webhook URLs and bearer-token secrets are supplied.
- Installable PWA with offline app shell and cached successful `GET /api/v1/` responses, isolated by a hash of the bearer token and cleared on sign-out.

### LMS grade CSV

Select the provider in the administrator LMS page and upload a CSV with these exact headers:

```text
externalGradeId,studentNumber,courseName,courseCode,assignmentName,score,maxScore,gradedAt
```

`externalGradeId` must be stable and unique within that provider. `score` must be between zero and `maxScore`. `gradedAt` must be an ISO 8601 timestamp that includes a timezone, such as `2026-12-22T14:30:00Z`. Batches are limited to 1,000 records.

This is export-based grade sync; scheduled provider API integrations are not configured.

### Email and SMS webhooks

Configure these values in Cloud Run environment variables or Secret Manager. Do not commit tokens:

- `EMAIL_DELIVERY_WEBHOOK_URL` (HTTPS)
- `EMAIL_DELIVERY_WEBHOOK_TOKEN`
- `SMS_DELIVERY_WEBHOOK_URL` (HTTPS)
- `SMS_DELIVERY_WEBHOOK_TOKEN`

The email webhook receives JSON `{ "to", "subject", "body" }`; the SMS webhook receives `{ "to", "body" }`. Both use `Authorization: Bearer <token>`. A successful 2xx response marks the delivery as sent. SMS requests require an E.164 phone number and administrator confirmation of recipient consent. Failed or unconfigured delivery is reported separately from the in-app message.

### Offline data and privacy

The PWA uses network-first behavior for API reads and falls back to the signed-in user's cached responses when offline. Cached API responses are stored in browser Cache Storage and are **not encrypted at rest**. Signing out clears that user's API cache. Avoid shared or public devices; browser storage can be evicted, and offline writes are not queued or synchronized.

## API routes

- `GET /` — service health
- `POST /api/v1/auth/login`, `POST /api/v1/auth/register` — authentication and student registration
- `GET /api/v1/users/me` — current account
- `GET /api/v1/lms/courses` — active course links for portal users
- `POST /api/v1/lms/courses` — administrator course-link creation
- `POST /api/v1/lms/grades/sync` — administrator grade import/upsert
- `GET /api/v1/lms/grades` — grades for the authenticated student
- `GET /api/v1/messages/inbox`, `PATCH /api/v1/messages/{id}/read` — recipient inbox
- `POST /api/v1/messages` — administrator message creation and optional webhook delivery
- `/api/v1/billing/...` — administrator-only billing ledger

Protected routes require a bearer token. Grade imports and billing writes are administrator-only; student grade reads are scoped to the signed-in student.

## Development

Build the frontend:

```powershell
cd frontend
npm ci
npm run build
```

FastAPI dependencies are listed in `backend-fastapi/requirement.txt`. Spring dependencies and the Java version are defined in `backend-springboot/pom.xml`. Both APIs require PostgreSQL and their configured database/JWT settings.

## Deployment

`deploy-gcp.sh` deploys one selected API backend:

```text
GCP_PROJECT_ID=<project-id> ./deploy-gcp.sh [fastapi|springboot]
```

The UI is a separate Cloud Run service. Preserve its `SPRING_API_URL` and `FASTAPI_API_URL` configuration when deploying it. The deployment script uses Secret Manager for database, JWT, and administrator-bootstrap secrets. Never place secret values in this file or source control.
