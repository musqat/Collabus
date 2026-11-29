package com.muscat.Collabus.Demo.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 공개 데모 방문자 한 명에게 만들어 주는 데이터 묶음
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "demo_sandboxes")
public class DemoSandbox {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false, updatable = false)
  private LocalDateTime createdAt;

  @Column(nullable = false)
  private LocalDateTime expiresAt;

  private DemoSandbox(LocalDateTime createdAt, LocalDateTime expiresAt) {
    this.createdAt = createdAt;
    this.expiresAt = expiresAt;
  }

  public static DemoSandbox open(LocalDateTime now, LocalDateTime expiresAt) {
    return new DemoSandbox(now, expiresAt);
  }
}
