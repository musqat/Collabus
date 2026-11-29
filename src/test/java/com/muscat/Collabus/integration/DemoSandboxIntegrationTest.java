package com.muscat.Collabus.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * 데모 샌드박스 생성을 실제 MySQL · Redis 로 확인한다
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Testcontainers
@EnabledIf(value = "dockerAvailable", disabledReason = "Docker 를 사용할 수 없는 환경에서는 건너뛴다")
@TestPropertySource(properties = {
    "spring.flyway.enabled=true",
    "spring.jpa.hibernate.ddl-auto=validate",
    "demo.sandbox.max-active=2"
})
@DisplayName("데모 샌드박스 통합 테스트")
class DemoSandboxIntegrationTest {

  @Container
  @ServiceConnection
  static MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.4");

  @Container
  @ServiceConnection(name = "redis")
  static GenericContainer<?> redis = new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private ObjectMapper objectMapper;

  @Autowired
  private JdbcTemplate jdbcTemplate;

  @Autowired
  private StringRedisTemplate redisTemplate;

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

  private JsonNode createSandbox() throws Exception {
    String body = mockMvc.perform(post("/api/demo/sessions"))
        .andExpect(status().isOk())
        .andReturn().getResponse().getContentAsString();
    return objectMapper.readTree(body).path("data");
  }

  private long sandboxIdOf(long userId) {
    return jdbcTemplate.queryForObject("SELECT sandbox_id FROM users WHERE id = ?", Long.class,
        userId);
  }

