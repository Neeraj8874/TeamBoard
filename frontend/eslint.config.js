// @ts-check
import js from '@eslint/js';
import importPlugin from 'eslint-plugin-import';
import jsxA11y from 'eslint-plugin-jsx-a11y';
import reactHooks from 'eslint-plugin-react-hooks';
import reactRefresh from 'eslint-plugin-react-refresh';
import globals from 'globals';
import tseslint from 'typescript-eslint';

const FEATURES = [
  'auth',
  'orgs',
  'members',
  'projects',
  'tasks',
  'api-keys',
  'audit',
  'account-security',
  'admin',
];

/**
 * Architecture rules (spec): a feature may import from `shared/` but never from another feature's
 * internals, and `shared/` may import from no feature (nor from `app/`). Only `app/` composes
 * features into routes.
 */
const architectureZones = [
  ...FEATURES.map((feature) => ({
    target: `./src/features/${feature}`,
    from: './src/features',
    except: [`./${feature}`],
    message: `features/${feature} must not import another feature; move shared code to src/shared.`,
  })),
  {
    target: './src/shared',
    from: ['./src/features', './src/app'],
    message: 'shared/ is the bottom layer: it must not import features or app.',
  },
  ...FEATURES.map((feature) => ({
    target: `./src/features/${feature}`,
    from: './src/app',
    message: 'Features must not import the app shell.',
  })),
];

export default tseslint.config(
  {
    ignores: [
      'dist',
      'node_modules',
      'coverage',
      'playwright-report',
      'test-results',
      'src/shared/api/schema.d.ts',
    ],
  },
  js.configs.recommended,
  ...tseslint.configs.strictTypeChecked,
  ...tseslint.configs.stylisticTypeChecked,
  jsxA11y.flatConfigs.strict,
  {
    languageOptions: {
      ecmaVersion: 2022,
      globals: globals.browser,
      parserOptions: { projectService: true, tsconfigRootDir: import.meta.dirname },
    },
    plugins: {
      'react-hooks': reactHooks,
      'react-refresh': reactRefresh,
      import: importPlugin,
    },
    settings: {
      'import/resolver': { typescript: { project: './tsconfig.json' }, node: true },
    },
    rules: {
      ...reactHooks.configs.recommended.rules,
      'react-refresh/only-export-components': ['warn', { allowConstantExport: true }],
      'import/no-restricted-paths': ['error', { zones: architectureZones }],
      'import/no-cycle': 'error',
      'no-restricted-globals': [
        'error',
        {
          name: 'localStorage',
          message: 'Tokens and user data must never be persisted in the browser (spec).',
        },
        {
          name: 'sessionStorage',
          message: 'Tokens and user data must never be persisted in the browser (spec).',
        },
      ],
      'no-restricted-properties': [
        'error',
        { object: 'window', property: 'localStorage', message: 'No browser storage (spec).' },
        { object: 'window', property: 'sessionStorage', message: 'No browser storage (spec).' },
        {
          object: 'document',
          property: 'cookie',
          message: 'Cookies are HttpOnly; never read them.',
        },
      ],
      '@typescript-eslint/restrict-template-expressions': ['error', { allowNumber: true }],
      '@typescript-eslint/no-confusing-void-expression': ['error', { ignoreArrowShorthand: true }],
      '@typescript-eslint/no-misused-promises': [
        'error',
        { checksVoidReturn: { attributes: false } },
      ],
    },
  },
  {
    files: ['**/*.test.{ts,tsx}', 'src/test/**', 'e2e/**'],
    rules: {
      // Tests may inspect browser storage to prove that nothing is stored there.
      'no-restricted-globals': 'off',
      'no-restricted-properties': 'off',
      '@typescript-eslint/no-non-null-assertion': 'off',
      '@typescript-eslint/unbound-method': 'off',
    },
  },
  {
    files: ['*.config.{js,ts}', 'scripts/**', 'e2e/**'],
    languageOptions: { globals: globals.node },
  },
  { files: ['**/*.{js,mjs}'], ...tseslint.configs.disableTypeChecked },
  {
    // Context modules deliberately export their provider together with its hooks.
    files: ['src/shared/auth/**', 'src/shared/components/FormError.tsx'],
    rules: { 'react-refresh/only-export-components': 'off' },
  },
);
