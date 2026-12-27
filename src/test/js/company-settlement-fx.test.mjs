import test from "node:test";
import assert from "node:assert/strict";
import {
    formatCompanyCash,
    markPlayedOnce,
    parseJsonData,
    shouldPlayOnce
} from "../../main/resources/static/company-settlement-fx.js";

test("parseJsonData는 빈 값이나 깨진 JSON에서 null을 돌려준다", () => {
    assert.equal(parseJsonData(""), null);
    assert.equal(parseJsonData(null), null);
    assert.equal(parseJsonData("{broken"), null);
    assert.deepEqual(parseJsonData('{"key":42,"cashDelta":100}'), { key: 42, cashDelta: 100 });
});

test("shouldPlayOnce와 markPlayedOnce는 같은 키를 한 번만 허용한다", () => {
    const store = new Map();
    const storage = {
        getItem: (k) => (store.has(k) ? store.get(k) : null),
        setItem: (k, v) => store.set(k, String(v))
    };
    assert.equal(shouldPlayOnce(storage, "k", 10), true);
    markPlayedOnce(storage, "k", 10);
    assert.equal(shouldPlayOnce(storage, "k", 10), false);
    assert.equal(shouldPlayOnce(storage, "k", 11), true);
    assert.equal(shouldPlayOnce(storage, "k", ""), false);
});

test("formatCompanyCash는 양수·음수·0원을 한국어 단위로 표시한다", () => {
    assert.equal(formatCompanyCash(0), "0원");
    assert.equal(formatCompanyCash(42_5000_0000), "42억 5,000만원");
    assert.equal(formatCompanyCash(-12_0000_0000), "-12억원");
});
