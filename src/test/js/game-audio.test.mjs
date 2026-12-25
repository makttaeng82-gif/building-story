import assert from "node:assert/strict";
import { test } from "node:test";
import { cashGainSpec, getSoundVolume } from "../../main/resources/static/game-audio.js";
import { getBgmTrackScale, resolveAmbientKey } from "../../main/resources/static/bgm-tracks.js";

function withSavedVolume(value) {
    globalThis.window = { localStorage: { getItem: () => value } };
    return getSoundVolume();
}

test("sound effects use the default volume until the player saves one", () => {
    assert.equal(withSavedVolume(null), 0.65);
    assert.equal(withSavedVolume("30"), 0.3);
    assert.equal(withSavedVolume("0"), 0);
});

test("cash gain sound selects small, mid, or big tier by amount", () => {
    assert.equal(cashGainSpec(0).url, "/assets/sfx/cash-small.mp3?v=1");
    assert.equal(cashGainSpec(99_999_999).url, "/assets/sfx/cash-small.mp3?v=1");
    assert.equal(cashGainSpec(NaN).url, "/assets/sfx/cash-small.mp3?v=1");
    assert.equal(cashGainSpec(100_000_000).url, "/assets/sfx/cash-mid.mp3?v=1");
    assert.equal(cashGainSpec(9_999_999_999).url, "/assets/sfx/cash-mid.mp3?v=1");
    assert.equal(cashGainSpec(10_000_000_000).url, "/assets/sfx/cash-big.mp3?v=1");
});

test("BGM tracks expose calibrated volume scales", () => {
    assert.equal(getBgmTrackScale("bgm-7"), 0.47);
    assert.equal(getBgmTrackScale("bgm-8"), 0.86);
    assert.equal(getBgmTrackScale("unknown"), 0.72);
});

test("ambient key resolves by view mode and winter months", () => {
    assert.equal(resolveAmbientKey("city", 1), "winter-wind");
    assert.equal(resolveAmbientKey("city", 2), "winter-wind");
    assert.equal(resolveAmbientKey("city", 12), "winter-wind");
    assert.equal(resolveAmbientKey("city", 3), "city-evening");
    assert.equal(resolveAmbientKey("city", 11), "city-evening");
    assert.equal(resolveAmbientKey("company", 1), "office-quiet");
    assert.equal(resolveAmbientKey("headquarters", 7), "office-quiet");
    assert.equal(resolveAmbientKey("stocks", 5), null);
});
