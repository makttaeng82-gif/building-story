import test from "node:test";
import assert from "node:assert/strict";
import { isFrontPage } from "../../main/resources/static/front-page.js";

const page = (...classes) => ({ frameElement: { classList: { contains: (name) => classes.includes(name) } } });

test("a page outside the shell is always in front", () => {
    assert.equal(isFrontPage({ frameElement: null }), true);
});

test("only the frame shown to the player is in front", () => {
    assert.equal(isFrontPage(page("game-frame", "is-active")), true);
    assert.equal(isFrontPage(page("game-frame", "is-back")), false);
});
