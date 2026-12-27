import test from "node:test";
import assert from "node:assert/strict";
import { setupStockHost } from "../../main/resources/static/stock-window-host.js";

function setup() {
    const received = [];
    const main = { player: "7", changes: 0 };
    const frame = {
        document: { body: { dataset: { viewMode: "city", get shortcutPlayer() { return main.player; } } }, querySelector: () => null },
        location: { pathname: "/main", search: "?view=city" },
        receiveStockChange: () => { main.changes += 1; }
    };
    let swapping = false;
    globalThis.screen = { availWidth: 1920, availHeight: 1080 };
    globalThis.localStorage = { getItem: () => null };
    globalThis.window = {};
    const popup = { closed: false, name: "stockDesk-7", opener: window, close() { this.closed = true; }, receiveStockDay: (day) => received.push(day) };
    window.open = () => popup;
    setupStockHost(() => ({ contentWindow: frame }), () => {}, () => swapping);
    const host = window.stockHost;
    host.open(frame);
    return { host, popup, frame, main, received, swap: (value) => { swapping = value; } };
}

test("하루 결과에 이벤트가 있으면 새 화면이 나올 때까지 막는다", () => {
    const { host, popup, frame } = setup();
    host.attach(popup, "7");
    host.tick({ stockWindow: {}, refresh: false }, frame, "7");
    assert.equal(host.hold, "");
    host.tick({ stockWindow: {}, event: "급락" }, frame, "7");
    assert.equal(host.hold, "이벤트");
    host.shown();
    assert.equal(host.hold, "");
});

test("예약과 배당 알림은 주식창에만 전하고 괄호 안은 자르지 않는다", () => {
    const { host, popup, frame } = setup();
    host.attach(popup, "7");
    const main = host.tick({ stockWindow: {}, refresh: false, notice: "3채 입주 완료 · 예약 체결: 바이트코어 익절 매도 3주 · 매도 예약 정리(손절 2주 · 익절 1주)" }, frame, "7");
    assert.equal(main, "3채 입주 완료");
    assert.deepEqual(host.takeNotices(), ["예약 체결: 바이트코어 익절 매도 3주 · 매도 예약 정리(손절 2주 · 익절 1주)"]);
});

test("주식창이 받기 전에 닫히면 남은 알림을 본 창에 돌려준다", () => {
    const { host, popup, frame } = setup();
    host.attach(popup, "7");
    host.tick({ stockWindow: {}, refresh: false, notice: "예약 체결: 바이트코어 저점 매수 1주" }, frame, "7");
    assert.equal(host.leftover(), "");
    popup.closed = true;
    assert.equal(host.leftover(), "예약 체결: 바이트코어 저점 매수 1주");
    assert.equal(host.leftover(), "");
});

test("본 창 화면이 바뀌는 중에 생긴 변경은 바뀐 뒤 한 번 전한다", () => {
    const { host, popup, main, swap } = setup();
    host.attach(popup, "7");
    swap(true);
    host.changed(popup);
    assert.equal(main.changes, 0);
    swap(false);
    host.shown();
    host.shown();
    assert.equal(main.changes, 1);
});

test("화면이 바뀌는 중에 입출금하면 새 화면에 그 금액을 바로 전하고 옛 금액임을 알린다", () => {
    const { host, popup, frame, swap } = setup();
    const received = [];
    frame.receiveStockChange = (balances) => received.push(balances);
    host.attach(popup, "7");
    swap(true);
    host.changed(popup, { cashRaw: "100" });
    host.shown();
    assert.deepEqual(received, [{ cashRaw: "100" }]);
    assert.equal(host.stale, true);
    host.shown();
    assert.equal(host.stale, false);
    host.changed(popup);
    host.changed(popup, { cashRaw: "200" });
    host.shown();
    assert.deepEqual(received, [{ cashRaw: "100" }, undefined]);
});

test("주식창이 열리는 중에 생긴 변경은 연결될 때 전한다", () => {
    const { host, popup, frame } = setup();
    let changes = 0;
    host.changed(frame);
    popup.receiveStockChange = () => { changes += 1; };
    host.attach(popup, "7");
    host.attach(popup, "7");
    assert.equal(changes, 1);
});

test("본 창 계정이 바뀌면 예전 주식창과 연결하지 않는다", () => {
    const { host, popup, main } = setup();
    assert.equal(host.connected("7"), false);
    host.attach(popup, "7");
    assert.equal(host.connected("7"), true);
    main.player = "8";
    assert.equal(host.connected("8"), false);
    assert.equal(host.connected("7"), false);
});

test("주식창이 요청 도중에 연결돼도 이벤트면 막고, 다음 날 결과가 평범하면 푼다", () => {
    const { host, frame } = setup();
    assert.equal(host.tick({ event: "급락", notice: "예약 체결: 바이트코어 저점 매수 1주" }, frame, "7"), undefined);
    assert.equal(host.hold, "이벤트");
    host.tick({ refresh: false }, frame, "7");
    assert.equal(host.hold, "");
});

test("물러난 화면의 늦은 응답은 매매를 막지 않고 뒤처진 화면만 새로 받게 한다", () => {
    const { host, popup, frame, main } = setup();
    host.attach(popup, "7");
    host.shown();
    frame.document.body.dataset.elapsedDays = "11";
    host.tick({ stockWindow: {}, refresh: true, elapsedDays: 11 }, {}, "7");
    assert.equal(main.changes, 0);
    host.tick({ stockWindow: {}, event: "급락", elapsedDays: 12 }, {}, "7");
    assert.equal(main.changes, 1);
    assert.equal(host.hold, "");
});

test("다른 계정의 알림과 하루 결과는 넘기지 않는다", () => {
    const { host, popup, frame, main } = setup();
    host.tick({ stockWindow: {}, refresh: false, notice: "배당 입금" }, frame, "7");
    main.player = "8";
    popup.name = "stockDesk-8";
    assert.equal(host.attach(popup, "8"), true);
    assert.deepEqual(host.takeNotices(), []);
    assert.equal(host.lastTick, undefined);
    host.tick({ stockWindow: {}, refresh: false, notice: "배당 입금" }, {}, "7");
    assert.deepEqual(host.takeNotices(), []);
});
