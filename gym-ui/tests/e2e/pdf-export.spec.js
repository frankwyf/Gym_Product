const { test, expect, chromium } = require('@playwright/test')
const { existsSync, readFileSync } = require('fs')
const path = require('path')

test.skip(!existsSync(process.env.PLAYWRIGHT_CHROMIUM_EXECUTABLE_PATH || chromium.executablePath()), 'Playwright browser binary is not installed')

test('@smoke jsPDF exports a canvas image as a PDF', async ({ page }, testInfo) => {
  await page.setContent('<canvas width="160" height="80"></canvas>')
  await page.addScriptTag({ path: path.resolve(__dirname, '../../node_modules/jspdf/dist/jspdf.umd.min.js') })

  const downloadPromise = page.waitForEvent('download')
  await page.evaluate(() => {
    const canvas = document.querySelector('canvas')
    const context = canvas.getContext('2d')
    context.fillStyle = '#336699'
    context.fillRect(0, 0, canvas.width, canvas.height)
    const pdf = new window.jspdf.jsPDF('p', 'mm', 'a4')
    const width = pdf.internal.pageSize.getWidth()
    pdf.addImage(canvas.toDataURL('image/png'), 'PNG', 0, 0, width, canvas.height * width / canvas.width)
    pdf.save('export.pdf')
  })

  const download = await downloadPromise
  const output = testInfo.outputPath('export.pdf')
  await download.saveAs(output)
  expect(download.suggestedFilename()).toBe('export.pdf')
  expect(readFileSync(output).subarray(0, 5).toString()).toBe('%PDF-')
})
