package com.muscat.Collabus.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import com.muscat.Collabus.Task.model.TaskRequestDto;
import com.muscat.Collabus.Task.repository.TaskRepository;
import com.muscat.Collabus.Task.repository.TaskUserRepository;
import com.muscat.Collabus.Task.service.TaskService;
import com.muscat.Collabus.User.entity.User;
import com.muscat.Collabus.User.repository.UserRepository;
import com.muscat.Collabus.Workspace.entity.Workspace;
import com.muscat.Collabus.Workspace.repository.WorkspaceRepository;
import com.muscat.Collabus.WorkspaceUser.entity.WorkspaceUser;
import com.muscat.Collabus.WorkspaceUser.entity.WorkspaceUserPk;
import com.muscat.Collabus.WorkspaceUser.repository.WorkspaceUserRepository;
import com.muscat.Collabus.config.jwt.JwtUtil;
import com.muscat.Collabus.config.token.RefreshTokenService;
import com.muscat.Collabus.enums.role.SystemRole;
import com.muscat.Collabus.enums.role.WorkspaceRole;
import com.muscat.Collabus.support.StompTestClient;
import java.time.LocalDate;
import java.util.List;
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
 * 워크스페이스 구독자가 Task 변경을 실제 STOMP 연결로 받는지 확인
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@DisplayName("보드 실시간 반영 통합 테스트")
class BoardRealtimeIntegrationTest {

  @LocalServerPort
  private int port;

  @Autowired
  private TaskService taskService;

  @Autowired
  private UserRepository userRepository;

  @Autowired
  private WorkspaceRepository workspaceRepository;

  @Autowired
  private WorkspaceUserRepository workspaceUserRepository;

  @Autowired
  private TaskRepository taskRepository;

  @Autowired
  private TaskUserRepository taskUserRepository;

  @Autowired
  private JwtUtil jwtUtil;

  @Autowired
  private TransactionTemplate transactionTemplate;

  @MockitoBean
  private RefreshTokenService refreshTokenService;

  private User master;
  private User outsider;
  private Workspace workspace;

  @BeforeEach
  void setUp() {
    when(refreshTokenService.isBlacklisted(anyString())).thenReturn(false);
    master = saveUser("board-master@test.com", "boardmaster", "0101");
    outsider = saveUser("board-outsider@test.com", "boardoutsider", "0102");
    workspace = workspaceRepository.save(Workspace.builder()
        .workspaceName("실시간 보드")
        .description("보드 변경 전송 확인")
        .founder(master)
        .build());
    workspaceUserRepository.save(WorkspaceUser.builder()
        .id(new WorkspaceUserPk(workspace.getId(), master.getId()))
        .workspace(workspace)
        .user(master)
        .role(WorkspaceRole.MASTER)
        .build());
  }

  @AfterEach
  void tearDown() {
    transactionTemplate.executeWithoutResult(status -> {
      taskRepository.findAll().stream()
          .filter(task -> task.getWorkspace().getId().equals(workspace.getId()))
          .forEach(task -> {
            taskUserRepository.deleteAll(taskUserRepository.findAllByTask(task));
            taskRepository.delete(task);
          });
      workspaceUserRepository.deleteAll(
          workspaceUserRepository.findAllById_WorkspaceId(workspace.getId()));
      workspaceRepository.deleteById(workspace.getId());
      userRepository.deleteAllById(List.of(master.getId(), outsider.getId()));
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

  private String topic() {
    return "/topic/workspaces/" + workspace.getId();
  }

  private void createTask() {
    TaskRequestDto dto = new TaskRequestDto();
    dto.setTitle("새 Task");
    dto.setDueDate(LocalDate.now().plusDays(7));
    dto.setWorkspaceId(workspace.getId());
    taskService.createTask(dto, master.getId());
  }

  @Test
  @DisplayName("멤버는 Task 가 생기면 워크스페이스 변경을 받는다")
  void memberReceivesBoardChange() throws Exception {
    try (StompTestClient client = StompTestClient.connect(port, tokenOf(master))) {
      client.subscribe(topic());
      Thread.sleep(300);

      createTask();

      Map<String, Object> message = client.next(3000);
      assertThat(message).isNotNull();
      assertThat(((Number) message.get("workspaceId")).longValue()).isEqualTo(workspace.getId());
    }
  }

  @Test
  @DisplayName("멤버가 아니면 구독이 막혀 변경을 받지 못한다")
  void outsiderCannotSubscribe() throws Exception {
    try (StompTestClient client = StompTestClient.connect(port, tokenOf(outsider))) {
      client.subscribe(topic());
      Thread.sleep(300);

      createTask();

      assertThat(client.next(1000)).isNull();
      assertThat(client.isConnected()).isFalse();
    }
  }
}
