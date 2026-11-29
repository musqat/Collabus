package com.muscat.Collabus.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.muscat.Collabus.Demo.service.DemoSandboxCleaner;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * 만료된 데모 샌드박스 정리를 실제 MySQL · Redis 와 업로드 폴더로 확인한다. 파일 삭제가 커밋 뒤에 돌아 트랜잭션을 롤백하지 않는다
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@EnabledIf(value = "dockerAvailable", disabledReason = "Docker 를 사용할 수 없는 환경에서는 건너뛴다")
@TestPropertySource(properties = {
    "spring.flyway.enabled=true",
    "spring.jpa.hibernate.ddl-auto=validate"
})
@DisplayName("데모 샌드박스 정리 통합 테스트")
class DemoSandboxCleanupIntegrationTest {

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

  @Autowired
  private DemoSandboxCleaner cleaner;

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

  /** 생성 응답과 그 샌드박스 id */
  private record Sandbox(JsonNode data, long id) {

    long visitorId() {
      return data.path("login").path("id").asLong();
    }

    String email() {
      return data.path("login").path("email").asText();
    }

    String bearer() {
      return "Bearer " + data.path("login").path("accessToken").asText();
    }
  }

  private Sandbox createSandbox() throws Exception {
    String body = mockMvc.perform(post("/api/demo/sessions"))
        .andExpect(status().isOk())
        .andReturn().getResponse().getContentAsString();
    JsonNode data = objectMapper.readTree(body).path("data");
    long sandboxId = jdbcTemplate.queryForObject("SELECT sandbox_id FROM users WHERE id = ?",
        Long.class, data.path("login").path("id").asLong());
    return new Sandbox(data, sandboxId);
  }

  private void expire(Sandbox sandbox) {
    jdbcTemplate.update(
        "UPDATE demo_sandboxes SET expires_at = NOW(6) - INTERVAL 1 MINUTE WHERE id = ?",
        sandbox.id());
  }

  private List<Long> workspacesOf(Sandbox sandbox) {
    return jdbcTemplate.queryForList("""
        SELECT w.id FROM workspaces w JOIN users u ON u.id = w.founder_id
        WHERE u.sandbox_id = ?""", Long.class, sandbox.id());
  }

  private long todoOfVisitor(Sandbox sandbox) {
    return jdbcTemplate.queryForObject(
        "SELECT id FROM todos WHERE assignee_id = ? AND status = 'IN_PROGRESS' ORDER BY id LIMIT 1", Long.class,
        sandbox.visitorId());
  }

