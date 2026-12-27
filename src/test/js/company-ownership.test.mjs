import test from "node:test";
import assert from "node:assert/strict";
import { contributionResult, governanceImpact, moneyText } from "../../main/resources/static/company-ownership.js";

test("유상증자 뒤 지분은 1주 단위로 버림해 계산한다", () => {
    const result = contributionResult({ issued: 14814816n, player: 10000000n, price: 193373n }, 10000000000n);
    assert.equal(result.shares, 51713n);
    assert.equal(result.before.toFixed(1), "67.5");
    assert.equal(result.after.toFixed(1), "67.6");
});

test("지분이 정확히 50%면 제약이 남는다", () => {
    const steps = ["없음", "1개", "2개", "3개"];
    assert.equal(governanceImpact(50, steps), "1개");
    assert.equal(governanceImpact(50.01, steps), "없음");
    assert.equal(governanceImpact(33.4, steps), "1개");
    assert.equal(governanceImpact(19.9, steps), "3개");
});

test("금액은 서버와 같은 단위로 줄여 보여 준다", () => {
    assert.equal(moneyText(1141692269268n), "1조1416억원");
    assert.equal(moneyText(48888000000n), "488억8800만원");
    assert.equal(moneyText(10000000000n), "100억원");
    assert.equal(moneyText(999n), "999원");
});
