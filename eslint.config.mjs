import { defineConfig, globalIgnores } from 'eslint/config';
import nextVitals from 'eslint-config-next/core-web-vitals';
import nextTs from 'eslint-config-next/typescript';

export default defineConfig([
  ...nextVitals, ...nextTs,
  {
    files: ['src/**/*.{ts,tsx}'],
    rules: {
      'no-restricted-syntax': ['error', {
        selector: "JSXAttribute[name.name='style']",
        message: 'Không dùng inline style. Viết CSS trong file .module.scss.',
      }],
    },
  },
  {
    files: ['src/features/**/components/**/*.{ts,tsx}', 'src/app/**/*.{ts,tsx}', 'src/components/**/*.{ts,tsx}'],
    rules: {
      'no-restricted-imports': ['error', {
        paths: ['axios', { name: '@/lib/api-client', message: 'Gọi API qua features/<module>/hooks.ts.' }],
        patterns: ['**/api-client', 'axios/*', '@/features/*/api', '**/api'],
      }],
    },
  },
  globalIgnores(['**/.next/**', 'out/**', 'next-env.d.ts', 'public/mockServiceWorker.js']),
]);
