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
    const result = choosePetSave("", save(300));
    assert.equal(result.data.ragdoll.exp, 300);
    assert.equal(result.sendToServer, true);
});

test("the later save wins", () => {
    assert.equal(choosePetSave(save(5, 10), save(7, 20)).data.ragdoll.exp, 7);
    assert.equal(choosePetSave(save(5, 10), save(7, 20)).sendToServer, true);
    const later = JSON.stringify({ savedAt: 20, type: "piglet", ragdoll: { exp: 5, hearts: 1 } });
    const earlier = JSON.stringify({ savedAt: 10, type: "ragdoll", ragdoll: { exp: 5, hearts: 9 } });
    assert.deepEqual(choosePetSave(later, earlier), { data: JSON.parse(later), sendToServer: false });
    assert.equal(choosePetSave(earlier, later).data.type, "piglet");
    assert.equal(choosePetSave(save(5, 20), save(5, 20)).sendToServer, false);
});

test("a later save never lowers how far a pet was raised", () => {
    const server = JSON.stringify({ savedAt: 200, ragdoll: { exp: 100 }, piglet: { exp: 50 } });
    const local = JSON.stringify({ savedAt: 100, ragdoll: { exp: 300 }, piglet: { exp: 0 } });
    assert.deepEqual(choosePetSave(server, local), {
        data: { savedAt: 200, ragdoll: { exp: 300 }, piglet: { exp: 50 } },
        sendToServer: true
    });
});

test("an old browser record without a saved time wins only when it was raised further", () => {
    assert.equal(choosePetSave(save(2, 20), save(300)).data.ragdoll.exp, 300);
    assert.equal(choosePetSave(save(2, 20), save(300)).sendToServer, true);
    assert.equal(choosePetSave(save(300, 20), save(2)).data.ragdoll.exp, 300);
});

test("broken or missing saves start fresh", () => {
    assert.deepEqual(choosePetSave("", null), { data: {}, sendToServer: false });
    assert.deepEqual(choosePetSave("{oops", "[1]"), { data: {}, sendToServer: false });
});

test("the browser record is used as is when the save file was not read", () => {
    assert.deepEqual(choosePetSave(null, save(300)), { data: JSON.parse(save(300)), sendToServer: false });
    assert.deepEqual(choosePetSave(null, null), { data: {}, sendToServer: false });
});

test("saved time always moves forward", () => {
    assert.equal(nextSavedAt(100, 200), 200);
    assert.equal(nextSavedAt(300, 200), 301);
    assert.equal(nextSavedAt(undefined, 200), 200);
});
