import assert from "node:assert/strict";
import { existsSync, readFileSync } from "node:fs";
import { test } from "node:test";
import { spotFor } from "../../main/resources/static/luxury-scene.js";

test("every luxury item has its pictures and a place in the showroom", () => {
    const catalog = readFileSync("src/main/java/com/game/buildingstory/service/LuxuryItemCatalog.java", "utf8");
    const css = readFileSync("src/main/resources/static/luxury-scene.css", "utf8");
    const items = [...catalog.matchAll(/new LuxuryItemSpec\("([^"]+)",.*"([^"]+)"\)/g)];
    assert.equal(items.length, 8);
    for (const [, key, thumb] of items) {
        assert.ok(existsSync(`src/main/resources/static${thumb}`), thumb);
        assert.ok(existsSync(`src/main/resources/static/assets/luxury/${key}.webp`), key);
        assert.ok(css.includes(`[data-key="${key}"]`), key);
    }
});

test("the lamp lights the middle of the item and never gets too small", () => {
    const spot = spotFor({ left: 40, top: 60, width: 30, height: 40 });
    assert.equal(spot.x, 55);
    assert.equal(spot.y, 78);
    assert.ok(Math.abs(spot.rx - 18.6) < 1e-9);
    const small = spotFor({ left: 0, top: 0, width: 5, height: 10 });
    assert.deepEqual([small.rx, small.ry], [9, 18]);
});
