package com.muscat.Collabus.Workspace.event;

import com.muscat.Collabus.config.websocket.WebSocketService;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
public class BoardChangedEventListener {

  private final WebSocketService webSocketService;
  private final Counter sendFailures;

  public BoardChangedEventListener(WebSocketService webSocketService, MeterRegistry meterRegistry) {
    this.webSocketService = webSocketService;
    // 실패가 없어도 0 으로 보이도록 시작 때 등록
    this.sendFailures = Counter.builder("collabus.realtime.send.failures")
        .tag("kind", "board")
        .register(meterRegistry);
  }

  // 커밋 이후에만 워크스페이스 구독자에게 전송
  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
  public void onBoardChanged(BoardChangedEvent event) {
    try {
      webSocketService.sendBoardChanged(event.workspaceId());
    } catch (Exception e) {
      // 전송 실패는 기록 · 집계만 하고 흡수
      sendFailures.increment();
      log.warn("보드 변경 전송 실패 - workspaceId={}", event.workspaceId(), e);
    }
  }
}
