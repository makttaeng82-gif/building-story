import assert from "node:assert/strict";
import fs from "node:fs";
import test from "node:test";
import { businessFromData, dealFromData, payoffFromData } from "../../main/resources/static/deal-scene.js";
import { sceneMoney } from "../../main/resources/static/scene-kit.js";

const ASSETS = new URL("../../main/resources/static", import.meta.url);

test("금액은 만원 단위까지 띄어 쓴다", () => {
    assert.equal(sceneMoney(0), "0원");
    assert.equal(sceneMoney(9_500), "9,500원");
    assert.equal(sceneMoney(4_250_009_999), "42억 5,000만원");
    assert.equal(sceneMoney(-120_000_000), "1억 2,000만원");
    assert.equal(sceneMoney(12_345_600_000_000), "12조 3,456억원");
});

test("대출 구매는 대출 금액을 함께 보여 준다", () => {
    const data = { kind: "BUY", name: "강남 업무빌딩", city: "서울", image: "/assets/buildings/seoul-1.jpg", price: "4250000000", monthlyRent: "18700000", loanAmount: "2000000000", cityCount: "3" };
    const deal = dealFromData(data);
    assert.equal(deal.kind, "buy");
    assert.equal(deal.lights, "/assets/buildings/lights/seoul-1.webp");
    assert.equal(deal.kicker, "서울 · 3번째 건물");
    assert.deepEqual(deal.figures.map(({ text }) => text), ["42억 5,000만원", "20억원", "1,870만원"]);
    assert.equal(dealFromData({ ...data, loanAmount: "0" }).figures.length, 2);
});

test("판매는 산 값과 판 값을 견줘 이익과 손해를 가른다", () => {
    const sell = (price, payout) => dealFromData({ kind: "SELL", name: "상가", city: "부산", image: "/assets/buildings/busan-1.jpg", price, purchasePrice: "500000000", payout });
    assert.equal(sell("600000000", "300000000").gain, true);
    assert.deepEqual(sell("600000000", "300000000").figures[2], { label: "산 값보다 더 받음", text: "+1억원", tone: "gain" });
    assert.match(sell("600000000", "300000000").line, /3억원을 받았습니다/);
    assert.match(sell("400000000", "0").line, /남은 돈이 없습니다/);
    assert.equal(sell("400000000", "0").gain, false);
    assert.deepEqual(sell("400000000", "0").figures[2], { label: "산 값보다 덜 받음", text: "-1억원", tone: "loss" });
    assert.equal(sell("500000000", "0").figures[2].tone, undefined);
});

test("완납은 갚은 돈과 아낀 이자를 보여 주고, 마지막 대출이면 따로 말한다", () => {
    const data = { kind: "PAID", name: "청주타워", city: "청주", image: "/assets/buildings/cheongju-1.jpg", amount: "300000000", interest: "1200000", debtFree: "false" };
    const deal = payoffFromData(data);
    assert.equal(deal.seal, "완납");
    assert.equal(deal.lights, "/assets/buildings/lights/cheongju-1.webp");
    assert.deepEqual(deal.figures.map(({ text }) => text), ["3억원", "120만원"]);
    assert.match(deal.line, /온전히 내 건물/);
    assert.match(payoffFromData({ ...data, debtFree: "true" }).line, /남은 대출이 하나도 없습니다/);
});

test("개업은 수입 변화와 전환비를 보여 주고, 줄면 줄었다고 말한다", () => {
    const data = { kind: "BUSINESS", name: "청주타워", city: "청주", image: "/assets/buildings/cheongju-1.jpg", business: "공공임대", before: "10000000", after: "14000000", cost: "200000000", deposit: "0", synergy: "false" };
    const deal = businessFromData(data);
    assert.equal(deal.seal, "허가");
    assert.equal(deal.kicker, "청주 · 공공임대 개업");
    assert.deepEqual(deal.figures.map(({ text }) => text), ["1,000만원 → 1,400만원", "+400만원", "2억원"]);
    assert.deepEqual(businessFromData({ ...data, after: "8000000" }).figures[1], { label: "줄어든 수익", text: "-200만원", tone: "loss" });
    assert.equal(businessFromData({ ...data, deposit: "50000000" }).figures[3].text, "5,000만원");
    assert.match(businessFromData({ ...data, synergy: "true" }).line, /10% 늘었습니다/);
});

test("모든 건물 사진에 창문 지도가 있다", () => {
    const photos = fs.readdirSync(new URL("static/assets/buildings/", ASSETS)).filter((name) => name.endsWith(".jpg"));
    assert.ok(photos.length >= 24);
    for (const name of photos) {
        assert.ok(fs.existsSync(new URL(`static/assets/buildings/lights/${name.replace(".jpg", ".webp")}`, ASSETS)), name);
    }
});
