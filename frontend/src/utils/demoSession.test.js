import { describe, expect, it } from 'vitest';
import { demoSessionUser, demoUntilLabel, msUntilDemoExpiry } from './demoSession';

const response = {
  login: {
    id: 7,
    email: 'demo-ab12cd34-0@sandbox.collabus',
    nickname: '방문자',
    displayName: '방문자#0420',
    role: 'USER',
    accessToken: 'access',
    refreshToken: 'refresh',
  },
  password: 'kqmzra4821',
  expiresAt: '2026-11-30T15:30:00+09:00',
};

describe('demoSessionUser', () => {
  it('로그인 응답에 데모 비밀번호와 만료 시각을 얹는다', () => {
    const user = demoSessionUser(response);

    expect(user.email).toBe(response.login.email);
    expect(user.accessToken).toBe('access');
    expect(user.demo).toEqual({ password: 'kqmzra4821', expiresAt: response.expiresAt });
  });
});

describe('msUntilDemoExpiry', () => {
  const user = demoSessionUser(response);
  const expiresAt = Date.parse(response.expiresAt);

  it('데모가 아닌 사용자는 null', () => {
    expect(msUntilDemoExpiry({ email: 'user1@test.com' }, expiresAt)).toBeNull();
    expect(msUntilDemoExpiry(null, expiresAt)).toBeNull();
  });

  it('만료까지 남은 밀리초', () => {
    expect(msUntilDemoExpiry(user, expiresAt - 60_000)).toBe(60_000);
  });

  it('지난 만료는 0', () => {
    expect(msUntilDemoExpiry(user, expiresAt + 1)).toBe(0);
  });
});

describe('demoUntilLabel', () => {
  it('만료 시각을 시:분으로 보인다', () => {
    const local = new Date(response.expiresAt);
    const hh = String(local.getHours()).padStart(2, '0');
    const mm = String(local.getMinutes()).padStart(2, '0');

    expect(demoUntilLabel(response.expiresAt)).toBe(`${hh}:${mm}`);
  });
});
