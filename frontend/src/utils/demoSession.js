// 데모 샌드박스 생성 응답을 저장할 사용자 정보로 바꿈. 데모 비밀번호와 만료 시각은 demo 에 둠
export function demoSessionUser({ login, password, expiresAt }) {
  return { ...login, demo: { password, expiresAt } };
}

// 데모 만료까지 남은 밀리초, 데모 사용자가 아니면 null
export function msUntilDemoExpiry(user, now = Date.now()) {
  if (!user?.demo?.expiresAt) {
    return null;
  }
  return Math.max(0, Date.parse(user.demo.expiresAt) - now);
}

// 만료 시각의 시:분 표기
export function demoUntilLabel(expiresAt) {
  const at = new Date(expiresAt);
  const hh = String(at.getHours()).padStart(2, '0');
  const mm = String(at.getMinutes()).padStart(2, '0');
  return `${hh}:${mm}`;
}
