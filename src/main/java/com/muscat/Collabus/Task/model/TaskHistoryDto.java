package com.muscat.Collabus.Task.model;

import com.muscat.Collabus.Task.entity.TaskHistory;
import com.muscat.Collabus.enums.TaskHistoryType;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
@Schema(description = "Task 변경 이력 응답 DTO")
public class TaskHistoryDto {

  @Schema(description = "이력 ID", example = "12")
  private Long id;

  @Schema(description = "변경 종류", example = "TODO_ASSIGNEE_CHANGED")
  private TaskHistoryType type;

  @Schema(description = "바꾼 사람 표시 이름, 지워진 계정이면 null", example = "muscat#1234")
  private String actorDisplayName;

  @Schema(description = "바뀐 대상(Todo 제목 · 멤버 표시 이름)", example = "표지 시안")
  private String target;

  @Schema(description = "바뀌기 전 값", example = "muscat#1234")
  private String beforeValue;

  @Schema(description = "바뀐 뒤 값", example = "lime#5678")
  private String afterValue;

  @Schema(description = "바뀐 시각", example = "2026-12-02T14:30:00")
  private LocalDateTime createdAt;

  public static TaskHistoryDto from(TaskHistory history) {
    return TaskHistoryDto.builder()
        .id(history.getId())
        .type(history.getType())
        .actorDisplayName(history.getActor() == null ? null : history.getActor().getDisplayName())
        .target(history.getTarget())
        .beforeValue(history.getBeforeValue())
        .afterValue(history.getAfterValue())
        .createdAt(history.getCreatedAt())
        .build();
  }
}
