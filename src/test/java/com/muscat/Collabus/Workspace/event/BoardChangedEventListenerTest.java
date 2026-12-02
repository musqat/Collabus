package com.muscat.Collabus.Workspace.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.muscat.Collabus.config.websocket.WebSocketService;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("보드 변경 전송 리스너")
class BoardChangedEventListenerTest {

  private final WebSocketService webSocketService = mock(WebSocketService.class);
  private final SimpleMeterRegistry meterRegistry = new SimpleMeterRegistry();
  private final BoardChangedEventListener listener =
      new BoardChangedEventListener(webSocketService, meterRegistry);

  private double failures() {
    return meterRegistry.counter("collabus.realtime.send.failures", "kind", "board").count();
  }

  @Test
  @DisplayName("워크스페이스 구독자에게 보낸다")
  void sendsToWorkspace() {
    listener.onBoardChanged(new BoardChangedEvent(3L));

    verify(webSocketService).sendBoardChanged(3L);
    assertThat(failures()).isZero();
  }

  @Test
  @DisplayName("전송이 실패하면 예외 없이 실패 수만 센다")
  void countsSendFailure() {
    doThrow(new IllegalStateException("브로커 연결 끊김")).when(webSocketService).sendBoardChanged(3L);

    assertThatCode(() -> listener.onBoardChanged(new BoardChangedEvent(3L)))
        .doesNotThrowAnyException();
    assertThat(failures()).isEqualTo(1);
  }
}
