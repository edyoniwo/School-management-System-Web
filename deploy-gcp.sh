#!/usr/bin/env bash
# CampusCore Cloud SQL + Cloud Run Deployment Script
# Engineered by EDWARD TSEMI YONIWO
set -euo pipefail

PROJECT_ID="${GCP_PROJECT_ID:?Set GCP_PROJECT_ID}"
REGION="${GCP_REGION:-northamerica-northeast1}"
SQL_INSTANCE="campuscore-pg"
DB_NAME="campuscore"
DB_USER="campuscore_app"
BACKEND_CHOICE="${1:-fastapi}"
FRONTEND_ORIGINS="${CAMPUSCORE_FRONTEND_ORIGINS:-${CAMPUSCORE_FRONTEND_ORIGIN:-http://localhost:5173}}"

gcloud config set project "${PROJECT_ID}"
gcloud services enable \
  sqladmin.googleapis.com \
  run.googleapis.com \
  secretmanager.googleapis.com \
  cloudbuild.googleapis.com \
  artifactregistry.googleapis.com

if ! gcloud sql instances describe "${SQL_INSTANCE}" >/dev/null 2>&1; then
  gcloud sql instances create "${SQL_INSTANCE}" \
    --database-version=POSTGRES_16 \
    --tier=db-custom-2-7680 \
    --edition=ENTERPRISE \
    --region="${REGION}" \
    --availability-type=REGIONAL
fi

if ! gcloud sql databases describe "${DB_NAME}" --instance="${SQL_INSTANCE}" >/dev/null 2>&1; then
  gcloud sql databases create "${DB_NAME}" --instance="${SQL_INSTANCE}"
fi

if ! gcloud sql users list --instance="${SQL_INSTANCE}" --filter="name=${DB_USER}" --format="value(name)" | grep -q "^${DB_USER}$"; then
  DB_PASSWORD="$(openssl rand -base64 32 | tr -d '\n')"
  gcloud sql users create "${DB_USER}" \
    --instance="${SQL_INSTANCE}" \
    --password="${DB_PASSWORD}"
else
  DB_PASSWORD="${CAMPUSCORE_DB_PASSWORD:?Set CAMPUSCORE_DB_PASSWORD to the existing Cloud SQL application-user password}"
fi

if ! gcloud secrets describe CAMPUSCORE_DB_PASSWORD >/dev/null 2>&1; then
  printf '%s' "${DB_PASSWORD}" | gcloud secrets create CAMPUSCORE_DB_PASSWORD --data-file=-
else
  printf '%s' "${DB_PASSWORD}" | gcloud secrets versions add CAMPUSCORE_DB_PASSWORD --data-file=-
fi

if ! gcloud secrets describe CAMPUSCORE_JWT_SECRET >/dev/null 2>&1; then
  JWT_SECRET="$(openssl rand -base64 48 | tr -d '\n')"
  printf '%s' "${JWT_SECRET}" | gcloud secrets create CAMPUSCORE_JWT_SECRET --data-file=-
fi

if ! gcloud secrets describe CAMPUSCORE_ADMIN_BOOTSTRAP_TOKEN >/dev/null 2>&1; then
  ADMIN_BOOTSTRAP_TOKEN="$(openssl rand -base64 48 | tr -d '\n')"
  printf '%s' "${ADMIN_BOOTSTRAP_TOKEN}" | gcloud secrets create CAMPUSCORE_ADMIN_BOOTSTRAP_TOKEN --data-file=-
fi

PROJECT_NUMBER="$(gcloud projects describe "${PROJECT_ID}" --format='value(projectNumber)')"
RUN_SERVICE_ACCOUNT="${CAMPUSCORE_RUN_SERVICE_ACCOUNT:-${PROJECT_NUMBER}-compute@developer.gserviceaccount.com}"
gcloud secrets add-iam-policy-binding CAMPUSCORE_ADMIN_BOOTSTRAP_TOKEN \
  --member="serviceAccount:${RUN_SERVICE_ACCOUNT}" \
  --role="roles/secretmanager.secretAccessor" \
  --quiet

CONN_NAME="$(gcloud sql instances describe "${SQL_INSTANCE}" --format='value(connectionName)')"

if [[ "${BACKEND_CHOICE}" == "fastapi" ]]; then
  gcloud run deploy campuscore-users-api-fastapi \
    --source ./backend-fastapi \
    --region "${REGION}" \
    --add-cloudsql-instances "${CONN_NAME}" \
    --set-env-vars "DB_NAME=${DB_NAME},DB_USER=${DB_USER},CLOUD_SQL_CONNECTION_NAME=${CONN_NAME},CORS_ORIGINS=${FRONTEND_ORIGINS}" \
    --set-secrets "DB_PASSWORD=CAMPUSCORE_DB_PASSWORD:latest,JWT_SECRET_KEY=CAMPUSCORE_JWT_SECRET:latest,ADMIN_BOOTSTRAP_TOKEN=CAMPUSCORE_ADMIN_BOOTSTRAP_TOKEN:latest" \
    --allow-unauthenticated
elif [[ "${BACKEND_CHOICE}" == "springboot" ]]; then
  gcloud run deploy campuscore-users-api \
    --source ./backend-springboot \
    --region "${REGION}" \
    --add-cloudsql-instances "${CONN_NAME}" \
    --set-env-vars "DB_USER=${DB_USER},JDBC_URL=jdbc:postgresql:///${DB_NAME}?cloudSqlInstance=${CONN_NAME}&socketFactory=com.google.cloud.sql.postgres.SocketFactory,CORS_ORIGINS=${FRONTEND_ORIGINS}" \
    --set-secrets "DB_PASSWORD=CAMPUSCORE_DB_PASSWORD:latest,JWT_SECRET_KEY=CAMPUSCORE_JWT_SECRET:latest,ADMIN_BOOTSTRAP_TOKEN=CAMPUSCORE_ADMIN_BOOTSTRAP_TOKEN:latest" \
    --allow-unauthenticated
else
  echo "Usage: GCP_PROJECT_ID=<project-id> ./deploy-gcp.sh [fastapi|springboot]" >&2
  exit 1
fi