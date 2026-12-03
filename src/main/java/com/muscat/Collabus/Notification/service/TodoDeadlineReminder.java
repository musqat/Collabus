package com.muscat.Collabus.Notification.service;

import com.muscat.Collabus.Notification.entity.SentTodoDeadlineReminder;
import com.muscat.Collabus.Notification.repository.SentTodoDeadlineReminderRepository;
import com.muscat.Collabus.Todo.entity.Todo;
import com.muscat.Collabus.Todo.repository.TodoRepository;
import com.muscat.Collabus.enums.NotificationType;
import com.muscat.Collabus.enums.status.TodoStatus;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 마감이 내일인 Todo 의 담당자에게 마감 임박 알림을 보내는 컴포넌트
 */
@Component
@RequiredArgsConstructor
public class TodoDeadlineReminder {

  private static final NotificationType TYPE = NotificationType.TODO_DEADLINE_APPROACHING;

  private final TodoRepository todoRepository;
  private final SentTodoDeadlineReminderRepository sentRepository;
  private final NotificationService notificationService;

  // 아직 받지 않은 담당자에게만 한 번, 보낸 개수 반환
  @Transactional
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

    List<Todo> targets = todos.stream()
        .filter(todo -> !reminded.contains(key(todo.getId(), todo.getAssignee().getId())))
        .toList();
    targets.forEach(todo -> {
      sentRepository.save(SentTodoDeadlineReminder.builder()
          .todo(todo)
          .user(todo.getAssignee())
          .build());
      notificationService.createNotification(
          todo.getAssignee().getId(), TYPE,
          String.format("'%s' 할일 마감이 내일입니다.", todo.getTitle()),
          todo.getId());
    });
    return targets.size();
  }

  // Todo 와 담당자 한 쌍
  private static String key(Long todoId, Long userId) {
    return todoId + ":" + userId;
  }
}
