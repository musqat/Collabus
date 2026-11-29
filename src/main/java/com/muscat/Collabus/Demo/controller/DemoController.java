package com.muscat.Collabus.Demo.controller;

import static com.muscat.Collabus.enums.response.CommonResponse.SUCCESS;

import com.muscat.Collabus.Demo.model.DemoSessionResponseDto;
import com.muscat.Collabus.Demo.service.DemoSandboxService;
import com.muscat.Collabus.Demo.service.DemoSandboxService.CreatedSandbox;
import com.muscat.Collabus.common.dto.ErrorResponseDto;
import com.muscat.Collabus.common.dto.ResponseDto;
import com.muscat.Collabus.config.token.LoginSessionIssuer;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.ZoneId;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping(path = "/api/demo", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Demo API", description = "공개 데모 방문자용 샌드박스")
public class DemoController {

  private final DemoSandboxService demoSandboxService;
  private final LoginSessionIssuer loginSessionIssuer;

  @Operation(
      summary = "데모 샌드박스 만들기",
      description = "방문자 전용 사용자 · 워크스페이스 · Task · Todo 를 만들고 방문자 계정으로 로그인합니다.",
      responses = {
          @ApiResponse(responseCode = "200", description = "생성과 로그인 성공",
              content = @Content(schema = @Schema(implementation = DemoSessionResponseDto.class))),
          @ApiResponse(responseCode = "429", description = "IP 단위 생성 한도 초과",
              content = @Content(schema = @Schema(implementation = ResponseDto.class))),
          @ApiResponse(responseCode = "503", description = "살아 있는 샌드박스가 상한",
              content = @Content(schema = @Schema(implementation = ErrorResponseDto.class)))
      }
  )
  @PostMapping("/sessions")
  public ResponseEntity<ResponseDto> createSession() {
    CreatedSandbox created = demoSandboxService.create();
    DemoSessionResponseDto response = new DemoSessionResponseDto(
        loginSessionIssuer.issue(created.visitor()), created.password(),
        created.expiresAt().atZone(ZoneId.systemDefault()).toOffsetDateTime());
    return ResponseEntity.ok(new ResponseDto(SUCCESS, response));
  }
}
