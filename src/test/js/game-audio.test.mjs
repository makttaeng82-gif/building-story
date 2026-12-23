import assert from "node:assert/strict";
import { test } from "node:test";
import { getSoundVolume } from "../../main/resources/static/game-audio.js";

function withSavedVolume(value) {
    globalThis.window = { localStorage: { getItem: () => value } };
    return getSoundVolume();
}

test("sound effects use the default volume until the player saves one", () => {
    assert.equal(withSavedVolume(null), 0.65);
    assert.equal(withSavedVolume("30"), 0.3);
    assert.equal(withSavedVolume("0"), 0);
});
