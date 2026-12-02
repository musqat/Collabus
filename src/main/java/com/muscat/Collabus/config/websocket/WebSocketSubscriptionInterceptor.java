package com.muscat.Collabus.config.websocket;

import com.muscat.Collabus.WorkspaceUser.repository.WorkspaceUserRepository;
import java.security.Principal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.stereotype.Component;

/**
 * STOMP 구독을 내 알림과 내가 속한 워크스페이스 주소로만 허용하는 인터셉터
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WebSocketSubscriptionInterceptor implements ChannelInterceptor {

  private final WorkspaceUserRepository workspaceUserRepository;

  @Override
  public Message<?> preSend(Message<?> message, MessageChannel channel) {
    StompHeaderAccessor accessor =
        MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
    if (accessor == null || accessor.getCommand() != StompCommand.SUBSCRIBE) {
      return message;
    }

    String destination = accessor.getDestination();
    if (WebSocketDestinations.NOTIFICATIONS.equals(destination)) {
      return message;
    }

    Principal user = accessor.getUser();
    boolean member = user != null && WebSocketDestinations.workspaceIdOf(destination)
        .map(workspaceId -> workspaceUserRepository.existsById_WorkspaceIdAndId_UserId(
            workspaceId, Long.valueOf(user.getName())))
        .orElse(false);
    if (!member) {
      log.warn("[WebSocket] 허용하지 않는 구독 - destination={}", destination);
      throw new IllegalArgumentException("구독할 수 없는 주소입니다.");
    }
    return message;
  }
}
