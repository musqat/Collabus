package com.muscat.Collabus.Workspace.event;

import com.muscat.Collabus.config.websocket.WebSocketService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
@RequiredArgsConstructor
public class BoardChangedEventListener {

  private final WebSocketService webSocketService;

  // 커밋 이후에만 워크스페이스 구독자에게 전송
  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
  public void onBoardChanged(BoardChangedEvent event) {
    try {
      webSocketService.sendBoardChanged(event.workspaceId());
    } catch (Exception e) {
      // 전송 실패는 기록만 하고 흡수
      log.warn("보드 변경 전송 실패 - workspaceId={}", event.workspaceId(), e);
    }
  }
}
