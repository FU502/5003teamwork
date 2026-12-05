import type { Page } from '@playwright/test'

/**
 * Waits until Element Plus overlays are gone.
 * Screenshots are part of the deliverable, so they should not contain a
 * half-faded confirm dialog or a toast.
 */
export async function settle(page: Page): Promise<void> {
  await page
    .locator('.el-message-box')
    .waitFor({ state: 'hidden', timeout: 5_000 })
    .catch(() => undefined)
  await page
    .locator('.el-message')
    .waitFor({ state: 'hidden', timeout: 6_000 })
    .catch(() => undefined)
}
