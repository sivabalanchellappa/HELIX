import { apiUrl } from './apiBase';

async function postJson(path, token, body) {
  const response = await fetch(apiUrl(path), { method: 'POST', headers: { 'Content-Type': 'application/json', ...(token ? { Authorization: `Bearer ${token}` } : {}) }, body: JSON.stringify(body) });
  const data = await response.json().catch(() => ({}));
  if (!response.ok) throw new Error(data.error || `Upload request failed (HTTP ${response.status}).`);
  return data;
}
function putPart(url, blob, onProgress) {
  return new Promise((resolve, reject) => {
    const request = new XMLHttpRequest(); request.open('PUT', url);
    request.upload.onprogress = event => { if (event.lengthComputable) onProgress(event.loaded, event.total); };
    request.onload = () => {
      if (request.status < 200 || request.status >= 300) return reject(new Error(`Storage upload failed (HTTP ${request.status}).`));
      const etag = request.getResponseHeader('ETag');
      if (!etag) return reject(new Error('Cloudflare R2 did not expose the ETag response header. Check bucket CORS ExposeHeaders.'));
      resolve(etag);
    };
    request.onerror = () => reject(new Error('Network error while uploading a file part.'));
    request.onabort = () => reject(new Error('File upload was cancelled.'));
    request.send(blob);
  });
}
export async function uploadFileToHelix(file, token, onProgress = () => {}) {
  if (!file || !Number.isFinite(file.size) || file.size < 1 || file.size > 1024 * 1024 * 1024) throw new Error('Choose a file larger than 0 bytes and no larger than 1 GB.');
  const init = await postJson('/api/media/multipart', token, { fileName: file.name, contentType: file.type || 'application/octet-stream', size: file.size });
  const completed = new Map(); const loadedByPart = new Map(); let nextIndex = 0;
  const updateProgress = () => { const loaded = [...loadedByPart.values()].reduce((sum, value) => sum + value, 0); onProgress({ loaded, total: file.size, percent: Math.min(99, Math.round((loaded / file.size) * 100)) }); };
  try {
    const worker = async () => {
      while (true) {
        const index = nextIndex++; if (index >= init.parts.length) return;
        const part = init.parts[index]; const start = (part.partNumber - 1) * init.partSize; const end = Math.min(file.size, start + init.partSize); const blob = file.slice(start, end);
        let etag; let lastError; for (let attempt = 0; attempt < 3; attempt++) { try { etag = await putPart(part.url, blob, loaded => { loadedByPart.set(part.partNumber, loaded); updateProgress(); }); break; } catch (error) { lastError = error; if (attempt < 2) await new Promise(resolve => setTimeout(resolve, 500 * (2 ** attempt))); } } if (!etag) throw lastError || new Error('Upload part failed after retries.');
        completed.set(part.partNumber, { PartNumber: part.partNumber, ETag: etag }); loadedByPart.set(part.partNumber, blob.size); updateProgress();
      }
    };
    await Promise.all(Array.from({ length: Math.min(4, init.parts.length) }, worker));
    const result = await postJson('/api/media/multipart/complete', token, { id: init.id, key: init.key, uploadId: init.uploadId, fileName: file.name, contentType: file.type || 'application/octet-stream', size: file.size, parts: [...completed.values()].sort((a, b) => a.PartNumber - b.PartNumber) });
    onProgress({ loaded: file.size, total: file.size, percent: 100 }); return result.attachment;
  } catch (error) {
    postJson('/api/media/multipart/abort', token, { key: init.key, uploadId: init.uploadId }).catch(() => {});
    throw error;
  }
}
export async function getMediaDownloadUrl(id, token) { return postJson('/api/media/download', token, { id }); }
export async function deleteMediaAttachment(id, token) {
  const response = await fetch(apiUrl(`/api/media/${encodeURIComponent(id)}`), { method: 'DELETE', headers: token ? { Authorization: `Bearer ${token}` } : {} });
  const data = await response.json().catch(() => ({})); if (!response.ok) throw new Error(data.error || 'Could not delete the attachment.'); return data;
}
