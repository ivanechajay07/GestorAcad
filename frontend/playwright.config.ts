import { existsSync } from 'node:fs';
import { defineConfig, devices } from '@playwright/test';

/**
 * Configuración de E2E.
 *
 * En local reutiliza Google Chrome instalado en el sistema para no descargar
 * navegadores. En CI usa el Chromium que instala el propio workflow con
 * `npx playwright install --with-deps chromium`.
 */
const baseURL = process.env.E2E_BASE_URL || 'http://localhost:3010';
const isCI = Boolean(process.env.CI);

const systemChromeCandidates = [
  process.env.CHROME_PATH,
  process.platform === 'win32' ? 'C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe' : undefined,
  process.platform === 'win32' ? 'C:\\Program Files (x86)\\Google\\Chrome\\Application\\chrome.exe' : undefined,
  process.platform === 'darwin' ? '/Applications/Google Chrome.app/Contents/MacOS/Google Chrome' : undefined,
  '/usr/bin/google-chrome',
  '/usr/bin/google-chrome-stable',
].filter((candidate): candidate is string => Boolean(candidate));

const useSystemChrome = !isCI && systemChromeCandidates.some((candidate) => existsSync(candidate));

export default defineConfig({
  testDir: './e2e',
  globalSetup: './e2e/global-setup.ts',
  timeout: 45_000,
  expect: {
    timeout: 15_000,
  },
  workers: 1,
  fullyParallel: false,
  retries: isCI ? 1 : 0,
  forbidOnly: isCI,
  reporter: [
    ['list'],
    ['html', { open: 'never' }],
  ],
  use: {
    baseURL,
    trace: 'on-first-retry',
    screenshot: 'only-on-failure',
    video: 'off',
  },
  projects: [
    {
      name: 'chromium',
      use: {
        ...devices['Desktop Chrome'],
        viewport: { width: 1440, height: 900 },
        ...(useSystemChrome ? { channel: 'chrome' as const } : {}),
      },
    },
  ],
});
