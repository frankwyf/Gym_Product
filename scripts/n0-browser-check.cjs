const { chromium } = require('../gym-ui/node_modules/@playwright/test')
const assert = require('assert')
async function main() {
  const browser = await chromium.launch({
    executablePath: '/Applications/Google Chrome.app/Contents/MacOS/Google Chrome', headless: true
  })
  const page = await browser.newPage()
  const failures = []
  const responses = []
  try {
    page.setDefaultTimeout(15000)
    page.on('console', message => { if (message.type() === 'error') failures.push(message.text().slice(0, 400)) })
    page.on('pageerror', error => failures.push(error.message))
    page.on('response', response => { if (response.url().includes('/ops/v1/')) responses.push(response) })
    await page.goto('http://127.0.0.1:18081/login?redirect=%2Ftool%2Ffacility')
    const form = page.locator('.login-form')
    await form.locator('input[type="text"]').first().fill('fixture-editor')
    await form.locator('input[type="password"]').fill(process.env.N0_FIXTURE_PASSWORD)
    const venue = page.waitForResponse(r => r.url().includes('/ops/v1/venue/getAvailableVenues'))
    await form.locator('button').click()
    const venueResponse = await venue
    assert.equal(venueResponse.status(), 200)
    assert.equal((await venueResponse.json()).code, 1)
    await page.locator('.el-table').first().waitFor()
    await page.getByText('Edit', { exact: true }).first().click()
    let dialog = page.locator('.el-dialog:visible')
    await dialog.waitFor()
    let save = page.waitForResponse(r => r.url().includes('/ops/v1/venue/edit') && r.request().method() === 'PUT')
    await dialog.getByText('Save', { exact: true }).click()
    assert.equal((await save).status(), 200)
    await dialog.waitFor({ state: 'hidden' })
    for (const [route, endpoint] of [
      ['course', '/ops/v1/until/allCourses'],
      ['reservation', '/ops/v1/reservation/page']
    ]) {
      const pending = page.waitForResponse(r => r.url().includes(endpoint) && r.request().method() === 'GET')
      await page.goto('http://127.0.0.1:18081/tool/' + route)
      const response = await pending
      assert.equal(response.status(), 200, route + ' HTTP status')
      assert.equal((await response.json()).code, 1, route + ' business status')
      await page.locator('.el-table').first().waitFor()
      if (route === 'course') {
        await page.getByText('Edit', { exact: true }).first().click()
        dialog = page.locator('.el-dialog:visible')
        await dialog.waitFor()
        save = page.waitForResponse(r => r.url().includes('/ops/v1/until/updateCourse') && r.request().method() === 'PUT')
        await dialog.getByText('Save', { exact: true }).click()
        assert.equal((await save).status(), 200)
        await dialog.waitFor({ state: 'hidden' })
      }
    }
    assert.deepEqual(failures, [])
    console.log('N0 browser login, venue and course edits, and reservation page passed.')
  } catch (error) {
    console.error('Browser check failed:', error.message, JSON.stringify({
      url: page.url(), requests: responses.map(r => r.url()), failures
    }))
    await page.screenshot({ path: require('path').join(__dirname, '../.dev/n0/browser-failure.png') })
    throw error
  } finally { await browser.close() }
}
main().catch(error => { console.error(error.message); process.exitCode = 1 })
