import { test, expect } from '@playwright/test'
import { preparePendingDeliveryOrder } from './helpers'
import { settle } from './ui'

const COURIER_PHONE = '13900139003' // 铜锣湾站 courier, id 4
const PASSWORD = '123456'

test('login -> delivery tab -> take order -> confirm delivered', async ({ page }) => {
  const orderId = await preparePendingDeliveryOrder()

  await page.goto('/login')
  await page.getByRole('button', { name: /末端跑腿员/ }).click()
  await page.getByPlaceholder('请输入注册手机号').fill(COURIER_PHONE)
  await page.getByPlaceholder('请输入密码').fill(PASSWORD)
  await page.getByRole('button', { name: '登录', exact: true }).click()

  await expect(page).toHaveURL(/\/hall$/)
  await page.getByRole('tab', { name: /待送货/ }).click()

  const orderCard = page.locator('.order-card', { hasText: `#${orderId}` })
  await expect(orderCard).toBeVisible()
  await expect(orderCard.getByText('送货到家', { exact: true })).toBeVisible()
  await settle(page)
  await page.screenshot({ path: 'e2e/__screenshots__/06-delivery-hall.png', fullPage: true })

  await orderCard.getByRole('button', { name: '接送货单' }).click()
  await page.locator('.el-message-box').getByRole('button', { name: '确认接单' }).click()

  await expect(page).toHaveURL(/\/tasks$/)
  const taskCard = page.locator('.task-card', { hasText: `订单 #${orderId}` })
  await expect(taskCard).toBeVisible()

  await taskCard.getByRole('button', { name: '确认送达' }).click()
  await page.locator('.el-message-box').getByRole('button', { name: '确认送达' }).click()

  await expect(page.locator('.task-card', { hasText: `订单 #${orderId}` })).toHaveCount(0)
  await settle(page)
  await page.screenshot({ path: 'e2e/__screenshots__/07-delivered.png', fullPage: true })
})
