import test from "node:test";
import assert from "node:assert/strict";
import { createCrowdPeople, renderCrowdOnCanvas } from "../../main/resources/static/stock-interview.js";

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
