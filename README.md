# Collabus

> 팀 협업 작업 관리 플랫폼. Workspace · Task · Todo 계층 구조 기반

[![CI](https://github.com/musqat/Collabus/actions/workflows/ci.yml/badge.svg)](https://github.com/musqat/Collabus/actions/workflows/ci.yml)

워크스페이스에서 Task 를 나누고, Task 안의 Todo 를 담당자에게 맡겨
`IN_PROGRESS → WAITING_REVIEW → CONFIRMED` 로 검수까지 끌고 갑니다.
권한은 MASTER · MANAGER · MEMBER 세 단계이며, 상태가 바뀌면 WebSocket 으로 알림이 가고, 같은 워크스페이스를 보는 화면은 새로고침 없이 갱신됩니다.

---

## Demo

**[collabus-chi.vercel.app](https://collabus-chi.vercel.app)** — 로그인 화면의 **데모 계정으로 둘러보기** 로 바로 들어갈 수 있습니다.

> 누를 때마다 나만 쓰는 사용자 · 워크스페이스 · Task · Todo 가 새로 만들어지고 2시간 뒤 지워집니다. 탈퇴나 비밀번호 변경까지 해 봐도 다른 방문자에게 영향이 없습니다.

> 요청이 없으면 서버가 일시 정지합니다. 첫 요청은 1초 안팎, 오래 쉰 뒤라면 더 걸립니다.

> 데모 로그인 → 대시보드 → 워크스페이스 → Task → 멤버 → Todo → 댓글

<img src="docs/screenshots/Animation.gif" width="100%" alt="Collabus Demo"/>

---

## Tech Stack

| Layer | Stack |
|-------|-------|
| Backend | Java 21 · Spring Boot 3.5 · Spring Security · JWT · WebSocket (STOMP, 알림 · 보드 갱신 푸시) |
| Frontend | React 18 · Vite · React Router v7 · TanStack Query · Zustand · Tailwind CSS |
| Database | MySQL 8.4 |
| Cache | Redis 7 — Refresh Token · 로그인 실패 횟수 · 블랙리스트 |
| Infra | Docker · Docker Compose · Nginx |
| Monitoring | Micrometer · Prometheus (Fly 수집) · Grafana 대시보드 |

<img src="docs/images/deployment.svg" width="100%" alt="배포 구조: 브라우저가 Vercel 에서 화면을 받고 Fly.io 의 Spring Boot 에 요청한다. 앱은 Aiven MySQL 과 Upstash Redis, Fly 볼륨을 쓴다"/>

---

<details>
<summary><b>Local Accounts</b> — 로컬 실행용 계정과 워크스페이스별 권한</summary>

로컬과 docker compose 에서는 더미 데이터가 자동으로 들어가 아래 계정으로 바로 로그인됩니다.
공개 데모에서는 이 계정들로 로그인할 수 없고, 데모 버튼이 방문자 전용 데이터를 새로 만듭니다.

| 이메일 | 비밀번호 | 소속 워크스페이스 |
|--------|---------|-----------------|
| `user1@test.com` | `password` | 마케팅팀 (MASTER) · 개발팀 (MANAGER) · 디자인팀 (MEMBER) |
| `user2@test.com` | `password` | 마케팅팀 (MANAGER) |
| `user3@test.com` | `password` | 마케팅팀 (MEMBER) |
| `user4@test.com` | `password` | 개발팀 (MASTER) |
| `user7@test.com` | `password` | 개발팀 (MEMBER) · 디자인팀 (MASTER) |

> `user1` ~ `user10` 모두 비밀번호 `password` 동일
>
> `user1` 은 워크스페이스마다 권한이 달라 MASTER·MANAGER·MEMBER 가 각각 무엇을
> 할 수 있는지 한 계정으로 확인할 수 있습니다.

</details>

---

<details>
<summary><b>Quick Start</b> — Docker 로 실행</summary>

```bash
# 1. 환경변수 설정
cp .env.example .env

# 2. 실행
docker compose up --build -d

# 3. 종료
docker compose down
```

| 서비스 | URL |
|--------|-----|
| 앱 | http://localhost |
| API | http://localhost:8080 |
| Swagger | http://localhost:8080/swagger-ui/index.html |

</details>

---

<details>
<summary><b>Environment Variables</b> — .env 와 frontend/.env</summary>

`.env.example` 과 `frontend/.env.example` 을 `.env` 로 복사하면 로컬과 docker compose 에서 바로 돕니다.

**배포 환경에서 더 넣는 값**: 관리형 DB·Redis 에 붙을 때만 필요합니다.

```env
DB_SSL_MODE=REQUIRED           # 로컬 기본값 DISABLED
DB_POOL_MAX=10                 # 커넥션 풀 크기
DB_POOL_MIN_IDLE=2             # 유휴 연결 수
REDIS_PASSWORD=                # 외부 Redis 비밀번호
REDIS_SSL=true                 # 로컬 기본값 false
CORS_ALLOWED_ORIGINS=https://example.vercel.app
SWAGGER_ENABLED=true
FILE_UPLOAD_DIR=/data/uploads
CLIENT_IP_HEADER=Fly-Client-IP  # 앞단 프록시가 덮어쓰는 접속 IP 헤더, 비우면 접속 주소
RATE_LIMIT_ENABLED=true        # 로그인 · 회원가입 · 데모 생성 IP 단위 제한
DEMO_SEED_LOGIN_ENABLED=false  # 공개 데모에서 시드 계정 로그인 차단
MANAGEMENT_PORT=9091           # 운영 지표 전용 포트, 외부에 열지 않음
```

</details>

---

## 핵심 구현

<img src="docs/images/request-flow.svg" width="100%" alt="요청 흐름: CORS, IP 단위 제한, JWT 인증, 컨트롤러 검증, 서비스 권한 확인을 거쳐 MySQL 에 닿고, 커밋된 뒤에만 알림이 STOMP 로 간다"/>

**권한 검사**
- 값만 비교하면 되는 본인 확인은 `@PreAuthorize` 로 처리. 도메인 권한은 DB 조회가 필요해
  SpEL 로 안 되므로 `TaskAuthorityUtil` 에 모으고 서비스가 직접 호출.
- 대가는 호출을 빠뜨리면 뚫린다는 것. 서비스 8개에서 31곳을 부르는데 컴파일이 안 잡아준다.
- 그래서 `TaskPermissionIntegrationTest` 45개가 역할 × 동작 조합을 표로 돌린다.

**WebSocket 인증 · 구독** — 알림과 보드 변경 신호를 보내는 단방향 채널. 동시 편집은 다루지 않는다.
- SockJS 핸드셰이크가 `Authorization` 헤더를 못 실어서, STOMP CONNECT 프레임에서
  인증하는 `ChannelInterceptor` 직접 구현.
- 로그아웃 블랙리스트를 여기서도 대조. HTTP 로 끊긴 토큰으로 WebSocket 만 사는 상태를 막는다.
- `WebSocketAuthInterceptorTest` 9개가 검증 갈래를 고정.
- 구독은 내 알림과 내가 속한 워크스페이스 주소만 허용. 보드 변경 신호에는 워크스페이스 ID 만 담고,
  화면은 권한 검사를 거치는 API 로 다시 불러온다.

**알림 발행은 커밋 이후**
- `@TransactionalEventListener(AFTER_COMMIT)` 으로 발행. 롤백된 작업의 알림은 안 나간다.
- 마감이 내일인 Todo 담당자에게 마감 임박 알림을 한 번 보낸다. 서버가 요청이 없으면 멈추므로 정해진 시각 대신 뜬 직후와 깨어 있는 동안 10분마다 확인하고, 한밤중을 피해 09:00 부터 보낸다. 받은 알림을 지워도 다시 가지 않게 보낸 기록을 따로 남기고, 같은 Todo 와 담당자 기록은 테이블에서 하나만 허용한다.

**수정 충돌** — Todo · Task
- 수정 창을 연 시점의 버전을 요청에 싣고, 지금 버전과 다르면 409. 나중에 저장한 사람이 앞선 수정을 모르고 덮어쓰지 못한다.
- 같은 순간에 겹친 저장은 `@Version` 이 잡아 같은 409 로 내려간다.
- 화면은 409 를 받으면 최신 내용을 다시 불러오고 수정 창을 닫는다.

**IP 단위 제한** — 이메일을 바꿔 가며 시도하는 경우를 막는다
- IP 는 앞단 프록시가 덮어쓰는 헤더 하나만 읽는다. 클라이언트가 써 보낸 `X-Forwarded-For` 로는 우회하지 못한다.
- 증가와 만료 설정을 Lua 스크립트 하나로 묶어, 중간에 끊겨도 만료 없는 키가 남지 않는다.

**데모 샌드박스** — 공개 데모를 방문자마다 따로 연다
- 데모 버튼을 누르면 사용자 5명 · 워크스페이스 3개 · Task 6개 · Todo 30개를 새로 넣고 방문자 계정으로 로그인한다. 테이블마다 여러 행 INSERT 한 번씩이라 DB 왕복이 10번 안쪽이다.
- 샌드박스 사용자는 같은 샌드박스 사람만 검색 · 초대할 수 있고, 일반 사용자에게는 보이지 않는다.
- 만든 지 2시간이 지나면 워크스페이스 CASCADE 로 하위 데이터를 지우고 첨부파일 · 로그인 세션까지 정리한다. 서버가 일시 정지하므로 새 샌드박스를 만들 때와 깨어 있는 동안 10분마다 돈다.
- 운영에서는 공유 시드 계정 로그인을 막아 한 방문자가 다음 방문자의 데모를 망가뜨리지 못한다.

**Task 변경 이력** — 누가 언제 무엇을 바꿨는지 Task 상세에서 본다
- Task 수정 · 멤버 · 매니저 · Todo 생성 · 수정 · 담당 · 검수 · 삭제를 바꾼 사람과 전후 값으로 남긴다. 값이 그대로면 남기지 않는다.
- 변경과 같은 트랜잭션에서 저장해 롤백된 변경은 이력에도 없다. Task 를 지우면 CASCADE 로 함께 지운다.
- 멤버가 나가거나 내보내질 때 풀리는 참여 · 매니저 · 담당도 이력에 남는다.

**운영 지표** — 지표는 외부에 열지 않는 관리 포트로만 낸다
- `/actuator/prometheus` 는 관리 포트에만 있고 서비스 포트에는 헬스체크만 남는다. Fly 가 내부망으로 가져가 기본 제공 Grafana 에 쌓는다.
- 대시보드 `ops/grafana/collabus-api.json` 은 요청 수 · 지연 분위수 · 5xx 비율 · 느린 API · DB 연결 풀 · Redis 지연 · 힙 · 실시간 전송 실패를 본다.
- 커밋 뒤 실시간 전송이 실패하면 예외는 흡수하고 종류별 카운터로 센다.

---

## Security

| 항목 | 구현 |
|------|------|
| 인증 | JWT Access Token (15분) + Refresh Token (7일) |
| Refresh Token Rotation | 로그인한 기기마다 따로 회전, 재발급 시 기존 RT 무효화, 사용자당 최대 10개 |
| 로그아웃 | 그 기기의 세션만 종료 + Access Token 블랙리스트 등록 (Redis) |
| Brute Force 방어 | 10분 안에 5회 실패 시 5번째 실패부터 10분 잠금 (Redis) |
| IP 단위 제한 | 로그인 1분 20회 · 회원가입 1시간 5회, 넘으면 429 + `Retry-After` (Redis) |
| 컨테이너 | 백엔드 · 프런트 모두 root 가 아닌 사용자로 실행 |
| 비밀번호 정책 | 8자 이상, 영문 + 숫자 필수 |
| 비밀번호 변경 | 현재 비밀번호 확인 후 변경, 모든 기기의 세션 종료 |
| WebSocket 인증 | STOMP CONNECT 프레임에서 JWT 검증 + 로그아웃 블랙리스트 대조, 구독은 속한 워크스페이스만 |
| 파일 접근 제어 | 업로드 · 목록 · 다운로드 모두 Task 를 볼 수 있는 사람만 허용, 수정 · 삭제는 업로더 본인만 |
| 업로드 제한 | 확장자 허용 목록 + 파일당 10MB, 경로 탈출 차단 |

---

## 만들며 겪은 것

동작하는 데까지 만들어놓고, 테스트를 71개에서 491개로 늘리며 코드를 처음부터 다시 읽었다.
그 과정에서 Todo 수정이 아예 안 되고 있었다는 것, 로그인이 실패 사유를 전부 "없는 이메일"
로 뭉개고 있었다는 것, 계정 잠금이 남의 계정을 잠그는 데 쓰일 수 있다는 것을 찾았다.
통과하고 있던 E2E 하나는 사실 조용히 건너뛰는 중이었다.

이 프로젝트에서 가장 값이 컸던 부분이다.

- [시행착오](docs/trial-and-error.md) — 짐작으로 시작한 것이 여러 번 틀렸다. 무엇을 믿었고 무엇으로 갈렸는지
- [문제 해결](docs/problem-solving.md) — 겪은 버그를 원인 → 해결
