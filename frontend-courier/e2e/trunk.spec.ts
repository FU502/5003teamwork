import { test, expect } from '@playwright/test'
import { prepareTrunkOrder, TEST_PASSWORD } from './helpers'
import { settle } from './ui'

test('trunk rider batches an order and confirms the station handover', async ({ page }) => {
  const { orderId, phone, nextStation, finalStation } = await prepareTrunkOrder()

  await page.goto('/login')
  // rider mode is the default tab
  await page.getByPlaceholder('Registered phone number').fill(phone)
  await page.getByPlaceholder('Password').fill(TEST_PASSWORD)
  await page.getByRole('button', { name: 'Sign in', exact: true }).click()
  await expect(page).toHaveURL(/\/errands$/)

  await page.getByRole('link', { name: 'Trunk' }).click()
  await expect(page).toHaveURL(/\/trunk$/)

  // choose the immediate next station of the prepared order
  await page.locator('.el-select').first().click()
  await page.locator('.el-select-dropdown__item', { hasText: nextStation }).first().click()

  const row = page.locator('.trunk-row', { hasText: `#${orderId}` })
  await expect(row).toBeVisible()
  await settle(page)
  await page.screenshot({ path: 'e2e/__screenshots__/11-trunk-hall.png', fullPage: true })

  await row.click()
  await page.getByRole('button', { name: /Take selected/ }).click()
  await page.locator('.el-message-box').getByRole('button', { name: 'Take', exact: true }).click()

  const tripCard = page.locator('.trip-card')
  await expect(tripCard).toBeVisible()
  await expect(tripCard).toContainText(`#${orderId}`)
  await settle(page)
  await page.screenshot({ path: 'e2e/__screenshots__/12-trunk-trip.png', fullPage: true })

  await page.getByRole('button', { name: 'Confirm delivery' }).click()
  await page.locator('.el-message-box').getByRole('button', { name: 'Confirm delivery' }).click()

  await expect(page.locator('.trip-card')).toHaveCount(0)
  await settle(page)
  await page.screenshot({ path: 'e2e/__screenshots__/13-trunk-delivered.png', fullPage: true })

  // the rider has moved to the next station and can take the following leg
  await page.locator('.el-select').first().click()
  await page.locator('.el-select-dropdown__item', { hasText: finalStation }).first().click()
  await expect(page.locator('.trunk-row', { hasText: `#${orderId}` })).toBeVisible()
})
