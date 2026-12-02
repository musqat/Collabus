// 이력 종류별 이름과 설명에 쓸 값
const KINDS = {
  TASK_TITLE_CHANGED: { label: '제목 변경', change: true },
  TASK_DESCRIPTION_CHANGED: { label: '설명 수정' },
  TASK_DUE_DATE_CHANGED: { label: '마감일 변경', change: true },
  TASK_MANAGER_CHANGED: { label: '매니저 변경', change: true },
  MEMBER_ADDED: { label: '멤버 추가' },
  MEMBER_REMOVED: { label: '멤버 제외' },
  TODO_CREATED: { label: 'Todo 추가' },
  TODO_DELETED: { label: 'Todo 삭제' },
  TODO_TITLE_CHANGED: { label: 'Todo 제목 변경', change: true, hideTarget: true },
  TODO_DUE_DATE_CHANGED: { label: 'Todo 마감일 변경', change: true },
  TODO_ASSIGNEE_CHANGED: { label: 'Todo 담당자 변경', change: true },
  TODO_REVIEW_REQUESTED: { label: '검수 요청' },
  TODO_CONFIRMED: { label: '검수 완료' },
};

// 이력 한 줄의 이름과 설명
export function describeHistory(history) {
  const kind = KINDS[history.type] ?? { label: history.type };
  const parts = [];
  if (history.target && !kind.hideTarget) {
    parts.push(history.target);
  }
  if (kind.change) {
    parts.push(`${history.beforeValue ?? '없음'} → ${history.afterValue ?? '없음'}`);
  }
  return { label: kind.label, detail: parts.join(' · ') };
}
