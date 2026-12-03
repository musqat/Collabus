package com.muscat.Collabus.Todo.service.impl;

import com.muscat.Collabus.common.util.VersionGuard;
import java.util.Set;
import com.muscat.Collabus.common.util.SortGuard;
import com.muscat.Collabus.Notification.service.NotificationService;
import com.muscat.Collabus.Task.entity.Task;
import com.muscat.Collabus.Task.repository.TaskUserRepository;
import com.muscat.Collabus.Todo.entity.Todo;
import com.muscat.Collabus.Todo.mapper.TodoMapper;
import com.muscat.Collabus.Todo.model.TodoRequestDto;
import com.muscat.Collabus.Todo.model.TodoUpdateRequestDto;
import com.muscat.Collabus.Todo.model.TodoResponseDto;
import com.muscat.Collabus.Todo.event.FilesDeletedEvent;
import com.muscat.Collabus.Todo.repository.TodoFileRepository;
import com.muscat.Collabus.Todo.repository.TodoRepository;
import com.muscat.Collabus.Task.service.TaskHistoryRecorder;
import com.muscat.Collabus.Todo.service.TodoService;
import com.muscat.Collabus.enums.TaskHistoryType;
import com.muscat.Collabus.User.entity.User;
import com.muscat.Collabus.Workspace.event.BoardChangedEvent;
import com.muscat.Collabus.common.dto.PageResponseDto;
import com.muscat.Collabus.common.exception.BusinessException;
import com.muscat.Collabus.common.util.EntityFinderUtil;
import com.muscat.Collabus.common.util.ParticipantUtil;
import com.muscat.Collabus.common.util.TaskAuthorityUtil;
import com.muscat.Collabus.common.util.TodoSpecifications;
import org.springframework.data.jpa.domain.Specification;
import com.muscat.Collabus.enums.NotificationType;
import com.muscat.Collabus.enums.response.TodoResponse;
import com.muscat.Collabus.enums.role.TaskRole;
import com.muscat.Collabus.enums.status.TodoStatus;
import org.springframework.transaction.annotation.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TodoServiceImpl implements TodoService {

    // 담당자 이름순 정렬을 위해 연관 경로를 하나 열어 둔다
    private static final Set<String> SORT_PATHS = Set.of("assignee.displayName");

    private final SortGuard sortGuard;
    private final TodoRepository todoRepository;
    private final TodoFileRepository todoFileRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final TodoMapper todoMapper;
    private final ParticipantUtil participantUtil;
    private final TaskAuthorityUtil taskAuthorityUtil;
    private final EntityFinderUtil finder;
    private final NotificationService notificationService;
    private final TaskUserRepository taskUserRepository;
    private final TaskHistoryRecorder historyRecorder;

    @Override
    @Transactional
    public TodoResponseDto createTodo(TodoRequestDto dto, Long creatorId) {
        Task task = finder.findTaskById(dto.getTaskId());
        // Task Manager 또는 Workspace Master/Manager만 Todo 생성 가능
        taskAuthorityUtil.validateCanManageTask(task, creatorId);

        validateDueDate(dto.getDueDate(), task);

        // 담당자 미지정 시 생성자를 담당자로 지정
        Long assigneeId = dto.getAssigneeId() != null ? dto.getAssigneeId() : creatorId;
        // 따로 정한 담당자는 Task 참여자만
        if (!assigneeId.equals(creatorId)) {
            participantUtil.validateTaskParticipant(task.getId(), assigneeId);
        }
        User assignee = finder.findUserById(assigneeId);
        Todo todo = todoMapper.mapToEntity(dto, task, assignee);
        Todo savedTodo = todoRepository.save(todo);
        historyRecorder.record(task, creatorId, TaskHistoryType.TODO_CREATED, savedTodo.getTitle());

        // 담당자가 생성자와 다른 경우 알림 전송
        if (!assigneeId.equals(creatorId)) {
            String message = String.format("'%s' 할일이 새로 할당되었습니다.", todo.getTitle());
            notificationService.createNotification(assigneeId,
                    NotificationType.TODO_ASSIGNED, message, savedTodo.getId());
        }

        publishBoardChanged(task);
        return todoMapper.mapToDto(savedTodo);
    }

    @Override
    @Transactional
    public TodoResponseDto updateTodo(Long todoId, TodoUpdateRequestDto dto, Long updaterId) {
        Todo todo = finder.findTodoById(todoId);
        validateManagerAuthority(todo.getTask(), updaterId);
        VersionGuard.requireSame(todo.getVersion(), dto.getVersion());
        if (!dto.getDueDate().equals(todo.getDueDate())) {
            validateDueDate(dto.getDueDate(), todo.getTask());
        }

        String beforeTitle = todo.getTitle();
        LocalDate beforeDueDate = todo.getDueDate();
        todoMapper.updateFromDto(dto, todo);
        historyRecorder.recordIfChanged(todo.getTask(), updaterId, TaskHistoryType.TODO_TITLE_CHANGED,
                todo.getTitle(), beforeTitle, todo.getTitle());
        historyRecorder.recordIfChanged(todo.getTask(), updaterId, TaskHistoryType.TODO_DUE_DATE_CHANGED,
                todo.getTitle(), beforeDueDate, todo.getDueDate());
        // 올라간 버전을 응답에 담기 위한 반영
        todoRepository.flush();
        publishBoardChanged(todo.getTask());
        return todoMapper.mapToDto(todo);
    }

    @Override
    @Transactional
    public void deleteTodo(Long todoId, Long userId) {
        Todo todo = finder.findTodoById(todoId);
        validateManagerAuthority(todo.getTask(), userId);

        // 레코드는 캐스케이드가 지우지만 디스크 파일은 남으므로 경로를 미리 모아둔다
        List<String> fileUrls = todoFileRepository.findAllByWork_Todo_Id(todoId)
                .stream().map(TodoFileRepository.FileLocation::getFileUrl).toList();

        todoRepository.delete(todo);
        historyRecorder.record(todo.getTask(), userId, TaskHistoryType.TODO_DELETED, todo.getTitle());
        eventPublisher.publishEvent(new FilesDeletedEvent(fileUrls));
        publishBoardChanged(todo.getTask());
    }

    @Override
    public TodoResponseDto getTodoById(Long todoId, Long requesterId) {
        return todoMapper.mapToDto(taskAuthorityUtil.requireViewableTodo(todoId, requesterId));
    }

    @Override
    public PageResponseDto<TodoResponseDto> getTodosByTask(Long taskId, Long requesterId,
            String status, String keyword, Pageable pageable) {
        taskAuthorityUtil.requireViewableTask(taskId, requesterId);

        Specification<Todo> spec = TodoSpecifications.inTask(taskId);
        if (status != null) {
            spec = spec.and(TodoSpecifications.hasStatus(parseStatus(status)));
        }
        if (keyword != null && !keyword.isBlank()) {
            spec = spec.and(TodoSpecifications.matches(keyword.trim()));
        }

        Pageable safePageable = sortGuard.apply(pageable, Todo.class, SORT_PATHS);
        Page<Todo> todos = todoRepository.findAll(spec, safePageable);

        return PageResponseDto.of(todos, todoMapper::mapToDto);
    }

    private TodoStatus parseStatus(String status) {
        try {
            return TodoStatus.valueOf(status);
        } catch (IllegalArgumentException e) {
            // 잘못된 쿼리 파라미터는 500 대신 400 응답
            throw new BusinessException(TodoResponse.INVALID_STATUS);
        }
    }

    @Override
    @Transactional
    public void completeOwnTodo(Long todoId, Long userId) {
        Todo todo = finder.findTodoById(todoId);
        participantUtil.validateTaskParticipant(todo.getTask().getId(), userId);
        validateAssignee(todo, userId);

        todo.requestReview();
        historyRecorder.record(todo.getTask(), userId, TaskHistoryType.TODO_REVIEW_REQUESTED,
                todo.getTitle());

        // Task 모든 MANAGER에게 검수 요청 알림 전송
        Task task = todo.getTask();
        String reviewMessage = String.format("'%s' 할일이 완료되어 검수를 기다리고 있습니다.", todo.getTitle());
        taskUserRepository.findByTaskAndRole(task, TaskRole.MANAGER).stream()
                .filter(m -> !m.getUser().getId().equals(userId))
                .forEach(m -> notificationService.createNotification(
                        m.getUser().getId(), NotificationType.TODO_REVIEW_REQUESTED, reviewMessage, todoId));
        publishBoardChanged(task);
    }

    // WAITING_REVIEW 상태 검사는 Todo.confirm() 안에 있다
    @Override
    @Transactional
    public TodoResponseDto confirmTodoCompletion(Long todoId, Long taskManagerId) {
        Todo todo = finder.findTodoById(todoId);
        taskAuthorityUtil.validateTaskManager(todo.getTask(), taskManagerId);

        todo.confirm();
        historyRecorder.record(todo.getTask(), taskManagerId, TaskHistoryType.TODO_CONFIRMED,
                todo.getTitle());

        // 담당자에게 검수 완료 알림 전송
        if (todo.getAssignee() != null && !todo.getAssignee().getId().equals(taskManagerId)) {
            String message = String.format("'%s' 할일이 검수 완료되었습니다.", todo.getTitle());
            notificationService.createNotification(todo.getAssignee().getId(),
                    NotificationType.TODO_COMPLETED, message, todoId);
        }

        publishBoardChanged(todo.getTask());
        return todoMapper.mapToDto(todo);
    }

    @Override
    @Transactional
    public void changeAssignee(Long todoId, Long newAssigneeId, Long managerId) {
        Todo todo = finder.findTodoById(todoId);
        Task task = todo.getTask();

        // 권한 검증: Task Manager만 담당자 변경 가능
        taskAuthorityUtil.validateTaskManager(task, managerId);

        // 같은 사람으로 변경 불가
        if (todo.getAssignee() != null && todo.getAssignee().getId().equals(newAssigneeId)) {
            throw new BusinessException(TodoResponse.ALREADY_ASSIGNED_TO_USER);
        }

        // Task 참여자 확인
        participantUtil.validateTaskParticipant(task.getId(), newAssigneeId);

        User newAssignee = finder.findUserById(newAssigneeId);

        historyRecorder.record(task, managerId, TaskHistoryType.TODO_ASSIGNEE_CHANGED, todo.getTitle(),
                TaskHistoryRecorder.nameOf(todo.getAssignee()), TaskHistoryRecorder.nameOf(newAssignee));
        todo.assignTo(newAssignee);

        // 새로운 담당자에게 할당 알림 전송
        if (!newAssigneeId.equals(managerId)) {
            String message = String.format("'%s' 할일이 새로 할당되었습니다.", todo.getTitle());
            notificationService.createNotification(newAssigneeId,
                    NotificationType.TODO_ASSIGNED, message, todoId);
        }
        publishBoardChanged(task);
    }

    private void publishBoardChanged(Task task) {
        eventPublisher.publishEvent(new BoardChangedEvent(task.getWorkspace().getId()));
    }

    private void validateDueDate(LocalDate dueDate, Task task) {
        if (dueDate.isAfter(task.getDueDate())) {
            throw new BusinessException(TodoResponse.NEED_BEFORE_TASK_DUE_DATE);
        }
        if (dueDate.isBefore(LocalDate.now())) {
            throw new BusinessException(TodoResponse.NEED_AFTER_NOW_DATE);
        }
    }

    private void validateAssignee(Todo todo, Long userId) {
        if (todo.getAssignee() == null || !todo.getAssignee().getId().equals(userId)) {
            throw new BusinessException(TodoResponse.ONLY_ASSIGNEE_CAN_COMPLETE);
        }
    }

    private void validateManagerAuthority(Task task, Long userId) {
        // Workspace MASTER 또는 Task MANAGER만 가능
        if (!taskAuthorityUtil.canManageTask(task, userId)) {
            throw new BusinessException(TodoResponse.ONLY_MANAGER_AUTHORIZED);
        }
    }
}
