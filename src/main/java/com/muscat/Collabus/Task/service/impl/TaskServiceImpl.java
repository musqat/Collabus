package com.muscat.Collabus.Task.service.impl;

import com.muscat.Collabus.common.util.VersionGuard;
import java.util.Objects;
import java.util.Set;
import com.muscat.Collabus.common.dto.PageResponseDto;
import org.springframework.data.domain.Pageable;
import com.muscat.Collabus.Notification.service.NotificationService;
import com.muscat.Collabus.Task.entity.Task;
import com.muscat.Collabus.Task.entity.TaskUser;
import com.muscat.Collabus.Task.entity.TaskUserPk;
import com.muscat.Collabus.Task.mapper.TaskMapper;
import com.muscat.Collabus.Task.mapper.TaskUserMapper;
import com.muscat.Collabus.Task.model.TaskRequestDto;
import com.muscat.Collabus.Task.model.TaskResponseDto;
import com.muscat.Collabus.Task.model.TaskUpdateRequestDto;
import com.muscat.Collabus.Task.model.TaskHistoryDto;
import com.muscat.Collabus.Task.model.TaskUserResponseDto;
import com.muscat.Collabus.Task.repository.TaskHistoryRepository;
import org.springframework.data.domain.PageRequest;
import com.muscat.Collabus.Task.repository.TaskRepository;
import com.muscat.Collabus.common.util.SortGuard;
import com.muscat.Collabus.common.util.TaskSpecifications;
import com.muscat.Collabus.enums.status.TodoStatus;
import com.muscat.Collabus.common.util.TodoSpecifications;
import com.muscat.Collabus.Todo.entity.Todo;
import com.muscat.Collabus.Todo.repository.TodoRepository;
import com.muscat.Collabus.Task.model.TodoProgressDto;
import com.muscat.Collabus.Todo.event.FilesDeletedEvent;
import com.muscat.Collabus.Todo.repository.TodoFileRepository;
import com.muscat.Collabus.Task.repository.TaskUserRepository;
import com.muscat.Collabus.Task.service.TaskHistoryRecorder;
import com.muscat.Collabus.Task.service.TaskService;
import com.muscat.Collabus.enums.TaskHistoryType;
import com.muscat.Collabus.User.entity.User;
import com.muscat.Collabus.Workspace.entity.Workspace;
import com.muscat.Collabus.Workspace.event.BoardChangedEvent;
import com.muscat.Collabus.common.exception.BusinessException;
import com.muscat.Collabus.common.util.EntityFinderUtil;
import com.muscat.Collabus.common.util.ParticipantUtil;
import com.muscat.Collabus.common.util.TaskAuthorityUtil;
import com.muscat.Collabus.enums.NotificationType;
import com.muscat.Collabus.enums.response.CommonResponse;
import com.muscat.Collabus.enums.response.TaskResponse;
import com.muscat.Collabus.enums.role.TaskRole;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TaskServiceImpl implements TaskService {

    private final SortGuard sortGuard;

    // 담당자 이름순 정렬을 위해 연관 경로를 하나 열어 둔다
    private static final Set<String> SORT_PATHS = Set.of("taskManager.displayName");

    private final TaskRepository taskRepository;
    private final TodoFileRepository todoFileRepository;
    private final TodoRepository todoRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final TaskUserRepository taskUserRepository;
    private final TaskMapper taskMapper;
    private final TaskUserMapper taskUserMapper;
    private final TaskAuthorityUtil taskAuthorityUtil;
    private final EntityFinderUtil finder;
    private final NotificationService notificationService;
    private final ParticipantUtil participantUtil;
    private final TaskHistoryRecorder historyRecorder;
    private final TaskHistoryRepository taskHistoryRepository;

    @Transactional
    @Override
    public TaskResponseDto createTask(TaskRequestDto dto, Long userId) {
        User creator = finder.findUserById(userId);
        Workspace workspace = finder.findWorkspaceById(dto.getWorkspaceId());

        // MASTER 또는 MANAGER만 Task 생성 가능
        taskAuthorityUtil.validateCanCreateTask(workspace, userId);

        // Task Manager 처리 - managerId가 null이면 생성자를 Manager로 지정
        User taskManager = null;
        if (dto.getManagerId() != null) {
            taskManager = finder.findUserById(dto.getManagerId());
        } else {
            taskManager = creator; // managerId가 없으면 생성자가 Manager
        }

        // 매니저와 멤버는 같은 워크스페이스 멤버만
        participantUtil.validateWorkspaceParticipant(workspace.getId(), taskManager.getId());
        if (dto.getMemberIds() != null) {
            dto.getMemberIds().forEach(memberId ->
                    participantUtil.validateWorkspaceParticipant(workspace.getId(), memberId));
        }

        Task task = taskRepository.save(taskMapper.mapToEntity(dto, workspace, taskManager));

        // Task Manager를 TaskUser에 추가
        if (taskManager != null) {
            taskUserRepository.save(new TaskUser(
                    new TaskUserPk(task.getId(), taskManager.getId()), task, taskManager, TaskRole.MANAGER));
        }

        // 추가 멤버들을 TaskUser에 추가
        if (dto.getMemberIds() != null && !dto.getMemberIds().isEmpty()) {
            for (Long memberId : dto.getMemberIds()) {
                // 이미 매니저로 추가된 경우 스킵
                if (taskManager != null && memberId.equals(taskManager.getId())) {
                    continue;
                }
                User member = finder.findUserById(memberId);
                taskUserRepository.save(new TaskUser(
                        new TaskUserPk(task.getId(), memberId), task, member, TaskRole.NORMAL));

                // 멤버에게 Task 할당 알림 전송
                if (!memberId.equals(userId)) {
                    String message = String.format("'%s' 태스크에 할당되었습니다.", task.getTitle());
                    notificationService.createNotification(memberId,
                            NotificationType.TASK_ASSIGNED, message, task.getId());
                }
            }
        }

        // Task Manager에게도 알림 전송 (생성자가 아닌 경우)
        if (taskManager != null && !taskManager.getId().equals(userId)) {
            String message = String.format("'%s' 태스크의 매니저로 지정되었습니다.", task.getTitle());
            notificationService.createNotification(taskManager.getId(),
                    NotificationType.TASK_ASSIGNED, message, task.getId());
        }

        publishBoardChanged(task);
        return taskMapper.mapToDto(task);
    }

    @Override
    public TaskResponseDto getTask(Long taskId, Long requesterId) {
        return taskMapper.mapToDto(taskAuthorityUtil.requireViewableTask(taskId, requesterId));
    }

    @Override
    public TodoProgressDto getWorkspaceProgress(Long workspaceId, Long requesterId) {
        taskAuthorityUtil.validateWorkspaceMember(workspaceId, requesterId);

        Specification<Todo> visible = TodoSpecifications.inWorkspace(workspaceId);
        if (!taskAuthorityUtil.canViewAllTasks(workspaceId, requesterId)) {
            visible = visible.and(TodoSpecifications.inTaskParticipatedBy(requesterId));
        }

        return countProgress(visible);
    }

    private TodoProgressDto countProgress(Specification<Todo> scope) {
        return TodoProgressDto.builder()
                .total(todoRepository.count(scope))
                .inProgress(countByStatus(scope, TodoStatus.IN_PROGRESS))
                .waitingReview(countByStatus(scope, TodoStatus.WAITING_REVIEW))
                .confirmed(countByStatus(scope, TodoStatus.CONFIRMED))
                .build();
    }

    private long countByStatus(Specification<Todo> scope, TodoStatus status) {
        return todoRepository.count(scope.and(TodoSpecifications.hasStatus(status)));
    }

    @Transactional
    @Override
    public TaskResponseDto updateTask(Long taskId, TaskUpdateRequestDto dto, Long userId) {
        Task task = finder.findTaskById(taskId);
        taskAuthorityUtil.validateCanManageTask(task, userId);
        VersionGuard.requireSame(task.getVersion(), dto.getVersion());
        if (!dto.getDueDate().equals(task.getDueDate())) {
            validateNewDueDate(task, dto.getDueDate());
        }

        String beforeTitle = task.getTitle();
        String beforeDescription = task.getDescription();
        LocalDate beforeDueDate = task.getDueDate();
        task.update(dto.getTitle(), dto.getDescription(), dto.getDueDate());
        historyRecorder.recordIfChanged(task, userId, TaskHistoryType.TASK_TITLE_CHANGED, null,
                beforeTitle, task.getTitle());
        if (!Objects.equals(beforeDescription, task.getDescription())) {
            historyRecorder.record(task, userId, TaskHistoryType.TASK_DESCRIPTION_CHANGED, null);
        }
        historyRecorder.recordIfChanged(task, userId, TaskHistoryType.TASK_DUE_DATE_CHANGED, null,
                beforeDueDate, task.getDueDate());
        // 올라간 버전을 응답에 담기 위한 반영
        taskRepository.flush();
        publishBoardChanged(task);
        return taskMapper.mapToDto(task);
    }

    @Transactional
    @Override
    public void deleteTask(Long taskId, Long userId) {
        Task task = finder.findTaskById(taskId);
        // Workspace Master 또는 Task Manager 만 삭제할 수 있다
        taskAuthorityUtil.validateCanManageTask(task, userId);

        // 삭제 전에 하위 첨부 파일 경로를 모아 이벤트로 넘긴다
        List<String> fileUrls = todoFileRepository.findAllByWork_Todo_Task_Id(taskId)
                .stream().map(TodoFileRepository.FileLocation::getFileUrl).toList();

        taskRepository.delete(task);
        eventPublisher.publishEvent(new FilesDeletedEvent(fileUrls));
        publishBoardChanged(task);
    }

    @Override
    public PageResponseDto<TaskResponseDto> getTasksByWorkspace(Long workspaceId, Long requesterId,
                                                                String keyword, Pageable pageable) {
        taskAuthorityUtil.validateWorkspaceMember(workspaceId, requesterId);

        Specification<Task> spec = TaskSpecifications.inWorkspace(workspaceId);

        if (!taskAuthorityUtil.canViewAllTasks(workspaceId, requesterId)) {
            spec = spec.and(TaskSpecifications.participatedBy(requesterId));
        }

        // 검색어가 있으면 조건을 더한다
        if (keyword != null && !keyword.isBlank()) {
            spec = spec.and(TaskSpecifications.matches(keyword));
        }

        return PageResponseDto.of(
                taskRepository.findAll(spec, sortGuard.apply(pageable, Task.class, SORT_PATHS)),
                taskMapper::mapToDto);
    }

    @Transactional
    @Override
    public void assignUserToTask(Long taskId, Long targetUserId, Long requesterId) {
        Task task = finder.findTaskById(taskId);
        taskAuthorityUtil.validateWorkspaceMaster(task, requesterId);
        participantUtil.validateWorkspaceParticipant(task.getWorkspace().getId(), targetUserId);

        User targetUser = finder.findUserById(targetUserId);
        if (taskUserRepository.existsByTaskAndUser(task, targetUser)) {
            throw new BusinessException(TaskResponse.TASK_USER_ALREADY_EXISTS);
        }

        taskUserRepository.save(new TaskUser(
                new TaskUserPk(taskId, targetUserId), task, targetUser, TaskRole.NORMAL));
        historyRecorder.record(task, requesterId, TaskHistoryType.MEMBER_ADDED,
                TaskHistoryRecorder.nameOf(targetUser));

        // 할당된 사용자에게 알림 전송
        if (!targetUserId.equals(requesterId)) {
            String message = String.format("'%s' 태스크에 할당되었습니다.", task.getTitle());
            notificationService.createNotification(targetUserId,
                    NotificationType.TASK_ASSIGNED, message, taskId);
        }
        publishBoardChanged(task);
    }

    @Transactional
    @Override
    public void removeUserFromTask(Long taskId, Long targetUserId, Long requesterId) {
        Task task = finder.findTaskById(taskId);
        taskAuthorityUtil.validateCanManageTask(task, requesterId);

        if (taskAuthorityUtil.isTaskManager(task, requesterId) && requesterId.equals(targetUserId)) {
            throw new BusinessException(CommonResponse.CANNOT_REMOVE_SELF);
        }

        TaskUser taskUser = taskUserRepository.findByTaskAndUser(task,
                        finder.findUserById(targetUserId))
                .orElseThrow(
                        () -> new BusinessException(TaskResponse.TASK_USER_NOT_FOUND));
        taskUserRepository.delete(taskUser);
        historyRecorder.record(task, requesterId, TaskHistoryType.MEMBER_REMOVED,
                TaskHistoryRecorder.nameOf(taskUser.getUser()));
        publishBoardChanged(task);
    }

    @Transactional
    @Override
    public void assignTaskManager(Long taskId, Long newManagerId, Long requesterId) {
        Task task = finder.findTaskById(taskId);
        taskAuthorityUtil.validateWorkspaceMaster(task, requesterId);

        User newManager = finder.findUserById(newManagerId);
        TaskUser newManagerTaskUser = taskUserRepository.findByTaskAndUser(task, newManager)
                .orElseThrow(
                        () -> new BusinessException(TaskResponse.TASK_USER_NOT_FOUND));

        taskUserRepository.findAllByTask(task).stream()
                .filter(tu -> tu.getRole() == TaskRole.MANAGER)
                .findFirst()
                .ifPresent(current -> {
                    current.changeRole(TaskRole.NORMAL);
                    taskUserRepository.save(current);
                });

        newManagerTaskUser.changeRole(TaskRole.MANAGER);
        historyRecorder.recordIfChanged(task, requesterId, TaskHistoryType.TASK_MANAGER_CHANGED, null,
                TaskHistoryRecorder.nameOf(task.getTaskManager()), TaskHistoryRecorder.nameOf(newManager));
        task.changeManager(newManager);
        taskRepository.save(task);
        taskUserRepository.save(newManagerTaskUser);
        publishBoardChanged(task);
    }

    @Override
    public PageResponseDto<TaskUserResponseDto> getTaskMembers(Long taskId, Long requesterId,
                                                               Pageable pageable) {
        taskAuthorityUtil.requireViewableTask(taskId, requesterId);
        return PageResponseDto.of(
                taskUserRepository.findAllByTask_Id(taskId, sortGuard.apply(pageable, TaskUser.class)),
                taskUserMapper::mapToDto);
    }

    @Override
    public PageResponseDto<TaskHistoryDto> getTaskHistories(Long taskId, Long requesterId,
                                                            Pageable pageable) {
        taskAuthorityUtil.requireViewableTask(taskId, requesterId);
        // 정렬은 최근 순 고정
        Pageable page = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize());
        return PageResponseDto.of(
                taskHistoryRepository.findAllByTask_IdOrderByIdDesc(taskId, page),
                TaskHistoryDto::from);
    }

    @Override
    public TodoProgressDto getTaskProgress(Long taskId, Long requesterId) {
        taskAuthorityUtil.requireViewableTask(taskId, requesterId);
        return countProgress(TodoSpecifications.inTask(taskId));
    }

    private void publishBoardChanged(Task task) {
        eventPublisher.publishEvent(new BoardChangedEvent(task.getWorkspace().getId()));
    }

    // 바꾼 마감일이 오늘 이후이고 딸린 Todo 마감일보다 이르지 않은지 확인
    private void validateNewDueDate(Task task, LocalDate dueDate) {
        if (dueDate.isBefore(LocalDate.now())) {
            throw new BusinessException(TaskResponse.NEED_AFTER_NOW_DATE);
        }
        todoRepository.findFirstByTask_IdOrderByDueDateDesc(task.getId())
                .filter(latest -> dueDate.isBefore(latest.getDueDate()))
                .ifPresent(latest -> {
                    throw new BusinessException(TaskResponse.NEED_AFTER_TODO_DUE_DATE);
                });
    }
}
