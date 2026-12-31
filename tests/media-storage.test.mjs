import test from 'node:test';
import assert from 'node:assert/strict';
import { MAX_MEDIA_FILE_SIZE, MEDIA_PART_SIZE, validateMediaUpload } from '../server/src/mediaStorage.js';

test('accepts a valid file up to the 1 GiB limit', () => {
  const file = validateMediaUpload({ fileName: 'movie.mp4', contentType: 'video/mp4', size: MAX_MEDIA_FILE_SIZE });
  assert.equal(file.fileName, 'movie.mp4');
  assert.equal(file.size, MAX_MEDIA_FILE_SIZE);
});

test('rejects empty files and files larger than 1 GiB', () => {
  assert.throws(() => validateMediaUpload({ fileName: 'empty.txt', size: 0 }), /larger than 0 bytes/);
  assert.throws(() => validateMediaUpload({ fileName: 'too-large.bin', size: MAX_MEDIA_FILE_SIZE + 1 }), /no larger than 1 GB/);
});

test('uses 10 MiB multipart chunks and sanitizes file paths', () => {
  assert.equal(MEDIA_PART_SIZE, 10 * 1024 * 1024);
  const file = validateMediaUpload({ fileName: '../../private/report.pdf', contentType: 'application/pdf', size: 10 });
  assert.equal(file.fileName.includes('/'), false);
  assert.equal(file.fileName, 'report.pdf');
});
