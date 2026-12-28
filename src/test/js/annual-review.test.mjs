import assert from "node:assert/strict";
import test from "node:test";
import { createAnnualReviewController } from "../../main/resources/static/annual-report-scene.js";
import { setupAssetFlowTabs } from "../../main/resources/static/asset-flow-tabs.js";

function makeKeyEvent(key, extra = {}) {
    let prevented = false;
    let stopped = false;
    return {
        key,
        isComposing: false,
        repeat: false,
        ctrlKey: false,
        altKey: false,
        metaKey: false,
        shiftKey: false,
        preventDefault() { prevented = true; },
        stopPropagation() { stopped = true; },
        get prevented() { return prevented; },
        get stopped() { return stopped; },
        ...extra
    };
}

test("두 장 결산에서 Enter 한 번은 2장으로만 넘기고 전환 중 Enter는 무시한다", () => {
    let finishTurn = null;
    let turnCount = 0;
    let finishCount = 0;

    const ctrl = createAnnualReviewController({
        hasSecond: true,
        replay: false,
        onTurn(done) {
            turnCount++;
            finishTurn = done;
        },
        onFinish() { finishCount++; }
    });

    // 1장 첫 Enter: 2장으로 전환 시작, 제출은 호출되지 않음
    const first = makeKeyEvent("Enter");
    assert.equal(ctrl.handleKeydown(first), "turn");
    assert.equal(first.prevented, true);
    assert.equal(first.stopped, true);
    assert.equal(turnCount, 1);
    assert.equal(finishCount, 0);
    assert.equal(ctrl.page, 1);
    assert.equal(ctrl.turning, true);

    // 전환 애니메이션 도중 들어온 Enter는 무시되어야 함 (한 번 눌러 두 장 넘어가기 방지)
    assert.equal(ctrl.handleKeydown(makeKeyEvent("Enter")), false);
    assert.equal(finishCount, 0);

    // 전환이 끝나도 누르고 있는 repeat Enter는 무시
    finishTurn();
    assert.equal(ctrl.turning, false);
    assert.equal(ctrl.handleKeydown(makeKeyEvent("Enter", { repeat: true })), false);
    assert.equal(finishCount, 0);

    // 2장에서 두 번째 Enter: 새해 시작 제출
    const second = makeKeyEvent("Enter");
    assert.equal(ctrl.handleKeydown(second), "finish");
    assert.equal(finishCount, 1);
    assert.equal(ctrl.finished, true);

    // 제출 이후 추가 Enter는 무시
    assert.equal(ctrl.handleKeydown(makeKeyEvent("Enter")), false);
    assert.equal(finishCount, 1);
});

test("한 장뿐인 결산은 Enter 한 번으로 새해 시작을 실행하고, 다시보기는 닫기를 실행한다", () => {
    let finishCount = 0;
    const single = createAnnualReviewController({
        hasSecond: false,
        replay: false,
        onFinish() { finishCount++; }
    });
    assert.equal(single.handleKeydown(makeKeyEvent("Enter")), "finish");
    assert.equal(finishCount, 1);
    assert.equal(single.handleKeydown(makeKeyEvent("Enter")), false);
    assert.equal(finishCount, 1);

    let closeCount = 0;
    let doneTurn = null;
    const replay = createAnnualReviewController({
        hasSecond: true,
        replay: true,
        onTurn(done) { doneTurn = done; },
        onClose() { closeCount++; }
    });
    assert.equal(replay.handleKeydown(makeKeyEvent("Enter")), "turn");
    assert.equal(closeCount, 0);
    doneTurn();
    assert.equal(replay.handleKeydown(makeKeyEvent("Enter")), "close");
    assert.equal(closeCount, 1);

    // 다시보기에서는 1장에서 Escape로 바로 닫을 수 있음
    let escClose = 0;
    const replayEsc = createAnnualReviewController({
        hasSecond: true,
        replay: true,
        onClose() { escClose++; }
    });
    assert.equal(replayEsc.handleKeydown(makeKeyEvent("Escape")), "close");
    assert.equal(escClose, 1);
});

test("자산 흐름 세 탭 전환과 지난 결산·기업 재무 콜백이 정확히 동작한다", () => {
    const prevWindow = globalThis.window;
    globalThis.window = {
        matchMedia: () => ({ matches: true }),
        requestAnimationFrame: (fn) => fn(0)
    };
    try {
        const makeEl = (dataset = {}) => {
            const attrs = new Map();
            const listeners = new Map();
            return {
                dataset,
                hidden: false,
                style: {},
                setAttribute(k, v) { attrs.set(k, String(v)); },
                getAttribute(k) { return attrs.get(k); },
                addEventListener(type, fn) { listeners.set(type, fn); },
                click() {
                    let prevented = false;
                    listeners.get("click")?.({ preventDefault() { prevented = true; } });
                    return prevented;
                }
            };
        };

        const tabSum = makeEl({ afTab: "sum" });
        const tabNow = makeEl({ afTab: "now" });
        const tabPast = makeEl({ afTab: "past" });
        const panelSum = makeEl({ afPanel: "sum" });
        const panelNow = makeEl({ afPanel: "now" });
        const panelPast = makeEl({ afPanel: "past" });
        const bar = makeEl({ afBar: "75" });
        const financeLink = makeEl({});
        const yearBtn = makeEl({ annualReplayYear: "8" });

        const content = {
            querySelectorAll(sel) {
                if (sel === "[data-af-tab]") return [tabSum, tabNow, tabPast];
                if (sel === "[data-af-panel]") return [panelSum, panelNow, panelPast];
                if (sel === "[data-af-bar]") return [bar];
                if (sel === "[data-annual-replay-year]") return [yearBtn];
                return [];
            },
            querySelector(sel) {
                if (sel === "[data-open-company-finance]") return financeLink;
                return null;
            }
        };

        let financeOpened = 0;
        let replayedYear = null;
        const api = setupAssetFlowTabs(content, {
            onOpenCompanyFinance() { financeOpened++; },
            onOpenReplay(year) { replayedYear = year; }
        });

        assert.equal(api.currentTab, "sum");
        assert.equal(panelSum.hidden, false);
        assert.equal(panelNow.hidden, true);
        assert.equal(panelPast.hidden, true);
        assert.equal(bar.style.width, "75%");

        tabNow.click();
        assert.equal(api.currentTab, "now");
        assert.equal(panelSum.hidden, true);
        assert.equal(panelNow.hidden, false);
        assert.equal(tabNow.getAttribute("aria-selected"), "true");

        tabPast.click();
        assert.equal(api.currentTab, "past");
        assert.equal(panelPast.hidden, false);

        yearBtn.click();
        assert.equal(replayedYear, 8);

        assert.equal(financeLink.click(), true);
        assert.equal(financeOpened, 1);
    } finally {
        globalThis.window = prevWindow;
    }
});
