package com.muscat.Collabus.Demo.service;

import com.muscat.Collabus.Todo.event.FilesDeletedEvent;
import com.muscat.Collabus.config.token.RefreshTokenService;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 만료된 데모 샌드박스를 데이터 · 첨부파일 · 로그인 세션까지 지운다
 */
@Component
@RequiredArgsConstructor
public class DemoSandboxCleaner {

  private static final int BATCH_SIZE = 20;

  private final JdbcTemplate jdbcTemplate;
  private final RefreshTokenService refreshTokenService;
  private final ApplicationEventPublisher eventPublisher;

  // 만료된 샌드박스 최대 20개 삭제, 지운 개수 반환
  @Transactional
  public int removeExpired() {
    List<Long> ids = jdbcTemplate.queryForList(
        "SELECT id FROM demo_sandboxes WHERE expires_at <= ? ORDER BY id LIMIT " + BATCH_SIZE,
        Long.class, Timestamp.valueOf(LocalDateTime.now()));
    if (ids.isEmpty()) {
      return 0;
    }

    String in = "(" + String.join(", ", Collections.nCopies(ids.size(), "?")) + ")";
    Object[] args = ids.toArray();

    List<String> emails = jdbcTemplate.queryForList(
        "SELECT email FROM users WHERE sandbox_id IN " + in, String.class, args);
    List<String> fileUrls = jdbcTemplate.queryForList("""
        SELECT f.file_url FROM todo_files f JOIN users u ON u.id = f.uploader_id
        WHERE u.sandbox_id IN""" + " " + in, String.class, args);

    // 워크스페이스를 지우면 멤버 · 초대 · Task · Todo · 작업 · 첨부 · 댓글이 함께 지워짐
    jdbcTemplate.update("""
        DELETE w FROM workspaces w JOIN users u ON u.id = w.founder_id
        WHERE u.sandbox_id IN""" + " " + in, args);
    jdbcTemplate.update("""
        DELETE i FROM workspace_invite i JOIN users u ON u.id IN (i.inviter_id, i.invitee_id)
        WHERE u.sandbox_id IN""" + " " + in, args);
    jdbcTemplate.update("""
        DELETE n FROM notifications n JOIN users u ON u.id = n.user_id
        WHERE u.sandbox_id IN""" + " " + in, args);
    jdbcTemplate.update("DELETE FROM users WHERE sandbox_id IN " + in, args);
    jdbcTemplate.update("DELETE FROM demo_sandboxes WHERE id IN " + in, args);

    emails.forEach(refreshTokenService::deleteAllRefreshTokens);
    if (!fileUrls.isEmpty()) {
      eventPublisher.publishEvent(new FilesDeletedEvent(fileUrls));
    }
    return ids.size();
  }
}
