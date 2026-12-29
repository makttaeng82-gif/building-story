import test from "node:test";
import assert from "node:assert/strict";
import { bubblePositionForCrowd, createCrowdPeople, isStaleActionResponse, renderCrowdOnCanvas, resolveActionView } from "../../main/resources/static/stock-interview.js";

function mockCanvasContext() {
    let ops = 0;
    const noop = () => { ops++; };
    return {
        get ops() { return ops; },
        globalAlpha: 1,
        fillStyle: "",
        strokeStyle: "",
        lineWidth: 1,
        lineCap: "butt",
        save: noop,
        restore: noop,
        beginPath: noop,
        rect: noop,
        clip: noop,
        fillRect: noop,
        moveTo: noop,
        lineTo: noop,
        quadraticCurveTo: noop,
        bezierCurveTo: noop,
        ellipse: noop,
        roundRect: noop,
        scale: noop,
        closePath: noop,
        fill: noop,
        stroke: noop,
        arc: noop,
        translate: noop,
        rotate: noop,
        createLinearGradient: () => ({ addColorStop: noop }),
        createRadialGradient: () => ({ addColorStop: noop })
    };
}

test("renderCrowdOnCanvas는 ACTIVE 상태에서 오류 없이 군중을 그린다", () => {
    const people = createCrowdPeople();
    const ctx = mockCanvasContext();
    const drawn = renderCrowdOnCanvas(ctx, people, {
        state: { stage: "ACTIVE", crowdCount: 28, candleDirection: "up" },
        t: 2.5,
        dt: 0.016,
        reducedMotion: true,
        light: false,
        W: 629,
        H: 410,
        currentPx: 158,
        effectiveZoneHeight: 158
    });
    assert.equal(drawn, 28);
    assert.ok(ctx.ops > 100);
});

test("renderCrowdOnCanvas는 currentPx가 20 미만이면 그리지 않고 0을 반환한다", () => {
    const people = createCrowdPeople();
    const ctx = mockCanvasContext();
    const drawn = renderCrowdOnCanvas(ctx, people, {
        state: { stage: "ASKING_FIRST", crowdCount: 0, candleDirection: "flat" },
        t: 1.0,
        dt: 0.016,
        reducedMotion: true,
        light: true,
        W: 358,
        H: 310,
        currentPx: 0,
        effectiveZoneHeight: 128
    });
    assert.equal(drawn, 0);
    assert.equal(ctx.ops, 0);
});

test("isStaleActionResponse는 같은 인터뷰의 앞 단계나 더 큰 remainingDays 응답을 거른다", () => {
    // 기사가 뜬 뒤 늦게 온 진행 중 응답은 거른다
    assert.equal(isStaleActionResponse(
        { id: 10, stage: "ARTICLE", remainingDays: 0 },
        { id: 10, stage: "ACTIVE", remainingDays: 1 }
    ), true);
    // 같은 단계에서 remainingDays가 더 큰 늦은 응답은 거른다
    assert.equal(isStaleActionResponse(
        { id: 10, stage: "ACTIVE", remainingDays: 20 },
        { id: 10, stage: "ACTIVE", remainingDays: 35 }
    ), true);
    // 평소처럼 바로 온 정상 응답(첫 질문 -> 진행 중, 두 번째 질문 -> 진행 중, 기사 닫기 -> null)은 허용
    assert.equal(isStaleActionResponse(
        { id: 10, stage: "ASKING_FIRST", remainingDays: 50 },
        { id: 10, stage: "ACTIVE", remainingDays: 50 }
    ), false);
    assert.equal(isStaleActionResponse(
        { id: 10, stage: "ASKING_SECOND", remainingDays: 25 },
        { id: 10, stage: "ACTIVE", remainingDays: 25 }
    ), false);
    assert.equal(isStaleActionResponse(
        { id: 10, stage: "ARTICLE", remainingDays: 0 },
        null
    ), false);

    // 두 번째 질문 D-24 답변 중 소프트 틱으로 D-23이 된 뒤 ACTIVE D-24가 도착하면 수용하되 D-23을 유지한다
    const resolvedSecond = resolveActionView(
        { id: 10, stage: "ASKING_SECOND", remainingDays: 23 },
        { id: 10, stage: "ACTIVE", remainingDays: 24 }
    );
    assert.equal(resolvedSecond.stale, false);
    assert.equal(resolvedSecond.view.stage, "ACTIVE");
    assert.equal(resolvedSecond.view.remainingDays, 23);

    // 첫 질문 D-24 답변 중 소프트 틱으로 D-23이 된 뒤 ACTIVE D-24가 도착해도 D-23이 되돌아가지 않는다
    const resolvedFirst = resolveActionView(
        { id: 10, stage: "ASKING_FIRST", remainingDays: 23 },
        { id: 10, stage: "ACTIVE", remainingDays: 24 }
    );
    assert.equal(resolvedFirst.stale, false);
    assert.equal(resolvedFirst.view.remainingDays, 23);
});

test("bubblePositionForCrowd는 0명일 때 null, 1명·3명·28명일 때 차트 영역 안에 배치한다", () => {
    const people = createCrowdPeople();
    assert.equal(bubblePositionForCrowd(people, { crowdCount: 0, W: 629, H: 410, zoneHeight: 158 }), null);

    for (const [W, H, zH] of [[629, 410, 158], [358, 310, 128]]) {
        const plotLeft = 16;
        const plotRight = W - (W < 500 ? 98 : 118);
        for (const crowdCount of [1, 3, 28]) {
            const pos = bubblePositionForCrowd(people, { crowdCount, remainingDays: 35, W, H, zoneHeight: zH, bubbleWidth: 110 });
            assert.ok(pos !== null);
            assert.ok(pos.left >= plotLeft + 24 && pos.left <= plotRight - 24, `left=${pos.left} out of [${plotLeft}, ${plotRight}]`);
            assert.ok(pos.bottom >= 76 && pos.bottom <= H - 36, `bottom=${pos.bottom} out of bounds`);
        }
    }
});
