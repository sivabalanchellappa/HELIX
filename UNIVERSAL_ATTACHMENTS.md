# HELIX Universal Attachments

## Storage architecture
- Firebase Authentication remains the identity provider. The Render API verifies each Firebase ID token and scopes every attachment operation to that UID.
- Cloud Firestore remains responsible for chat history and chat documents; attachment binary bytes are not stored in Firestore.
- MongoDB Atlas stores attachment metadata and GridFS stores files at or below `ATTACHMENT_GRIDFS_THRESHOLD_BYTES` (default 10 MiB).
- Larger files are uploaded directly to a private Backblaze B2 bucket using a short-lived presigned S3-compatible URL. The browser never receives B2 application credentials.
- Profile photos and other unrelated Firebase Storage features remain unchanged.

## Supported file types
Images: PNG, JPG, JPEG, WebP, GIF  
Videos: MP4, MOV, WebM  
Documents: PDF, DOCX, TXT, CSV  
Code: JS, TS, Python, Java  
Audio: MP3, WAV, M4A  
Archives (also accepted): ZIP, TAR, GZ

The shared policy currently limits each file to 1,000,000,000 bytes and each message to 10 attachments. Server-side maximum is configurable with `ATTACHMENT_MAX_BYTES`; keep it aligned with the client policy until larger-file support is explicitly tested.

## Render backend environment
Set these on the HELIX Render web service (never in VITE_ variables or Git):
- `MONGODB_URI`: Atlas application-user connection string for the `helix_media` database.
- `MONGODB_DATABASE=helix_media`
- `MONGODB_GRIDFS_BUCKET=attachments`
- `ATTACHMENT_GRIDFS_THRESHOLD_BYTES=10485760` (10 MiB default; server clamps this to 1–50 MiB).
- `ATTACHMENT_MAX_BYTES=1000000000`
- `B2_ENDPOINT`: exact S3 endpoint shown by the B2 bucket details.
- `B2_REGION`: exact region token in that endpoint (for example, `us-west-004`; use your bucket's actual region).
- `B2_BUCKET_NAME`: exact private B2 bucket name.
- `B2_KEY_ID`: bucket-scoped B2 application key ID.
- `B2_APPLICATION_KEY`: matching B2 application key secret.

Do not commit real connection strings or B2 credentials. Use an Atlas database user restricted to the `helix_media` database and a B2 application key restricted to the HELIX bucket with read/write access.

## B2 bucket CORS
Allow the exact deployed web origins (including the Vercel production and preview origins you intend to support) to send `PUT`, `GET` and `HEAD` requests and the `Content-Type` header. Expose `ETag` only if the client later needs it. Do not make the bucket public. Keep the CORS origin list narrow.

## API flow
1. Authenticated client calls `POST /api/attachments/initiate` with name, content type and size.
2. Small files are streamed to the authenticated `PUT /api/attachments/:id/content` endpoint and stored in GridFS.
3. Large files are PUT directly to the private B2 bucket with a 15-minute presigned URL, then the client calls `POST /api/attachments/:id/complete`.
4. Metadata is returned only to the owner. Downloads and deletion require a fresh Firebase ID token and an owner match.

## Security and operational notes
- Do not log tokens, connection strings, presigned URLs or B2 keys.
- Atlas Network Access must allow the Render service's outbound IP ranges. Avoid a permanent `0.0.0.0/0` Atlas rule.
- Keep B2 private; a presigned URL is short-lived and should be treated as a bearer credential.
- The API validates file extension, declared size, authenticated owner and upload completion. Production hardening should add server-side magic-byte inspection, malware scanning, per-user quotas, abandoned-upload cleanup and checksum verification before accepting executable/archive files at scale.
- GridFS uses the configured Atlas cluster storage quota; it is not unlimited. Monitor Atlas storage and B2 usage/costs.
- This implementation covers upload, metadata, download and delete. It does not automatically extract document text, transcribe audio, inspect video frames or make every model multimodally understand attachments; those are separate processing pipelines.
- Native Android now uploads through the authenticated Render API and uses the same Atlas/B2 routing. Native inline previews and an authenticated in-app download flow remain follow-up work; do not treat those as complete yet.
