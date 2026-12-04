import { defineConfig } from 'eslint/config';
import graylog from 'eslint-config-graylog';

// Parts of the UI which are completely translated. Extend the list when translating more of them, so they stay that way.
const TRANSLATED_FILES = [
  'src/components/navigation/UserMenu.tsx',
  'src/components/users/UserDetails/PreferencesSection.tsx',
  'src/components/users/UserEdit/PreferencesSection.tsx',
  'src/components/users/languages/**',
  'src/components/welcome/**',
  'src/pages/WelcomePage.tsx',
];

export default defineConfig([
  {
    extends: [graylog],
  },
  {
    files: TRANSLATED_FILES,
    ignores: ['**/*.test.*', '**/*.stories.*', '**/__tests__/**'],
    rules: {
      'graylog/no-untranslated-text': 'error',
    },
  },
  {
    files: ['docs/graylog-luma/**'],
    rules: {
      'graylog/no-literal-product-name': 'off',
    },
  },
]);
