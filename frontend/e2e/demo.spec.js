import { test, expect } from './fixtures';

test.describe('데모 샌드박스', () => {
  test('데모 버튼을 누르면 나만 쓰는 워크스페이스 세 개로 들어간다', async ({ page }) => {
    await page.goto('/login');
    await page.getByRole('button', { name: '데모 계정으로 둘러보기' }).click();

    await expect(page).toHaveURL(/\/dashboard/);
    for (const name of ['마케팅팀', '개발팀', '디자인팀']) {
      await expect(page.getByRole('main').getByText(name, { exact: true }).first()).toBeVisible();
    }
    await expect(page.getByText(/^데모/).first()).toBeVisible();

    await page.getByRole('button', { name: '사용자 메뉴' }).click();
    await expect(page.getByText('데모 비밀번호')).toBeVisible();
    await expect(page.getByText(/@sandbox\.collabus$/).first()).toBeVisible();
  });

  test('다시 누르면 다른 방문자 계정이 만들어진다', async ({ page }) => {
    const emails = [];
    for (let i = 0; i < 2; i++) {
      await page.goto('/login');
      await page.evaluate(() => localStorage.clear());
      await page.goto('/login');
      await page.getByRole('button', { name: '데모 계정으로 둘러보기' }).click();
      await expect(page).toHaveURL(/\/dashboard/);
      emails.push(await page.evaluate(() => JSON.parse(localStorage.getItem('user')).email));
    }

    expect(emails[0]).toMatch(/@sandbox\.collabus$/);
    expect(emails[1]).not.toBe(emails[0]);
  });
});
