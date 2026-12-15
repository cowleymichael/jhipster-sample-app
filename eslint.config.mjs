import angular from '@angular-eslint/eslint-plugin';
import js from '@eslint/js';
import { defineConfig } from 'eslint/config';
import prettier from 'eslint-config-prettier/flat';
import cypress from 'eslint-plugin-cypress';
import globals from 'globals';
import ts from 'typescript-eslint';

// Keep the NgModule lifecycle and metadata checks; the new Angular preset assumes standalone components.
const angularRules = {
  '@angular-eslint/component-class-suffix': 'error',
  '@angular-eslint/contextual-lifecycle': 'error',
  '@angular-eslint/directive-class-suffix': 'error',
  '@angular-eslint/no-empty-lifecycle-method': 'error',
  '@angular-eslint/no-input-rename': 'error',
  '@angular-eslint/no-inputs-metadata-property': 'error',
  '@angular-eslint/no-output-native': 'error',
  '@angular-eslint/no-output-on-prefix': 'error',
  '@angular-eslint/no-output-rename': 'error',
  '@angular-eslint/no-outputs-metadata-property': 'error',
  '@angular-eslint/use-lifecycle-interface': 'warn',
  '@angular-eslint/use-pipe-transform-interface': 'error',
  '@angular-eslint/component-selector': ['error', { type: 'element', prefix: 'jhi', style: 'kebab-case' }],
  '@angular-eslint/directive-selector': ['error', { type: 'attribute', prefix: 'jhi', style: 'camelCase' }],
  '@angular-eslint/relative-url-prefix': 'error',
  'no-restricted-syntax': [
    'error',
    {
      selector: 'ClassDeclaration:has(MethodDefinition[key.name="ngDoCheck"]):has(MethodDefinition[key.name="ngOnChanges"])',
      message: 'Do not implement ngDoCheck and ngOnChanges on the same class.',
    },
    {
      selector: 'Decorator > CallExpression[callee.name=/^(Component|Directive)$/] > ObjectExpression > Property[key.name="host"]',
      message: 'Use host bindings instead of the host metadata property.',
    },
  ],
};

const cypressTests = ['src/test/javascript/cypress/**/*.ts'];

export default defineConfig(
  {
    ignores: ['**/node_modules/**', 'src/main/docker/**', 'target/**', 'build/**', 'node/**', 'postcss.config.js'],
  },
  {
    files: ['**/*.{js,cjs,mjs}'],
    extends: [js.configs.recommended, prettier],
    languageOptions: { globals: { ...globals.node, ...globals.browser } },
  },
  {
    files: ['**/*.ts'],
    ignores: cypressTests,
    extends: [js.configs.recommended, ts.configs.recommendedTypeChecked, prettier],
    plugins: { '@angular-eslint': angular },
    languageOptions: {
      globals: { ...globals.browser, ...globals.commonjs },
      parserOptions: { project: ['./tsconfig.app.json', './src/test/javascript/cypress/tsconfig.json', './tsconfig.spec.json'] },
    },
    rules: {
      ...angularRules,
      '@typescript-eslint/no-empty-object-type': ['error', { allowObjectTypes: 'always' }],
      '@typescript-eslint/explicit-function-return-type': ['error', { allowExpressions: true }],
      '@typescript-eslint/explicit-module-boundary-types': 'off',
      '@typescript-eslint/member-ordering': [
        'error',
        {
          default: [
            'public-static-field',
            'protected-static-field',
            'private-static-field',
            'public-instance-field',
            'protected-instance-field',
            'private-instance-field',
            'constructor',
            'public-static-method',
            'protected-static-method',
            'private-static-method',
            'public-instance-method',
            'protected-instance-method',
            'private-instance-method',
          ],
        },
      ],
      '@typescript-eslint/no-explicit-any': 'off',
      '@typescript-eslint/no-floating-promises': 'off',
      '@typescript-eslint/no-non-null-assertion': 'off',
      '@typescript-eslint/parameter-properties': ['warn', { allow: ['public', 'private', 'protected'] }],
      '@typescript-eslint/no-shadow': 'error',
      '@typescript-eslint/no-unnecessary-condition': 'error',
      '@typescript-eslint/no-unsafe-argument': 'off',
      '@typescript-eslint/no-unsafe-assignment': 'off',
      '@typescript-eslint/no-unsafe-call': 'off',
      '@typescript-eslint/no-unsafe-member-access': 'off',
      '@typescript-eslint/prefer-nullish-coalescing': 'error',
      '@typescript-eslint/prefer-optional-chain': 'error',
      '@typescript-eslint/unbound-method': 'off',
      'arrow-body-style': 'error',
      curly: 'error',
      eqeqeq: ['error', 'always', { null: 'ignore' }],
      'guard-for-in': 'error',
      'no-bitwise': 'error',
      'no-caller': 'error',
      'no-console': ['error', { allow: ['warn', 'error'] }],
      'no-eval': 'error',
      'no-labels': 'error',
      'no-new': 'error',
      'no-new-wrappers': 'error',
      'object-shorthand': ['error', 'always', { avoidExplicitReturnArrows: true }],
      radix: 'error',
      'spaced-comment': ['warn', 'always'],
    },
  },
  {
    files: cypressTests,
    extends: [js.configs.recommended, ts.configs.recommended, cypress.configs.recommended],
    rules: { '@typescript-eslint/no-namespace': ['error', { allowDeclarations: true }] },
  }
);
