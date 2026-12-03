package com.muscat.Collabus.Notification.service;

import java.time.LocalTime;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 서버가 깨어 있는 동안 마감 임박 알림을 주기적으로 보낸다
 */
@Component
class TodoDeadlineSchedule {

  private final TodoDeadlineReminder reminder;
  private final LocalTime sendFrom;

  TodoDeadlineSchedule(TodoDeadlineReminder reminder,
      @Value("${notification.deadline.send-from:09:00}") LocalTime sendFrom) {
    this.reminder = reminder;
    this.sendFrom = sendFrom;
  }

  @Scheduled(fixedDelayString = "${notification.deadline.interval:PT10M}",
      initialDelayString = "${notification.deadline.initial-delay:PT1M}")
  void run() {
    runAt(LocalTime.now());
  }

  // 보내기 시작 시각 전이면 건너뜀
  void runAt(LocalTime now) {
    if (now.isBefore(sendFrom)) {
      return;
    }
    reminder.remindDueTomorrow();
  }
}
