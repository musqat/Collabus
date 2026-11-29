package com.muscat.Collabus.Demo.model;

import com.muscat.Collabus.User.model.LoginResponseDto;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.OffsetDateTime;

@Schema(name = "DemoSessionResponse", description = "데모 샌드박스 생성 응답")
public record DemoSessionResponseDto(

    @Schema(description = "방문자 계정의 로그인 응답")
    LoginResponseDto login,

    @Schema(description = "방문자 계정 비밀번호", example = "kqmzra4821")
    String password,

    @Schema(description = "샌드박스가 지워지는 시각, 시간대 포함")
    OffsetDateTime expiresAt
) {

}
