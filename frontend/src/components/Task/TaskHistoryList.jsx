import { useTaskHistories } from '../../hooks/useTask';
import usePageParam from '../../hooks/usePageParam';
import { describeHistory } from '../../utils/taskHistory';
import { formatRelativeTime } from '../../utils/dateUtils';
import Pagination from '../Pagination';

/**
 * Task 와 딸린 Todo 의 변경 이력 목록
 */
export default function TaskHistoryList({ taskId }) {
  const [page, setPage] = usePageParam('historyPage');
  const { histories, totalPages, isLoading } = useTaskHistories(taskId, { page });

  if (isLoading) {
    return <div className="py-12 text-center text-gray-500">불러오는 중...</div>;
  }
  if (histories.length === 0) {
    return <div className="py-12 text-center text-gray-500">변경 이력이 없습니다</div>;
  }

  return (
    <div>
      <ul className="divide-y divide-gray-200 border border-gray-200 rounded-lg">
        {histories.map((history) => {
          const { label, detail } = describeHistory(history);
          return (
            <li key={history.id} className="px-4 py-3 flex flex-col sm:flex-row sm:items-center gap-1 sm:gap-4">
              <span className="text-sm font-medium text-gray-900 sm:w-36 shrink-0">{label}</span>
              <span className="text-sm text-gray-700 flex-1 min-w-0 break-words">{detail}</span>
              <span className="text-xs text-gray-500 shrink-0">
                {history.actorDisplayName ?? '알 수 없음'} · {formatRelativeTime(history.createdAt)}
              </span>
            </li>
          );
        })}
      </ul>
      <Pagination page={page} totalPages={totalPages} onChange={setPage} />
    </div>
  );
}
