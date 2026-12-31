import { randomUUID } from 'node:crypto';
import { getApps } from 'firebase-admin/app';
import { getFirestore } from 'firebase-admin/firestore';
import {
  S3Client,
  CreateMultipartUploadCommand,
  UploadPartCommand,
  CompleteMultipartUploadCommand,
  AbortMultipartUploadCommand,
  HeadObjectCommand,
  GetObjectCommand,
  DeleteObjectCommand
} from '@aws-sdk/client-s3';
import { getSignedUrl } from '@aws-sdk/s3-request-presigner';

export const MAX_MEDIA_FILE_SIZE = 1024 * 1024 * 1024;
export const MEDIA_PART_SIZE = 10 * 1024 * 1024;
const DOWNLOAD_URL_TTL_SECONDS = 15 * 60;
const UPLOAD_URL_TTL_SECONDS = 60 * 60;
const DEFAULT_FIRESTORE_DATABASE_ID = 'ai-studio-android-hitlerai-d5ec51c2-7788-41d2-b4d7-7d248c648e62';

let s3Client;
function getR2Config() {
  const { R2_ACCOUNT_ID, R2_ACCESS_KEY_ID, R2_SECRET_ACCESS_KEY, R2_BUCKET_NAME } = process.env;
  const missing = ['R2_ACCOUNT_ID', 'R2_ACCESS_KEY_ID', 'R2_SECRET_ACCESS_KEY', 'R2_BUCKET_NAME'].filter(key => !process.env[key]);
  if (missing.length) {
    const error = new Error(`Cloudflare R2 is not configured. Missing: ${missing.join(', ')}.`);
    error.status = 503;
    throw error;
  }
  return { accountId: R2_ACCOUNT_ID, accessKeyId: R2_ACCESS_KEY_ID, secretAccessKey: R2_SECRET_ACCESS_KEY, bucket: R2_BUCKET_NAME };
}

function getR2Client() {
  if (s3Client) return s3Client;
  const config = getR2Config();
  s3Client = new S3Client({
    region: 'auto',
    endpoint: `https://${config.accountId}.r2.cloudflarestorage.com`,
    credentials: { accessKeyId: config.accessKeyId, secretAccessKey: config.secretAccessKey },
    forcePathStyle: true
  });
  return s3Client;
}

function getBucket() {
  return getR2Config().bucket;
}

function getMediaCollection(uid) {
  const app = getApps()[0];
  if (!app) {
    const error = new Error('Firebase Admin is not initialized.');
    error.status = 503;
    throw error;
  }
  const databaseId = process.env.FIRESTORE_DATABASE_ID || DEFAULT_FIRESTORE_DATABASE_ID;
  return getFirestore(app, databaseId).collection('users').doc(uid).collection('mediaAttachments');
}

function safeFileName(value) {
  const name = String(value || 'attachment').normalize('NFKC').split(/[\\/]/).pop();
  return name.replace(/[\u0000-\u001f\u007f]/g, '').replace(/[^\p{L}\p{N}._() -]/gu, '_').slice(0, 180) || 'attachment';
}

export function validateMediaUpload({ fileName, contentType, size } = {}) {
  if (typeof fileName !== 'string' || !fileName.trim()) {
    const error = new Error('A file name is required.');
    error.status = 400;
    throw error;
  }
  if (!Number.isSafeInteger(size) || size < 1 || size > MAX_MEDIA_FILE_SIZE) {
    const error = new Error('Files must be larger than 0 bytes and no larger than 1 GB.');
    error.status = 413;
    throw error;
  }
  const candidateType = typeof contentType === 'string' ? contentType.trim().toLowerCase() : '';
  const type = /^[a-z0-9.+-]+\/[a-z0-9.+-]+$/.test(candidateType) && candidateType.length <= 255 ? candidateType : 'application/octet-stream';
  return { fileName: safeFileName(fileName), contentType: type, size };
}

export async function createMediaMultipart({ uid, fileName, contentType, size }) {
  const file = validateMediaUpload({ fileName, contentType, size });
  const id = randomUUID();
  const key = `users/${uid}/attachments/${id}/${file.fileName}`;
  const bucket = getBucket();
  const client = getR2Client();
  const created = await client.send(new CreateMultipartUploadCommand({
    Bucket: bucket,
    Key: key,
    ContentType: file.contentType,
    Metadata: { owneruid: uid, attachmentid: id }
  }));
  if (!created.UploadId) throw new Error('Cloudflare R2 did not return a multipart upload ID.');
  const partCount = Math.ceil(file.size / MEDIA_PART_SIZE);
  const parts = await Promise.all(Array.from({ length: partCount }, async (_, index) => {
    const partNumber = index + 1;
    const url = await getSignedUrl(client, new UploadPartCommand({
      Bucket: bucket, Key: key, UploadId: created.UploadId, PartNumber: partNumber
    }), { expiresIn: UPLOAD_URL_TTL_SECONDS });
    return { partNumber, url };
  }));
  return { id, key, uploadId: created.UploadId, partSize: MEDIA_PART_SIZE, parts };
}

