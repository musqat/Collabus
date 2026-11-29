package com.muscat.Collabus.Demo.service;

import static com.muscat.Collabus.enums.role.WorkspaceRole.MANAGER;
import static com.muscat.Collabus.enums.role.WorkspaceRole.MASTER;
import static com.muscat.Collabus.enums.role.WorkspaceRole.MEMBER;
import static com.muscat.Collabus.enums.status.TodoStatus.CONFIRMED;
import static com.muscat.Collabus.enums.status.TodoStatus.IN_PROGRESS;
import static com.muscat.Collabus.enums.status.TodoStatus.WAITING_REVIEW;

import com.muscat.Collabus.enums.role.WorkspaceRole;
import com.muscat.Collabus.enums.status.TodoStatus;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 샌드박스 하나에 들어가는 사용자 · 워크스페이스 · Task · Todo 본보기. 사용자는 목록 순번으로 가리키고 0 번이 방문자
 */
final class DemoSandboxTemplate {

  static final int VISITOR = 0;

  static final List<String> NICKNAMES = List.of("방문자", "김하늘", "이준호", "박서연", "최민재");

  static final List<WorkspaceSeed> WORKSPACES = List.of(
      new WorkspaceSeed("마케팅팀", "브랜드 관리와 캠페인을 맡는 팀", 0,
          members(0, MASTER, 1, MANAGER, 2, MEMBER),
          List.of(
              new TaskSeed("하반기 브랜드 캠페인", "새 슬로건을 중심으로 한 통합 캠페인", 0,
                  List.of(0, 1, 2), 30, List.of(
                  new TodoSeed("캠페인 콘셉트 확정", "슬로건 후보 세 안 중 최종안과 근거 정리", 0, 3, CONFIRMED),
                  new TodoSeed("타깃 페르소나 정의", "20 · 30대 직장인 기준 페르소나 두 종", 1, 5, CONFIRMED),
                  new TodoSeed("매체 예산 배분안", "검색 · SNS · 옥외 비중과 예상 도달률", 2, 4, WAITING_REVIEW),
                  new TodoSeed("키비주얼 시안 검토", "디자인팀 1차 시안 피드백 정리", 0, 6, IN_PROGRESS),
                  new TodoSeed("랜딩페이지 카피 작성", "헤드라인과 버튼 문구 각 두 안", 1, 9, IN_PROGRESS))),
              new TaskSeed("SNS 콘텐츠 제작", "인스타그램 · 유튜브 콘텐츠 기획과 제작", 1,
                  List.of(1, 0, 2), 45, List.of(
                  new TodoSeed("월간 콘텐츠 캘린더", "다음 달 게시 일정과 주제 정리", 1, 2, CONFIRMED),
                  new TodoSeed("숏폼 영상 대본", "제품 소개 30초 영상 대본 두 편", 0, 7, WAITING_REVIEW),
                  new TodoSeed("인플루언서 후보 조사", "팔로워 규모별 후보와 단가", 2, 10, IN_PROGRESS),
                  new TodoSeed("댓글 응대 지침", "자주 받는 질문과 답변 예시", 0, 12, IN_PROGRESS),
                  new TodoSeed("지난달 성과 리포트", "도달 · 참여율 정리와 개선점", 1, 4, WAITING_REVIEW))))),
      new WorkspaceSeed("개발팀", "서비스 개발과 운영을 맡는 팀", 3,
          members(3, MASTER, 0, MANAGER, 4, MEMBER, 2, MEMBER),
          List.of(
              new TaskSeed("백엔드 API 개발", "REST API 설계와 구현", 0,
                  List.of(0, 4, 2), 40, List.of(
                  new TodoSeed("API 명세 초안", "엔드포인트와 요청 · 응답 형식 정리", 0, 3, CONFIRMED),
                  new TodoSeed("인증 흐름 구현", "로그인 · 토큰 재발급 · 로그아웃", 4, 8, WAITING_REVIEW),
                  new TodoSeed("목록 페이지네이션", "정렬 · 필터와 페이지 크기 제한", 2, 10, IN_PROGRESS),
                  new TodoSeed("에러 응답 통일", "예외별 상태 코드와 문구 정리", 0, 6, IN_PROGRESS),
                  new TodoSeed("통합 테스트 보강", "권한 경계 테스트 추가", 4, 14, IN_PROGRESS))),
              new TaskSeed("데이터베이스 최적화", "느린 쿼리 정리와 인덱스 점검", 3,
                  List.of(3, 0, 4), 25, List.of(
                  new TodoSeed("느린 쿼리 수집", "실행 시간 상위 쿼리 목록", 3, 2, CONFIRMED),
                  new TodoSeed("실행 계획 분석", "상위 쿼리의 실행 계획과 원인", 0, 5, WAITING_REVIEW),
                  new TodoSeed("복합 인덱스 적용", "목록 정렬용 인덱스 추가와 전후 측정", 4, 9, IN_PROGRESS),
                  new TodoSeed("커넥션 풀 점검", "풀 크기와 대기 시간 확인", 3, 11, IN_PROGRESS),
                  new TodoSeed("백업 복구 연습", "백업에서 복구까지 걸리는 시간 측정", 0, 15, IN_PROGRESS))))),
      new WorkspaceSeed("디자인팀", "화면 설계와 디자인 시스템을 맡는 팀", 4,
          members(4, MASTER, 1, MANAGER, 3, MEMBER, 0, MEMBER),
          List.of(
              new TaskSeed("모바일 앱 UI 디자인", "주요 화면 UI 와 사용 흐름 설계", 4,
                  List.of(4, 0, 3), 50, List.of(
                  new TodoSeed("사용 흐름 정리", "가입부터 첫 작업까지의 흐름도", 4, 3, CONFIRMED),
                  new TodoSeed("와이어프레임", "주요 화면 다섯 개 와이어프레임", 3, 7, WAITING_REVIEW),
                  new TodoSeed("홈 화면 시안", "카드형 · 목록형 두 안", 0, 10, IN_PROGRESS),
                  new TodoSeed("아이콘 세트 정리", "자주 쓰는 아이콘 스무 개", 3, 12, IN_PROGRESS),
                  new TodoSeed("사용성 테스트 준비", "참가자 모집과 과제 시나리오", 0, 16, IN_PROGRESS))),
              new TaskSeed("디자인 시스템 구축", "공통 컴포넌트와 색 · 글꼴 규칙", 1,
                  List.of(1, 0, 3), 60, List.of(
                  new TodoSeed("색상 토큰 정의", "기본 · 강조 · 경고 색과 명도 단계", 1, 4, CONFIRMED),
                  new TodoSeed("버튼 컴포넌트", "크기 세 단계와 상태별 모양", 0, 8, WAITING_REVIEW),
                  new TodoSeed("입력창 컴포넌트", "오류 · 비활성 상태 포함", 3, 11, IN_PROGRESS),
                  new TodoSeed("간격 규칙 문서", "4px 단위 간격표", 1, 13, IN_PROGRESS),
                  new TodoSeed("컴포넌트 사용 예시", "화면별 적용 예시 모음", 0, 18, IN_PROGRESS))))));

  private DemoSandboxTemplate() {
  }

  private static Map<Integer, WorkspaceRole> members(Object... pairs) {
    Map<Integer, WorkspaceRole> members = new LinkedHashMap<>();
    for (int i = 0; i < pairs.length; i += 2) {
      members.put((Integer) pairs[i], (WorkspaceRole) pairs[i + 1]);
    }
    return members;
  }

  record WorkspaceSeed(String name, String description, int founder,
                       Map<Integer, WorkspaceRole> members, List<TaskSeed> tasks) {

  }

  record TaskSeed(String title, String description, int manager, List<Integer> members,
                  int dueInDays, List<TodoSeed> todos) {

  }

  record TodoSeed(String title, String description, int assignee, int dueInDays,
                  TodoStatus status) {

  }
}
