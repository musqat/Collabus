package com.muscat.Collabus.Notification.event;

import com.muscat.Collabus.config.websocket.WebSocketService;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
public class NotificationEventListener {

  private final WebSocketService webSocketService;
  private final Counter sendFailures;

  public NotificationEventListener(WebSocketService webSocketService, MeterRegistry meterRegistry) {
    this.webSocketService = webSocketService;
    // 실패가 없어도 0 으로 보이도록 시작 때 등록
    this.sendFailures = Counter.builder("collabus.realtime.send.failures")
        .tag("kind", "notification")
        .register(meterRegistry);
  }

  // 커밋 이후에만 사용자에게 전송
  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
  public void onNotificationCreated(NotificationCreatedEvent event) {
    try {
      webSocketService.sendNotificationToUser(event.userId(), event.notification());
    } catch (Exception e) {
      // 전송 실패는 기록 · 집계만 하고 흡수
      sendFailures.increment();
      log.warn("실시간 알림 전송 실패 - userId={}", event.userId(), e);
    }
  }
}
