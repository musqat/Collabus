package com.muscat.Collabus.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.muscat.Collabus.Task.entity.Task;
import com.muscat.Collabus.Task.entity.TaskHistory;
import com.muscat.Collabus.Task.model.TaskRequestDto;
import com.muscat.Collabus.Task.model.TaskUpdateRequestDto;
import com.muscat.Collabus.Task.repository.TaskHistoryRepository;
import com.muscat.Collabus.Task.repository.TaskRepository;
import com.muscat.Collabus.Task.service.TaskService;
import com.muscat.Collabus.Todo.model.TodoRequestDto;
import com.muscat.Collabus.Todo.model.TodoResponseDto;
import com.muscat.Collabus.Todo.model.TodoUpdateRequestDto;
import com.muscat.Collabus.Todo.repository.TodoRepository;
import com.muscat.Collabus.Todo.service.TodoService;
import com.muscat.Collabus.User.entity.User;
import com.muscat.Collabus.User.repository.UserRepository;
import com.muscat.Collabus.Workspace.entity.Workspace;
import com.muscat.Collabus.Workspace.repository.WorkspaceRepository;
import com.muscat.Collabus.WorkspaceUser.entity.WorkspaceUser;
import com.muscat.Collabus.WorkspaceUser.entity.WorkspaceUserPk;
import com.muscat.Collabus.WorkspaceUser.repository.WorkspaceUserRepository;
import com.muscat.Collabus.WorkspaceUser.service.WorkspaceUserService;
import com.muscat.Collabus.config.token.RefreshTokenService;
import com.muscat.Collabus.enums.TaskHistoryType;
import com.muscat.Collabus.enums.role.SystemRole;
import com.muscat.Collabus.enums.role.WorkspaceRole;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

/**
 * Task · Todo 를 바꾸는 서비스 호출이 변경 이력을 남기는지 실제 JPA 로 확인
 */
@SpringBootTest
@Transactional
@DisplayName("Task 변경 이력 통합 테스트")
class TaskHistoryIntegrationTest {

  @Autowired
  private TaskService taskService;

  @Autowired
  private TodoService todoService;

  @Autowired
  private TaskHistoryRepository taskHistoryRepository;

  @Autowired
  private TaskRepository taskRepository;

  @Autowired
  private TodoRepository todoRepository;

  @Autowired
  private UserRepository userRepository;

  @Autowired
  private WorkspaceRepository workspaceRepository;

  @Autowired
  private WorkspaceUserRepository workspaceUserRepository;

  @Autowired
  private WorkspaceUserService workspaceUserService;

  @MockitoBean
  private RefreshTokenService refreshTokenService;

  private User master;
  private User member;
  private Workspace workspace;
  private Long taskId;

