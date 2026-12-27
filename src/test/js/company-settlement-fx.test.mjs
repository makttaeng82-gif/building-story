import test from "node:test";
import assert from "node:assert/strict";
import {
    buildStageData,
    formatCompanyCash,
    hasSeenCrisisKey,
    markPlayedOnce,
    markSeenCrisisKey,
    parseJsonData,
    selectJoinableCrisis,
    shouldPlayOnce
} from "../../main/resources/static/company-settlement-fx.js";
import { buildCrisisStageData } from "../../main/resources/static/company-crisis-stage.js";
import { computeHqLightParams } from "../../main/resources/static/company-hq-photo.js";
import { decisionFromNotice } from "../../main/resources/static/decision-sheet.js";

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

test("hasSeenCrisisKey와 markSeenCrisisKey는 서로 다른 위기 키를 독립적으로 1회만 허용한다", () => {
    const store = new Map();
    const storage = {
        getItem: (k) => (store.has(k) ? store.get(k) : null),
        setItem: (k, v) => store.set(k, String(v))
    };
    assert.equal(hasSeenCrisisKey(storage, "ck", "incident:12"), false);
    markSeenCrisisKey(storage, "ck", "incident:12");
    assert.equal(hasSeenCrisisKey(storage, "ck", "incident:12"), true);
    assert.equal(hasSeenCrisisKey(storage, "ck", "fixed:12"), false);
    markSeenCrisisKey(storage, "ck", "fixed:12");
    assert.equal(hasSeenCrisisKey(storage, "ck", "fixed:12"), true);
});

test("computeHqLightParams는 슬롯 0%·100%·치명 장애·운영중단 비율을 시안대로 돌려준다", () => {
    assert.deepEqual(computeHqLightParams("NORMAL", 0, 4), { frac: 0.22, red: 0.0 });
    assert.deepEqual(computeHqLightParams("NORMAL", 4, 4), { frac: 1.0, red: 0.0 });
    assert.deepEqual(computeHqLightParams("CRITICAL", 2, 4), { frac: 0.05, red: 0.12 });
    assert.deepEqual(computeHqLightParams("SUSPENDED", 0, 4), { frac: 0.0, red: 0.0 });
});

test("운영 재개 알림은 결재서와 겹치지 않도록 제외하고 위기 무대 데이터를 올바르게 구성한다", () => {
    assert.equal(decisionFromNotice("유상증자 완료 · 기업 운영 재개 · 밀린 비서 월급 지급 · 내 지분 100.0%"), null);
    const d = buildCrisisStageData({ mode: "resume", hqLevel: 5, name: "테스트AI", chip: "다시 운영 시작", title: "회사가 다시 움직입니다", sub: "다시 문을 열었습니다." });
    assert.equal(d.mode, "resume");
    assert.equal(d.tx, 0.5);
});

test("미지급 달에 지출이 4개 이상이면 3번째 이후를 묶어 낼 돈 합계가 장부와 일치한다", () => {
    const flow = {
        key: 12,
        companyName: "테스트AI",
        hqLevel: 3,
        period: "5년 2월 정산",
        openingCash: 100_0000_0000,
        closingCash: 0,
        cashDelta: -100_0000_0000,
        unpaidAmount: 40_0000_0000,
        inflows: [{ label: "월 이용료", signedAmount: 60_0000_0000 }],
        outflows: [
            { label: "운영비", signedAmount: -90_0000_0000 },
            { label: "작업비", signedAmount: -50_0000_0000 },
            { label: "월급", signedAmount: -40_0000_0000 },
            { label: "법인세", signedAmount: -20_0000_0000 }
        ]
    };
    const d = buildStageData(flow, null);
    assert.equal(d.out.length, 4);
    assert.equal(d.outSum, 200_0000_0000);
    assert.equal(d.out[2].n, "그 밖의 지출");
    assert.equal(d.out[2].v, 60_0000_0000);
    assert.equal(d.out[3].unpaid, true);
});

test("selectJoinableCrisis는 첫 미재생 항목이 resume이면 뒤의 incident/fixed에 handoff를 붙이지 않는다", () => {
    const flow = { key: 15 };
    assert.equal(selectJoinableCrisis(flow, [
        { key: "resume:100", mode: "resume" },
        { key: "fixed:5", mode: "fixed" }
    ]), null);
    assert.equal(selectJoinableCrisis(flow, [
        { key: "stop:15", mode: "stop" }
    ])?.key, "stop:15");
    assert.equal(selectJoinableCrisis(flow, [
        { key: "incident:9", mode: "incident" }
    ])?.key, "incident:9");
});
