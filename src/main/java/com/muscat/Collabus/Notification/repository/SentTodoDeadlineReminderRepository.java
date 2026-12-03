package com.muscat.Collabus.Notification.repository;

import com.muscat.Collabus.Notification.entity.SentTodoDeadlineReminder;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SentTodoDeadlineReminderRepository
    extends JpaRepository<SentTodoDeadlineReminder, Long> {

  // 이 Todo 들에 남은 보낸 기록
  List<SentTodoDeadlineReminder> findAllByTodo_IdIn(Collection<Long> todoIds);
}
