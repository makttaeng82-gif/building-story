import test from "node:test";
import assert from "node:assert/strict";
import { advanceNewsAge } from "../../main/resources/static/stock-price-refresh.js";

test("지난 날만큼 뉴스 날짜를 넘기고 날짜가 아닌 문구는 그대로 둔다", () => {
    const items = ["오늘", "어제", "9일 전", "7월 5일 결론"].map((textContent) => ({ textContent }));
    globalThis.document = { querySelectorAll: () => items };
    advanceNewsAge(1);
    assert.deepEqual(items.map((item) => item.textContent), ["어제", "2일 전", "10일 전", "7월 5일 결론"]);
    advanceNewsAge(3);
    assert.deepEqual(items.map((item) => item.textContent), ["4일 전", "5일 전", "13일 전", "7월 5일 결론"]);
    advanceNewsAge(0);
    advanceNewsAge(NaN);
    assert.equal(items[0].textContent, "4일 전");
});