export async function completeMediaMultipart({ uid, id, key, uploadId, parts, fileName, contentType, size }) {
  if (typeof id !== 'string' || typeof key !== 'string' || !key.startsWith(`users/${uid}/attachments/${id}/`) || typeof uploadId !== 'string') {
    const error = new Error('Invalid upload reference.');
    error.status = 400;
    throw error;
  }
  const file = validateMediaUpload({ fileName, contentType, size });
  const expectedParts = Math.ceil(file.size / MEDIA_PART_SIZE);
  if (!Array.isArray(parts) || parts.length !== expectedParts) {
    const error = new Error('The upload is incomplete. Retry missing parts before completing it.');
    error.status = 400;
    throw error;
  }
  const normalizedParts = parts.map(part => ({
    PartNumber: Number(part?.PartNumber),
    ETag: typeof part?.ETag === 'string' ? part.ETag : ''
  })).sort((a, b) => a.PartNumber - b.PartNumber);
  if (normalizedParts.some((part, index) => part.PartNumber !== index + 1 || !part.ETag)) {
    const error = new Error('Upload part receipts are invalid.');
    error.status = 400;
    throw error;
  }
  const client = getR2Client();
  const bucket = getBucket();
  await client.send(new CompleteMultipartUploadCommand({
    Bucket: bucket, Key: key, UploadId: uploadId, MultipartUpload: { Parts: normalizedParts }
  }));
  const head = await client.send(new HeadObjectCommand({ Bucket: bucket, Key: key }));
  if (Number(head.ContentLength) !== file.size) {
    await client.send(new DeleteObjectCommand({ Bucket: bucket, Key: key })).catch(() => {});
    const error = new Error('Stored file size did not match the upload declaration. The object was discarded.');
    error.status = 422;
    throw error;
  }
  const record = {
    id, ownerUid: uid, objectKey: key, fileName: file.fileName,
    contentType: file.contentType, size: file.size,
    etag: head.ETag || null, createdAt: new Date().toISOString(),
    storage: 'cloudflare-r2'
  };
  try {
    await getMediaCollection(uid).doc(id).set(record);
  } catch (error) {
    await client.send(new DeleteObjectCommand({ Bucket: bucket, Key: key })).catch(() => {});
    throw error;
  }
  return { id, fileName: record.fileName, contentType: record.contentType, size: record.size, createdAt: record.createdAt, storage: record.storage };
}

export async function createMediaDownloadUrl({ uid, id }) {
  const snapshot = await getMediaCollection(uid).doc(String(id || '')).get();
  if (!snapshot.exists) {
    const error = new Error('Attachment was not found or you do not have access.');
    error.status = 404;
    throw error;
  }
  const record = snapshot.data();
  const inlineTypes = ['image/jpeg', 'image/png', 'image/gif', 'image/webp', 'image/avif', 'video/mp4', 'video/webm', 'audio/mpeg', 'audio/wav', 'audio/mp4', 'audio/ogg', 'audio/webm'];
  const disposition = inlineTypes.includes(String(record.contentType || '').toLowerCase()) ? 'inline' : 'attachment';
  const url = await getSignedUrl(getR2Client(), new GetObjectCommand({
    Bucket: getBucket(),
    Key: record.objectKey,
    ResponseContentType: record.contentType || 'application/octet-stream',
    ResponseContentDisposition: `${disposition}; filename*=UTF-8''${encodeURIComponent(record.fileName || 'attachment')}`
  }), { expiresIn: DOWNLOAD_URL_TTL_SECONDS });
  return { url, expiresIn: DOWNLOAD_URL_TTL_SECONDS, fileName: record.fileName, contentType: record.contentType, size: record.size };
}

export async function deleteMediaAttachment({ uid, id }) {
  const collection = getMediaCollection(uid);
  const document = collection.doc(String(id || ''));
  const snapshot = await document.get();
  if (!snapshot.exists) return { deleted: false };
  const record = snapshot.data();
  await getR2Client().send(new DeleteObjectCommand({ Bucket: getBucket(), Key: record.objectKey }));
  await document.delete();
  return { deleted: true };
}

export async function abortMediaMultipart({ uid, key, uploadId }) {
  if (typeof key !== 'string' || !key.startsWith(`users/${uid}/attachments/`) || typeof uploadId !== 'string') {
    const error = new Error('Invalid upload reference.');
    error.status = 400;
    throw error;
  }
  await getR2Client().send(new AbortMultipartUploadCommand({ Bucket: getBucket(), Key: key, UploadId: uploadId }));
  return { aborted: true };
}
