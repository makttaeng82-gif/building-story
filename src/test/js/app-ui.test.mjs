import assert from "node:assert/strict";
import { test } from "node:test";
import {
    calculateGiftPurchasePreview,
    giftPurchaseConfirmationDetail,
    markSecretaryTrainingFormPending
} from "../../main/resources/static/app-ui.js";

test("gift purchase preview calculates maximum, total, balance, and confirmation detail", () => {
    const preview = calculateGiftPurchasePreview("32000000", "12500000", "2", "99");
    assert.deepEqual(preview, {
        valid: true,
        maximum: 2,
        totalText: "2,500만원",
        balanceLabel: "구매 후 잔액",
        balanceText: "700만원",
        affordable: true,
        confirmationDetail: "총액 2,500만원 · 구매 후 잔액 700만원"
    });
});

test("gift purchase preview marks unaffordable totals and invalid quantities", () => {
    const shortage = calculateGiftPurchasePreview("1000000", "150000", "9", "99");
    assert.equal(shortage.maximum, 6);
    assert.equal(shortage.affordable, false);
    assert.equal(shortage.confirmationDetail, "총액 135만원 · 부족액 35만원");
    assert.deepEqual(calculateGiftPurchasePreview("1000000", "150000", "0", "99"), {
        valid: false,
        maximum: 6
    });
});

test("gift confirmation uses the live preview when the summary is blank", () => {
    assert.equal(
        giftPurchaseConfirmationDetail("  ", "32000000", "150000", "2"),
        "총액 30만원 · 구매 후 잔액 3,170만원"
    );
    assert.equal(giftPurchaseConfirmationDetail("", null, null, null), "구매 내용을 확인할 수 없습니다.");
});

test("secretary training form accepts only the first submit", () => {
    const submit = { disabled: false };
    const form = { dataset: {}, querySelector: () => submit };
    assert.equal(markSecretaryTrainingFormPending(form), true);
    assert.equal(submit.disabled, true);
    assert.equal(markSecretaryTrainingFormPending(form), false);
});
