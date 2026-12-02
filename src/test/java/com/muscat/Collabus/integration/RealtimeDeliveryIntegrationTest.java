package com.muscat.Collabus.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import com.muscat.Collabus.Notification.repository.NotificationRepository;
import com.muscat.Collabus.Notification.service.NotificationService;
import com.muscat.Collabus.User.entity.User;
import com.muscat.Collabus.User.repository.UserRepository;
import com.muscat.Collabus.config.jwt.JwtUtil;
import com.muscat.Collabus.config.token.RefreshTokenService;
import com.muscat.Collabus.enums.NotificationType;
import com.muscat.Collabus.enums.role.SystemRole;
import com.muscat.Collabus.support.StompTestClient;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 실제 STOMP 연결로 알림이 받는 사람에게 닿는지 확인
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@DisplayName("실시간 알림 전달 통합 테스트")
class RealtimeDeliveryIntegrationTest {

  @LocalServerPort
  private int port;

  @Autowired
  private NotificationService notificationService;

  @Autowired
  private NotificationRepository notificationRepository;

  @Autowired
  private UserRepository userRepository;

  @Autowired
  private JwtUtil jwtUtil;

  @Autowired
  private TransactionTemplate transactionTemplate;

  @MockitoBean
  private RefreshTokenService refreshTokenService;

  private User receiver;
  private User other;

  @BeforeEach
  void setUp() {
    when(refreshTokenService.isBlacklisted(anyString())).thenReturn(false);
    receiver = saveUser("receiver@test.com", "receiver", "0001");
    other = saveUser("other@test.com", "other", "0002");
  }

  @AfterEach
  void tearDown() {
    transactionTemplate.executeWithoutResult(status -> {
      notificationRepository.deleteByUser_Id(receiver.getId());
      notificationRepository.deleteByUser_Id(other.getId());
      userRepository.deleteAllById(java.util.List.of(receiver.getId(), other.getId()));
    });
  }

  private User saveUser(String email, String nickname, String tag) {
    return userRepository.save(User.builder()
        .email(email)
        .nickname(nickname)
        .password("로그인을 하지 않으므로 쓰이지 않는다")
        .tag(tag)
        .displayName(nickname + "#" + tag)
        .role(SystemRole.USER)
        .build());
  }

  private String tokenOf(User user) {
    return jwtUtil.generateToken(user.getId(), user.getEmail(), "USER", user.getDisplayName(),
        jwtUtil.newSessionId());
  }

  @Test
  @DisplayName("알림은 받는 사람의 연결로 간다")
  void notificationReachesReceiver() throws Exception {
    try (StompTestClient client = StompTestClient.connect(port, tokenOf(receiver))) {
      client.subscribe("/user/queue/notifications");
      Thread.sleep(300);

      notificationService.createNotification(
          receiver.getId(), NotificationType.TASK_ASSIGNED, "태스크가 할당되었습니다", 1L);

      Map<String, Object> message = client.next(3000);
      assertThat(message).isNotNull();
      assertThat(message.get("message")).isEqualTo("태스크가 할당되었습니다");
    }
  }

  @Test
  @DisplayName("다른 사람의 알림은 받지 않는다")
  void notificationSkipsOthers() throws Exception {
    try (StompTestClient client = StompTestClient.connect(port, tokenOf(other))) {
      client.subscribe("/user/queue/notifications");
      Thread.sleep(300);

      notificationService.createNotification(
          receiver.getId(), NotificationType.TASK_ASSIGNED, "태스크가 할당되었습니다", 1L);

      assertThat(client.next(1000)).isNull();
    }
  }
}
