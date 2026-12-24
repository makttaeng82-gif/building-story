import assert from "node:assert/strict";
import { test } from "node:test";
import { parseToastNotice } from "../../main/resources/static/game-toasts.js";

test("raw amounts consume exactly one won suffix in both display modes", () => {
    for (const mode of ["all", "custom"]) {
        const notices = parseToastNotice("공모가 5,000원 · 수령액 12000000원 · 국고 300억원", { mode });
        const text = notices.map((notice) => notice.text).join(" ");
        assert.match(text, /5,000원 · 수령액 1,200만원 · 국고 300억원$/);
    }
});

test("typed and older IPO or sale notices keep their financial details", () => {
    const cases = [
        ["stock-ipo", "상장 완료 · 공모가 5,000원 · 법인 조달금 300억원"],
        ["building-deal", "건물 판매 완료 · 현금 입금 12340000원 · 남은 대출 10만원"]
    ];
    for (const [expectedType, message] of cases) {
        for (const type of [undefined, expectedType]) {
            const [notice, ...extra] = parseToastNotice(message, { mode: "custom", type });
            assert.equal(notice.type, expectedType);
            assert.equal(extra.length, 0);
            assert.match(notice.text, /(?:법인 조달금 300억원|남은 대출 10만원)$/);
        }
    }
});

test("custom filters distinguish close event types and keep explicit errors marked as warnings", () => {
    const cases = [
        ["청주 빌딩 월세 기준 대비 +5%로 조정했습니다", "rent-setting"],
        ["일반 대출 24개월 자동 갱신", "loan-renewal"],
        ["담보대출 24개월 자동 재심사 통과", "loan-renewal"],
        ["대출상환 완료", "loan-principal"],
        ["대출이자 연체 1개월", "debt-warning"],
        ["비서 급여 미지급 1명", "staff-salary"],
        ["관리직원 월급 지급 1명", "manager-salary"]
    ];
    for (const [message, type] of cases) {
        assert.equal(parseToastNotice(message, { mode: "custom" })[0].type, type);
    }
    const message = "지역을 변경하지 못했습니다. 다시 시도해 주세요.";
    assert.deepEqual(parseToastNotice(message, { mode: "custom", type: "warnings" }), [
        { text: message, type: "warnings", tone: "danger" }
    ]);
});

test("limit order notices stay grouped in important and custom modes and stay separate across multiple orders", () => {
    for (const partial of [
        "예약 일부 체결: 한빛 저점 매수 10주 (15주 대기)",
        "예약 일부 체결 · 한빛 저점 매수 10주 · 15주 대기"
    ]) {
        const importantItems = parseToastNotice(partial, { mode: "important" });
        assert.equal(importantItems.length, 1);
        assert.equal(importantItems[0].tone, "highlight");
        assert.match(importantItems[0].text, /한빛 저점 매수 10주/);
        assert.match(importantItems[0].text, /15주 대기/);

        const customItems = parseToastNotice(partial, { mode: "custom" });
        assert.equal(customItems.length, 1);
        assert.equal(customItems[0].type, "stock-orders");
    }

    for (const canceled of [
        "예약 미체결(취소): 한빛 (예수금 부족)",
        "예약 미체결(취소) · 한빛 (예수금 부족)"
    ]) {
        const customItems = parseToastNotice(canceled, { mode: "custom" });
        assert.equal(customItems.length, 1);
        assert.equal(customItems[0].type, "stock-orders");
        assert.equal(customItems[0].tone, "danger");
        assert.match(customItems[0].text, /예수금 부족/);
    }

    const multi = "예약 체결: 한빛 저점 매수 10주 · 예약 일부 체결: 바이트코어 익절 매도 5주 (10주 대기)";
    const importantMulti = parseToastNotice(multi, { mode: "important" });
    assert.equal(importantMulti.length, 2);
    assert.match(importantMulti[0].text, /한빛/);
    assert.match(importantMulti[1].text, /바이트코어/);

    const customMulti = parseToastNotice(multi, { mode: "custom" });
    assert.equal(customMulti.length, 2);
    assert.equal(customMulti[0].type, "stock-orders");
    assert.equal(customMulti[1].type, "stock-orders");
});

test("completed stock trades count as important notices, order failures stay warnings", () => {
    const tone = (message) => parseToastNotice(message)[0].tone;
    assert.equal(tone("바이트코어 1000주 매수"), "highlight");
    assert.equal(tone("바이트코어 500주 매도"), "highlight");
    assert.equal(tone("매수 유동성 부족"), "danger");
});

test("a lower resignation risk is not shown as a warning", () => {
    const tones = (message) => parseToastNotice(message, { mode: "all" }).map((notice) => notice.tone);
    assert.ok(!tones("팀 처우 개선 완료 · 안정성 +2 · 퇴사위험 -10 · 마케팅효과 -4").includes("danger"));
    assert.ok(tones("일정 압박 · 퇴사위험 +3").includes("danger"));
});

test("shareholder notices stay visible in important mode and keep a stock type", () => {
    for (const [message, type] of [
        ["데일리브루 외 2곳의 주주총회 투표가 열렸습니다", "stock-earnings"],
        ["데일리브루 주요 주주가 됐습니다", "stock-orders"]
    ]) {
        assert.equal(parseToastNotice(message)[0].tone, "highlight");
        assert.equal(parseToastNotice(message, { mode: "custom" })[0].type, type);
    }
});
