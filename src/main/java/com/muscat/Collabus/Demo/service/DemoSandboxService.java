package com.muscat.Collabus.Demo.service;

import com.muscat.Collabus.Demo.entity.DemoSandbox;
import com.muscat.Collabus.Demo.repository.DemoSandboxRepository;
import com.muscat.Collabus.Demo.service.DemoSandboxWriter.SandboxUser;
import com.muscat.Collabus.User.model.UserResponseDto;
import com.muscat.Collabus.common.exception.BusinessException;
import com.muscat.Collabus.enums.response.DemoResponse;
import com.muscat.Collabus.enums.role.SystemRole;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 공개 데모 방문자에게 따로 쓰는 샌드박스를 만들어 준다
 */
@Service
public class DemoSandboxService {

  private static final String LETTERS = "abcdefghjkmnpqrstuvwxyz";
  private static final String DIGITS = "23456789";

  private final DemoSandboxRepository sandboxRepository;
  private final DemoSandboxWriter writer;
  private final DemoSandboxCleaner cleaner;
  private final PasswordEncoder passwordEncoder;
  private final int maxActive;
  private final Duration lifetime;
  private final SecureRandom random = new SecureRandom();

  DemoSandboxService(
      DemoSandboxRepository sandboxRepository,
      DemoSandboxWriter writer,
      DemoSandboxCleaner cleaner,
      PasswordEncoder passwordEncoder,
      @Value("${demo.sandbox.max-active:50}") int maxActive,
      @Value("${demo.sandbox.lifetime:PT2H}") Duration lifetime) {
    this.sandboxRepository = sandboxRepository;
    this.writer = writer;
    this.cleaner = cleaner;
    this.passwordEncoder = passwordEncoder;
    this.maxActive = maxActive;
    this.lifetime = lifetime;
  }

  // 만료된 샌드박스를 지운 뒤 새 샌드박스와 방문자 계정, 살아 있는 샌드박스가 상한이면 거절
  @Transactional
  public CreatedSandbox create() {
    cleaner.removeExpired();
    LocalDateTime now = LocalDateTime.now();
    if (sandboxRepository.countByExpiresAtAfter(now) >= maxActive) {
      throw new BusinessException(DemoResponse.SANDBOX_FULL);
    }

    DemoSandbox sandbox = sandboxRepository.save(DemoSandbox.open(now, now.plus(lifetime)));
    String password = randomPassword();
    SandboxUser visitor = writer.write(sandbox.getId(), passwordEncoder.encode(password), now)
        .get(DemoSandboxTemplate.VISITOR);

    UserResponseDto user = UserResponseDto.builder()
        .id(visitor.id())
        .email(visitor.email())
        .nickname(visitor.nickname())
        .displayName(visitor.displayName())
        .role(SystemRole.USER)
        .build();
    return new CreatedSandbox(user, password, sandbox.getExpiresAt());
  }

  // 영문 여섯 자 + 숫자 네 자
  private String randomPassword() {
    StringBuilder password = new StringBuilder();
    for (int i = 0; i < 6; i++) {
      password.append(LETTERS.charAt(random.nextInt(LETTERS.length())));
    }
    for (int i = 0; i < 4; i++) {
      password.append(DIGITS.charAt(random.nextInt(DIGITS.length())));
    }
    return password.toString();
  }

  public record CreatedSandbox(UserResponseDto visitor, String password, LocalDateTime expiresAt) {

  }
}
