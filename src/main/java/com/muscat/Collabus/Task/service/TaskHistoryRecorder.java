package com.muscat.Collabus.Task.service;

import com.muscat.Collabus.Task.entity.Task;
import com.muscat.Collabus.Task.entity.TaskHistory;
import com.muscat.Collabus.Task.repository.TaskHistoryRepository;
import com.muscat.Collabus.User.entity.User;
import com.muscat.Collabus.User.repository.UserRepository;
import com.muscat.Collabus.enums.TaskHistoryType;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Task 변경 이력을 남기는 컴포넌트
 */
@Component
@RequiredArgsConstructor
public class TaskHistoryRecorder {

  private static final int MAX_VALUE_LENGTH = 255;

  private final TaskHistoryRepository taskHistoryRepository;
  private final UserRepository userRepository;

  // 대상 · 전후 값이 없는 이력 한 줄
  public void record(Task task, Long actorId, TaskHistoryType type, String target) {
    record(task, actorId, type, target, null, null);
  }

  // 이력 한 줄, 값은 문자열로 바꿔 길이 상한까지
  public void record(Task task, Long actorId, TaskHistoryType type, String target,
      Object before, Object after) {
    taskHistoryRepository.save(TaskHistory.builder()
        .task(task)
        .actor(actorId == null ? null : userRepository.getReferenceById(actorId))
        .type(type)
        .target(clip(target))
        .beforeValue(clip(before))
        .afterValue(clip(after))
        .build());
  }

  // 값이 바뀌었을 때만 남기는 이력
  public void recordIfChanged(Task task, Long actorId, TaskHistoryType type, String target,
      Object before, Object after) {
    if (!Objects.equals(before, after)) {
      record(task, actorId, type, target, before, after);
    }
  }

  // 사용자 표시 이름, 없으면 null
  public static String nameOf(User user) {
    return user == null ? null : user.getDisplayName();
  }

  private static String clip(Object value) {
    if (value == null) {
      return null;
    }
    String text = value.toString();
    return text.length() > MAX_VALUE_LENGTH ? text.substring(0, MAX_VALUE_LENGTH) : text;
  }
}
