import assert from "node:assert/strict";
import fs from "node:fs";
import test from "node:test";
import { effectFigures, headquartersFromData } from "../../main/resources/static/deal-scene.js";
import { decisionFromNotice } from "../../main/resources/static/decision-sheet.js";
import { countedWorth } from "../../main/resources/static/annual-report-scene.js";
import { slipFromTrade } from "../../main/resources/static/trade-slip.js";

const HQ = new URL("../../main/resources/static/assets/hq/", import.meta.url);

test("체결 전표는 매도일 때만 번 돈이나 잃은 돈을 적는다", () => {
    const trade = { name: "바이트코어", quantity: 1200, price: 84300, amount: 101_160_000 };
    const buy = slipFromTrade({ ...trade, sell: false, profit: 0 });
    assert.equal(buy.title, "매수 체결");
    assert.equal(buy.detail, "1,200주 × 84,300원");
    assert.equal(buy.profit, "");
    assert.equal(buy.tone, "");
    const gain = slipFromTrade({ ...trade, sell: true, profit: 3_000_000 });
    assert.deepEqual([gain.profitLabel, gain.profit, gain.tone], ["번 돈", "+300만원", "gain"]);
    const loss = slipFromTrade({ ...trade, sell: true, profit: -2_400_000 });
    assert.deepEqual([loss.profitLabel, loss.profit, loss.tone], ["잃은 돈", "-240만원", "loss"]);
});

test("결재서는 실제로 처리된 결정에만 나오고, 장면이 따로 있는 착공은 뺀다", () => {
    assert.equal(decisionFromNotice("AI개발 3명 채용 승인 · 다음 월 정산 입사").seal, "승인");
    assert.equal(decisionFromNotice("제3기 주주총회 부결 · 브랜드 -3").tone, "warn");
    for (const rejected of ["착공금 부족 (60억원 필요)", "협상이 완료된 거점만 토지 매입 및 착공할 수 있습니다.",
        "판교 AI 타워 증축 착공 완료! 착공금 600억원 지급", "이미 본사 사옥 증축 공사가 진행 중입니다.", "법인 현금이 부족합니다.",
        "자사주 매입 비율은 2% 또는 5%만 가능합니다.", "도쿄 지사는 이미 진행 중이거나 개설 완료되었습니다."]) {
        assert.equal(decisionFromNotice(rejected), null, rejected);
    }
    const buyback = decisionFromNotice("자사주 12,000주 매입·소각 완료 · 창업자 지분 61.2%");
    assert.deepEqual([buyback.seal, buyback.subject], ["체결", "자사주 12,000주 매입·소각 완료"]);
    assert.equal(decisionFromNotice("이서준 님 명예 퇴직 처리 완료 · 퇴직금 24000000원 지급").lines[0].text, "퇴직금 2,400만원 지급");
    const pact = decisionFromNotice("도쿄 지사 고용 확대 협약 개시! (2개월 소요 · 실사비 15억원)");
    assert.deepEqual([pact.seal, pact.subject, pact.lines.map(({ text }) => text)],
        ["승인", "도쿄 지사 고용 확대 협약 개시", ["2개월 소요", "실사비 15억원"]]);
    const hire = decisionFromNotice("서비스운영팀 10명 채용 승인 (정원 26명 자동 조정) · 다음 월 정산 입사");
    assert.deepEqual([hire.subject, hire.lines.map(({ text }) => text)],
        ["서비스운영팀 10명 채용 승인", ["정원 26명 자동 조정", "다음 월 정산 입사"]]);
    const deal = decisionFromNotice("프레시밀 일반계약 체결 · 제품 조건 합의 · 월 이용료 300,000,000원 · 납품 대금 750,000,000원 · 구축 예상 6개월");
    assert.equal(decisionFromNotice("특수임대 계약 체결 · 월세 300,000,000원"), null);
    assert.deepEqual([deal.seal, deal.contract, deal.subject, deal.lines.map(({ text }) => text)],
        ["계약", true, "프레시밀 일반계약", ["제품 조건 합의", "월 이용료 3억원", "납품 대금 7억 5,000만원", "구축 예상 6개월"]]);
});

test("결재서의 증감은 플레이어에게 좋은 쪽으로 표시한다", () => {
    const { lines } = decisionFromNotice("김도윤 님 1:1 면담 완료 · 퇴사위험 -12% · 완성도 +1 · 안정성 -2 · 비전 공유");
    assert.deepEqual(lines.map(({ tone }) => tone), ["up", "up", "down", ""]);
});

test("사옥 효과는 이름과 값으로 나누고 줄임말을 푼다", () => {
    assert.deepEqual(effectFigures("클라우드 -4% · 플랫폼 -0.5%p · 사무·복리비 18% · 성장률 +4% (영구)"), [
        { label: "클라우드 비용", text: "-4%" }, { label: "플랫폼 수수료", text: "-0.5%p" },
        { label: "사무·복리비", text: "18%" }, { label: "성장률", text: "+4%" }
    ]);
    const opening = headquartersFromData({ kind: "OPEN", name: "도쿄 지사", company: "한빛", level: "1", image: "/assets/hq/branch-tokyo.png", effects: "경쟁력 +3%" });
    assert.equal(opening.lights, "/assets/hq/lights/branch-tokyo.webp");
    assert.equal(opening.before, "/assets/hq/build/branch-tokyo.webp");
    assert.equal(opening.kicker, "한빛 · 완공");
    const build = headquartersFromData({ kind: "BUILD", name: "판교 AI 타워", company: "한빛", level: "3", image: "/assets/hq/hq-lv3.png",
        upfront: "60000000000", monthly: "22500000000", months: "4" });
    assert.equal(build.image, "/assets/hq/build/hq-lv3.webp");
    assert.deepEqual(build.figures.map(({ text }) => text), ["600억원", "225억원", "4개월"]);
});

test("모든 사옥 그림에 창문 지도와 공사 중 그림이 있다", () => {
    const pictures = fs.readdirSync(HQ).filter((name) => /^(hq-lv\d|branch-[a-z]+)\.png$/.test(name));
    assert.equal(pictures.length, 9);
    for (const name of pictures) {
        for (const folder of ["lights", "build"]) assert.ok(fs.existsSync(new URL(`${folder}/${name.replace(".png", ".webp")}`, HQ)), `${folder}/${name}`);
    }
});

test("연간 결산 숫자는 작년 순자산에서 올해 순자산까지 움직이고, 줄어든 해도 맞게 센다", () => {
    assert.deepEqual(countedWorth(12_584_300_000, 2_136_500_000, 0), { worth: "104억4780만원", growth: "0원" });
    assert.deepEqual(countedWorth(12_584_300_000, 2_136_500_000, 1), { worth: "125억8430만원", growth: "+21억3650만원" });
    assert.deepEqual(countedWorth(900_000_000, -100_000_000, 0.5), { worth: "9억5000만원", growth: "-5000만원" });
    assert.deepEqual(countedWorth(-20_000_000, -50_000_000, 1), { worth: "-2000만원", growth: "-5000만원" });
});
