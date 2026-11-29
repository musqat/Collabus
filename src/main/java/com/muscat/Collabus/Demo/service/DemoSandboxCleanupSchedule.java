package com.muscat.Collabus.Demo.service;

import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 서버가 깨어 있는 동안 만료된 데모 샌드박스를 주기적으로 지운다
 */
@Component
@RequiredArgsConstructor
class DemoSandboxCleanupSchedule {

  private final DemoSandboxCleaner cleaner;

  @Scheduled(fixedDelayString = "${demo.sandbox.cleanup-interval:PT10M}",
      initialDelayString = "${demo.sandbox.cleanup-interval:PT10M}")
  void run() {
    cleaner.removeExpired();
  }
}
