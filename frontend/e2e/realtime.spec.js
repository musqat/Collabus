import { request } from '@playwright/test';
import { test, expect, seedWorkspace, ACCOUNTS } from './fixtures';

const API = process.env.API_URL ?? 'http://localhost:8080';

// 화면 밖에서 API 로 Task 하나 생성
async function createTaskByApi(workspaceId, title) {
  const api = await request.newContext({ baseURL: API });
  const auth = await api.post('/api/users/login', {
    data: { email: ACCOUNTS.master.email, password: ACCOUNTS.master.password },
  });
  const token = (await auth.json()).data.accessToken;
  await api.post('/api/tasks', {
    headers: { Authorization: `Bearer ${token}` },
    data: { workspaceId, title, description: 'realtime', dueDate: '2030-12-31' },
  });
  await api.dispose();
}

test.describe('보드 실시간 반영', () => {
  test('다른 곳에서 만든 Task 가 새로고침 없이 목록에 나타난다', async ({ loggedIn: page }) => {
    const { workspaceId } = await seedWorkspace();
    await page.goto(`/workspace/${workspaceId}`);
    await expect(page.getByRole('heading', { name: /e2e-task-/ })).toBeVisible();

    const title = `realtime-${Date.now()}`;
    await createTaskByApi(workspaceId, title);

    // 30초 주기 새로고침보다 짧은 대기
    await expect(page.getByRole('heading', { name: title })).toBeVisible({ timeout: 5000 });
  });
});
