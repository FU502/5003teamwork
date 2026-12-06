import { test, expect } from '@playwright/test'
import { prepareErrandOrder, TEST_PASSWORD } from './helpers'
import { settle } from './ui'

const API = process.env.API_BASE ?? 'http://localhost:8080'

test('rider claims errand, picks up and verifies the 4-digit code', async ({ page }) => {
  const { orderId, verifyCode, phone } = await prepareErrandOrder()
  expect(verifyCode).toMatch(/^\d{4}$/)

  await page.goto('/login')
  await settle(page)
  await page.screenshot({ path: 'e2e/__screenshots__/01-login.png', fullPage: true })

  // rider mode is the default tab
  await page.getByPlaceholder('Registered phone number').fill(phone)
  await page.getByPlaceholder('Password').fill(TEST_PASSWORD)
  await page.getByRole('button', { name: 'Sign in', exact: true }).click()

  await expect(page).toHaveURL(/\/errands$/)
  const errandCard = page.locator('.errand-card', { hasText: `#${orderId}` })
  await expect(errandCard).toBeVisible()
  await settle(page)
  await page.screenshot({ path: 'e2e/__screenshots__/02-errand-hall.png', fullPage: true })

  await errandCard.getByRole('button', { name: 'Accept', exact: true }).click()
  await page.locator('.el-message-box').getByRole('button', { name: 'Accept', exact: true }).click()

  await expect(page).toHaveURL(/\/errands\/mine$/)
  const mineCard = page.locator('.errand-card', { hasText: `#${orderId}` })
  await expect(mineCard).toBeVisible()
  await expect(mineCard.getByText('Accepted')).toBeVisible()
  await settle(page)
  await page.screenshot({ path: 'e2e/__screenshots__/03-errand-mine.png', fullPage: true })

  await mineCard.getByRole('button', { name: 'Confirm pickup' }).click()
  await page.locator('.el-message-box').getByRole('button', { name: 'Confirm pickup' }).click()
  await expect(mineCard.getByText('In transit')).toBeVisible()

  await mineCard.getByRole('button', { name: 'Verify & deliver' }).click()
  const dialog = page.locator('.el-dialog')
  await expect(dialog).toBeVisible()
  await dialog.locator('input').fill(verifyCode)
  await settle(page)
  await page.screenshot({ path: 'e2e/__screenshots__/04-verify-code.png', fullPage: true })
  await dialog.getByRole('button', { name: 'Confirm delivery' }).click()

  await expect(mineCard.getByText('Delivered')).toBeVisible()
  await settle(page)
  await page.screenshot({ path: 'e2e/__screenshots__/08-errand-delivered.png', fullPage: true })
})

test('wrong verify code is rejected and the order stays in transit', async ({ page }) => {
  const { orderId, verifyCode, phone, rider } = await prepareErrandOrder()

  // drive the order to ERRAND_IN_TRANSIT through the API
  const auth = { Authorization: `Bearer ${rider.token}`, 'Content-Type': 'application/json' }
  const claim = await fetch(`${API}/api/orders/errands/${orderId}/claim`, {
    method: 'POST',
    headers: auth,
  })
  expect(claim.ok).toBeTruthy()
  const pickup = await fetch(`${API}/api/orders/errands/${orderId}/pickup`, {
    method: 'PUT',
    headers: auth,
  })
  expect(pickup.ok).toBeTruthy()

  await page.goto('/login')
  await page.getByPlaceholder('Registered phone number').fill(phone)
  await page.getByPlaceholder('Password').fill(TEST_PASSWORD)
  await page.getByRole('button', { name: 'Sign in', exact: true }).click()
  await expect(page).toHaveURL(/\/errands$/)
  await page.goto('/errands/mine')

  const card = page.locator('.errand-card', { hasText: `#${orderId}` })
  await expect(card).toBeVisible()
  await card.getByRole('button', { name: 'Verify & deliver' }).click()
  await page.locator('.el-dialog input').fill('0000')
  await page.locator('.el-dialog').getByRole('button', { name: 'Confirm delivery' }).click()

  await expect(page.locator('.el-message')).toContainText('Invalid verification code')
  await expect(card.getByText('In transit')).toBeVisible()

  // cleanup: close the order so the rider is not left BUSY
  await fetch(`${API}/api/orders/errands/${orderId}/deliver`, {
    method: 'PUT',
    headers: auth,
    body: JSON.stringify({ verifyCode }),
  })
})
