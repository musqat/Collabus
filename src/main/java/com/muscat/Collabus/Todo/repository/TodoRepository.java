package com.muscat.Collabus.Todo.repository;

import com.muscat.Collabus.Todo.entity.Todo;
import com.muscat.Collabus.enums.status.TodoStatus;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface TodoRepository extends JpaRepository<Todo, Long>,
    JpaSpecificationExecutor<Todo> {

  // Todo 목록. 담당자를 함께 표시하므로 한 번에 가져온다
  @Override
  @EntityGraph(attributePaths = {"assignee"})
  Page<Todo> findAll(Specification<Todo> spec, Pageable pageable);

  // Task 안에서 마감일이 가장 늦은 Todo
  Optional<Todo> findFirstByTask_IdOrderByDueDateDesc(Long taskId);

  // 워크스페이스 안에서 이 사람이 담당자인 Todo
  List<Todo> findAllByTask_Workspace_IdAndAssignee_Id(Long workspaceId, Long userId);

  // 그날 마감이고 그 상태가 아니며 탈퇴하지 않은 담당자가 있는 Todo, 담당자까지 함께
  @EntityGraph(attributePaths = "assignee")
  List<Todo> findAllByDueDateAndStatusNotAndAssigneeIsNotNullAndAssignee_DeletedAtIsNull(
      LocalDate dueDate, TodoStatus status);
}
