// 알림 종류별로 열 화면
const PATHS = {
  TASK_ASSIGNED: 'task',
  TODO_ASSIGNED: 'todo',
  TODO_DEADLINE_APPROACHING: 'todo',
  TODO_COMPLETED: 'todo',
  TODO_REVIEW_REQUESTED: 'todo',
  COMMENT_ADDED: 'todo',
  WORKSPACE_INVITED: 'workspace',
};

// 알림을 누르면 갈 주소, 없으면 null
export function notificationPath(notification) {
  const page = PATHS[notification.type];
  if (!page || notification.relatedEntityId == null) return null;
  return `/${page}/${notification.relatedEntityId}`;
}
