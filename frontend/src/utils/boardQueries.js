// 워크스페이스의 Task · Todo 화면이 쓰는 쿼리 키 앞부분
const BOARD_QUERY_ROOTS = new Set([
  'tasks',
  'task',
  'task-members',
  'task-progress',
  'task-histories',
  'workspace-progress',
  'todos',
  'todo',
]);

// 보드가 바뀌었을 때 다시 불러올 쿼리인지
export function isBoardQuery(queryKey) {
  return Array.isArray(queryKey) && BOARD_QUERY_ROOTS.has(queryKey[0]);
}

// 워크스페이스 변경을 받는 STOMP 주소
export function workspaceTopic(workspaceId) {
  return `/topic/workspaces/${workspaceId}`;
}
