const { test, expect, chromium } = require('@playwright/test')
const { existsSync } = require('fs')

const browserAvailable = existsSync(process.env.PLAYWRIGHT_CHROMIUM_EXECUTABLE_PATH || chromium.executablePath())

test.skip(!browserAvailable, 'Playwright browser binary is not installed in current environment')

test('@smoke login page should render username/password form', async ({ page }) => {
  await page.goto('/login')
  await expect(page).toHaveURL(/\/login/)

  const inputCount = await page.locator('input').count()
  expect(inputCount).toBeGreaterThanOrEqual(2)
})

test('@smoke login sends credentials without an existing bearer token', async ({ page, context }) => {
  await page.route('**/dev-api/**', async route => {
    const url = new URL(route.request().url())
    if (url.pathname.endsWith('/captchaImage')) {
      await route.fulfill({ json: { code: 200, captchaOnOff: false } })
    } else if (url.pathname.endsWith('/login')) {
      await route.fulfill({ json: { code: 500, msg: 'Test login rejected' } })
    } else {
      await route.abort()
    }
  })

  await page.goto('/login')
  await expect(page.locator('.login-code-img')).toHaveCount(0)
  await context.addCookies([{ name: 'Admin-Token', value: 'test-token', url: 'http://127.0.0.1:8081' }])
  await page.locator('.login-form input[type="text"]').first().fill('test-user')
  await page.locator('.login-form input[type="password"]').fill('test-password')
  const requestPromise = page.waitForRequest(request => request.url().endsWith('/dev-api/login') && request.method() === 'POST')
  await page.locator('.login-form button').click()
  const request = await requestPromise
  expect(request.headers().authorization).toBeUndefined()
  expect(request.postDataJSON()).toMatchObject({ username: 'test-user', password: 'test-password' })
})
