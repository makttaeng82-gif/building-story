import test from "node:test";
import assert from "node:assert/strict";
import { choosePetSave, nextSavedAt } from "../../main/resources/static/pet-save.js";

const save = (exp, savedAt) => JSON.stringify({ savedAt, ragdoll: { exp } });

test("an empty browser reads the pet from the save file", () => {
    const result = choosePetSave(save(300, 10), null);
    assert.equal(result.data.ragdoll.exp, 300);
    assert.equal(result.sendToServer, false);
});

test("progress made before this version is moved into the save file", () => {
    const result = choosePetSave(null, save(300));
    assert.equal(result.data.ragdoll.exp, 300);
    assert.equal(result.sendToServer, true);
});

test("the later save wins", () => {
    assert.equal(choosePetSave(save(5, 10), save(7, 20)).data.ragdoll.exp, 7);
    assert.equal(choosePetSave(save(5, 10), save(7, 20)).sendToServer, true);
    assert.equal(choosePetSave(save(5, 20), save(7, 10)).data.ragdoll.exp, 5);
    assert.equal(choosePetSave(save(5, 20), save(5, 20)).sendToServer, false);
});

test("an old browser record without a saved time wins only when it was raised further", () => {
    assert.equal(choosePetSave(save(2, 20), save(300)).data.ragdoll.exp, 300);
    assert.equal(choosePetSave(save(2, 20), save(300)).sendToServer, true);
    assert.equal(choosePetSave(save(300, 20), save(2)).data.ragdoll.exp, 300);
});

test("broken or missing saves start fresh", () => {
    assert.deepEqual(choosePetSave(null, null), { data: {}, sendToServer: false });
    assert.deepEqual(choosePetSave("{oops", "[1]"), { data: {}, sendToServer: false });
});

test("saved time always moves forward", () => {
    assert.equal(nextSavedAt(100, 200), 200);
    assert.equal(nextSavedAt(300, 200), 301);
    assert.equal(nextSavedAt(undefined, 200), 200);
});
