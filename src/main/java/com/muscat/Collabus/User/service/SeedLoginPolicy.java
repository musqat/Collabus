package com.muscat.Collabus.User.service;

import com.muscat.Collabus.User.entity.User;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 시드 데이터로 넣은 공유 데모 계정의 로그인 허용 여부를 정한다
 */
@Component
public class SeedLoginPolicy {

  private final boolean seedLoginEnabled;

  public SeedLoginPolicy(@Value("${demo.seed-login-enabled:true}") boolean seedLoginEnabled) {
    this.seedLoginEnabled = seedLoginEnabled;
  }

  // 로그인 · 재발급을 막을 계정인지
  public boolean blocks(User user) {
    return !seedLoginEnabled && user.isDemoSeed();
  }
}
