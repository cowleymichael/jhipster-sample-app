const { createHash } = require('node:crypto');
const { mkdirSync, readFileSync, readdirSync, renameSync, watch, writeFileSync } = require('node:fs');
const { join } = require('node:path');
const { createBuilder, scheduleTargetAndForget } = require('@angular-devkit/architect');
const { concatMap } = require('rxjs');
const merge = require('lodash/merge');
const environment = require('./environment');
const proxy = require('./proxy.conf');

const translations = 'src/main/webapp/i18n';
const generated = 'target/webapp';

function prepareAssets(development) {
  mkdirSync(`${generated}/i18n`, { recursive: true });
  const hash = createHash('sha256');
  for (const language of readdirSync(translations, { withFileTypes: true }).filter(entry => entry.isDirectory())) {
    const folder = join(translations, language.name);
    const messages = {};
    for (const file of readdirSync(folder)
      .filter(name => name.endsWith('.json'))
      .sort()) {
      merge(messages, JSON.parse(readFileSync(join(folder, file), 'utf8')));
    }
    const json = JSON.stringify(messages);
    hash.update(language.name).update(json);
    writeFileSync(`${generated}/i18n/${language.name}.json`, json);
  }
  const values = {
    ...environment,
    I18N_HASH: hash.digest('hex'),
    __DEBUG_INFO_ENABLED__: development || environment.__DEBUG_INFO_ENABLED__,
  };
  // Angular fingerprints this script alongside the app, including Maven's APP_VERSION and the translation hash.
  writeFileSync(`${generated}/environment.js`, `Object.assign(globalThis, ${JSON.stringify(values)});`);
}

async function syncBrowsers({ ssl, port }, serve, context) {
  const sync = require('browser-sync').create();
  const config = {
    listen: '127.0.0.1',
    port: 9000,
    https: Boolean(ssl),
    online: false,
    open: !process.env.CI,
    proxy: {
      target: `http${ssl ? 's' : ''}://localhost:${serve ? (port ?? 4200) : 8080}`,
      ws: true,
      proxyOptions: { changeOrigin: false },
    },
    socket: { clients: { heartbeatTimeout: 60000 } },
  };
  await new Promise((resolve, reject) => sync.init(config, error => (error ? reject(error) : resolve())));
  context.addTeardown(() => sync.exit());
  return sync;
}

async function lint(context) {
  const { ESLint } = require('eslint');
  const eslint = new ESLint({ cache: true, cacheLocation: 'target/.eslintcache' });
  const results = await eslint.lintFiles(['src/main/webapp/**/*.ts']);
  const output = (await eslint.loadFormatter()).format(results);
  if (output) context.logger.info(output);
  return !results.some(result => result.errorCount);
}

async function report(output) {
  const { visualizer } = require('esbuild-visualizer');
  const stats = 'target/browser-stats.json';
  renameSync(join(output, 'browser-stats.json'), stats);
  const html = await visualizer(JSON.parse(readFileSync(stats, 'utf8')));
  writeFileSync(join(output, '../stats.html'), html);
}

module.exports = createBuilder((options, context) => {
  const { project, target } = context.target;
  const serve = target === 'serve';
  const configuration = context.target.configuration || (serve ? 'development' : 'production');
  const development = configuration === 'development';
  // Architect includes undefined CLI fields, which are not valid options on the delegated target.
  const overrides = Object.fromEntries(Object.entries(options).filter(([, value]) => value !== undefined));
  if (serve && !options.proxyConfig) {
    mkdirSync(generated, { recursive: true });
    overrides.proxyConfig = `${generated}/proxy.conf.json`;
    writeFileSync(overrides.proxyConfig, JSON.stringify(proxy({ tls: Boolean(options.ssl) })));
  }
  if (!serve && options.outputPath) overrides.outputPath = { base: options.outputPath, browser: '' };
  prepareAssets(development);
  if (serve || options.watch) {
    const watcher = watch(translations, { recursive: true }, () => prepareAssets(development));
    context.addTeardown(() => watcher.close());
  }
  let sync;
  const child = { project, target: serve ? 'dev-server' : 'browser', configuration };
  return scheduleTargetAndForget(context, child, overrides).pipe(
    concatMap(async result => {
      const success = result.success && (!development || (await lint(context)));
      if (development && !process.env.CI) {
        require('desktop-notifier').notify({
          title: 'Jhipster Sample Application',
          icon: join(__dirname, 'logo-jhipster.png'),
          message: success ? 'Build complete' : 'Build failed',
        });
      }
      if (success && (serve || options.watch)) {
        if (!sync) sync = await syncBrowsers(options, serve, context);
        else if (!serve) sync.reload();
      }
      if (success && !serve && !development && options.statsJson !== false) {
        await report(options.outputPath ?? 'target/classes/static');
      }
      return { ...result, success };
    })
  );
});
