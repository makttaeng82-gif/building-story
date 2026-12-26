import test from "node:test";
import assert from "node:assert/strict";
import { shouldDeferEffect, takePendingTitlePromotion, waitForUnblocked } from "../../main/resources/static/effect-gate.js";

function memoryStorage() {
    const map = new Map();
    return {
        getItem(k) { return map.has(k) ? map.get(k) : null; },
        setItem(k, v) { map.set(k, String(v)); },
        removeItem(k) { map.delete(k); }
    };
}

test("shouldDeferEffect returns true when blocked or aborted", () => {
    assert.equal(shouldDeferEffect({ blocked: false, aborted: false }), false);
    assert.equal(shouldDeferEffect({ blocked: true, aborted: false }), true);
    assert.equal(shouldDeferEffect({ blocked: false, aborted: true }), true);
});

test("waitForUnblocked resolves immediately when no overlay is open", async () => {
    const start = Date.now();
    const ok = await waitForUnblocked({ isBlocked: () => false, pollMs: 50, settleMs: 50 });
    assert.equal(ok, true);
    assert.ok(Date.now() - start < 40);
});

test("waitForUnblocked waits until two consecutive overlays close", async () => {
    let blocked = true;
    let openedSecond = false;
    setTimeout(() => {
        blocked = false;
        // 첫 창이 닫힌 직후 두 번째 창이 연이어 열리는 상황
        setTimeout(() => {
            openedSecond = true;
            blocked = true;
            setTimeout(() => { blocked = false; }, 45);
        }, 10);
    }, 30);

    const ok = await waitForUnblocked({ isBlocked: () => blocked, pollMs: 20, settleMs: 30 });
    assert.equal(ok, true);
    assert.equal(openedSecond, true);
    assert.equal(blocked, false);
});

test("waitForUnblocked returns false when aborted while waiting", async () => {
    let aborted = false;
    setTimeout(() => { aborted = true; }, 25);
    const ok = await waitForUnblocked({
        isBlocked: () => true,
        isAborted: () => aborted,
        pollMs: 15,
        settleMs: 15
    });
    assert.equal(ok, false);
});

test("takePendingTitlePromotion holds text while blocked and replays once after reload", () => {
    const storage = memoryStorage();
    // 1. 차단 창이 떠 있을 때는 표시하지 않고 보관만 한다.
    assert.equal(takePendingTitlePromotion(storage, "42", "새 칭호 · 광역 투자 준비", true), null);
    // 2. 폼 제출로 화면이 새로 그려져 서버 flash 문구가 비어 있어도 보관분으로 한 번 표시한다.
    assert.equal(takePendingTitlePromotion(storage, "42", "", false), "새 칭호 · 광역 투자 준비");
    // 3. 이미 한 번 보여 준 뒤에는 다시 나오지 않는다.
    assert.equal(takePendingTitlePromotion(storage, "42", "", false), null);
});

test("takePendingTitlePromotion returns current text directly when not blocked", () => {
    const storage = memoryStorage();
    assert.equal(takePendingTitlePromotion(storage, "7", "새 칭호 · 첫 건물주", false), "새 칭호 · 첫 건물주");
    assert.equal(takePendingTitlePromotion(storage, "7", "", false), null);
});
