package com.muscat.Collabus.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;

import com.muscat.Collabus.Notification.entity.Notification;
import com.muscat.Collabus.Notification.entity.SentTodoDeadlineReminder;
import com.muscat.Collabus.Notification.repository.NotificationRepository;
import com.muscat.Collabus.Notification.repository.SentTodoDeadlineReminderRepository;
import com.muscat.Collabus.Notification.service.TodoDeadlineReminder;
import com.muscat.Collabus.Task.entity.Task;
import com.muscat.Collabus.Task.repository.TaskRepository;
import com.muscat.Collabus.Todo.entity.Todo;
import com.muscat.Collabus.Todo.repository.TodoRepository;
import com.muscat.Collabus.User.entity.User;
import com.muscat.Collabus.User.repository.UserRepository;
import com.muscat.Collabus.Workspace.entity.Workspace;
import com.muscat.Collabus.Workspace.repository.WorkspaceRepository;
import com.muscat.Collabus.config.token.RefreshTokenService;
import com.muscat.Collabus.config.websocket.WebSocketService;
import com.muscat.Collabus.enums.NotificationType;
import com.muscat.Collabus.enums.role.SystemRole;
import com.muscat.Collabus.enums.status.TodoStatus;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

/**
 * 두 서버가 같은 Todo 의 마감 임박 알림을 함께 보내려 할 때 한 번만 가는지 커밋되는 트랜잭션으로 확인
 */
@SpringBootTest
@DisplayName("Todo 마감 임박 알림 겹침 통합 테스트")
class TodoDeadlineReminderOverlapIntegrationTest {

  @Autowired
  private TodoDeadlineReminder reminder;

  @Autowired
  private NotificationRepository notificationRepository;

  @Autowired
  private TodoRepository todoRepository;

  @Autowired
  private TaskRepository taskRepository;

  @Autowired
  private WorkspaceRepository workspaceRepository;

  @Autowired
  private UserRepository userRepository;

  @Autowired
  private JdbcTemplate jdbcTemplate;

  @MockitoSpyBean
  private SentTodoDeadlineReminderRepository sentRepository;

  @MockitoBean
  private RefreshTokenService refreshTokenService;

  @MockitoBean
  private WebSocketService webSocketService;

  private final LocalDate tomorrow = LocalDate.now().plusDays(1);

  private User assignee;
  private Workspace workspace;
  private Task task;

  @BeforeEach
  void setUp() {
    assignee = userRepository.save(User.builder()
        .email("overlap-a@test.com")
        .nickname("overlapa")
        .password("로그인을 하지 않으므로 쓰이지 않는다")
        .tag("0401")
        .displayName("overlapa#0401")
        .role(SystemRole.USER)
        .build());
    workspace = workspaceRepository.save(Workspace.builder()
        .workspaceName("겹침 확인용")
        .description("마감 임박 알림")
        .founder(assignee)
        .build());
    task = taskRepository.save(Task.builder()
        .workspace(workspace)
        .title("발표 준비")
        .dueDate(LocalDate.now().plusDays(7))
        .taskManager(assignee)
        .build());
  }

  @AfterEach
  void cleanUp() {
    jdbcTemplate.update("DELETE FROM notifications WHERE user_id = ?", assignee.getId());
    jdbcTemplate.update("DELETE FROM sent_todo_deadline_reminders WHERE user_id = ?",
        assignee.getId());
    jdbcTemplate.update("DELETE FROM todos WHERE task_id = ?", task.getId());
    jdbcTemplate.update("DELETE FROM task WHERE id = ?", task.getId());
    jdbcTemplate.update("DELETE FROM workspaces WHERE id = ?", workspace.getId());
    jdbcTemplate.update("DELETE FROM users WHERE id = ?", assignee.getId());
  }

  private Todo saveTodo(String title) {
    return todoRepository.save(Todo.builder()
        .task(task)
        .title(title)
        .status(TodoStatus.IN_PROGRESS)
        .dueDate(tomorrow)
        .assignee(assignee)
        .build());
  }

  private List<Long> remindedTodoIds() {
    return notificationRepository.findByUser_IdOrderByIdDesc(assignee.getId(), Pageable.unpaged())
        .stream()
        .filter(n -> n.getType() == NotificationType.TODO_DEADLINE_APPROACHING)
        .map(Notification::getRelatedEntityId)
        .toList();
  }

  @Test
  @DisplayName("보낸 기록을 확인한 뒤 다른 서버가 먼저 보낸 Todo 는 건너뛰고 나머지는 보낸다")
  void skipsTodoAnotherServerSentFirst() {
    Todo sentElsewhere = saveTodo("슬라이드");
    Todo untouched = saveTodo("대본");
    sentRepository.save(SentTodoDeadlineReminder.builder()
        .todo(sentElsewhere)
        .user(assignee)
        .build());
    doReturn(List.of()).when(sentRepository).findAllByTodo_IdIn(any());

    int sent = reminder.remindDueTomorrow();

    assertThat(sent).isEqualTo(1);
    assertThat(remindedTodoIds()).containsExactly(untouched.getId());
  }
}
