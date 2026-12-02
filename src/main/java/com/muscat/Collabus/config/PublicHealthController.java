package com.muscat.Collabus.config;

import io.swagger.v3.oas.annotations.Hidden;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.actuate.health.HealthEndpoint;
import org.springframework.boot.actuate.health.Status;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 관리 포트로 옮긴 헬스체크를 서비스 포트의 같은 주소로도 여는 컨트롤러
 */
@Hidden
@RestController
@RequiredArgsConstructor
public class PublicHealthController {

  private final HealthEndpoint healthEndpoint;

  // 상태만 담은 헬스체크, UP 이 아니면 503
  @GetMapping("/actuator/health")
  public ResponseEntity<Map<String, String>> health() {
    Status status = healthEndpoint.health().getStatus();
    return ResponseEntity.status(Status.UP.equals(status) ? 200 : 503)
        .body(Map.of("status", status.getCode()));
  }
}
