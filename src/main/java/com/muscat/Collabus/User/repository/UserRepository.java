package com.muscat.Collabus.User.repository;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Page;
import com.muscat.Collabus.User.entity.User;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, Long> {

    // email 조회
    Optional<User> findByEmail(String email);

    // 일반 가입자끼리의 검색
    Page<User> findByNicknameContainingIgnoreCaseAndDeletedAtIsNullAndSandboxIdIsNull(
            String keyword, Pageable pageable);

    // 같은 데모 샌드박스 안의 검색
    Page<User> findByNicknameContainingIgnoreCaseAndDeletedAtIsNullAndSandboxId(
            String keyword, Long sandboxId, Pageable pageable);

    // displayName 조회
    Optional<User> findByDisplayName(String displayName);

    // displayName 확인
    boolean existsByDisplayName(String displayName);

    // 유저 다중 검색
    Page<User> findByNicknameContainingIgnoreCase(String keyword, Pageable pageable);

    // displayName 중복 체크
    boolean existsByDisplayNameAndIdNot(String newDisplayName, Long userId);
}