  @Test
  @DisplayName("방문자 계정으로 로그인한 토큰과 비밀번호 · 만료 시각을 준다")
  void createReturnsLogin() throws Exception {
    JsonNode data = createSandbox();

    String accessToken = data.path("login").path("accessToken").asText();
    assertThat(accessToken).isNotBlank();
    assertThat(data.path("login").path("refreshToken").asText()).isNotBlank();
    OffsetDateTime expiresAt = OffsetDateTime.parse(data.path("expiresAt").asText());
    assertThat(Duration.between(OffsetDateTime.now(), expiresAt).toMinutes()).isBetween(118L, 120L);

    mockMvc.perform(get("/api/workspaces/joined").header("Authorization", "Bearer " + accessToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.totalElements").value(3));
  }

  @Test
  @DisplayName("받은 비밀번호로 다시 로그인할 수 있다")
  void passwordWorks() throws Exception {
    JsonNode data = createSandbox();

    mockMvc.perform(post("/api/users/login")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(Map.of(
                "email", data.path("login").path("email").asText(),
                "password", data.path("password").asText()))))
        .andExpect(status().isOk());
  }

  @Test
  @DisplayName("사용자 5명 · 워크스페이스 3개 · Task 6개 · Todo 30개가 한 샌드박스에 묶인다")
  void createsSandboxData() throws Exception {
    long visitorId = createSandbox().path("login").path("id").asLong();
    long sandboxId = sandboxIdOf(visitorId);

    assertThat(jdbcTemplate.queryForObject(
        "SELECT COUNT(*) FROM users WHERE sandbox_id = ?", Integer.class, sandboxId))
        .isEqualTo(5);
    assertThat(jdbcTemplate.queryForObject("""
        SELECT COUNT(*) FROM workspaces w JOIN users u ON u.id = w.founder_id
        WHERE u.sandbox_id = ?""", Integer.class, sandboxId)).isEqualTo(3);
    assertThat(jdbcTemplate.queryForObject("""
        SELECT COUNT(*) FROM task t JOIN workspaces w ON w.id = t.workspace_id
        JOIN users u ON u.id = w.founder_id WHERE u.sandbox_id = ?""", Integer.class, sandboxId))
        .isEqualTo(6);
    assertThat(jdbcTemplate.queryForObject("""
        SELECT COUNT(*) FROM todos d JOIN task t ON t.id = d.task_id
        JOIN workspaces w ON w.id = t.workspace_id
        JOIN users u ON u.id = w.founder_id WHERE u.sandbox_id = ?""", Integer.class, sandboxId))
        .isEqualTo(30);
  }

  @Test
  @DisplayName("방문자는 워크스페이스마다 MASTER · MANAGER · MEMBER 를 하나씩 받는다")
  void visitorHasEachRole() throws Exception {
    long visitorId = createSandbox().path("login").path("id").asLong();

    List<String> roles = jdbcTemplate.queryForList(
        "SELECT role FROM workspace_user WHERE user_id = ? ORDER BY role", String.class, visitorId);

    assertThat(roles).containsExactly("MASTER", "MANAGER", "MEMBER");
  }

  @Test
  @DisplayName("Task 멤버와 Todo 담당자는 모두 그 워크스페이스 멤버다")
  void membersBelongToWorkspace() throws Exception {
    long visitorId = createSandbox().path("login").path("id").asLong();
    long sandboxId = sandboxIdOf(visitorId);

    Integer strayTaskMembers = jdbcTemplate.queryForObject("""
        SELECT COUNT(*) FROM task_user tu JOIN task t ON t.id = tu.task_id
        JOIN users u ON u.id = tu.user_id
        LEFT JOIN workspace_user wu ON wu.workspace_id = t.workspace_id AND wu.user_id = tu.user_id
        WHERE u.sandbox_id = ? AND wu.user_id IS NULL""", Integer.class, sandboxId);
    Integer strayAssignees = jdbcTemplate.queryForObject("""
        SELECT COUNT(*) FROM todos d JOIN task t ON t.id = d.task_id
        JOIN users u ON u.id = d.assignee_id
        LEFT JOIN task_user tu ON tu.task_id = d.task_id AND tu.user_id = d.assignee_id
        WHERE u.sandbox_id = ? AND tu.user_id IS NULL""", Integer.class, sandboxId);

    assertThat(strayTaskMembers).isZero();
    assertThat(strayAssignees).isZero();
  }

  @Test
  @DisplayName("샌드박스마다 사용자 이메일과 표시 이름이 겹치지 않는다")
  void sandboxesDoNotCollide() throws Exception {
    long first = sandboxIdOf(createSandbox().path("login").path("id").asLong());
    long second = sandboxIdOf(createSandbox().path("login").path("id").asLong());

    Map<Long, Long> counts = jdbcTemplate.queryForList(
            "SELECT sandbox_id FROM users WHERE sandbox_id IN (?, ?)", Long.class, first, second)
        .stream().collect(Collectors.groupingBy(id -> id, Collectors.counting()));

    assertThat(first).isNotEqualTo(second);
    assertThat(counts).containsEntry(first, 5L).containsEntry(second, 5L);
  }

  @Test
  @DisplayName("살아 있는 샌드박스가 상한이면 503 이다")
  void rejectsOverCapacity() throws Exception {
    createSandbox();
    createSandbox();

    mockMvc.perform(post("/api/demo/sessions"))
        .andExpect(status().isServiceUnavailable());
  }

  private String bearerOf(JsonNode sandbox) {
    return "Bearer " + sandbox.path("login").path("accessToken").asText();
  }

  // 시드 계정 user1 의 토큰
  private String seedBearer() throws Exception {
    String body = mockMvc.perform(post("/api/users/login")
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"email":"user1@test.com","password":"password"}
                """))
        .andExpect(status().isOk())
        .andReturn().getResponse().getContentAsString();
    return "Bearer " + objectMapper.readTree(body).path("data").path("accessToken").asText();
  }

  private String displayNameOf(JsonNode sandbox, String nickname) {
    return jdbcTemplate.queryForObject(
        "SELECT display_name FROM users WHERE sandbox_id = ? AND nickname = ?", String.class,
        sandboxIdOf(sandbox.path("login").path("id").asLong()), nickname);
  }

  private long masterWorkspaceOf(JsonNode sandbox) {
    return jdbcTemplate.queryForObject(
        "SELECT workspace_id FROM workspace_user WHERE user_id = ? AND role = 'MASTER'",
        Long.class, sandbox.path("login").path("id").asLong());
  }

  @Test
  @DisplayName("샌드박스 사용자 검색에는 같은 샌드박스 사람만 나온다")
  void searchStaysInSandbox() throws Exception {
    JsonNode first = createSandbox();
    createSandbox();

    mockMvc.perform(get("/api/users/search").param("keyword", "김하늘")
            .header("Authorization", bearerOf(first)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.totalElements").value(1))
        .andExpect(jsonPath("$.data.content[0].displayName").value(displayNameOf(first, "김하늘")));
    mockMvc.perform(get("/api/users/search").param("keyword", "user1")
            .header("Authorization", bearerOf(first)))
        .andExpect(jsonPath("$.data.totalElements").value(0));
  }

  @Test
  @DisplayName("일반 사용자 검색에는 샌드박스 사람이 나오지 않는다")
  void searchHidesSandboxFromOthers() throws Exception {
    createSandbox();

    mockMvc.perform(get("/api/users/search").param("keyword", "김하늘")
            .header("Authorization", seedBearer()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.totalElements").value(0));
  }

  @Test
  @DisplayName("표시 이름 조회도 샌드박스 경계를 넘지 못한다")
  void displayNameStaysInSandbox() throws Exception {
    JsonNode first = createSandbox();
    JsonNode second = createSandbox();

    mockMvc.perform(get("/api/users/{displayName}", displayNameOf(first, "이준호"))
            .header("Authorization", bearerOf(first)))
        .andExpect(status().isOk());
    mockMvc.perform(get("/api/users/{displayName}", displayNameOf(second, "이준호"))
            .header("Authorization", bearerOf(first)))
        .andExpect(status().isNotFound());
    mockMvc.perform(get("/api/users/{displayName}", displayNameOf(first, "이준호"))
            .header("Authorization", seedBearer()))
        .andExpect(status().isNotFound());
    mockMvc.perform(get("/api/users/{displayName}", "user2#0002")
            .header("Authorization", bearerOf(first)))
        .andExpect(status().isNotFound());
  }

  @Test
  @DisplayName("다른 샌드박스나 일반 사용자는 초대할 수 없다")
  void inviteStaysInSandbox() throws Exception {
    JsonNode first = createSandbox();
    JsonNode second = createSandbox();
    long workspaceId = masterWorkspaceOf(first);
    long seedUserId = jdbcTemplate.queryForObject(
        "SELECT id FROM users WHERE email = 'user2@test.com'", Long.class);
    long sameSandboxOutsider = jdbcTemplate.queryForObject(
        "SELECT id FROM users WHERE sandbox_id = ? AND nickname = '박서연'", Long.class,
        sandboxIdOf(first.path("login").path("id").asLong()));

    for (long target : new long[]{second.path("login").path("id").asLong(), seedUserId}) {
      mockMvc.perform(post("/api/workspaces/" + workspaceId + "/invites")
              .header("Authorization", bearerOf(first))
              .contentType(MediaType.APPLICATION_JSON)
              .content("""
                  {"userId":%d,"role":"MEMBER"}
                  """.formatted(target)))
          .andExpect(status().isNotFound());
    }
    mockMvc.perform(post("/api/workspaces/" + workspaceId + "/invites")
            .header("Authorization", bearerOf(first))
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"userId":%d,"role":"MEMBER"}
                """.formatted(sameSandboxOutsider)))
        .andExpect(status().isOk());
  }

  @Test
  @DisplayName("일반 사용자도 샌드박스 사람을 초대할 수 없다")
  void seedCannotInviteSandboxUser() throws Exception {
    JsonNode sandbox = createSandbox();
    long seedWorkspace = jdbcTemplate.queryForObject("""
        SELECT wu.workspace_id FROM workspace_user wu JOIN users u ON u.id = wu.user_id
        WHERE u.email = 'user1@test.com' AND wu.role = 'MASTER' LIMIT 1""", Long.class);

    mockMvc.perform(post("/api/workspaces/" + seedWorkspace + "/invites")
            .header("Authorization", seedBearer())
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"userId":%d,"role":"MEMBER"}
                """.formatted(sandbox.path("login").path("id").asLong())))
        .andExpect(status().isNotFound());
  }
}
