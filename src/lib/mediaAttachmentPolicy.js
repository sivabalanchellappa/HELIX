export const MAX_ATTACHMENT_BYTES = 1_000_000_000;
export const MAX_ATTACHMENTS_PER_MESSAGE = 10;

export const ATTACHMENT_TYPES = Object.freeze({
  png: { contentType: 'image/png', category: 'image' },
  jpg: { contentType: 'image/jpeg', category: 'image' },
  jpeg: { contentType: 'image/jpeg', category: 'image' },
  webp: { contentType: 'image/webp', category: 'image' },
  gif: { contentType: 'image/gif', category: 'image' },
  mp4: { contentType: 'video/mp4', category: 'video' },
  mov: { contentType: 'video/quicktime', category: 'video' },
  webm: { contentType: 'video/webm', category: 'video' },
  pdf: { contentType: 'application/pdf', category: 'document' },
  docx: { contentType: 'application/vnd.openxmlformats-officedocument.wordprocessingml.document', category: 'document' },
  txt: { contentType: 'text/plain', category: 'document' },
  csv: { contentType: 'text/csv', category: 'document' },
  js: { contentType: 'text/javascript', category: 'code' },
  ts: { contentType: 'text/typescript', category: 'code' },
  py: { contentType: 'text/x-python', category: 'code' },
  java: { contentType: 'text/x-java-source', category: 'code' },
  zip: { contentType: 'application/zip', category: 'archive' },
  tar: { contentType: 'application/x-tar', category: 'archive' },
  gz: { contentType: 'application/gzip', category: 'archive' },
  mp3: { contentType: 'audio/mpeg', category: 'audio' },
  wav: { contentType: 'audio/wav', category: 'audio' },
  m4a: { contentType: 'audio/mp4', category: 'audio' },
});

export function describeAttachment(fileName, size) {
  const extension = String(fileName || '').split('.').pop()?.toLowerCase() || '';
  const descriptor = ATTACHMENT_TYPES[extension];
  if (!descriptor) {
    throw new Error('This file type is not supported by HELIX Universal Attachments.');
  }
  if (!Number.isSafeInteger(size) || size <= 0) {
    throw new Error('The selected file is empty or its size is invalid.');
  }
  if (size > MAX_ATTACHMENT_BYTES) {
    throw new Error('HELIX supports files up to 1 GB (1,000,000,000 bytes) each.');
  }
  return { extension, ...descriptor };
}
