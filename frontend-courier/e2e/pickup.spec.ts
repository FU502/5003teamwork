import { test, expect } from '@playwright/test'
import { preparePendingPickupOrder, TEST_PASSWORD } from './helpers'
import { settle } from './ui'

test.describe('logistics last-mile (courier)', () => {
  test('login -> hall -> take order -> complete pickup', async ({ page }) => {
    const { orderId, phone } = await preparePendingPickupOrder()

    await page.goto('/login')
    await page.getByRole('button', { name: /Last-mile Courier/ }).click()
    await page.getByPlaceholder('Registered phone number').fill(phone)
    await page.getByPlaceholder('Password').fill(TEST_PASSWORD)
    await page.getByRole('button', { name: 'Sign in', exact: true }).click()

    await expect(page).toHaveURL(/\/hall$/)
    await expect(page.getByRole('heading', { name: /Workbench/ })).toBeVisible()

    const orderCard = page.locator('.order-card', { hasText: `#${orderId}` })
    await expect(orderCard).toBeVisible()
    await settle(page)
    await page.screenshot({ path: 'e2e/__screenshots__/05-logistics-hall.png', fullPage: true })

    await orderCard.getByRole('button', { name: 'Take pickup order' }).click()
    await page.locator('.el-message-box').getByRole('button', { name: 'Take', exact: true }).click()

    await expect(page).toHaveURL(/\/tasks$/)
    const taskCard = page.locator('.task-card', { hasText: `Order #${orderId}` })
    await expect(taskCard).toBeVisible()

    await taskCard.getByRole('button', { name: 'Complete pickup' }).click()
    await page.locator('.el-message-box').getByRole('button', { name: 'Complete pickup' }).click()

    await expect(page.locator('.task-card', { hasText: `Order #${orderId}` })).toHaveCount(0)
    await settle(page)
    await page.screenshot({ path: 'e2e/__screenshots__/09-logistics-tasks-empty.png', fullPage: true })
  })

  test('wrong password returns the backend message and stays on the login page', async ({ page }) => {
    await page.goto('/login')
    await page.getByRole('button', { name: /Last-mile Courier/ }).click()
    await page.getByPlaceholder('Registered phone number').fill('19900000000')
    await page.getByPlaceholder('Password').fill('definitely-wrong')
    await page.getByRole('button', { name: 'Sign in', exact: true }).click()

    await expect(page.locator('.el-message')).toContainText('Invalid phone number or password')
    await expect(page).toHaveURL(/\/login$/)
  })
})
