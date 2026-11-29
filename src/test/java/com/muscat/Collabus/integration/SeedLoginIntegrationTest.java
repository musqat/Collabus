package com.muscat.Collabus.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.muscat.Collabus.User.model.UserResponseDto;
import com.muscat.Collabus.User.repository.UserRepository;
import com.muscat.Collabus.config.token.LoginSessionIssuer;
import com.muscat.Collabus.enums.role.SystemRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * 시드 계정 로그인을 끈 운영 설정을 실제 MySQL · Redis 로 확인한다
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Testcontainers
@EnabledIf(value = "dockerAvailable", disabledReason = "Docker 를 사용할 수 없는 환경에서는 건너뛴다")
@TestPropertySource(properties = {
    "spring.flyway.enabled=true",
    "spring.jpa.hibernate.ddl-auto=validate",
    "demo.seed-login-enabled=false"
})
@DisplayName("시드 계정 로그인 차단 통합 테스트")
class SeedLoginIntegrationTest {

  @Container
  @ServiceConnection
  static MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.4");

  @Container
  @ServiceConnection(name = "redis")
  static GenericContainer<?> redis = new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private StringRedisTemplate redisTemplate;

  @Autowired
  private UserRepository userRepository;

  @Autowired
  private LoginSessionIssuer loginSessionIssuer;

  static boolean dockerAvailable() {
    try {
      return DockerClientFactory.instance().isDockerAvailable();
    } catch (Throwable e) {
      return false;
    }
  }

  @BeforeEach
  void flush() {
    redisTemplate.getConnectionFactory().getConnection().serverCommands().flushAll();
  }

  private ResultActions login(String email, String password) throws Exception {
    return mockMvc.perform(post("/api/users/login")
        .contentType(MediaType.APPLICATION_JSON)
        .content("""
            {"email":"%s","password":"%s"}
            """.formatted(email, password)));
  }

  @ParameterizedTest(name = "{0} 로그인은 404")
  @ValueSource(strings = {"user1@test.com", "user10@test.com", "admin@collabus.com"})
  @DisplayName("시드 계정은 맞는 비밀번호로도 로그인되지 않는다")
  void seedLoginRejected(String email) throws Exception {
    login(email, "password").andExpect(status().isNotFound());
  }

  @Test
  @DisplayName("시드 계정의 남은 로그인 세션은 재발급되지 않는다")
  void seedReissueRejected() throws Exception {
    var seed = userRepository.findByEmail("user1@test.com").orElseThrow();
    String refreshToken = loginSessionIssuer.issue(UserResponseDto.builder()
        .id(seed.getId())
        .email(seed.getEmail())
        .nickname(seed.getNickname())
        .displayName(seed.getDisplayName())
        .role(SystemRole.USER)
        .build()).getRefreshToken();

    mockMvc.perform(post("/api/token/refresh")
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"refreshToken":"%s"}
                """.formatted(refreshToken)))
        .andExpect(status().isUnauthorized());
  }

  @Test
  @DisplayName("새로 가입한 계정은 그대로 로그인된다")
  void registeredUserLogsIn() throws Exception {
    mockMvc.perform(post("/api/users/register")
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"email":"new@test.com","nickname":"newbie","password":"password1"}
                """))
        .andExpect(status().isCreated());

    login("new@test.com", "password1").andExpect(status().isOk());
  }

  @Test
  @DisplayName("데모 샌드박스는 그대로 만들어진다")
  void sandboxStillWorks() throws Exception {
    mockMvc.perform(post("/api/demo/sessions")).andExpect(status().isOk());
  }
}
