import { test, expect } from '@playwright/test'
import { settle } from './ui'

const PASSWORD = 'Demo5003!'

test('register a new rider from the rider app, then sign in', async ({ page }) => {
  const phone = `18${String(Date.now()).slice(-9)}`

  await page.goto('/login')
  await page.getByRole('tab', { name: 'Register' }).click()

  // account type defaults to "Errand Rider"; station defaults to the first one
  await page.getByPlaceholder('e.g. 19001000009').fill(phone)
  await page.getByPlaceholder('Password').fill(PASSWORD)
  await page.getByPlaceholder('Your name').fill('New Rider')
  await settle(page)
  await page.screenshot({ path: 'e2e/__screenshots__/10-register.png', fullPage: true })

  await page.getByRole('button', { name: 'Create account' }).click()

  await expect(page.locator('.el-message').last()).toContainText('Account created')
  // the login form is prefilled with the new account
  await expect(page.getByPlaceholder('Registered phone number')).toHaveValue(phone)
  await expect(page.getByRole('button', { name: 'Sign in', exact: true })).toBeVisible()

  await page.getByRole('button', { name: 'Sign in', exact: true }).click()
  await expect(page).toHaveURL(/\/errands$/)
  await expect(page.getByRole('heading', { name: 'Errand Hall' })).toBeVisible()
})

test('registering the same phone twice shows the backend error', async ({ page }) => {
  const phone = `18${String(Date.now()).slice(-9)}`

  const register = async () => {
    await page.goto('/login')
    await page.getByRole('tab', { name: 'Register' }).click()
    await page.getByPlaceholder('e.g. 19001000009').fill(phone)
    await page.getByPlaceholder('Password').fill(PASSWORD)
    await page.getByRole('button', { name: 'Create account' }).click()
  }

  await register()
  await expect(page.locator('.el-message').last()).toContainText('Account created')

  await register()
  await expect(page.locator('.el-message').last()).toContainText('already registered')
})
