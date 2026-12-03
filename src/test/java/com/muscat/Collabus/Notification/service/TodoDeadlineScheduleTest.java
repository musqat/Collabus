package com.muscat.Collabus.Notification.service;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.time.LocalTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Todo 마감 임박 알림 보내는 시각")
class TodoDeadlineScheduleTest {

  private final TodoDeadlineReminder reminder = mock(TodoDeadlineReminder.class);
  private final TodoDeadlineSchedule schedule =
      new TodoDeadlineSchedule(reminder, LocalTime.of(9, 0));

  @Test
  @DisplayName("보내기 시작 시각 전에는 건너뛴다")
  void skipsBeforeSendFrom() {
    schedule.runAt(LocalTime.of(0, 5));
    schedule.runAt(LocalTime.of(8, 59));

    verify(reminder, never()).remindDueTomorrow();
  }

  @Test
  @DisplayName("보내기 시작 시각부터는 보낸다")
  void sendsFromSendFrom() {
    schedule.runAt(LocalTime.of(9, 0));

    verify(reminder).remindDueTomorrow();
  }
}
