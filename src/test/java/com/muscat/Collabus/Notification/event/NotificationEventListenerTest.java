package com.muscat.Collabus.Notification.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.muscat.Collabus.Notification.dto.NotificationResponse;
import com.muscat.Collabus.config.websocket.WebSocketService;
import com.muscat.Collabus.enums.NotificationType;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("알림 전송 리스너")
class NotificationEventListenerTest {

  private static final Long USER_ID = 7L;

  private final WebSocketService webSocketService = mock(WebSocketService.class);
  private final SimpleMeterRegistry meterRegistry = new SimpleMeterRegistry();
  private final NotificationEventListener listener =
      new NotificationEventListener(webSocketService, meterRegistry);

  private final NotificationResponse notification = NotificationResponse.builder()
      .id(1L)
      .type(NotificationType.TASK_ASSIGNED)
      .message("태스크가 할당되었습니다")
      .isRead(false)
      .build();

  private double failures() {
    return meterRegistry.counter("collabus.realtime.send.failures", "kind", "notification").count();
  }

  @Test
  @DisplayName("받은 알림을 그 사용자에게 보낸다")
  void sendsToUser() {
    listener.onNotificationCreated(new NotificationCreatedEvent(USER_ID, notification));

    verify(webSocketService, times(1)).sendNotificationToUser(USER_ID, notification);
    assertThat(failures()).isZero();
  }

  @Test
  @DisplayName("전송이 실패하면 예외 없이 실패 수만 센다")
  void countsSendFailure() {
    doThrow(new IllegalStateException("브로커 연결 끊김"))
        .when(webSocketService).sendNotificationToUser(USER_ID, notification);

    assertThatCode(() ->
        listener.onNotificationCreated(new NotificationCreatedEvent(USER_ID, notification)))
        .doesNotThrowAnyException();
    assertThat(failures()).isEqualTo(1);
  }
}
