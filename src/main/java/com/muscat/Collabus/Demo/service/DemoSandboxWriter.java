package com.muscat.Collabus.Demo.service;

import com.muscat.Collabus.Demo.service.DemoSandboxTemplate.TaskSeed;
import com.muscat.Collabus.Demo.service.DemoSandboxTemplate.TodoSeed;
import com.muscat.Collabus.Demo.service.DemoSandboxTemplate.WorkspaceSeed;
import com.muscat.Collabus.enums.role.TaskRole;
import com.muscat.Collabus.enums.role.WorkspaceRole;
import java.security.SecureRandom;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Component;

/**
 * 샌드박스 본보기를 테이블마다 여러 행 INSERT 한 번씩으로 넣는다
 */
@Component
@RequiredArgsConstructor
class DemoSandboxWriter {

  private static final String EMAIL_DOMAIN = "@sandbox.collabus";

  private final JdbcTemplate jdbcTemplate;
  private final SecureRandom random = new SecureRandom();

  // 본보기 전체를 넣고 순번별 사용자 id 반환
  List<SandboxUser> write(long sandboxId, String passwordHash, LocalDateTime now) {
    Timestamp at = Timestamp.valueOf(now);
    LocalDate today = now.toLocalDate();

    List<SandboxUser> users = insertUsers(sandboxId, passwordHash, at);
    List<Long> userIds = users.stream().map(SandboxUser::id).toList();

    List<WorkspaceSeed> workspaces = DemoSandboxTemplate.WORKSPACES;
    List<Long> workspaceIds = insertReturningIds(
        "INSERT INTO workspaces (workspace_name, description, founder_id, created_at, updated_at)",
        workspaces.stream()
            .map(w -> new Object[]{w.name(), w.description(), userIds.get(w.founder()), at, at})
            .toList());

    List<Object[]> members = new ArrayList<>();
    List<Object[]> tasks = new ArrayList<>();
    List<TaskSeed> taskSeeds = new ArrayList<>();
    for (int w = 0; w < workspaces.size(); w++) {
      WorkspaceSeed workspace = workspaces.get(w);
      for (Map.Entry<Integer, WorkspaceRole> member : workspace.members().entrySet()) {
        members.add(new Object[]{workspaceIds.get(w), userIds.get(member.getKey()),
            member.getValue().name(), at, at});
      }
      for (TaskSeed task : workspace.tasks()) {
        tasks.add(new Object[]{workspaceIds.get(w), task.title(), task.description(),
            userIds.get(task.manager()), Date.valueOf(today.plusDays(task.dueInDays())), at, at});
        taskSeeds.add(task);
      }
    }
    insert("INSERT INTO workspace_user (workspace_id, user_id, role, created_at, updated_at)",
        members);
    List<Long> taskIds = insertReturningIds(
        "INSERT INTO task (workspace_id, title, description, task_manager_id, due_date, created_at,"
            + " updated_at)", tasks);

    List<Object[]> taskMembers = new ArrayList<>();
    List<Object[]> todos = new ArrayList<>();
    for (int t = 0; t < taskSeeds.size(); t++) {
      TaskSeed task = taskSeeds.get(t);
      for (int member : task.members()) {
        TaskRole role = member == task.manager() ? TaskRole.MANAGER : TaskRole.NORMAL;
        taskMembers.add(new Object[]{taskIds.get(t), userIds.get(member), role.name()});
      }
      for (TodoSeed todo : task.todos()) {
        todos.add(new Object[]{taskIds.get(t), userIds.get(todo.assignee()), todo.title(),
            todo.description(), Date.valueOf(today.plusDays(todo.dueInDays())),
            todo.status().name(), at, at});
      }
    }
    insert("INSERT INTO task_user (task_id, user_id, role)", taskMembers);
    insert("INSERT INTO todos (task_id, assignee_id, title, description, due_date, status,"
        + " created_at, updated_at)", todos);

    return users;
  }

