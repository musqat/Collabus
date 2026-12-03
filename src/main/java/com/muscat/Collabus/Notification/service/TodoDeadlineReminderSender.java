package com.muscat.Collabus.Notification.service;

import com.muscat.Collabus.Notification.entity.SentTodoDeadlineReminder;
import com.muscat.Collabus.Notification.repository.SentTodoDeadlineReminderRepository;
import com.muscat.Collabus.Todo.entity.Todo;
import com.muscat.Collabus.enums.NotificationType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Todo 하나의 마감 임박 알림을 보낸 기록과 함께 한 트랜잭션으로 남기는 컴포넌트
 */
@Component
@RequiredArgsConstructor
public class TodoDeadlineReminderSender {

  private final SentTodoDeadlineReminderRepository sentRepository;
  private final NotificationService notificationService;

  // 보낸 기록이 이미 있으면 예외와 함께 알림도 남기지 않음
  @Transactional
  public void send(Todo todo) {
    sentRepository.saveAndFlush(SentTodoDeadlineReminder.builder()
        .todo(todo)
        .user(todo.getAssignee())
        .build());
    notificationService.createNotification(
        todo.getAssignee().getId(), NotificationType.TODO_DEADLINE_APPROACHING,
        String.format("'%s' 할일 마감이 내일입니다.", todo.getTitle()),
        todo.getId());
  }
}
