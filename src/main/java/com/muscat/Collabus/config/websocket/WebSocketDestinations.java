package com.muscat.Collabus.config.websocket;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 구독할 수 있는 STOMP 주소
 */
public final class WebSocketDestinations {

  public static final String NOTIFICATIONS = "/user/queue/notifications";

  private static final String WORKSPACE_PREFIX = "/topic/workspaces/";
  private static final Pattern WORKSPACE = Pattern.compile("^/topic/workspaces/([0-9]{1,18})$");

  private WebSocketDestinations() {
  }

  // 워크스페이스 변경을 받는 주소
  public static String workspaceTopic(Long workspaceId) {
    return WORKSPACE_PREFIX + workspaceId;
  }

  // 워크스페이스 주소의 ID, 형식이 다르면 빈 값
  public static Optional<Long> workspaceIdOf(String destination) {
    if (destination == null) {
      return Optional.empty();
    }
    Matcher matcher = WORKSPACE.matcher(destination);
    return matcher.matches() ? Optional.of(Long.parseLong(matcher.group(1))) : Optional.empty();
  }
}
