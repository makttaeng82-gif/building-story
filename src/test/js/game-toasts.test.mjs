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
