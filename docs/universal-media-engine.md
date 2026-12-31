# HELIX Universal Media Engine

## Scope
Private Cloudflare R2 object storage for Home Chat attachments. The browser uploads directly to R2 using short-lived, per-part presigned URLs. The HELIX API authenticates Firebase ID tokens, creates and completes multipart uploads, and stores owner-scoped metadata in the existing named Cloud Firestore database.

## Required Render environment variables
Set these on the HELIX API service (never in Vite/client variables):
- `R2_ACCOUNT_ID`: Cloudflare account ID.
- `R2_ACCESS_KEY_ID`: R2 API token access key ID.
- `R2_SECRET_ACCESS_KEY`: R2 API token secret.
- `R2_BUCKET_NAME`: private R2 bucket name.
- `FIRESTORE_DATABASE_ID`: optional; defaults to the existing HELIX named Firestore database ID.

Create an R2 API token scoped to Object Read & Write for only the HELIX bucket. Do not use an account-wide token.

## Bucket CORS
Configure the R2 bucket CORS policy with the exact production and preview frontend origins used by HELIX. Replace origins; do not use a wildcard in production:
```json
[
  {
    "AllowedOrigins": ["https://YOUR-HELIX-DOMAIN", "http://localhost:5173"],
    "AllowedMethods": ["PUT", "GET", "HEAD"],
    "AllowedHeaders": ["*"],
    "ExposeHeaders": ["ETag"],
    "MaxAgeSeconds": 3600
  }
]
```
The `ETag` response header must be exposed for multipart completion. CORS does not replace authentication; all upload initiation, completion, download URL and delete operations require a valid Firebase ID token.

## Upload behaviour
- Maximum file size: 1 GiB (1,073,741,824 bytes).
- Multipart chunk size: 10 MiB.
- Browser concurrency: four parts at a time.
- Presigned upload-part URL lifetime: 60 minutes.
- Signed download URL lifetime: 15 minutes.
- R2 objects are private; no public bucket URL is stored or exposed.
- Metadata is stored at `users/{uid}/mediaAttachments/{attachmentId}`.
- Object keys are owner-prefixed: `users/{uid}/attachments/{attachmentId}/{safeFileName}`.

## Deployment and billing
The code branch does not provision an R2 bucket, create credentials, set Render environment variables, configure bucket CORS, or deploy anything. Complete those steps in Cloudflare and Render after reviewing the branch. R2 usage beyond the free allowance is billable; 1 GiB uploads are supported but are not free storage at scale.

## Current functional boundary
Home Chat uploads, persists attachment references with conversation messages, and renders image/video/audio/document attachments using short-lived authenticated download URLs. The current chat-model request includes attachment descriptors but does not yet send file contents to the model. Vision, OCR, video frame extraction, document parsing and audio transcription are separate multimodal-processing integrations.
