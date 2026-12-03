package com.muscat.Collabus.integration;

import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

import com.muscat.Collabus.Notification.service.TodoDeadlineReminder;
import com.muscat.Collabus.config.token.RefreshTokenService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/**
 * 서버가 떠 있는 동안 마감 임박 알림이 주기적으로 도는지 확인
 */
@SpringBootTest(properties = {
    "notification.deadline.initial-delay=PT0.1S",
    "notification.deadline.interval=PT0.2S",
    "notification.deadline.send-from=00:00"
})
@DisplayName("Todo 마감 임박 알림 일정")
class TodoDeadlineScheduleIntegrationTest {

  @MockitoBean
  private TodoDeadlineReminder reminder;

  @MockitoBean
  private RefreshTokenService refreshTokenService;

  @Test
  @DisplayName("뜬 직후 한 번 돌고 정해진 간격마다 다시 돈다")
  void runsRepeatedly() {
    verify(reminder, timeout(3000).atLeast(2)).remindDueTomorrow();
  }
}
