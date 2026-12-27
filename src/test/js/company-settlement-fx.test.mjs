import test from "node:test";
import assert from "node:assert/strict";
import {
    buildStageData,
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

test("formatCompanyCash는 서버 MoneyText와 동일한 단위로 표시한다", () => {
    assert.equal(formatCompanyCash(0), "0원");
    assert.equal(formatCompanyCash(42_5000_0000), "42억5000만원");
    assert.equal(formatCompanyCash(45_7166_2737_0000), "45조7166억원");
    assert.equal(formatCompanyCash(-12_0000_0000), "-12억원");
});

test("buildStageData는 못 낸 돈과 신기록을 무대 데이터에 정확히 반영한다", () => {
    const flow = {
        key: 9,
        companyName: "테스트AI",
        hqLevel: 5,
        period: "10년 8월 정산",
        openingCash: 50_0000_0000,
        closingCash: 0,
        cashDelta: -50_0000_0000,
        unpaidAmount: 40_0000_0000,
        inflows: [{ label: "월 이용료", signedAmount: 40_0000_0000 }],
        outflows: [
            { label: "월급", signedAmount: -60_0000_0000 },
            { label: "운영비", signedAmount: -40_0000_0000 }
        ]
    };
    const record = { title: "월매출 최고 기록", valueText: "40억원", subText: "이전 최고 30억원" };
    const d = buildStageData(flow, record);
    assert.equal(d.name, "테스트AI");
    assert.equal(d.out.some((row) => row.unpaid && row.n === "못 낸 돈" && row.v === 40_0000_0000), true);
    assert.deepEqual(d.rec, { title: "월매출 최고 기록", value: "40억원", sub: "이전 최고 30억원" });
});
