import { auth } from './firebase';
import { MAX_ATTACHMENT_BYTES, MAX_ATTACHMENTS_PER_MESSAGE, describeAttachment } from './mediaAttachmentPolicy.js';

export { MAX_ATTACHMENT_BYTES, MAX_ATTACHMENTS_PER_MESSAGE };

const API_BASE = String(import.meta.env.VITE_API_BASE_URL || import.meta.env.VITE_API_URL || '').replace(/\\/$/, '');
const apiUrl = path => `${API_BASE}${path}`;

async function authHeaders(extra = {}) {
  const user = auth?.currentUser;
  if (!user) throw new Error('Sign in to HELIX before managing attachments.');
  return { Authorization: `Bearer ${await user.getIdToken()}`, ...extra };
}

async function parseResponse(response, fallback) {
  const data = await response.json().catch(() => ({}));
  if (!response.ok) throw new Error(data.error || fallback);
  return data;
}

export async function uploadAttachment(file, { onProgress = () => {} } = {}) {
  if (!file || !Number.isSafeInteger(file.size) || file.size > MAX_ATTACHMENT_BYTES) {
    throw new Error('Choose a supported file up to 1 GB.');
  }
  const descriptor = describeAttachment(file.name, file.size);
  const headers = await authHeaders({ 'Content-Type': 'application/json' });
  const initiated = await parseResponse(await fetch(apiUrl('/api/attachments/initiate'), {
    method: 'POST', headers, body: JSON.stringify({ fileName: file.name, contentType: file.type, size: file.size })
  }), 'Could not start the attachment upload.');

  if (initiated.storage === 'gridfs') {
    const uploadHeaders = await authHeaders({ 'Content-Type': 'application/octet-stream' });
    const response = await fetch(apiUrl(initiated.uploadUrl), { method: 'PUT', headers: uploadHeaders, body: file });
    await parseResponse(response, 'Could not upload the attachment to MongoDB.');
    onProgress(100);
  } else {
    const response = await fetch(initiated.uploadUrl, { method: 'PUT', headers: initiated.headers || { 'Content-Type': descriptor.contentType }, body: file });
    if (!response.ok) throw new Error('Backblaze B2 rejected the attachment upload.');
    onProgress(95);
    await parseResponse(await fetch(apiUrl(`/api/attachments/${initiated.id}/complete`), {
      method: 'POST', headers: await authHeaders({ 'Content-Type': 'application/json' }), body: '{}'
    }), 'Could not verify the B2 upload.');
    onProgress(100);
  }
  return {
    id: initiated.id, name: file.name, contentType: descriptor.contentType,
    size: file.size, category: descriptor.category,
    downloadUrl: apiUrl(`/api/attachments/${initiated.id}/download`)
  };
}

export async function loadAttachment(_uid, id) {
  if (!id) return null;
  const data = await parseResponse(await fetch(apiUrl(`/api/attachments/${encodeURIComponent(id)}`), {
    headers: await authHeaders()
  }), 'Could not load the attachment.');
  return data;
}

export async function downloadAttachment(id) {
  const response = await fetch(apiUrl(`/api/attachments/${encodeURIComponent(id)}/download`), {
    headers: await authHeaders()
  });
  if (!response.ok) {
    const data = await response.json().catch(() => ({}));
    throw new Error(data.error || 'Could not download the attachment.');
  }
  return URL.createObjectURL(await response.blob());
}

export async function deleteAttachment(attachment) {
  if (!attachment?.id) throw new Error('Choose an attachment to remove.');
  await parseResponse(await fetch(apiUrl(`/api/attachments/${encodeURIComponent(attachment.id)}`), {
    method: 'DELETE', headers: await authHeaders()
  }), 'Could not remove the attachment.');
}
