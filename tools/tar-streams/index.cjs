'use strict';

const { Duplex, Readable } = require('node:stream');
const { finished } = require('node:stream/promises');
const tar = require('tar');

function create(options, files) {
  const output = tar.create(options, files);
  return options.file ? output : Readable.fromWeb(output);
}

function extract(options) {
  if (options.file) {
    return tar.extract(options);
  }

  const sink = Duplex.from(async chunks => {
    const source = Readable.from(chunks, { objectMode: false });
    // tar can stop at the first end marker. The download checksum still needs every byte.
    await tar.extract({ ...options, input: source.iterator({ destroyOnReturn: false }) });
    await finished(source.resume());
  });
  // pacote waits for "end", not the writable's "finish".
  sink.once('finish', () => sink.emit('end'));
  return sink;
}

module.exports = { c: create, x: extract, extract };
