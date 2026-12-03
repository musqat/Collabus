package com.muscat.Collabus.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.muscat.Collabus.Notification.entity.Notification;
import com.muscat.Collabus.Notification.repository.NotificationRepository;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Pageable;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

/**
 * 마감 하루 전 Todo 담당자에게 알림이 한 번만 가는지 실제 JPA 로 확인
 */
@SpringBootTest
@Transactional
@DisplayName("Todo 마감 임박 알림 통합 테스트")
class TodoDeadlineReminderIntegrationTest {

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

  @MockitoBean
  private RefreshTokenService refreshTokenService;

  @MockitoBean
  private WebSocketService webSocketService;

  private final LocalDate tomorrow = LocalDate.now().plusDays(1);

  private User assignee;
  private User other;
  private Task task;

  @BeforeEach
  void setUp() {
    assignee = saveUser("deadline-a@test.com", "deadlinea", "0301");
    other = saveUser("deadline-b@test.com", "deadlineb", "0302");
    Workspace workspace = workspaceRepository.save(Workspace.builder()
        .workspaceName("마감 확인용")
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

  private Todo saveTodo(String title, LocalDate dueDate, TodoStatus status, User owner) {
    return todoRepository.save(Todo.builder()
        .task(task)
        .title(title)
        .status(status)
        .dueDate(dueDate)
        .assignee(owner)
        .build());
  }

  private List<Notification> remindersOf(User user) {
    return notificationRepository.findByUser_IdOrderByIdDesc(user.getId(), Pageable.unpaged())
        .stream()
        .filter(n -> n.getType() == NotificationType.TODO_DEADLINE_APPROACHING)
        .toList();
  }

  @Test
  @DisplayName("내일 마감이고 검수가 안 끝난 Todo 의 담당자만 받는다")
  void remindsOnlyOpenTodosDueTomorrow() {
    Todo inProgress = saveTodo("슬라이드", tomorrow, TodoStatus.IN_PROGRESS, assignee);
    Todo waiting = saveTodo("대본", tomorrow, TodoStatus.WAITING_REVIEW, assignee);
    saveTodo("장소 예약", tomorrow, TodoStatus.CONFIRMED, assignee);
    saveTodo("리허설", tomorrow.plusDays(1), TodoStatus.IN_PROGRESS, assignee);
    saveTodo("포스터", tomorrow, TodoStatus.IN_PROGRESS, null);

    int sent = reminder.remindDueTomorrow();

    assertThat(sent).isEqualTo(2);
    assertThat(remindersOf(assignee))
        .extracting(Notification::getRelatedEntityId, Notification::getMessage)
        .containsExactlyInAnyOrder(
            tuple(inProgress.getId(), "'슬라이드' 할일 마감이 내일입니다."),
            tuple(waiting.getId(), "'대본' 할일 마감이 내일입니다."));
  }

  @Test
  @DisplayName("다시 돌려도 같은 담당자에게 두 번 보내지 않는다")
  void remindsOnce() {
    saveTodo("슬라이드", tomorrow, TodoStatus.IN_PROGRESS, assignee);

    reminder.remindDueTomorrow();
    int second = reminder.remindDueTomorrow();

    assertThat(second).isZero();
    assertThat(remindersOf(assignee)).hasSize(1);
  }

  @Test
  @DisplayName("받은 알림을 지워도 다시 보내지 않는다")
  void doesNotResendAfterNotificationDeleted() {
    saveTodo("슬라이드", tomorrow, TodoStatus.IN_PROGRESS, assignee);
    reminder.remindDueTomorrow();

    notificationRepository.deleteAll(remindersOf(assignee));

    assertThat(reminder.remindDueTomorrow()).isZero();
    assertThat(remindersOf(assignee)).isEmpty();
  }

  @Test
  @DisplayName("담당자가 바뀌면 새 담당자도 한 번 받는다")
  void remindsNewAssignee() {
    Todo todo = saveTodo("슬라이드", tomorrow, TodoStatus.IN_PROGRESS, assignee);
    reminder.remindDueTomorrow();

    todo.assignTo(other);
    int sent = reminder.remindDueTomorrow();

    assertThat(sent).isEqualTo(1);
    assertThat(remindersOf(other)).hasSize(1);
  }

  @Test
  @DisplayName("탈퇴한 담당자에게는 보내지 않는다")
  void skipsWithdrawnAssignee() {
    saveTodo("슬라이드", tomorrow, TodoStatus.IN_PROGRESS, other);
    other.withdraw("withdrawn@test.com", "탈퇴한 사용자#0302", "unusable");

    assertThat(reminder.remindDueTomorrow()).isZero();
  }

  @Test
  @DisplayName("트랜잭션 안에서는 실시간 전송을 하지 않는다")
  void sendsAfterCommitOnly() {
    saveTodo("슬라이드", tomorrow, TodoStatus.IN_PROGRESS, assignee);

    reminder.remindDueTomorrow();

    verify(webSocketService, never()).sendNotificationToUser(anyLong(), any());
  }
}
