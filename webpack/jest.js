const { createBuilder } = require('@angular-devkit/architect');
const { runCLI } = require('jest');
const { resolve } = require('node:path');

module.exports = createBuilder(async ({ configPath, ...options }, context) => {
  const config = resolve(context.workspaceRoot, configPath);
  const { results } = await runCLI({ ...options, config, _: [] }, [context.workspaceRoot]);
  return { success: results.success };
});