  @BeforeEach
  void setUp() {
    master = saveUser("history-master@test.com", "hmaster", "0201");
    member = saveUser("history-member@test.com", "hmember", "0202");
    workspace = workspaceRepository.save(Workspace.builder()
        .workspaceName("이력 확인용")
        .description("변경 이력")
        .founder(master)
        .build());
    join(master, WorkspaceRole.MASTER);
    join(member, WorkspaceRole.MEMBER);

    TaskRequestDto dto = new TaskRequestDto();
    dto.setTitle("기획서");
    dto.setDescription("초안");
    dto.setDueDate(LocalDate.now().plusDays(10));
    dto.setWorkspaceId(workspace.getId());
    taskId = taskService.createTask(dto, master.getId()).getId();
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

  private void join(User user, WorkspaceRole role) {
    workspaceUserRepository.save(WorkspaceUser.builder()
        .id(new WorkspaceUserPk(workspace.getId(), user.getId()))
        .workspace(workspace)
        .user(user)
        .role(role)
        .build());
  }

  private List<TaskHistory> histories() {
    return taskHistoryRepository.findAllByTask_IdOrderByIdAsc(taskId);
  }

  private Task task() {
    return taskRepository.findById(taskId).orElseThrow();
  }

  @Test
  @DisplayName("Task 를 만들 때는 이력이 없다")
  void createLeavesNoHistory() {
    assertThat(histories()).isEmpty();
  }

  @Test
  @DisplayName("Task 수정은 바뀐 항목만 전후 값과 함께 남는다")
  void updateRecordsChangedFields() {
    LocalDate before = task().getDueDate();
    LocalDate after = before.plusDays(5);

    taskService.updateTask(taskId, TaskUpdateRequestDto.builder()
        .title("기획서 v2").description("초안").dueDate(after).version(task().getVersion())
        .build(), master.getId());

    assertThat(histories())
        .extracting(TaskHistory::getType, TaskHistory::getBeforeValue, TaskHistory::getAfterValue)
        .containsExactly(
            tuple(TaskHistoryType.TASK_TITLE_CHANGED, "기획서", "기획서 v2"),
            tuple(TaskHistoryType.TASK_DUE_DATE_CHANGED, before.toString(), after.toString()));
    assertThat(histories()).allSatisfy(history ->
        assertThat(history.getActor().getId()).isEqualTo(master.getId()));
  }

  @Test
  @DisplayName("멤버 추가 · 매니저 변경 · 멤버 제외가 순서대로 남는다")
  void memberChangesRecorded() {
    taskService.assignUserToTask(taskId, member.getId(), master.getId());
    taskService.assignTaskManager(taskId, member.getId(), master.getId());
    taskService.assignTaskManager(taskId, master.getId(), master.getId());
    taskService.removeUserFromTask(taskId, member.getId(), master.getId());

    assertThat(histories())
        .extracting(TaskHistory::getType, TaskHistory::getTarget,
            TaskHistory::getBeforeValue, TaskHistory::getAfterValue)
        .containsExactly(
            tuple(TaskHistoryType.MEMBER_ADDED, "hmember#0202", null, null),
            tuple(TaskHistoryType.TASK_MANAGER_CHANGED, null, "hmaster#0201", "hmember#0202"),
            tuple(TaskHistoryType.TASK_MANAGER_CHANGED, null, "hmember#0202", "hmaster#0201"),
            tuple(TaskHistoryType.MEMBER_REMOVED, "hmember#0202", null, null));
  }

  @Test
  @DisplayName("Todo 생성부터 삭제까지 Task 이력에 남는다")
  void todoLifecycleRecorded() {
    taskService.assignUserToTask(taskId, member.getId(), master.getId());
    LocalDate due = LocalDate.now().plusDays(3);
    TodoResponseDto todo = todoService.createTodo(TodoRequestDto.builder()
        .taskId(taskId).title("표지").description("표지 작업").dueDate(due).build(), master.getId());
    Long todoId = todo.getId();

    todoService.updateTodo(todoId, TodoUpdateRequestDto.builder()
        .title("표지 시안").description("표지 작업").dueDate(due.plusDays(1))
        .version(todoRepository.findById(todoId).orElseThrow().getVersion())
        .build(), master.getId());
    todoService.changeAssignee(todoId, member.getId(), master.getId());
    todoService.completeOwnTodo(todoId, member.getId());
    todoService.confirmTodoCompletion(todoId, master.getId());
    todoService.deleteTodo(todoId, master.getId());

    assertThat(histories())
        .extracting(TaskHistory::getType, TaskHistory::getTarget,
            TaskHistory::getBeforeValue, TaskHistory::getAfterValue)
        .containsExactly(
            tuple(TaskHistoryType.MEMBER_ADDED, "hmember#0202", null, null),
            tuple(TaskHistoryType.TODO_CREATED, "표지", null, null),
            tuple(TaskHistoryType.TODO_TITLE_CHANGED, "표지 시안", "표지", "표지 시안"),
            tuple(TaskHistoryType.TODO_DUE_DATE_CHANGED, "표지 시안",
                due.toString(), due.plusDays(1).toString()),
            tuple(TaskHistoryType.TODO_ASSIGNEE_CHANGED, "표지 시안", "hmaster#0201", "hmember#0202"),
            tuple(TaskHistoryType.TODO_REVIEW_REQUESTED, "표지 시안", null, null),
            tuple(TaskHistoryType.TODO_CONFIRMED, "표지 시안", null, null),
            tuple(TaskHistoryType.TODO_DELETED, "표지 시안", null, null));

    assertThat(histories().get(5).getActor().getId()).isEqualTo(member.getId());
  }

  @Test
  @DisplayName("멤버가 워크스페이스를 나가면 참여 해제와 담당 비움이 그 멤버 이름으로 남는다")
  void leavingMemberRecorded() {
    taskService.assignUserToTask(taskId, member.getId(), master.getId());
    todoService.createTodo(TodoRequestDto.builder()
        .taskId(taskId).title("교정").description("교정 작업")
        .dueDate(LocalDate.now().plusDays(3)).assigneeId(member.getId()).build(), master.getId());

    workspaceUserService.leaveWorkspace(workspace.getId(), member.getId());

    List<TaskHistory> histories = histories();
    assertThat(histories.subList(2, histories.size()))
        .extracting(TaskHistory::getType, TaskHistory::getTarget,
            TaskHistory::getBeforeValue, TaskHistory::getAfterValue)
        .containsExactly(
            tuple(TaskHistoryType.MEMBER_REMOVED, "hmember#0202", null, null),
            tuple(TaskHistoryType.TODO_ASSIGNEE_CHANGED, "교정", "hmember#0202", null));
    assertThat(histories.get(2).getActor().getId()).isEqualTo(member.getId());
  }
}
