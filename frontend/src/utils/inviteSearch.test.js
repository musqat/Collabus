import { describe, expect, it } from 'vitest';
import { keywordNotice, resultNotice } from './inviteSearch';

describe('초대 검색 안내 문구', () => {
  it('두 글자 미만이면 글자 수 안내', () => {
    expect(keywordNotice(' 박 ')).toBe('닉네임을 2글자 이상 입력하세요');
  });

  it('두 글자 이상이면 안내 없음', () => {
    expect(keywordNotice('박서')).toBeNull();
  });

  it('초대할 사람이 없으면 결과 없음 안내', () => {
    expect(resultNotice([])).toBe('초대할 수 있는 사용자가 없습니다');
  });

  it('결과가 있으면 안내 없음', () => {
    expect(resultNotice([{ id: 1 }])).toBeNull();
  });
});
