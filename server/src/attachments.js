import { randomUUID } from 'node:crypto';
import { Readable } from 'node:stream';
import { pipeline } from 'node:stream/promises';
import { Router } from 'express';
import { DeleteObjectCommand, GetObjectCommand, HeadObjectCommand, PutObjectCommand } from '@aws-sdk/client-s3';
import { getSignedUrl } from '@aws-sdk/s3-request-presigner';
import { describeAttachment } from '../../src/lib/mediaAttachmentPolicy.js';
import { attachmentBucketName, getAttachmentDatabase, getB2Client, gridFsThreshold, maxAttachmentBytes, objectId } from './attachmentStorage.js';

const router = Router();
const cleanName = value => String(value || 'attachment').normalize('NFKD').replace(/[^a-zA-Z0-9._-]+/g, '-').replace(/^-+|-+$/g, '').slice(0, 120) || 'attachment';
const fail = (res, status, error) => res.status(status).json({ error });

async function ownedRecord(uid, id) {
  const { db } = await getAttachmentDatabase();
  const record = await db.collection('attachmentMetadata').findOne({ _id: objectId(id), ownerUid: uid });
  return { db, record };
}

router.post('/initiate', async (req, res) => {
  try {
    const { fileName, contentType, size } = req.body || {};
    if (typeof fileName !== 'string' || !Number.isSafeInteger(size) || size <= 0 || size > maxAttachmentBytes()) {
      return fail(res, 400, 'Invalid file name or file size.');
    }
    let descriptor;
    try { descriptor = describeAttachment(fileName, size); }
    catch (error) { return fail(res, 415, error.message); }
    const id = randomUUID();
    const safeName = cleanName(fileName);
    const storageKey = `users/${req.firebaseUser.uid}/${id}/${safeName}`;
    const storage = size <= gridFsThreshold() ? 'gridfs' : 'b2';
    const { db } = await getAttachmentDatabase();
    const record = {
      attachmentId: id, ownerUid: req.firebaseUser.uid, fileName: safeName,
      originalName: fileName.slice(0, 180), contentType: descriptor.contentType,
      declaredContentType: typeof contentType === 'string' ? contentType.slice(0, 120) : '',
      category: descriptor.category, size, storage, storageKey, status: 'pending',
      createdAt: new Date(), updatedAt: new Date()
    };
    await db.collection('attachmentMetadata').insertOne(record);
    if (storage === 'gridfs') {
      return res.status(201).json({ id, storage, uploadUrl: `/api/attachments/${id}/content`, contentType: 'application/octet-stream' });
    }
    const command = new PutObjectCommand({ Bucket: attachmentBucketName(), Key: storageKey, ContentType: descriptor.contentType,
      Metadata: { owneruid: req.firebaseUser.uid, attachmentid: id } });
    const uploadUrl = await getSignedUrl(getB2Client(), command, { expiresIn: 900 });
    return res.status(201).json({ id, storage, uploadUrl, headers: { 'Content-Type': descriptor.contentType } });
  } catch (error) {
    console.error('Attachment initiation failed:', error.message);
    return fail(res, 503, error.message || 'Attachment storage is unavailable.');
  }
});

router.put('/:id/content', async (req, res) => {
  try {
    const { db, record } = await ownedRecord(req.firebaseUser.uid, req.params.id);
    if (!record || record.storage !== 'gridfs' || record.status !== 'pending') return fail(res, 404, 'Attachment upload was not found.');
    if (!Buffer.isBuffer(req.body) || req.body.length !== record.size) return fail(res, 400, 'Uploaded file size does not match the declared size.');
    const { bucket } = await getAttachmentDatabase();
    const upload = bucket.openUploadStream(record.attachmentId, {
      contentType: record.contentType,
      metadata: { ownerUid: record.ownerUid, attachmentId: record.attachmentId, category: record.category, fileName: record.fileName }
    });
    await pipeline(Readable.from(req.body), upload);
    await db.collection('attachmentMetadata').updateOne({ _id: record._id }, { $set: { status: 'ready', updatedAt: new Date(), gridFsId: upload.id } });
    return res.json({ id: record.attachmentId, status: 'ready' });
  } catch (error) {
    console.error('GridFS attachment upload failed:', error.message);
    return fail(res, 500, 'Could not store the attachment in MongoDB.');
  }
});

router.post('/:id/complete', async (req, res) => {
  try {
    const { db, record } = await ownedRecord(req.firebaseUser.uid, req.params.id);
    if (!record || record.storage !== 'b2' || record.status !== 'pending') return fail(res, 404, 'Attachment upload was not found.');
    const head = await getB2Client().send(new HeadObjectCommand({ Bucket: attachmentBucketName(), Key: record.storageKey }));
    if (Number(head.ContentLength) !== record.size) return fail(res, 400, 'Uploaded file size does not match the declared size.');
    await db.collection('attachmentMetadata').updateOne({ _id: record._id }, { $set: { status: 'ready', updatedAt: new Date() } });
    return res.json({ id: record.attachmentId, status: 'ready' });
  } catch (error) {
    console.error('B2 attachment completion failed:', error.message);
    return fail(res, 400, 'Could not verify the uploaded attachment in B2.');
  }
});

router.get('/:id', async (req, res) => {
  try {
    const { record } = await ownedRecord(req.firebaseUser.uid, req.params.id);
    if (!record || record.status !== 'ready') return fail(res, 404, 'Attachment was not found.');
    return res.json({ id: record.attachmentId, name: record.originalName, contentType: record.contentType,
      size: record.size, category: record.category, downloadUrl: `/api/attachments/${record.attachmentId}/download` });
  } catch (error) { return fail(res, 503, error.message); }
});

router.get('/:id/download', async (req, res) => {
  try {
    const { record } = await ownedRecord(req.firebaseUser.uid, req.params.id);
    if (!record || record.status !== 'ready') return fail(res, 404, 'Attachment was not found.');
    res.set('Content-Type', record.contentType);
    res.set('Content-Disposition', `inline; filename="${record.fileName.replace(/["\\\\]/g, '')}"`);
    res.set('Cache-Control', 'private, no-store');
    if (record.storage === 'b2') {
      const command = new GetObjectCommand({ Bucket: attachmentBucketName(), Key: record.storageKey });
      return res.redirect(302, await getSignedUrl(getB2Client(), command, { expiresIn: 300 }));
    }
    const { bucket } = await getAttachmentDatabase();
    const files = await bucket.find({ filename: record.attachmentId }).toArray();
    if (!files.length) return fail(res, 404, 'Attachment data is missing.');
    await pipeline(bucket.openDownloadStream(files[0]._id), res);
  } catch (error) {
    if (!res.headersSent) return fail(res, 500, 'Could not download the attachment.');
    res.destroy(error);
  }
});

router.delete('/:id', async (req, res) => {
  try {
    const { db, record } = await ownedRecord(req.firebaseUser.uid, req.params.id);
    if (!record) return fail(res, 404, 'Attachment was not found.');
    if (record.storage === 'b2') {
      await getB2Client().send(new DeleteObjectCommand({ Bucket: attachmentBucketName(), Key: record.storageKey }));
    } else if (record.gridFsId) {
      const { bucket } = await getAttachmentDatabase();
      await bucket.delete(record.gridFsId).catch(() => {});
    }
    await db.collection('attachmentMetadata').deleteOne({ _id: record._id });
    return res.json({ deleted: true });
  } catch (error) { return fail(res, 500, 'Could not delete the attachment.'); }
});

export default router;
