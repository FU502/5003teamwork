import { test, expect } from '@playwright/test'
import { preparePendingDeliveryOrder, TEST_PASSWORD } from './helpers'
import { settle } from './ui'

test('login -> delivery tab -> take order -> confirm delivered', async ({ page }) => {
  const { orderId, phone } = await preparePendingDeliveryOrder()

  await page.goto('/login')
  await page.getByRole('button', { name: /Last-mile Courier/ }).click()
  await page.getByPlaceholder('Registered phone number').fill(phone)
  await page.getByPlaceholder('Password').fill(TEST_PASSWORD)
  await page.getByRole('button', { name: 'Sign in', exact: true }).click()

  await expect(page).toHaveURL(/\/hall$/)
  await page.getByRole('tab', { name: /Delivery/ }).click()

  const orderCard = page.locator('.order-card', { hasText: `#${orderId}` })
  await expect(orderCard).toBeVisible()
  await expect(orderCard.getByText('Deliver to customer', { exact: true })).toBeVisible()
  await settle(page)
  await page.screenshot({ path: 'e2e/__screenshots__/06-delivery-hall.png', fullPage: true })

  await orderCard.getByRole('button', { name: 'Take delivery order' }).click()
  await page.locator('.el-message-box').getByRole('button', { name: 'Take', exact: true }).click()

  await expect(page).toHaveURL(/\/tasks$/)
  const taskCard = page.locator('.task-card', { hasText: `Order #${orderId}` })
  await expect(taskCard).toBeVisible()

  await taskCard.getByRole('button', { name: 'Confirm delivery' }).click()
  await page.locator('.el-message-box').getByRole('button', { name: 'Confirm delivery' }).click()

  await expect(page.locator('.task-card', { hasText: `Order #${orderId}` })).toHaveCount(0)
  await settle(page)
  await page.screenshot({ path: 'e2e/__screenshots__/07-delivered.png', fullPage: true })
})
