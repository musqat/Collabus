import { describe, expect, it } from 'vitest';
import { describeHistory } from './taskHistory';

describe('Task 변경 이력 문구', () => {
  it('전후 값이 있으면 화살표로 잇는다', () => {
    expect(describeHistory({
      type: 'TASK_DUE_DATE_CHANGED', beforeValue: '2030-01-01', afterValue: '2030-01-05',
    })).toEqual({ label: '마감일 변경', detail: '2030-01-01 → 2030-01-05' });
  });

  it('Todo 이력은 대상 이름을 앞에 둔다', () => {
    expect(describeHistory({
      type: 'TODO_ASSIGNEE_CHANGED', target: '표지', beforeValue: 'a#1', afterValue: null,
    })).toEqual({ label: 'Todo 담당자 변경', detail: '표지 · a#1 → 없음' });
  });

  it('대상만 있는 이력', () => {
    expect(describeHistory({ type: 'MEMBER_ADDED', target: 'b#2' }))
      .toEqual({ label: '멤버 추가', detail: 'b#2' });
    expect(describeHistory({ type: 'TODO_CONFIRMED', target: '표지' }))
      .toEqual({ label: '검수 완료', detail: '표지' });
  });

  it('값이 없는 이력은 설명 없이 이름만', () => {
    expect(describeHistory({ type: 'TASK_DESCRIPTION_CHANGED' }))
      .toEqual({ label: '설명 수정', detail: '' });
  });

  it('모르는 종류는 종류 이름을 그대로 보인다', () => {
    expect(describeHistory({ type: 'SOMETHING_NEW', target: 'x' }))
      .toEqual({ label: 'SOMETHING_NEW', detail: 'x' });
  });
});
