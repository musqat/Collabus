package com.muscat.Collabus.Task.repository;

import com.muscat.Collabus.Task.entity.TaskHistory;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TaskHistoryRepository extends JpaRepository<TaskHistory, Long> {

  // 최근 것부터, 바꾼 사람까지 함께
  @EntityGraph(attributePaths = "actor")
  Page<TaskHistory> findAllByTask_IdOrderByIdDesc(Long taskId, Pageable pageable);

  List<TaskHistory> findAllByTask_IdOrderByIdAsc(Long taskId);
}
