import { request } from '@playwright/test';
import { test, expect, seedWorkspace, ACCOUNTS } from './fixtures';

const API = process.env.API_URL ?? 'http://localhost:8080';

// API 로 Task 제목 변경
async function renameTask(taskId, title) {
  const api = await request.newContext({ baseURL: API });
  const auth = await api.post('/api/users/login', {
    data: { email: ACCOUNTS.master.email, password: ACCOUNTS.master.password },
  });
  const headers = { Authorization: `Bearer ${(await auth.json()).data.accessToken}` };
  const task = (await (await api.get(`/api/tasks/${taskId}`, { headers })).json()).data;
  await api.patch(`/api/tasks/${taskId}`, {
    headers,
    data: { title, description: task.description, dueDate: task.dueDate, version: task.version },
  });
  await api.dispose();
}

test.describe('Task 변경 이력', () => {
  test('제목을 바꾸면 변경 이력 탭에 전후 값과 바꾼 사람이 나온다', async ({ loggedIn: page }) => {
    const { taskId } = await seedWorkspace();
    const title = `renamed-${Date.now()}`;
    await renameTask(taskId, title);

    await page.goto(`/task/${taskId}`);
    await page.getByRole('button', { name: '변경 이력' }).click();

    const row = page.getByRole('listitem').filter({ hasText: '제목 변경' });
    await expect(row).toContainText(`→ ${title}`);
    await expect(row).toContainText(ACCOUNTS.master.displayName);
  });
});
