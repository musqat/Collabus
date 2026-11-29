package com.muscat.Collabus.Demo.repository;

import com.muscat.Collabus.Demo.entity.DemoSandbox;
import java.time.LocalDateTime;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DemoSandboxRepository extends JpaRepository<DemoSandbox, Long> {

  long countByExpiresAtAfter(LocalDateTime now);
}
