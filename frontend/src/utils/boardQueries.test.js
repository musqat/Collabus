import { describe, expect, it } from 'vitest';
import { isBoardQuery, workspaceTopic } from './boardQueries';

describe('보드 변경 때 다시 불러올 쿼리', () => {
  it('Task · Todo 목록과 상세, 진행률은 다시 불러온다', () => {
    expect(isBoardQuery(['tasks', '3', 0, '', 'createdAt,desc'])).toBe(true);
    expect(isBoardQuery(['task', '5'])).toBe(true);
    expect(isBoardQuery(['todos', '5', null, 0])).toBe(true);
    expect(isBoardQuery(['workspace-progress', '3'])).toBe(true);
    expect(isBoardQuery(['task-histories', '5', 0, 20])).toBe(true);
  });

  it('알림 · 워크스페이스 목록 · 댓글은 그대로 둔다', () => {
    expect(isBoardQuery(['notifications', 'recent'])).toBe(false);
    expect(isBoardQuery(['workspaces', 0])).toBe(false);
    expect(isBoardQuery(['todo-comments', '9', 0])).toBe(false);
  });

  it('워크스페이스 주소', () => {
    expect(workspaceTopic(3)).toBe('/topic/workspaces/3');
  });
});
