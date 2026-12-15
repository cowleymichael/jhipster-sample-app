import { mkdirSync, writeFileSync } from 'fs';
// Lighthouse 13's localization declarations still use the global LH namespace.
import type { Config, Flags } from 'lighthouse/types/internal/global';

export default (on: Cypress.PluginEvents, config: Cypress.PluginConfigOptions) => {
  let endpoint: string | undefined;
  const browserEndpoint = () => {
    if (!endpoint) {
      throw new Error('Lighthouse and Pa11y require a Chromium browser.');
    }
    return endpoint;
  };

  on('before:browser:launch', (browser, launchOptions) => {
    if (browser.name === 'chrome' && browser.isHeadless) {
      launchOptions.args.push('--disable-gpu');
    }
    return launchOptions;
  });

  on('after:browser:launch', (browser, details) => {
    endpoint = browser.family === 'chromium' ? details.webSocketDebuggerUrl : undefined;
  });

  on('task', {
    async lighthouse({
      url,
      thresholds,
      opts,
      config: settings,
    }: {
      url: string;
      thresholds: Record<string, number>;
      opts?: Flags;
      config?: Config;
    }) {
      const { default: lighthouse } = await import('lighthouse');
      const { hostname, port } = new URL(browserEndpoint());
      const result = await lighthouse(url, { disableStorageReset: true, ...opts, hostname, port: Number(port), output: 'html' }, settings);
      if (!result || result.lhr.runtimeError || typeof result.report !== 'string') {
        throw new Error(result?.lhr.runtimeError?.message ?? 'Lighthouse did not produce an HTML report.');
      }
      mkdirSync('target/cypress', { recursive: true });
      writeFileSync('target/cypress/lhreport.html', result.report);

      const failures: string[] = [];
      for (const [key, limit] of Object.entries(thresholds)) {
        const category = result.lhr.categories[key];
        const metric = result.lhr.audits[key]?.numericValue;
        if (category) {
          if (category.score === null || category.score * 100 < limit) {
            failures.push(`${key} score ${category.score === null ? 'unavailable' : category.score * 100}, expected at least ${limit}`);
          }
        } else if (metric === undefined || metric > limit) {
          failures.push(`${key} value ${metric ?? 'unavailable'}, expected at most ${limit}`);
        }
      }
      if (failures.length) {
        throw new Error(failures.join('\n'));
      }
      return null;
    },
    async pa11y({ url, opts }: { url: string; opts?: Record<string, unknown> }) {
      const { default: pa11y } = await import('pa11y');
      const { connect } = await import('puppeteer');
      const browser = await connect({ browserWSEndpoint: browserEndpoint() });
      try {
        const { issues } = await pa11y(url, { runners: ['axe'], ...opts, browser });
        if (issues.length) {
          throw new Error(issues.map(issue => `${issue.code}: ${issue.message} (${issue.selector})`).join('\n'));
        }
        return null;
      } finally {
        await browser.disconnect();
      }
    },
  });
  return config;
};
