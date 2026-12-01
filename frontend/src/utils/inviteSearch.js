// 서버가 받는 최소 검색어 길이
export const MIN_INVITE_KEYWORD = 2;

// 검색어가 짧을 때의 안내 문구, 검색할 수 있으면 null
export function keywordNotice(keyword) {
  return keyword.trim().length < MIN_INVITE_KEYWORD
    ? `닉네임을 ${MIN_INVITE_KEYWORD}글자 이상 입력하세요`
    : null;
}

// 검색 결과가 비었을 때의 안내 문구, 결과가 있으면 null
export function resultNotice(results) {
  return results.length === 0 ? '초대할 수 있는 사용자가 없습니다' : null;
}
