import { test, expect } from '@playwright/test'
import { preparePendingPickupOrder } from './helpers'
import { settle } from './ui'

const COURIER_PHONE = '13900139002' // 中环站 courier, id 3
const PASSWORD = '123456'

test.describe('logistics last-mile (courier)', () => {
  test('login -> hall -> take order -> complete pickup', async ({ page }) => {
    const orderId = await preparePendingPickupOrder()

    await page.goto('/login')
    await page.getByRole('button', { name: /末端跑腿员/ }).click()
    await page.getByPlaceholder('请输入注册手机号').fill(COURIER_PHONE)
    await page.getByPlaceholder('请输入密码').fill(PASSWORD)
    await page.getByRole('button', { name: '登录', exact: true }).click()

    await expect(page).toHaveURL(/\/hall$/)
    await expect(page.getByRole('heading', { name: /工作台/ })).toBeVisible()

    const orderCard = page.locator('.order-card', { hasText: `#${orderId}` })
    await expect(orderCard).toBeVisible()
    await settle(page)
    await page.screenshot({ path: 'e2e/__screenshots__/05-logistics-hall.png', fullPage: true })

    await orderCard.getByRole('button', { name: '接取件单' }).click()
    await page.locator('.el-message-box').getByRole('button', { name: '确认接单' }).click()

    await expect(page).toHaveURL(/\/tasks$/)
    const taskCard = page.locator('.task-card', { hasText: `订单 #${orderId}` })
    await expect(taskCard).toBeVisible()

    await taskCard.getByRole('button', { name: '完成取件' }).click()
    await page.locator('.el-message-box').getByRole('button', { name: '完成取件' }).click()

    await expect(page.locator('.task-card', { hasText: `订单 #${orderId}` })).toHaveCount(0)
    await settle(page)
    await page.screenshot({ path: 'e2e/__screenshots__/09-logistics-tasks-empty.png', fullPage: true })
  })
})
