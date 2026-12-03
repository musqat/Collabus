import { describe, expect, it } from 'vitest';
import { notificationPath } from './notificationPath';

describe('알림을 누르면 갈 화면', () => {
  it('Task 할당은 Task 화면', () => {
    expect(notificationPath({ type: 'TASK_ASSIGNED', relatedEntityId: 3 })).toBe('/task/3');
  });

  it('Todo 할당 · 마감 임박 · 검수 · 댓글은 Todo 화면', () => {
    for (const type of ['TODO_ASSIGNED', 'TODO_DEADLINE_APPROACHING', 'TODO_COMPLETED',
      'TODO_REVIEW_REQUESTED', 'COMMENT_ADDED']) {
      expect(notificationPath({ type, relatedEntityId: 7 })).toBe('/todo/7');
    }
  });

  it('초대는 워크스페이스 화면', () => {
    expect(notificationPath({ type: 'WORKSPACE_INVITED', relatedEntityId: 2 })).toBe('/workspace/2');
  });

  it('대상이 없거나 모르는 종류면 이동하지 않는다', () => {
    expect(notificationPath({ type: 'TASK_ASSIGNED', relatedEntityId: null })).toBeNull();
    expect(notificationPath({ type: 'SOMETHING', relatedEntityId: 1 })).toBeNull();
  });
});
