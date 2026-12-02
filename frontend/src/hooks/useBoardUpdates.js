import { useEffect } from 'react';
import { useQueryClient } from '@tanstack/react-query';
import { webSocketClient } from '../api/websocket';
import { isBoardQuery, workspaceTopic } from '../utils/boardQueries';

// 워크스페이스의 Task · Todo 가 바뀌면 보고 있는 화면을 다시 불러오는 구독
export function useBoardUpdates(workspaceId) {
  const queryClient = useQueryClient();

  useEffect(() => {
    if (!workspaceId) return undefined;

    return webSocketClient.subscribe(workspaceTopic(workspaceId), () => {
      queryClient.invalidateQueries({ predicate: (query) => isBoardQuery(query.queryKey) });
    });
  }, [workspaceId, queryClient]);
}
