import { defineConfig } from 'eslint/config';
import graylog from 'eslint-config-graylog';

export default defineConfig([
  {
    extends: [graylog],
  },
  {
    files: ['docs/**'],
    rules: {
      'graylog/no-literal-product-name': 'off',
    },
  },
]);
