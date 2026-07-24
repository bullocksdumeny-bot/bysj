import { test, expect } from '@playwright/test'

test('AI workflow entry is reachable without exposing provider credentials', async ({ page }) => {
  await page.goto('/login')
  await expect(page).toHaveURL(/login/)
  await expect(page.locator('body')).not.toContainText('Authorization')
  await expect(page.locator('body')).not.toContainText('AI_API_KEY')
})