  private List<SandboxUser> insertUsers(long sandboxId, String passwordHash, Timestamp at) {
    List<String> nicknames = DemoSandboxTemplate.NICKNAMES;
    String token = HexFormat.of().formatHex(randomBytes(4));
    List<String> tags = uniqueTags(nicknames);

    List<Object[]> rows = new ArrayList<>();
    List<SandboxUser> users = new ArrayList<>();
    for (int i = 0; i < nicknames.size(); i++) {
      String email = "demo-" + token + "-" + i + EMAIL_DOMAIN;
      String displayName = nicknames.get(i) + "#" + tags.get(i);
      rows.add(new Object[]{email, nicknames.get(i), passwordHash, tags.get(i), displayName,
          "USER", sandboxId, at, at});
      users.add(new SandboxUser(null, email, nicknames.get(i), displayName));
    }
    List<Long> ids = insertReturningIds(
        "INSERT INTO users (email, nickname, password, tag, display_name, role, sandbox_id,"
            + " created_at, updated_at)", rows);

    List<SandboxUser> withIds = new ArrayList<>();
    for (int i = 0; i < users.size(); i++) {
      SandboxUser user = users.get(i);
      withIds.add(new SandboxUser(ids.get(i), user.email(), user.nickname(), user.displayName()));
    }
    return withIds;
  }

  // 이미 쓰는 표시 이름과 겹치지 않는 네 자리 태그
  private List<String> uniqueTags(List<String> nicknames) {
    List<String> tags = new ArrayList<>(Collections.nCopies(nicknames.size(), null));
    Set<Integer> pending = new HashSet<>();
    for (int i = 0; i < nicknames.size(); i++) {
      pending.add(i);
    }
    while (!pending.isEmpty()) {
      List<String> candidates = new ArrayList<>();
      for (int i : pending) {
        tags.set(i, "%04d".formatted(random.nextInt(10_000)));
        candidates.add(nicknames.get(i) + "#" + tags.get(i));
      }
      Set<String> taken = new HashSet<>(jdbcTemplate.queryForList(
          "SELECT display_name FROM users WHERE display_name IN ("
              + placeholders(candidates.size()) + ")", String.class, candidates.toArray()));
      pending.removeIf(i -> !taken.contains(nicknames.get(i) + "#" + tags.get(i)));
    }
    return tags;
  }

  private void insert(String into, List<Object[]> rows) {
    jdbcTemplate.update(into + values(rows), flatten(rows));
  }

  // 여러 행 INSERT 한 번과 행 순서대로의 생성 id
  private List<Long> insertReturningIds(String into, List<Object[]> rows) {
    String sql = into + values(rows);
    Object[] args = flatten(rows);
    KeyHolder keys = new GeneratedKeyHolder();
    jdbcTemplate.update(connection -> {
      PreparedStatement statement = connection.prepareStatement(sql,
          Statement.RETURN_GENERATED_KEYS);
      for (int i = 0; i < args.length; i++) {
        statement.setObject(i + 1, args[i]);
      }
      return statement;
    }, keys);
    List<Long> ids = keys.getKeyList().stream()
        .map(key -> ((Number) key.values().iterator().next()).longValue())
        .toList();
    if (ids.size() != rows.size()) {
      throw new IllegalStateException("생성 id 개수가 행 수와 다름: " + ids.size() + " / " + rows.size());
    }
    return ids;
  }

  private static String values(List<Object[]> rows) {
    String row = "(" + placeholders(rows.get(0).length) + ")";
    return " VALUES " + String.join(", ", Collections.nCopies(rows.size(), row));
  }

  private static String placeholders(int count) {
    return String.join(", ", Collections.nCopies(count, "?"));
  }

  private static Object[] flatten(List<Object[]> rows) {
    return rows.stream().flatMap(Arrays::stream).toArray();
  }

  private byte[] randomBytes(int length) {
    byte[] bytes = new byte[length];
    random.nextBytes(bytes);
    return bytes;
  }

  record SandboxUser(Long id, String email, String nickname, String displayName) {

  }
}
