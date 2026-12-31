import test from 'node:test';
import assert from 'node:assert/strict';
import {
  ATTACHMENT_TYPES,
  MAX_ATTACHMENT_BYTES,
  MAX_ATTACHMENTS_PER_MESSAGE,
  describeAttachment,
} from '../src/lib/mediaAttachmentPolicy.js';

test('the universal attachment allowlist covers all requested file types', () => {
  assert.deepEqual(Object.keys(ATTACHMENT_TYPES).sort(), [
    'csv','docx','gif','gz','java','jpeg','jpg','js','m4a','mov','mp3','mp4',
    'pdf','png','py','tar','ts','wav','webm','webp','txt','zip',
  ].sort());
});

test('the shared upload policy uses a strict decimal 1 GB per-file limit', () => {
  assert.equal(MAX_ATTACHMENT_BYTES, 1_000_000_000);
  assert.equal(MAX_ATTACHMENTS_PER_MESSAGE, 10);
  assert.equal(describeAttachment('large-video.mp4', MAX_ATTACHMENT_BYTES).category, 'video');
  assert.throws(() => describeAttachment('too-large.mp4', MAX_ATTACHMENT_BYTES + 1), /1 GB/);
});

test('extension matching is case-insensitive and returns canonical MIME/category', () => {
  assert.deepEqual(describeAttachment('PHOTO.JPEG', 1024), {
    extension: 'jpeg', contentType: 'image/jpeg', category: 'image',
  });
  assert.equal(describeAttachment('bundle.ZIP', 1024).category, 'archive');
  assert.equal(describeAttachment('source.PY', 1024).contentType, 'text/x-python');
});

test('unsupported, empty and invalid-size files are rejected', () => {
  assert.throws(() => describeAttachment('malware.exe', 1024), /not supported/);
  assert.throws(() => describeAttachment('empty.pdf', 0), /empty/);
  assert.throws(() => describeAttachment('unknown.pdf', Number.NaN), /invalid/);
});
