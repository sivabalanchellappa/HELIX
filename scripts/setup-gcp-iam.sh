#!/usr/bin/env bash
set -euo pipefail
PROJECT_ID="gen-lang-client-0422625744"
gcloud config set project "$PROJECT_ID"
gcloud services enable run.googleapis.com cloudbuild.googleapis.com artifactregistry.googleapis.com aiplatform.googleapis.com secretmanager.googleapis.com identitytoolkit.googleapis.com firestore.googleapis.com
gcloud iam service-accounts create hitler-ai-runtime --display-name="HELIX Cloud Run runtime" || true
gcloud projects add-iam-policy-binding "$PROJECT_ID" --member="serviceAccount:hitler-ai-runtime@$PROJECT_ID.iam.gserviceaccount.com" --role="roles/aiplatform.user"
gcloud projects add-iam-policy-binding "$PROJECT_ID" --member="serviceAccount:hitler-ai-runtime@$PROJECT_ID.iam.gserviceaccount.com" --role="roles/datastore.user"
