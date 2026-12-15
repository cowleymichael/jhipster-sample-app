import { mkdirSync, writeFileSync } from 'node:fs';
import type pa11y from 'pa11y';

interface LighthouseInput {
  url: string;
  thresholds: Record<string, number>;
  config: { extends?: string } & Record<string, unknown>;
}

async function runLighthouse({ url, thresholds, config }: LighthouseInput): Promise<Record<string, number>> {
  const { default: lighthouse } = await import('lighthouse');
  const { launch } = await import('chrome-launcher');
  const chrome = await launch({ chromeFlags: ['--headless', '--disable-gpu'] });
  try {
    const { extends: preset = 'lighthouse:default', ...settings } = config;
    const result = await lighthouse(url, { ...settings, output: 'html', port: chrome.port }, { extends: preset });
    if (!result || typeof result.report !== 'string') {
      throw new Error('Lighthouse did not return its HTML report.');
    }
    mkdirSync('target/cypress', { recursive: true });
    writeFileSync('target/cypress/lhreport.html', result.report);
    const scores: Record<string, number> = {};
    for (const [name, minimum] of Object.entries(thresholds)) {
      const category = result.lhr.categories[name];
      // Lighthouse retired PWA scoring. A nonzero requirement must still fail rather than disappear.
      if (name === 'pwa' && !category && minimum === 0) {
        continue;
      }
      if (category?.score == null) {
        throw new Error(`Lighthouse did not score ${name}.`);
      }
      scores[name] = Math.round(category.score * 100);
      if (scores[name] < minimum) {
        throw new Error(`${name}: ${scores[name]} is below ${minimum}. See target/cypress/lhreport.html`);
      }
    }
    return scores;
  } finally {
    await chrome.kill();
  }
}

async function runPa11y({ url, options }: { url: string; options: Parameters<typeof pa11y>[1] }): Promise<number> {
  const { default: audit } = await import('pa11y');
  const { issues } = await audit(url, options);
  if (issues.length > (options?.threshold ?? 0)) {
    throw new Error(`Pa11y: ${issues.map(issue => issue.message).join('\n')}`);
  }
  return issues.length;
}

export default function setupNodeEvents(on: Cypress.PluginEvents, config: Cypress.PluginConfigOptions): Cypress.PluginConfigOptions {
  on('before:browser:launch', (browser, launchOptions) => {
    if (browser.name === 'chrome' && browser.isHeadless) {
      launchOptions.args.push('--disable-gpu');
    }
    return launchOptions;
  });
  on('task', { lighthouse: runLighthouse, pa11y: runPa11y });
  return config;
}
