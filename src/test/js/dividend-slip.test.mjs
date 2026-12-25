import assert from "node:assert/strict";
import { test } from "node:test";
import {
    formatExactWon,
    isDividendSlipSeen,
    markDividendSlipSeen
} from "../../main/resources/static/dividend-slip.js";

test("formatExactWon keeps exact won precision and omits zero won remainder", () => {
    assert.equal(formatExactWon(0), "0원");
    assert.equal(formatExactWon(8500), "8,500원");
    assert.equal(formatExactWon(12_500_000), "1,250만원");
    assert.equal(formatExactWon(12_500_321), "1,250만 321원");
    assert.equal(formatExactWon(1_234_567_890), "12억 3,456만 7,890원");
});

test("dividend slip seen state is tracked per player and advances by quarter elapsedDays", () => {
    const store = new Map();
    const prevWindow = globalThis.window;
    globalThis.window = {
        localStorage: {
            getItem: (k) => (store.has(k) ? store.get(k) : null),
            setItem: (k, v) => store.set(k, String(v))
        }
    };
    try {
        const p1q1 = { playerId: 1, elapsedDays: 91 };
        const p1q2 = { playerId: 1, elapsedDays: 182 };
        const p2q1 = { playerId: 2, elapsedDays: 91 };

        assert.equal(isDividendSlipSeen(p1q1), false);
        markDividendSlipSeen(p1q1);
        assert.equal(isDividendSlipSeen(p1q1), true);
        assert.equal(isDividendSlipSeen(p1q2), false);
        assert.equal(isDividendSlipSeen(p2q1), false);

        markDividendSlipSeen(p1q2);
        assert.equal(isDividendSlipSeen(p1q2), true);
        // 예전 세이브로 되돌리면 앞선 분기 배당도 다시 보여 준다.
        assert.equal(isDividendSlipSeen(p1q1), false);
    } finally {
        globalThis.window = prevWindow;
    }
});
