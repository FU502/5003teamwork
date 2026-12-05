import { test, expect } from '@playwright/test'
import { preparePendingPickupOrder } from './helpers'
import { settle } from './ui'

const COURIER_PHONE = '13900139002' // 中环站 courier, id 3
const PASSWORD = '123456'

test.describe('courier pickup flow', () => {
  test('login -> hall -> take order -> complete pickup', async ({ page }) => {
    const orderId = await preparePendingPickupOrder()

    await page.goto('/login')
    await settle(page)
    await page.screenshot({ path: 'e2e/__screenshots__/01-login.png', fullPage: true })

    await page.getByPlaceholder('请输入注册手机号').fill(COURIER_PHONE)
    await page.getByPlaceholder('请输入密码').fill(PASSWORD)
    await page.getByRole('button', { name: '登录', exact: true }).click()

    await expect(page).toHaveURL(/\/hall$/)
    await expect(page.getByRole('heading', { name: '骑手工作台' })).toBeVisible()

    const orderCard = page.locator('.order-card', { hasText: `#${orderId}` })
    await expect(orderCard).toBeVisible()
    await settle(page)
    await page.screenshot({ path: 'e2e/__screenshots__/02-hall.png', fullPage: true })

    await orderCard.getByRole('button', { name: '接取件单' }).click()
    await page.locator('.el-message-box').getByRole('button', { name: '确认接单' }).click()

    await expect(page).toHaveURL(/\/tasks$/)
    const taskCard = page.locator('.task-card', { hasText: `订单 #${orderId}` })
    await expect(taskCard).toBeVisible()
    await settle(page)
    await page.screenshot({ path: 'e2e/__screenshots__/03-tasks.png', fullPage: true })

    await taskCard.getByRole('button', { name: '完成取件' }).click()
    await page.locator('.el-message-box').getByRole('button', { name: '完成取件' }).click()

    await expect(page.locator('.task-card', { hasText: `订单 #${orderId}` })).toHaveCount(0)
    await settle(page)
    await page.screenshot({ path: 'e2e/__screenshots__/04-tasks-empty.png', fullPage: true })
  })

  test('wrong password surfaces the backend message', async ({ page }) => {
    await page.goto('/login')
    await page.getByPlaceholder('请输入注册手机号').fill(COURIER_PHONE)
    await page.getByPlaceholder('请输入密码').fill('wrong-password')
    await page.getByRole('button', { name: '登录', exact: true }).click()

    await expect(page.locator('.el-message')).toContainText('密码错误')
    await expect(page).toHaveURL(/\/login$/)
  })
})
