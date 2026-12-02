package com.muscat.Collabus.Task.entity;

import com.muscat.Collabus.User.entity.User;
import com.muscat.Collabus.enums.TaskHistoryType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

/**
 * Task 와 딸린 Todo 에서 누가 무엇을 바꿨는지 남기는 이력
 */
@Getter
@Builder
@AllArgsConstructor
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "task_histories")
public class TaskHistory {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "task_id", nullable = false)
  @OnDelete(action = OnDeleteAction.CASCADE)
  private Task task;

  // 바꾼 사람, 지워진 계정이면 null
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "actor_id")
  @OnDelete(action = OnDeleteAction.SET_NULL)
  private User actor;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  private TaskHistoryType type;

  // 바뀐 대상 이름(Todo 제목 · 멤버 표시 이름)
  @Column
  private String target;

  @Column(name = "before_value")
  private String beforeValue;

  @Column(name = "after_value")
  private String afterValue;

  @Column(name = "created_at", nullable = false, updatable = false)
  private LocalDateTime createdAt;

  @PrePersist
  void prePersist() {
    if (createdAt == null) {
      createdAt = LocalDateTime.now();
    }
  }
}
