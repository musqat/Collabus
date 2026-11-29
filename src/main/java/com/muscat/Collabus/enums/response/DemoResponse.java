package com.muscat.Collabus.enums.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
@Schema(description = "데모 응답 코드")
public enum DemoResponse implements BaseResponseEnum {

  SANDBOX_FULL("503", "지금은 데모를 둘러보는 사람이 많습니다. 잠시 뒤 다시 시도해주세요.");

  private final String code;
  private final String message;

}
