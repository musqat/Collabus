package com.muscat.Collabus.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.muscat.Collabus.config.token.RefreshTokenService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.actuate.observability.AutoConfigureObservability;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalManagementPort;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/**
 * 운영 지표는 관리 포트에서만, 헬스체크는 서비스 포트에서도 열리는지 확인
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureObservability
@DisplayName("운영 지표 노출")
class MetricsExposureIntegrationTest {

  @LocalServerPort
  private int serverPort;

  @LocalManagementPort
  private int managementPort;

  @Autowired
  private TestRestTemplate rest;

  @MockitoBean
  private RefreshTokenService refreshTokenService;

  private ResponseEntity<String> get(int port, String path) {
    return rest.getForEntity("http://localhost:" + port + path, String.class);
  }

  @Test
  @DisplayName("관리 포트는 인증 없이 Prometheus 형식 지표를 준다")
  void managementPort_ServesPrometheus() {
    ResponseEntity<String> response = get(managementPort, "/actuator/prometheus");

    assertThat(response.getStatusCode().value()).isEqualTo(200);
    assertThat(response.getBody())
        .contains("hikaricp_connections_active")
        .contains("jvm_memory_used_bytes")
        .contains("application=\"collabus\"");
  }

  @Test
  @DisplayName("서비스 포트에는 지표 주소가 없다")
  void serverPort_HidesPrometheus() {
    assertThat(get(serverPort, "/actuator/prometheus").getStatusCode().value())
        .isIn(401, 404);
  }

  @Test
  @DisplayName("서비스 포트의 헬스체크 주소는 그대로 열려 있다")
  void serverPort_KeepsHealth() {
    // Redis 가 없는 테스트 환경이라 503 일 수 있어 경로가 살아 있는지만 확인
    assertThat(get(serverPort, "/actuator/health").getStatusCode().value())
        .isIn(200, 503);
  }
}
