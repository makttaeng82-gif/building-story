import assert from "node:assert/strict";
import { test } from "node:test";
import { cityWeatherFor, monthFromElapsedDays } from "../../main/resources/static/city-weather.js";
import { resolveAmbientKey } from "../../main/resources/static/bgm-tracks.js";

const CITIES = ["seoul", "busan", "incheon", "daejeon", "sejong", "cheongju"];

test("cityWeatherFor is deterministic for the same city and elapsedDays", () => {
    for (const city of CITIES) {
        for (let day = 1; day <= 400; day += 13) {
            assert.deepEqual(cityWeatherFor(city, day), cityWeatherFor(city, day));
        }
    }
});

test("weather episodes always last 4 to 6 consecutive days and never 1 day", () => {
    for (const city of CITIES) {
        let run = 0;
        let runs = [];
        for (let day = 1; day <= 1460; day += 1) {
            const w = cityWeatherFor(city, day);
            if (w.kind !== "clear") {
                run += 1;
            } else if (run > 0) {
                runs.push(run);
                run = 0;
            }
        }
        assert.ok(runs.length >= 20, `${city} should have multiple episodes over 4 years`);
        for (const len of runs) {
            assert.ok(len >= 4 && len <= 6, `${city} had invalid episode length ${len}`);
        }
    }
});

test("seasonal frequency matches spring/autumn ~1/mo, summer ~2-3/mo heavy rain, winter heavy snow only", () => {
    const counts = { spring: 0, summer: 0, autumn: 0, winter: 0 };
    const years = 10;
    for (let day = 1; day <= 365 * years; day += 1) {
        const prev = day === 1 ? { kind: "clear" } : cityWeatherFor("seoul", day - 1);
        const cur = cityWeatherFor("seoul", day);
        const m = monthFromElapsedDays(day);
        if (m === 12 || m === 1 || m === 2) {
            assert.notEqual(cur.kind, "rain", `winter day ${day} (month ${m}) must not rain`);
        } else {
            assert.notEqual(cur.kind, "snow", `non-winter day ${day} (month ${m}) must not snow`);
        }
        if (cur.kind !== "clear" && prev.kind === "clear") {
            if (m >= 3 && m <= 5) counts.spring += 1;
            else if (m >= 6 && m <= 8) {
                counts.summer += 1;
                assert.equal(cur.intensity, "heavy");
            } else if (m >= 9 && m <= 11) counts.autumn += 1;
            else counts.winter += 1;
        }
    }
    const perMonth = (n) => n / (years * 3);
    assert.ok(perMonth(counts.spring) >= 0.6 && perMonth(counts.spring) <= 1.6, `spring=${perMonth(counts.spring)}`);
    assert.ok(perMonth(counts.summer) >= 1.7 && perMonth(counts.summer) <= 3.0, `summer=${perMonth(counts.summer)}`);
    assert.ok(perMonth(counts.autumn) >= 0.6 && perMonth(counts.autumn) <= 1.6, `autumn=${perMonth(counts.autumn)}`);
    assert.ok(perMonth(counts.winter) >= 0.6 && perMonth(counts.winter) <= 1.8, `winter=${perMonth(counts.winter)}`);
});

test("different cities can have different weather on the same day", () => {
    let diffCount = 0;
    for (let day = 60; day <= 300; day += 1) {
        if (cityWeatherFor("seoul", day).kind !== cityWeatherFor("busan", day).kind) {
            diffCount += 1;
        }
    }
    assert.ok(diffCount >= 30, `expected Seoul and Busan to differ often, got ${diffCount}`);
});

test("month and year boundaries preserve valid weather and winter never rains", () => {
    // Nov 30 (334) -> Dec 1 (335), Dec 31 (365) -> Jan 1 (366), Feb 28 (59) -> Mar 1 (60)
    for (const day of [59, 60, 334, 335, 365, 366, 730, 731]) {
        for (const city of CITIES) {
            const w = cityWeatherFor(city, day);
            const m = monthFromElapsedDays(day);
            assert.ok(["clear", "rain", "snow"].includes(w.kind));
            if (m === 12 || m === 1 || m === 2) assert.notEqual(w.kind, "rain");
        }
    }
});

test("resolveAmbientKey switches to city-rain on rainy non-winter days and keeps winter-wind in winter", () => {
    let rainyDay = 0;
    let clearDay = 0;
    for (let day = 160; day <= 230; day += 1) {
        const w = cityWeatherFor("seoul", day);
        if (!rainyDay && w.kind === "rain") rainyDay = day;
        if (!clearDay && w.kind === "clear") clearDay = day;
    }
    assert.ok(rainyDay > 0 && clearDay > 0);
    assert.equal(resolveAmbientKey("city", monthFromElapsedDays(rainyDay), { city: "seoul", elapsedDays: rainyDay }), "city-rain");
    assert.equal(resolveAmbientKey("city", monthFromElapsedDays(clearDay), { city: "seoul", elapsedDays: clearDay }), "city-evening");
    // 겨울에는 함박눈 날에도 겨울 바람 유지
    assert.equal(resolveAmbientKey("city", 1, { city: "seoul", elapsedDays: 10 }), "winter-wind");
    assert.equal(resolveAmbientKey("company", monthFromElapsedDays(rainyDay), { city: "seoul", elapsedDays: rainyDay }), "office-quiet");
    assert.equal(resolveAmbientKey("stocks", monthFromElapsedDays(rainyDay), { city: "seoul", elapsedDays: rainyDay }), null);
});
