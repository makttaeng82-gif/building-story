import assert from "node:assert/strict";
import { test } from "node:test";
import {
    markSecretaryTrainingFormPending
} from "../../main/resources/static/app-ui.js";

test("secretary training form accepts only the first submit", () => {
    const submit = { disabled: false };
    const form = { dataset: {}, querySelector: () => submit };
    assert.equal(markSecretaryTrainingFormPending(form), true);
    assert.equal(submit.disabled, true);
    assert.equal(markSecretaryTrainingFormPending(form), false);
});
