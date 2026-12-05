import { test, expect } from '@playwright/test'
import { createErrandOrder } from './helpers'
import { settle } from './ui'

const RIDER_PHONE = '13700137001' // 九龙枢纽 rider, id 2 - reserved for errand tests
const PASSWORD = '123456'

test('rider claims errand, picks up and verifies the 4-digit code', async ({ page }) => {
  const { orderId, verifyCode } = await createErrandOrder()
  expect(verifyCode).toMatch(/^\d{4}$/)

  await page.goto('/login')
  await settle(page)
  await page.screenshot({ path: 'e2e/__screenshots__/01-login.png', fullPage: true })

  // rider mode is the default tab
  await page.getByPlaceholder('请输入注册手机号').fill(RIDER_PHONE)
  await page.getByPlaceholder('请输入密码').fill(PASSWORD)
  await page.getByRole('button', { name: '登录', exact: true }).click()

  await expect(page).toHaveURL(/\/errands$/)
  const errandCard = page.locator('.errand-card', { hasText: `#${orderId}` })
  await expect(errandCard).toBeVisible()
  await settle(page)
  await page.screenshot({ path: 'e2e/__screenshots__/02-errand-hall.png', fullPage: true })

  await errandCard.getByRole('button', { name: '接单' }).click()
  await page.locator('.el-message-box').getByRole('button', { name: '确认接单' }).click()

  await expect(page).toHaveURL(/\/errands\/mine$/)
  const mineCard = page.locator('.errand-card', { hasText: `#${orderId}` })
  await expect(mineCard).toBeVisible()
  await expect(mineCard.getByText('已接单')).toBeVisible()
  await settle(page)
  await page.screenshot({ path: 'e2e/__screenshots__/03-errand-mine.png', fullPage: true })

  await mineCard.getByRole('button', { name: '确认取货' }).click()
  await page.locator('.el-message-box').getByRole('button', { name: '确认取货' }).click()
  await expect(mineCard.getByText('配送中')).toBeVisible()

  await mineCard.getByRole('button', { name: '核销送达' }).click()
  const dialog = page.locator('.el-dialog')
  await expect(dialog).toBeVisible()
  await dialog.locator('input').fill(verifyCode)
  await settle(page)
  await page.screenshot({ path: 'e2e/__screenshots__/04-verify-code.png', fullPage: true })
  await dialog.getByRole('button', { name: '确认送达' }).click()

  await expect(mineCard.getByText('已送达')).toBeVisible()
  await settle(page)
  await page.screenshot({ path: 'e2e/__screenshots__/08-errand-delivered.png', fullPage: true })
})

test('wrong verify code is rejected', async ({ page }) => {
  const { orderId, verifyCode } = await createErrandOrder()

  // prepare the order to ERRAND_IN_TRANSIT directly through the API
  const res = await fetch(`http://localhost:8080/api/login/RiderLogin`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ phone: RIDER_PHONE, password: PASSWORD }),
  })
  const session = (await res.json()) as { UserID: number; token: string }
  const auth = { Authorization: `Bearer ${session.token}`, 'Content-Type': 'application/json' }
  await fetch(`http://localhost:8080/api/orders/errands/${orderId}/claim`, { method: 'POST', headers: auth })
  await fetch(`http://localhost:8080/api/orders/errands/${orderId}/pickup`, { method: 'PUT', headers: auth })

  await page.goto('/login')
  await page.getByPlaceholder('请输入注册手机号').fill(RIDER_PHONE)
  await page.getByPlaceholder('请输入密码').fill(PASSWORD)
  await page.getByRole('button', { name: '登录', exact: true }).click()
  await expect(page).toHaveURL(/\/errands$/)
  await page.goto('/errands/mine')

  const card = page.locator('.errand-card', { hasText: `#${orderId}` })
  await expect(card).toBeVisible()
  await card.getByRole('button', { name: '核销送达' }).click()
  await page.locator('.el-dialog input').fill('0000')
  await page.locator('.el-dialog').getByRole('button', { name: '确认送达' }).click()

  await expect(page.locator('.el-message')).toContainText('核销码错误')
  await expect(card.getByText('配送中')).toBeVisible()

  // cleanup: close the order so the shared seed rider is not left BUSY
  await fetch(`http://localhost:8080/api/orders/errands/${orderId}/deliver`, {
    method: 'PUT',
    headers: auth,
    body: JSON.stringify({ verifyCode }),
  })
})
