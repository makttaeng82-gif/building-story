import test from "node:test";
import assert from "node:assert/strict";
import {
    RECORD_CATEGORIES,
    initPhoneRecords,
    collectUnreadByCategory,
    groupMilestonesByYear,
    pickSeenTokens,
    renderArticleModalHtml,
    renderRecordCardHtml
} from "../../main/resources/static/phone-records.js";

test("조회 도중 홈 이동과 휴대폰 닫기 뒤 다시 열면 최신 응답만 표시한다", async (t) => {
    const pending = [];
    const section = { querySelectorAll: () => [], querySelector: () => null, addEventListener() {} };
    const shell = { dataset: { phoneRecordUnread: "1", phoneScreen: "showcase" }, querySelector: () => section };
    globalThis.document = section;
    t.after(() => { delete globalThis.document; });
    t.mock.method(globalThis, "fetch", () => new Promise(resolve => pending.push(resolve)));
    const ui = initPhoneRecords(shell, { playerKey: "test" });
    ui.onOpenShowcase();
    ui.onLeaveShowcase();
    ui.onOpenShowcase();
    ui.onClosePhone();
    ui.onOpenShowcase();
    assert.equal(pending.length, 3);
    const respond = async (index, records) => {
        pending[index]({ ok: true, json: async () => ({ records }) });
        await new Promise(resolve => setImmediate(resolve));
    };
    await respond(1, []);
    assert.equal(shell.dataset.phoneRecordUnread, "1");
    await respond(2, []);
    await respond(0, [{ unread: true, category: "기업" }]);
    assert.equal(shell.dataset.phoneRecordUnread, "0");
});

test("collectUnreadByCategory는 총 미읽음, 최신 1건, 분야별 건수를 정확히 집계한다", () => {
    const records = [
        { key: "asset_max", category: "자산", unread: false, version: "1" },
        { key: "sale_profit", category: "부동산", unread: true, version: "3" },
        { key: "iv_best", category: "인터뷰", unread: true, version: "2" },
        { key: "iv_worst", category: "인터뷰", unread: true, version: "1" }
    ];
    const summary = collectUnreadByCategory(records);
    assert.equal(summary.total, 3);
    assert.equal(summary.latest.key, "sale_profit");
    assert.deepEqual(summary.byCategory, { 부동산: 1, 인터뷰: 2 });
    assert.equal(RECORD_CATEGORIES.length, 6);
});

test("pickSeenTokens는 현재 화면에 실제 표시된 버전(key:version)만 반환한다", () => {
    const records = [
        { key: "sale_profit", category: "부동산", unread: true, version: "3" },
        { key: "iv_best", category: "인터뷰", unread: true, version: "2" },
        { key: "iv_worst", category: "인터뷰", unread: false, version: "1" }
    ];
    assert.deepEqual(pickSeenTokens(records, "preview"), ["sale_profit:3"]);
    assert.deepEqual(pickSeenTokens(records, "unread"), ["sale_profit:3", "iv_best:2"]);
    assert.deepEqual(pickSeenTokens(records, "category", "인터뷰"), ["iv_best:2"]);
    assert.deepEqual(pickSeenTokens(records, "category", "자산"), []);
});

test("groupMilestonesByYear는 최신 연도순으로 묶고 날짜 미상 항목을 분리한다", () => {
    const milestones = [
        { key: "ipo", title: "상장", date: "12년 8월 3일" },
        { key: "first_buy", title: "첫 건물 직접 매입", date: "1년 2월 10일" },
        { key: "old_100eok", title: "개인 순자산 첫 100억 돌파", date: "미상" },
        { key: "company", title: "기업 설립", date: "12년 1월 5일" },
        { key: "old_stock", title: "주식 개방", date: "" }
    ];
    const { datedGroups, undated } = groupMilestonesByYear(milestones);
    assert.equal(datedGroups.length, 2);
    assert.equal(datedGroups[0].year, "12년");
    assert.deepEqual(datedGroups[0].items.map((m) => m.key), ["ipo", "company"]);
    assert.equal(datedGroups[1].year, "1년");
    assert.deepEqual(undated.map((m) => m.key), ["old_100eok", "old_stock"]);
});

test("renderRecordCardHtml과 renderArticleModalHtml은 톤·기사 버튼·보관 기사 내용을 올바르게 렌더링한다", () => {
    const html = renderRecordCardHtml({
        key: "iv_best",
        category: "인터뷰",
        title: "가장 많이 번 인터뷰",
        value: "+21억 원",
        tone: "up",
        detail: "데일리브루",
        date: "12년 7월 15일",
        previous: "지난 기록보다 4억 500만원 더 벌었어요.",
        note: "8년 3월부터 기록",
        unread: true,
        version: "2",
        article: true
    }, { isPreview: true });
    assert.match(html, /새 기록 · 인터뷰/);
    assert.match(html, /phone-record-value is-up/);
    assert.match(html, /data-record-open-article="iv_best"/);
    assert.match(html, /그날 기사 보기/);

    const emptyHtml = renderRecordCardHtml({
        key: "auction_max",
        category: "경매",
        title: "최고 낙찰가",
        value: "",
        tone: "plain",
        detail: "",
        date: "",
        previous: "",
        note: "경매에서 건물을 인수하면 기록돼요.",
        unread: false,
        version: "0",
        article: false
    });
    assert.match(emptyHtml, /is-empty/);
    assert.doesNotMatch(emptyHtml, /phone-record-value/);
    assert.match(emptyHtml, /경매에서 건물을 인수하면 기록돼요/);

    const modalHtml = renderArticleModalHtml({
        stockName: "데일리브루",
        headline: "한발 앞선 사람",
        subhead: "사람들이 가장 몰렸을 때 자리를 떴다",
        saidText: "“성공을 확신합니다”",
        sellTimingText: "발표 12일 전",
        actualResultText: "신사업 성공",
        profitLabel: "번 돈",
        profitText: "+21억 원",
        profitPositive: true,
        trustLevelBefore: 3,
        trustLevelAfter: 4,
        trustChangeLabel: "보통 → 높음",
        trustNote: "다음 인터뷰에는 사람이 더 모입니다."
    });
    assert.match(modalHtml, /건물주경제/);
    assert.match(modalHtml, /데일리브루 특집/);
    assert.match(modalHtml, /한발 앞선 사람/);
    assert.match(modalHtml, /보통 → 높음/);
    assert.match(modalHtml, /data-record-article-close/);
});
