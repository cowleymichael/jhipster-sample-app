# JHipster archive streams

The application maintainers own this private development adapter for the JHipster generator. It is not a general replacement
for `tar` or an upstream-supported upgrade of either caller. Do not publish it or widen the overrides without retesting.

Both callers expect Node streams. `tar` 8 creates Web streams and extracts from a file or an input, returning a promise.
`index.cjs` adapts only the methods they use:

- `pacote` 21.5.3 uses `c` for creation and `x` for extraction. Signal `end` only after extraction finishes.
- `node-gyp` 12.4.0 uses `extract` for files and downloads. Drain the entire download for its checksum.

## Installation

Use the checked-in lock with `npm ci`. The root alias `"tar": "file:tools/tar-streams"` links to `@jhipster-sample/tar-streams`
1.0.0, not the upstream package. npm 11.20.0 resolves a differently named file override relative to each parent, leaving
invalid links. The root link and two version-scoped `$tar` references let both callers find the same adapter.
Its dependency is the unmodified registry package `tar` 8.1.9 at `tools/tar-streams/node_modules/tar`. npm checks its
integrity against the root lock. Nothing patches installed code or the npm CLI.

Run `npm ls tar`, `npm ls --all`, `npm ls --all --package-lock-only` and `npm run test:archives`. The last command is also
part of `npm test`. When migrating an older lock, generate the new lock with `npm install --package-lock-only --ignore-scripts`
in a clean copy containing all package manifests and no old lock or installed dependencies. An incremental refresh from the
old layout can point the adapter back to itself. Check the resulting diff and run a clean install and the tests.

## Removal

When a caller's published dependency range and stream API support `tar` 8, remove its override and adapt its resolution test.
Retest package creation, extraction and generator installation for `pacote`, or streamed and file-based builds for `node-gyp`.
When neither needs the adapter, remove the root file dependency, this directory, its formatting selectors, `test:archives`
and its `pretest` invocation. Keep lint and the application test command. Regenerate the lock and rerun all checks.
