package com.muscat.Collabus.Notification.service;

import com.muscat.Collabus.Notification.repository.SentTodoDeadlineReminderRepository;
import com.muscat.Collabus.Todo.entity.Todo;
import com.muscat.Collabus.Todo.repository.TodoRepository;
import com.muscat.Collabus.enums.status.TodoStatus;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

/**
 * 마감이 내일인 Todo 의 담당자에게 마감 임박 알림을 보내는 컴포넌트
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TodoDeadlineReminder {

  private final TodoRepository todoRepository;
  private final SentTodoDeadlineReminderRepository sentRepository;
  private final TodoDeadlineReminderSender sender;

  // 아직 받지 않은 담당자에게만 한 번, 보낸 개수 반환
  public int remindDueTomorrow() {
    List<Todo> todos = todoRepository
        .findAllByDueDateAndStatusNotAndAssigneeIsNotNullAndAssignee_DeletedAtIsNull(
            LocalDate.now().plusDays(1), TodoStatus.CONFIRMED);
    if (todos.isEmpty()) {
      return 0;
    }

    Set<String> reminded = sentRepository
        .findAllByTodo_IdIn(todos.stream().map(Todo::getId).toList())
        .stream()
        .map(sent -> key(sent.getTodo().getId(), sent.getUser().getId()))
        .collect(Collectors.toSet());

    int sentCount = 0;
    for (Todo todo : todos) {
      if (reminded.contains(key(todo.getId(), todo.getAssignee().getId()))) {
        continue;
      }
      if (sendOnce(todo)) {
        sentCount++;
      }
    }
    return sentCount;
  }

  // 다른 서버가 먼저 보냈거나 그사이 Todo 가 지워졌으면 false
  private boolean sendOnce(Todo todo) {
    try {
      sender.send(todo);
      return true;
    } catch (DataIntegrityViolationException e) {
      log.debug("마감 임박 알림 건너뜀 todoId={}", todo.getId());
      return false;
    }
  }

  // Todo 와 담당자 한 쌍
  private static String key(Long todoId, Long userId) {
    return todoId + ":" + userId;
  }
}
