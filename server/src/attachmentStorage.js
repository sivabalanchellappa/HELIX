import { MongoClient, GridFSBucket, ObjectId } from 'mongodb';
import { S3Client } from '@aws-sdk/client-s3';

let clientPromise;
let s3Client;

export async function getAttachmentDatabase() {
  const uri = process.env.MONGODB_URI;
  if (!uri) throw new Error('MONGODB_URI is not configured on the HELIX backend.');
  if (!clientPromise) {
    const client = new MongoClient(uri, { maxPoolSize: 10, serverSelectionTimeoutMS: 10000 });
    clientPromise = client.connect().catch(error => { clientPromise = undefined; throw error; });
  }
  const client = await clientPromise;
  const db = client.db(process.env.MONGODB_DATABASE || 'helix_media');
  return { db, bucket: new GridFSBucket(db, { bucketName: process.env.MONGODB_GRIDFS_BUCKET || 'attachments' }) };
}

export function getB2Client() {
  if (!process.env.B2_ENDPOINT || !process.env.B2_REGION || !process.env.B2_BUCKET_NAME ||
      !process.env.B2_KEY_ID || !process.env.B2_APPLICATION_KEY) {
    throw new Error('Backblaze B2 storage is not fully configured on the HELIX backend.');
  }
  if (!s3Client) {
    s3Client = new S3Client({
      endpoint: process.env.B2_ENDPOINT,
      region: process.env.B2_REGION,
      credentials: { accessKeyId: process.env.B2_KEY_ID, secretAccessKey: process.env.B2_APPLICATION_KEY },
      forcePathStyle: true
    });
  }
  return s3Client;
}

export function attachmentBucketName() {
  return process.env.B2_BUCKET_NAME;
}

export function gridFsThreshold() {
  const value = Number(process.env.ATTACHMENT_GRIDFS_THRESHOLD_BYTES || 10 * 1024 * 1024);
  return Number.isSafeInteger(value) && value >= 1024 * 1024 ? Math.min(value, 50 * 1024 * 1024) : 10 * 1024 * 1024;
}

export function maxAttachmentBytes() {
  const value = Number(process.env.ATTACHMENT_MAX_BYTES || 1_000_000_000);
  return Number.isSafeInteger(value) && value > 0 ? Math.min(value, 5_000_000_000) : 1_000_000_000;
}

export function objectId(value) {
  return ObjectId.isValid(value) ? new ObjectId(value) : null;
}
