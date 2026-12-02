package com.muscat.Collabus.config.websocket;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.muscat.Collabus.WorkspaceUser.repository.WorkspaceUserRepository;
import java.security.Principal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;

@ExtendWith(MockitoExtension.class)
@DisplayName("WebSocket 구독 범위")
class WebSocketSubscriptionInterceptorTest {

  private static final Principal USER_7 = () -> "7";

  @Mock
  private WorkspaceUserRepository workspaceUserRepository;

  @Mock
  private MessageChannel channel;

  @InjectMocks
  private WebSocketSubscriptionInterceptor interceptor;

  private Message<byte[]> subscribe(String destination, Principal user) {
    StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
    accessor.setDestination(destination);
    accessor.setUser(user);
    return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
  }

  @Test
  @DisplayName("내 알림 주소는 그대로 넘긴다")
  void notifications_Allowed() {
    Message<byte[]> message = subscribe("/user/queue/notifications", USER_7);

    assertThat(interceptor.preSend(message, channel)).isSameAs(message);
  }

  @Test
  @DisplayName("속한 워크스페이스 주소는 넘긴다")
  void memberWorkspace_Allowed() {
    when(workspaceUserRepository.existsById_WorkspaceIdAndId_UserId(3L, 7L)).thenReturn(true);
    Message<byte[]> message = subscribe("/topic/workspaces/3", USER_7);

    assertThat(interceptor.preSend(message, channel)).isSameAs(message);
  }

  @Test
  @DisplayName("속하지 않은 워크스페이스 주소는 막는다")
  void otherWorkspace_Rejected() {
    when(workspaceUserRepository.existsById_WorkspaceIdAndId_UserId(3L, 7L)).thenReturn(false);

    assertThatThrownBy(() -> interceptor.preSend(subscribe("/topic/workspaces/3", USER_7), channel))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  @DisplayName("정해진 주소가 아니면 조회 없이 막는다")
  void unknownDestination_Rejected() {
    assertThatThrownBy(() -> interceptor.preSend(subscribe("/topic/workspaces/3/x", USER_7), channel))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> interceptor.preSend(subscribe("/user/5/queue/notifications", USER_7), channel))
        .isInstanceOf(IllegalArgumentException.class);

    verify(workspaceUserRepository, never()).existsById_WorkspaceIdAndId_UserId(anyLong(), anyLong());
  }

  @Test
  @DisplayName("구독이 아닌 프레임은 그대로 넘긴다")
  void nonSubscribe_PassesThrough() {
    StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SEND);
    accessor.setDestination("/app/anything");
    Message<byte[]> message = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

    assertThat(interceptor.preSend(message, channel)).isSameAs(message);
  }
}