  // 방문자가 남긴 댓글 · 작업 · 첨부파일과 같은 샌드박스 동료에게 보낸 초대
  private Path useSandbox(Sandbox sandbox) throws Exception {
    long todoId = todoOfVisitor(sandbox);
    mockMvc.perform(post("/api/todo/comments").param("todoId", String.valueOf(todoId))
            .header("Authorization", sandbox.bearer())
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"content":"확인했습니다"}
                """))
        .andExpect(status().isOk());

    String work = mockMvc.perform(post("/api/todo/works").param("todoId", String.valueOf(todoId))
            .header("Authorization", sandbox.bearer())
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"title":"작업","content":"내용"}
                """))
        .andExpect(status().isOk())
        .andReturn().getResponse().getContentAsString();
    long workId = objectMapper.readTree(work).path("data").path("id").asLong();

    mockMvc.perform(multipart("/api/todo/files").file(new MockMultipartFile("file", "note.txt",
                MediaType.TEXT_PLAIN_VALUE, "첨부".getBytes(StandardCharsets.UTF_8)))
            .param("workId", String.valueOf(workId))
            .header("Authorization", sandbox.bearer()))
        .andExpect(status().isOk());

    long masterWorkspace = jdbcTemplate.queryForObject(
        "SELECT workspace_id FROM workspace_user WHERE user_id = ? AND role = 'MASTER'",
        Long.class, sandbox.visitorId());
    long colleague = jdbcTemplate.queryForObject(
        "SELECT id FROM users WHERE sandbox_id = ? AND nickname = '박서연'", Long.class,
        sandbox.id());
    mockMvc.perform(post("/api/workspaces/" + masterWorkspace + "/invites")
            .header("Authorization", sandbox.bearer())
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"userId":%d,"role":"MEMBER"}
                """.formatted(colleague)))
        .andExpect(status().isOk());

    String fileUrl = jdbcTemplate.queryForObject(
        "SELECT file_url FROM todo_files WHERE uploader_id = ?", String.class,
        sandbox.visitorId());
    Path stored = Path.of(fileUrl);
    assertThat(stored).exists();
    return stored;
  }

  private int rowsLeft(Sandbox sandbox, List<Long> workspaceIds) {
    String in = workspaceIds.isEmpty() ? "0"
        : String.join(",", workspaceIds.stream().map(String::valueOf).toList());
    String users = "SELECT id FROM users WHERE sandbox_id = " + sandbox.id();
    int total = 0;
    for (String sql : List.of(
        "SELECT COUNT(*) FROM demo_sandboxes WHERE id = " + sandbox.id(),
        "SELECT COUNT(*) FROM users WHERE sandbox_id = " + sandbox.id(),
        "SELECT COUNT(*) FROM workspaces WHERE id IN (" + in + ")",
        "SELECT COUNT(*) FROM workspace_user WHERE workspace_id IN (" + in + ")",
        "SELECT COUNT(*) FROM task WHERE workspace_id IN (" + in + ")",
        "SELECT COUNT(*) FROM todos WHERE assignee_id IN (" + users + ")",
        "SELECT COUNT(*) FROM todo_work WHERE author_id IN (" + users + ")",
        "SELECT COUNT(*) FROM todo_comments WHERE author_id IN (" + users + ")",
        "SELECT COUNT(*) FROM todo_files WHERE uploader_id IN (" + users + ")",
        "SELECT COUNT(*) FROM notifications WHERE user_id IN (" + users + ")",
        "SELECT COUNT(*) FROM workspace_invite WHERE workspace_id IN (" + in + ")")) {
      total += jdbcTemplate.queryForObject(sql, Integer.class);
    }
    return total;
  }

  @Test
  @DisplayName("만료된 샌드박스는 모든 테이블 · 업로드 파일 · 로그인 세션까지 지워진다")
  void removesEverything() throws Exception {
    Sandbox sandbox = createSandbox();
    Path stored = useSandbox(sandbox);
    List<Long> workspaceIds = workspacesOf(sandbox);
    assertThat(redisTemplate.keys("RT*" + sandbox.email() + "*")).isNotEmpty();
    expire(sandbox);

    cleaner.removeExpired();

    assertThat(rowsLeft(sandbox, workspaceIds)).isZero();
    assertThat(Files.exists(stored)).isFalse();
    assertThat(redisTemplate.keys("RT*" + sandbox.email() + "*")).isEmpty();
  }

  @Test
  @DisplayName("방문자가 탈퇴한 샌드박스도 남김없이 지워진다")
  void removesAfterWithdrawal() throws Exception {
    Sandbox sandbox = createSandbox();
    List<Long> workspaceIds = workspacesOf(sandbox);
    mockMvc.perform(delete("/api/users/delete").param("email", sandbox.email())
            .header("Authorization", sandbox.bearer()))
        .andExpect(status().isOk());
    expire(sandbox);

    cleaner.removeExpired();

    assertThat(rowsLeft(sandbox, workspaceIds)).isZero();
  }

  @Test
  @DisplayName("만료 전 샌드박스와 시드 데이터는 그대로 둔다")
  void keepsLiveSandboxes() throws Exception {
    Sandbox expired = createSandbox();
    Sandbox live = createSandbox();
    int seedUsers = jdbcTemplate.queryForObject(
        "SELECT COUNT(*) FROM users WHERE sandbox_id IS NULL", Integer.class);
    expire(expired);

    cleaner.removeExpired();

    assertThat(jdbcTemplate.queryForObject(
        "SELECT COUNT(*) FROM users WHERE sandbox_id = ?", Integer.class, live.id())).isEqualTo(5);
    assertThat(workspacesOf(live)).hasSize(3);
    assertThat(jdbcTemplate.queryForObject(
        "SELECT COUNT(*) FROM users WHERE sandbox_id IS NULL", Integer.class)).isEqualTo(seedUsers);
  }

  @Test
  @DisplayName("새 샌드박스를 만들 때 만료된 샌드박스를 먼저 지운다")
  void createRemovesExpiredFirst() throws Exception {
    Sandbox old = createSandbox();
    List<Long> workspaceIds = workspacesOf(old);
    expire(old);

    createSandbox();

    assertThat(rowsLeft(old, workspaceIds)).isZero();
  }
}
