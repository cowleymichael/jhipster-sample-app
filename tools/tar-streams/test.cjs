'use strict';

const assert = require('node:assert/strict');
const { createHash, randomBytes } = require('node:crypto');
const { once } = require('node:events');
const { mkdir, mkdtemp, readFile, readdir, rm, stat, writeFile } = require('node:fs/promises');
const { createRequire } = require('node:module');
const { join } = require('node:path');
const { PassThrough, Readable } = require('node:stream');
const { finished, pipeline } = require('node:stream/promises');
const { test } = require('node:test');
const { setImmediate } = require('node:timers/promises');
const { pathToFileURL } = require('node:url');
const adapter = require('./index.cjs');

const jhipster = createRequire(require.resolve('generator-jhipster'));
const yeoman = createRequire(jhipster.resolve('yeoman-environment'));
const loader = createRequire(yeoman.resolve('fly-import'));
const arborist = createRequire(loader.resolve('@npmcli/arborist'));
const pacote = arborist('pacote');
const Arborist = loader('@npmcli/arborist');

async function temporaryDirectory(t) {
  const directory = await mkdtemp(join(__dirname, '.fixture-'));
  t.after(() => rm(directory, { recursive: true, force: true, maxRetries: 3 }));
  return directory;
}

test('both pinned consumers use the adapter and its own registry tar', () => {
  const runner = createRequire(arborist.resolve('@npmcli/run-script'));
  assert.equal(arborist('pacote/package.json').version, '21.5.3');
  assert.equal(runner('node-gyp/package.json').version, '12.4.0');
  for (const entry of [arborist.resolve('pacote'), runner.resolve('node-gyp')]) {
    assert.equal(createRequire(entry).resolve('tar'), require.resolve('./index.cjs'));
  }
  const upstream = require('tar/package.json');
  assert.equal(upstream.name, 'tar');
  assert.equal(upstream.version, '8.1.9');
});

test('pacote packs, reads and extracts a generator that Arborist can lock and Yeoman can run', async t => {
  const root = await temporaryDirectory(t);
  const src = join(root, 'source');
  const dest = join(root, 'unpacked');
  const client = join(root, 'consumer');
  const name = 'generator-archive-example';
  const file = join(root, 'generator.tgz');
  const spec = pathToFileURL(file).href;
  const options = { Arborist, audit: false, offline: true, cache: join(root, 'cache') };
  await mkdir(join(src, 'generators/app'), { recursive: true });
  await writeFile(
    join(src, 'package.json'),
    JSON.stringify({ name, version: '1.0.0', type: 'module', bin: './run.js', files: ['generators'] })
  );
  await writeFile(join(src, 'run.js'), '#!/usr/bin/env node\n');
  await writeFile(join(src, 'ignored.txt'), 'not included');
  await writeFile(
    join(src, 'generators/app/index.js'),
    `import Generator from 'yeoman-generator';
export default class extends Generator {
  writing() { this.fs.write(this.destinationPath('generated.txt'), 'made by Yeoman'); }
}`
  );

  await pacote.tarball.file(pathToFileURL(src).href, file, options);
  const integrity = `sha512-${createHash('sha512')
    .update(await readFile(file))
    .digest('base64')}`;
  assert.equal((await pacote.manifest(spec, options)).name, name);
  const unpacked = await pacote.extract(spec, dest, { ...options, integrity });
  assert.equal(unpacked.integrity, integrity);
  assert.deepEqual((await readdir(dest)).sort(), ['generators', 'package.json', 'run.js']);
  if (process.platform !== 'win32') {
    assert.ok((await stat(join(dest, 'run.js'))).mode & 0o100);
  }

  await mkdir(client);
  await writeFile(join(client, 'package.json'), '{"name":"consumer","version":"1.0.0","private":true}');
  const config = { ...options, path: client };
  await new Arborist(config).reify({ add: [spec] });
  const lock = await new Arborist(config).loadVirtual();
  assert.equal(lock.children.get(name).integrity, integrity);
  assert.equal((await new Arborist(config).loadActual()).children.get(name).version, '1.0.0');

  const { createEnv } = await import(pathToFileURL(jhipster.resolve('yeoman-environment')).href);
  await writeFile(join(root, '.yo-rc.json'), '{}');
  const env = createEnv({ cwd: root, arboristRegistry: 'http://127.0.0.1/' });
  await env.installLocalGenerators({ [name]: spec }, true);
  await env.run('archive-example');
  assert.equal(await readFile(join(root, 'generated.txt'), 'utf8'), 'made by Yeoman');
});

test('file operations and streamed extraction complete after disk writes and source drainage', async t => {
  const cwd = await temporaryDirectory(t);
  const bytes = randomBytes(192 * 1024);
  const file = join(cwd, 'headers.tar');
  await writeFile(join(cwd, 'version.h'), bytes);
  await adapter.c({ cwd, file, prefix: 'include' }, ['version.h']);
  await adapter.extract({ cwd, file });
  assert.deepEqual(await readFile(join(cwd, 'include/version.h')), bytes);

  const destination = join(cwd, 'headers');
  await mkdir(destination);
  const sink = adapter.x({ cwd: destination, strip: 1 });
  const completed = once(sink, 'end').then(() => readFile(join(destination, 'version.h')));
  const input = Readable.from([await readFile(file), Buffer.alloc(256 * 1024)]);
  const [, extracted] = await Promise.all([pipeline(input, sink), completed]);
  assert.ok(input.readableEnded);
  assert.deepEqual(extracted, bytes);
});

test('missing files and directories propagate errors without reporting completion', async t => {
  const cwd = await temporaryDirectory(t);
  await assert.rejects(adapter.extract({ file: join(cwd, 'missing.tar'), cwd }), { code: 'ENOENT' });
  await assert.rejects(finished(adapter.c({ cwd, strict: true }, ['missing']).resume()), { code: 'ENOENT' });
  await writeFile(join(cwd, 'example.txt'), 'ordinary input');
  const sink = adapter.x({ cwd: join(cwd, 'missing') });
  let completed = false;
  sink.once('end', () => {
    completed = true;
  });
  await assert.rejects(pipeline(adapter.c({ cwd }, ['example.txt']), sink), { code: 'ENOENT' });
  assert.equal(completed, false);
});

test('interrupting a download aborts extraction instead of signaling success', async t => {
  const cwd = await temporaryDirectory(t);
  const file = join(cwd, 'download.tar');
  await writeFile(join(cwd, 'example.txt'), 'ordinary input');
  await adapter.c({ cwd, file }, ['example.txt']);
  const source = new PassThrough();
  const sink = adapter.extract({ cwd });
  const stopped = new Error('download canceled');
  let completed = false;
  sink.once('end', () => {
    completed = true;
  });
  const done = pipeline(source, sink);
  source.write((await readFile(file)).subarray(0, 256));
  await setImmediate();
  source.destroy(stopped);
  await assert.rejects(done, stopped);
  assert.ok(sink.destroyed);
  assert.equal(completed, false);
});

test('stopping a reader cancels archive creation', async t => {
  const cwd = await temporaryDirectory(t);
  await writeFile(join(cwd, 'file'), randomBytes(128 * 1024));
  const source = adapter.c({ cwd }, ['file']);
  const stopped = new Error('read canceled');
  source.once('data', () => source.destroy(stopped));
  await assert.rejects(finished(source), stopped);
});
