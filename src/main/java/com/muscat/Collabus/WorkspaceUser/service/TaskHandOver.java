package com.muscat.Collabus.WorkspaceUser.service;

import com.muscat.Collabus.Task.entity.Task;
import com.muscat.Collabus.Task.entity.TaskUser;
import com.muscat.Collabus.Task.entity.TaskUserPk;
import com.muscat.Collabus.Task.repository.TaskRepository;
import com.muscat.Collabus.Task.repository.TaskUserRepository;
import com.muscat.Collabus.Todo.repository.TodoRepository;
import com.muscat.Collabus.User.entity.User;
import com.muscat.Collabus.Workspace.event.BoardChangedEvent;
import com.muscat.Collabus.WorkspaceUser.repository.WorkspaceUserRepository;
import com.muscat.Collabus.enums.role.TaskRole;
import com.muscat.Collabus.enums.role.WorkspaceRole;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/**
 * 워크스페이스를 떠난 사람의 Task 자리를 정리하는 컴포넌트
 */
@Component
@RequiredArgsConstructor
public class TaskHandOver {

  private final TaskRepository taskRepository;
  private final TaskUserRepository taskUserRepository;
  private final TodoRepository todoRepository;
  private final WorkspaceUserRepository workspaceUserRepository;
  private final ApplicationEventPublisher eventPublisher;

  // 매니저 자리는 MASTER 에게, Task 참여는 삭제, 담당 Todo 는 담당자 비움
  public void releaseTasks(Long workspaceId, Long leaverId) {
    taskUserRepository.deleteAll(
        taskUserRepository.findAllByTask_Workspace_IdAndUser_Id(workspaceId, leaverId));

    User master = workspaceUserRepository
        .findFirstById_WorkspaceIdAndRole(workspaceId, WorkspaceRole.MASTER)
        .orElseThrow()
        .getUser();
    for (Task task : taskRepository.findAllByWorkspace_IdAndTaskManager_Id(workspaceId, leaverId)) {
      task.changeManager(master);
      taskUserRepository.findByTaskAndUser(task, master).ifPresentOrElse(
          taskUser -> taskUser.changeRole(TaskRole.MANAGER),
          () -> taskUserRepository.save(TaskUser.builder()
              .id(new TaskUserPk(task.getId(), master.getId()))
              .task(task)
              .user(master)
              .role(TaskRole.MANAGER)
              .build()));
    }

    todoRepository.findAllByTask_Workspace_IdAndAssignee_Id(workspaceId, leaverId)
        .forEach(todo -> todo.assignTo(null));
    eventPublisher.publishEvent(new BoardChangedEvent(workspaceId));
  }
}
