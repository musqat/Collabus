package com.muscat.Collabus.config.token;

import com.muscat.Collabus.User.model.LoginResponseDto;
import com.muscat.Collabus.User.model.UserResponseDto;
import com.muscat.Collabus.config.jwt.JwtUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 인증을 마친 사용자에게 기기 하나의 로그인 세션을 열어 준다
 */
@Component
@RequiredArgsConstructor
public class LoginSessionIssuer {

  private final JwtUtil jwtUtil;
  private final RefreshTokenService refreshTokenService;

  // 새 세션 ID 로 토큰 쌍 발급과 RT 저장
  public LoginResponseDto issue(UserResponseDto user) {
    String sessionId = jwtUtil.newSessionId();
    String accessToken = jwtUtil.generateToken(user.getId(), user.getEmail(),
        user.getRole().name(), user.getDisplayName(), sessionId);
    String refreshToken = jwtUtil.generateRefreshToken(user.getEmail(), sessionId);
    refreshTokenService.saveRefreshToken(user.getEmail(), sessionId, refreshToken,
        jwtUtil.getRefreshExpiration());

    return LoginResponseDto.builder()
        .id(user.getId())
        .email(user.getEmail())
        .nickname(user.getNickname())
        .displayName(user.getDisplayName())
        .role(user.getRole())
        .accessToken(accessToken)
        .refreshToken(refreshToken)
        .build();
  }
}
