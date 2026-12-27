/*
 * /play는 다음 화면을 뒤에서 미리 그린 뒤 바꾼다. 지금 플레이어에게 보이는 화면인지 알려 준다.
 * 뒤에서 기다리거나 이미 물러난 화면은 날짜를 넘기거나 보던 상태를 저장하면 안 된다.
 */
export function isFrontPage(page = window) {
    const frame = page.frameElement;
    return !frame || frame.classList.contains("is-active");
}
