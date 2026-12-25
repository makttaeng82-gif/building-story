/*
 * 도시 화면 상단 그림 위의 날씨(비 · 함박눈) 판정과 캔버스 연출을 담당한다.
 * - 날짜(elapsedDays)와 도시(city)만으로 결정되는 순수 함수(DB 열 없음, 새로고침 일관).
 * - 비: 흐린 청회색 하늘·지평선 물안개·습기에 번지는 창문 불빛·
 *       바람 결이 바뀌는 다층 빗줄기·크기가 다양한 유리창 물방울(반전 굴절 + 물길).
 * - 겨울: 평소 약한 눈, 가끔 4~6일 함박눈.
 * - 비가 오는 동안 봄 꽃잎·여름 빛망울·가을 낙엽은 서서히 쉬고, 맑아지면 다시 나온다.
 */

const MONTH_DAYS = [31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31];
const SLOT_DAYS = 10;

export function monthFromElapsedDays(elapsedDays) {
    const day = Math.max(1, Math.floor(Number(elapsedDays) || 1));
    let rem = (day - 1) % 365;
    for (let m = 0; m < 12; m += 1) {
        if (rem < MONTH_DAYS[m]) return m + 1;
        rem -= MONTH_DAYS[m];
    }
    return 12;
}

export function seasonForMonth(month) {
    const m = Number(month);
    if (m >= 3 && m <= 5) return "spring";
    if (m >= 6 && m <= 8) return "summer";
    if (m >= 9 && m <= 11) return "autumn";
    return "winter";
}

function hashUint(str, seed) {
    let h = (2166136261 ^ (seed | 0)) >>> 0;
    for (let i = 0; i < str.length; i += 1) {
        h ^= str.charCodeAt(i);
        h = Math.imul(h, 16777619) >>> 0;
    }
    h ^= h >>> 13;
    h = Math.imul(h, 1274126177) >>> 0;
    h ^= h >>> 16;
    return h >>> 0;
}

/**
 * 도시와 경과일만으로 그날의 날씨를 결정한다.
 * - 10일 슬롯 안에 4~6일 연속 구간을 배치하고 슬롯 양끝(0, 9)을 비워
 *   하루짜리 비나 10일 이상 이어지는 비를 원천 차단한다.
 * - 도시별 오프셋과 해시 시드가 달라 서울은 비, 부산은 맑음이 자연스럽게 나온다.
 */
export function cityWeatherFor(city, elapsedDays, monthOverride = null) {
    const key = String(city || "seoul").trim().toLowerCase() || "seoul";
    const day = Math.max(1, Math.floor(Number(elapsedDays) || 1));
    const currentMonth = (monthOverride != null && Number(monthOverride) >= 1 && Number(monthOverride) <= 12)
        ? Math.floor(Number(monthOverride))
        : monthFromElapsedDays(day);

    const cityOffset = hashUint(key, 7919) % SLOT_DAYS;
    const shifted = day - 1 + cityOffset;
    const slotIndex = Math.floor(shifted / SLOT_DAYS);
    const pos = shifted - slotIndex * SLOT_DAYS;

    const slotMidDay = Math.max(1, slotIndex * SLOT_DAYS + 5 - cityOffset);
    const slotSeason = seasonForMonth(monthFromElapsedDays(slotMidDay));
    const chance = slotSeason === "summer" ? 0.76 : (slotSeason === "winter" ? 0.38 : 0.34);

    const slotKey = `${key}:${slotIndex}`;
    const roll = (hashUint(slotKey, 104729) % 10000) / 10000;
    if (roll >= chance) {
        return { kind: "clear", intensity: "none", dayInEpisode: 0, episodeDays: 0 };
    }

    const episodeDays = 4 + (hashUint(slotKey, 224737) % 3); // 4, 5, 6일
    const maxStart = SLOT_DAYS - 1 - episodeDays; // pos 9는 항상 비워 인접 슬롯과 붙지 않게 한다
    const start = 1 + (hashUint(slotKey, 350377) % Math.max(1, maxStart));

    if (pos < start || pos >= start + episodeDays) {
        return { kind: "clear", intensity: "none", dayInEpisode: 0, episodeDays: 0 };
    }

    const currentSeason = seasonForMonth(currentMonth);
    if (currentSeason === "winter") {
        return { kind: "snow", intensity: "heavy", dayInEpisode: pos - start + 1, episodeDays };
    }
    return {
        kind: "rain",
        intensity: currentSeason === "summer" ? "heavy" : "normal",
        dayInEpisode: pos - start + 1,
        episodeDays
    };
}

function clamp(v, lo, hi) {
    return Math.max(lo, Math.min(hi, v));
}

function extractHeroImageUrl(hero) {
    if (!hero) return "";
    const bg = hero.style.backgroundImage || window.getComputedStyle(hero).backgroundImage || "";
    const match = bg.match(/url\(["']?([^"')]+)["']?\)/);
    return match ? match[1] : "";
}

/**
 * 도시 그림을 화면에 보이는 그대로 잘라 두 장으로 준비한다.
 * small은 물방울에 비칠 축소 그림, glow는 켜진 창문만 남긴 그림이다(흐린 하늘에 묻힌 불빛을 다시 살린다).
 * 하늘의 노을이 창문으로 잡히지 않게 창문 지도(assets/title/lights) 아래 절반의 도시 윤곽을 쓴다.
 */
function createCityPicture(hero, city) {
    const small = document.createElement("canvas");
    const glow = document.createElement("canvas");
    small.width = 240;
    let ready = false;
    let loadedUrl = "";
    let pictureUrl = "";
    let picture = null;
    let map = null;

    function crop(target, image, top = 0, imageHeight = image.naturalHeight) {
        target.height = Math.max(1, Math.round((target.width * hero.clientHeight) / hero.clientWidth));
        const ctx = target.getContext("2d", { willReadFrequently: true });
        // 배경의 center 46% / cover와 같은 자리를 그린다
        const ratio = picture.naturalWidth / picture.naturalHeight;
        const w = Math.max(target.width, target.height * ratio);
        const h = w / ratio;
        ctx.drawImage(image, 0, top, image.naturalWidth, imageHeight, (target.width - w) * 0.5, (target.height - h) * 0.46, w, h);
        return ctx;
    }

    function sample() {
        if (!picture || !hero.clientWidth || !hero.clientHeight) return;
        crop(small, picture);
        glow.width = Math.min(960, Math.round(hero.clientWidth));
        if (map) {
            const outline = crop(glow, map, map.naturalHeight / 2, map.naturalHeight / 2).getImageData(0, 0, glow.width, glow.height).data;
            const ctx = crop(glow, picture);
            const lit = ctx.getImageData(0, 0, glow.width, glow.height);
            for (let i = 0; i < lit.data.length; i += 4) {
                const [red, green, blue] = [lit.data[i], lit.data[i + 1], lit.data[i + 2]];
                const light = red * 0.3 + green * 0.59 + blue * 0.11;
                // 창문의 불빛은 노랗고, 유리벽에 비친 노을은 붉다
                const yellow = clamp((green - blue - 24) / 38, 0, 1) * clamp((56 - (red - green)) / 22, 0, 1);
                // 그림 아래쪽은 글자가 놓이므로 배경 그늘(city-hero-header::after)과 같은 정도로 줄인다
                const y = Math.floor(i / 4 / glow.width) / glow.height;
                // 넓게 빛나는 벽면이 조명처럼 튀지 않게 밝기를 눌러 준다
                const soft = Math.min(light, 118);
                lit.data[i] = soft * 1.32;
                lit.data[i + 1] = soft * 0.98;
                lit.data[i + 2] = soft * 0.56;
                lit.data[i + 3] = outline[i] * yellow * clamp((light - 84) / 70, 0, 1) * (1 - clamp((y - 0.2) / 0.5, 0, 1) * 0.72);
            }
            ctx.putImageData(lit, 0, 0);
        }
        ready = true;
    }

    function load(url, done) {
        const image = new Image();
        image.decoding = "async";
        image.onload = () => {
            done(image);
            sample();
        };
        image.src = url;
    }

    /** 창문이 켜지고 꺼지는 장면(city-lights.js)이 끝난 뒤에 새 그림으로 바꾼다. */
    function refresh() {
        const url = extractHeroImageUrl(hero);
        if (!url || url === loadedUrl || lightsPlaying()) return;
        loadedUrl = url;
        load(url, (image) => {
            if (url !== loadedUrl) return;
            picture = image;
            pictureUrl = url;
        });
    }

    function lightsPlaying() {
        return Boolean(hero.querySelector(".city-lights-canvas"));
    }

    /** 준비한 불빛이 지금 화면의 도시와 같은가 */
    function matchesHero() {
        return !lightsPlaying() && pictureUrl === extractHeroImageUrl(hero);
    }

    refresh();
    load(`/assets/title/lights/city-${city}.webp?v=2`, (image) => { map = image; });
    return { small, glow, isReady: () => ready, hasGlow: () => ready && Boolean(map), matchesHero, refresh, resize: sample };
}

const FLAKE = 48;

/** 가운데가 또렷하고 가장자리만 부드러운 눈송이. */
function flakeSprite() {
    const sprite = document.createElement("canvas");
    sprite.width = sprite.height = FLAKE;
    const ctx = sprite.getContext("2d");
    const half = FLAKE / 2;
    const fill = ctx.createRadialGradient(half, half, 0, half, half, half);
    fill.addColorStop(0, "rgba(255, 255, 255, 1)");
    fill.addColorStop(0.42, "rgba(248, 251, 255, .9)");
    fill.addColorStop(1, "rgba(236, 244, 255, 0)");
    ctx.fillStyle = fill;
    ctx.fillRect(0, 0, FLAKE, FLAKE);
    return sprite;
}

function makeRainStreak(layer, width, height, heavy, randomY) {
    // layer 0 = 아주 먼 가늘고 촘촘한 비, layer 1 = 중경, layer 2 = 드문 근경 굵은 비
    const lenBoost = heavy ? 1.32 : 1.0;
    const widthBoost = heavy ? 1.34 : 1.0;
    const speedBoost = heavy ? 1.22 : 1.0;
    if (layer === 0) {
        return {
            layer,
            x: Math.random() * (width + 100) - 50,
            y: randomY ? Math.random() * height : -20 - Math.random() * 70,
            len: (13 + Math.random() * 11) * lenBoost,
            vy: (6.2 + Math.random() * 3.4) * speedBoost,
            vxBase: -(0.95 + Math.random() * 0.55) * speedBoost,
            w: (0.5 + Math.random() * 0.28) * widthBoost,
            alpha: (0.11 + Math.random() * 0.10) * (heavy ? 1.18 : 1)
        };
    }
    if (layer === 1) {
        return {
            layer,
            x: Math.random() * (width + 120) - 60,
            y: randomY ? Math.random() * height : -35 - Math.random() * 90,
            len: (25 + Math.random() * 17) * lenBoost,
            vy: (11.8 + Math.random() * 5.2) * speedBoost,
            vxBase: -(1.95 + Math.random() * 0.95) * speedBoost,
            w: (0.8 + Math.random() * 0.4) * widthBoost,
            alpha: (0.18 + Math.random() * 0.12) * (heavy ? 1.18 : 1)
        };
    }
    return {
        layer,
        x: Math.random() * (width + 140) - 70,
        y: randomY ? Math.random() * height : -65 - Math.random() * 140,
        len: (46 + Math.random() * 26) * lenBoost,
        vy: (20.0 + Math.random() * 8.5) * speedBoost,
        vxBase: -(3.3 + Math.random() * 1.4) * speedBoost,
        w: (1.25 + Math.random() * 0.52) * widthBoost,
        alpha: (0.26 + Math.random() * 0.15) * (heavy ? 1.16 : 1)
    };
}

function makeGlassDrop(width, height, initial = false) {
    // 좌하단 도시 제목 영역을 피해 시인성을 지키면서 자연스럽게 배치
    let x = Math.random() * width;
    let y = Math.random() * height * 0.78;
    if (x < width * 0.36 && y > height * 0.42) {
        y *= 0.46;
    }
    const mobile = width < 520;
    const tierRoll = Math.random();
    let maxR;
    let isRunner = false;
    if (tierRoll < 0.42) {
        // 작은 맺힘 방울
        maxR = (mobile ? 1.4 : 1.7) + Math.random() * (mobile ? 0.9 : 1.1);
    } else if (tierRoll < 0.78) {
        // 중간 방울
        maxR = (mobile ? 2.5 : 3.0) + Math.random() * (mobile ? 1.3 : 1.6);
        isRunner = Math.random() < 0.25;
    } else {
        // 흘러내리는 큰 방울 (소수)
        maxR = (mobile ? 4.2 : 5.0) + Math.random() * (mobile ? 1.6 : 2.2);
        isRunner = true;
    }
    return {
        x,
        y,
        r: initial ? maxR * (0.6 + Math.random() * 0.4) : 0.9 + Math.random() * 0.7,
        maxR,
        growRate: 0.35 + Math.random() * 0.45,
        clingTime: initial ? Math.random() * 1.6 : 1.1 + Math.random() * 2.6,
        vy: 0,
        isRunner,
        phase: Math.random() * Math.PI * 2,
        life: initial ? Math.random() * 3.5 : 0,
        maxLife: isRunner ? 10 + Math.random() * 5 : 6 + Math.random() * 5,
        trail: []
    };
}

function makeHeavySnowflake(width, height, randomY) {
    // 대부분은 멀리서 내리는 작은 눈, 가까운 큰 눈송이는 드물다
    const near = Math.random() ** 2.6;
    return {
        x: Math.random() * (width + 60) - 30,
        y: randomY ? Math.random() * height : -10 - Math.random() * 30,
        size: 2.6 + near * 8.4,
        vy: 0.55 + near * 1.35 + Math.random() * 0.25,
        vx: 0.2 + near * 0.5,
        phase: Math.random() * Math.PI * 2,
        sway: 0.25 + near * 0.6,
        alpha: 0.5 + Math.random() * 0.4
    };
}

/**
 * 도시 히어로 캔버스에 비/함박눈 효과를 얹는 렌더러를 생성한다.
 * city-atmosphere.js의 계절 파티클 루프 안에서 함께 호출된다.
 */
export function createCityWeatherRenderer(canvas, hero) {
    const city = hero?.dataset?.city || "seoul";
    const picture = createCityPicture(hero, city);
    const flake = flakeSprite();

    let width = Math.max(1, Math.floor(canvas.getBoundingClientRect().width || 800));
    let height = Math.max(1, Math.floor(canvas.getBoundingClientRect().height || 320));
    let elapsedDays = Number(document.body?.dataset?.elapsedDays || 1);
    let month = Number(canvas.dataset.gameMonth || document.body?.dataset?.gameMonth || 1);
    let weather = cityWeatherFor(city, elapsedDays, month);

    const storageKey = `buildingStory.cityWeather.${city}`;
    let rainMix = weather.kind === "rain" ? 1 : 0;
    let heavySnowMix = weather.kind === "snow" && weather.intensity === "heavy" ? 1 : 0;
    let glowMix = 1;
    let streaks = [];
    let glassDrops = [];
    let heavyFlakes = [];

    function targetCounts() {
        const mobile = width < 520;
        const heavy = weather.intensity === "heavy";
        const scale = (mobile ? 0.55 : 1.0) * (heavy ? 1.42 : 1.0);
        return {
            far: Math.round(150 * scale),
            mid: Math.round(78 * scale),
            near: Math.round(13 * scale),
            glass: mobile ? 8 : 12,
            heavySnow: mobile ? 90 : 190
        };
    }

    function initPools() {
        const c = targetCounts();
        const heavy = weather.intensity === "heavy";
        streaks = [
            ...Array.from({ length: c.far }, () => makeRainStreak(0, width, height, heavy, true)),
            ...Array.from({ length: c.mid }, () => makeRainStreak(1, width, height, heavy, true)),
            ...Array.from({ length: c.near }, () => makeRainStreak(2, width, height, heavy, true))
        ];
        glassDrops = Array.from({ length: c.glass }, () => makeGlassDrop(width, height, true));
        heavyFlakes = Array.from({ length: c.heavySnow }, () => makeHeavySnowflake(width, height, true));
    }

    // 날짜가 넘어가 새로고침돼도 같은 도시의 비·함박눈이 처음부터 끊기지 않게 이어 받는다.
    let restored = false;
    try {
        const raw = window.sessionStorage.getItem(storageKey);
        if (raw) {
            const parsed = JSON.parse(raw);
            if (parsed && parsed.city === city && (Date.now() - parsed.ts) < 15000) {
                rainMix = clamp(Number(parsed.rainMix) || 0, 0, 1);
                heavySnowMix = clamp(Number(parsed.heavySnowMix) || 0, 0, 1);
                if (Array.isArray(parsed.streaks) && parsed.streaks.length > 0 && parsed.streaks[0].vxBase != null) {
                    const dtFrames = Math.min(24, Math.max(0, (Date.now() - parsed.ts) / 16.67));
                    streaks = parsed.streaks.map((s) => ({
                        ...s,
                        x: s.x + s.vxBase * dtFrames,
                        y: s.y + s.vy * dtFrames
                    }));
                }
                if (Array.isArray(parsed.glassDrops) && parsed.glassDrops.length > 0) {
                    glassDrops = parsed.glassDrops;
                }
                if (Array.isArray(parsed.heavyFlakes) && parsed.heavyFlakes[0]?.size) {
                    heavyFlakes = parsed.heavyFlakes;
                }
                restored = streaks.length > 0 && heavyFlakes.length > 0;
            }
        }
    } catch {}
    if (!restored) {
        initPools();
    }

    function saveState() {
        try {
            window.sessionStorage.setItem(storageKey, JSON.stringify({
                ts: Date.now(),
                city,
                rainMix,
                heavySnowMix,
                streaks,
                glassDrops,
                heavyFlakes
            }));
        } catch {}
    }

    window.addEventListener("pagehide", saveState);
    window.addEventListener("beforeunload", saveState);

    function refreshWeatherFromDom() {
        elapsedDays = Number(document.body?.dataset?.elapsedDays || elapsedDays);
        month = Number(document.body?.dataset?.gameMonth || canvas.dataset.gameMonth || month);
        weather = cityWeatherFor(city, elapsedDays, month);
    }

    window.addEventListener("buildingStory:dayAdvanced", refreshWeatherFromDom);

    function resize(nextW, nextH) {
        width = Math.max(1, nextW);
        height = Math.max(1, nextH);
        picture.resize();
        const c = targetCounts();
        const wantStreaks = c.far + c.mid + c.near;
        if (Math.abs(streaks.length - wantStreaks) > 16) {
            initPools();
        }
    }

    /** 구름 낀 하늘과 먼 풍경의 안개. 노을은 가리고 켜진 창문은 습기에 번지며 도드라진다. */
    function drawOvercast(ctx, mix, { sky, mist, depth }) {
        const cloud = ctx.createLinearGradient(0, 0, 0, height * 0.75);
        cloud.addColorStop(0, `rgba(${sky}, ${0.86 * depth * mix})`);
        cloud.addColorStop(0.28, `rgba(${sky}, ${0.7 * depth * mix})`);
        cloud.addColorStop(0.6, `rgba(${sky}, ${0.32 * depth * mix})`);
        cloud.addColorStop(1, `rgba(${sky}, 0)`);
        ctx.fillStyle = cloud;
        ctx.fillRect(0, 0, width, height * 0.75);

        const haze = ctx.createLinearGradient(0, height * 0.14, 0, height * 0.66);
        haze.addColorStop(0, `rgba(${mist}, 0)`);
        haze.addColorStop(0.45, `rgba(${mist}, ${0.26 * depth * mix})`);
        haze.addColorStop(0.72, `rgba(${mist}, ${0.16 * depth * mix})`);
        haze.addColorStop(1, `rgba(${mist}, 0)`);
        ctx.fillStyle = haze;
        ctx.fillRect(0, height * 0.14, width, height * 0.52);

        if (!picture.hasGlow() || glowMix <= 0) return;
        ctx.save();
        ctx.globalCompositeOperation = "lighter";
        ctx.globalAlpha = 0.62 * mix * glowMix;
        ctx.drawImage(picture.glow, 0, 0, width, height);
        // 작은 그림을 크게 늘려 한 번 더 겹치면 불빛이 번져 보인다
        for (const spread of [3, 8]) {
            for (const [dx, dy] of [[-1, 0], [1, 0], [0, -1], [0, 1]]) {
                ctx.globalAlpha = (spread === 3 ? 0.12 : 0.08) * mix * glowMix;
                ctx.drawImage(picture.glow, dx * spread, dy * spread, width, height);
            }
        }
        ctx.restore();
    }

    function drawRainStreaks(ctx, mix, dtScale, tSec) {
        const heavy = weather.intensity === "heavy";
        const activeCount = Math.floor(streaks.length * Math.min(1, 0.2 + 0.8 * mix));
        // 바람 결이 서서히 바뀌어 빗줄기 기울기가 자연스럽게 흔들린다
        const wind = 1.0 + 0.30 * Math.sin(tSec * 0.42) + 0.15 * Math.sin(tSec * 1.13);

        ctx.save();
        ctx.lineCap = "round";
        for (let i = 0; i < activeCount; i += 1) {
            const s = streaks[i];
            const vx = s.vxBase * wind;
            s.x += vx * dtScale;
            s.y += s.vy * dtScale;
            if (s.y - s.len > height + 16 || s.x < -80 || s.x > width + 80) {
                streaks[i] = makeRainStreak(s.layer, width, height, heavy, false);
                continue;
            }
            const dx = (vx / s.vy) * s.len;
            const x0 = s.x - dx;
            const y0 = s.y - s.len;
            const a = s.alpha * mix;

            if (s.layer >= 1) {
                // 양 끝이 사라지는 부드러운 하늘빛 빗줄기 (순백 바늘 느낌 제거)
                const grad = ctx.createLinearGradient(x0, y0, s.x, s.y);
                const rgb = s.layer === 2 ? "184, 206, 232" : "164, 188, 216";
                grad.addColorStop(0, `rgba(${rgb}, 0)`);
                grad.addColorStop(0.55, `rgba(${rgb}, ${a})`);
                grad.addColorStop(0.85, `rgba(${rgb}, ${a * 0.82})`);
                grad.addColorStop(1, `rgba(${rgb}, 0)`);
                ctx.strokeStyle = grad;
            } else {
                ctx.strokeStyle = `rgba(150, 174, 204, ${a})`;
            }
            ctx.lineWidth = s.w;
            ctx.beginPath();
            ctx.moveTo(x0, y0);
            ctx.lineTo(s.x, s.y);
            ctx.stroke();
        }
        ctx.restore();
    }

    function drawGlassDroplets(ctx, mix, dtSec, tSec) {
        if (mix < 0.05) return;
        const refReady = picture.isReady();
        const refCanvas = picture.small;

        for (let i = 0; i < glassDrops.length; i += 1) {
            const d = glassDrops[i];
            d.life += dtSec;

            // 성장 -> 정지 -> 흘러내림
            if (d.r < d.maxR) {
                d.r = Math.min(d.maxR, d.r + d.growRate * dtSec);
            } else if (d.clingTime > 0) {
                d.clingTime -= dtSec;
            } else if (d.isRunner) {
                const accel = 15 + Math.max(0, d.maxR - 3) * 8;
                d.vy = Math.min(58, d.vy + accel * dtSec);
                d.y += d.vy * dtSec;
                d.x += Math.sin(tSec * 2.1 + d.phase + d.y * 0.035) * 6.5 * dtSec;
                if (d.trail.length === 0 || Math.hypot(d.x - d.trail[d.trail.length - 1].x, d.y - d.trail[d.trail.length - 1].y) > 4.2) {
                    d.trail.push({ x: d.x, y: d.y, r: Math.max(0.8, d.r * 0.22), age: 0 });
                    if (d.trail.length > 22) d.trail.shift();
                }
            }

            // 지나간 자국이 잠깐(약 3.2초) 남았다가 사라진다
            for (let j = d.trail.length - 1; j >= 0; j -= 1) {
                d.trail[j].age += dtSec;
                if (d.trail[j].age > 3.2) d.trail.splice(j, 1);
            }

            const fadeIn = clamp(d.life / 0.85, 0, 1);
            const fadeOut = clamp((d.maxLife - d.life) / 1.3, 0, 1);
            const dropAlpha = fadeIn * fadeOut * mix * 0.78;

            if (d.life >= d.maxLife || d.y > height + 18) {
                glassDrops[i] = makeGlassDrop(width, height, false);
                continue;
            }
            if (dropAlpha <= 0.02) continue;

            // 흘러내린 연속 물길(어두운 줄이 되지 않게 screen 블렌드로 주변보다 살짝 밝게만 표시)
            if (d.trail.length >= 2) {
                ctx.save();
                ctx.globalCompositeOperation = "screen";
                ctx.lineCap = "round";
                for (let j = 1; j < d.trail.length; j += 1) {
                    const prev = d.trail[j - 1];
                    const cur = d.trail[j];
                    const ta = (1 - cur.age / 3.2) * 0.20 * dropAlpha;
                    if (ta <= 0.01) continue;
                    ctx.strokeStyle = `rgba(196, 218, 242, ${ta})`;
                    ctx.lineWidth = Math.max(0.65, cur.r * 0.9);
                    ctx.beginPath();
                    ctx.moveTo(prev.x, prev.y);
                    ctx.lineTo(cur.x, cur.y);
                    ctx.stroke();
                }
                ctx.restore();
            }

            const moving = d.vy > 6;
            const rx = d.r * (moving ? 0.82 : 1.0);
            const ry = d.r * (moving ? 1.32 : 1.06);

            ctx.save();
            ctx.globalAlpha = dropAlpha;

            // 물방울 모양 클립 (흘러내릴 때는 아래가 둥글고 위가 좁은 물방울형)
            ctx.beginPath();
            if (moving) {
                ctx.moveTo(d.x, d.y - ry);
                ctx.bezierCurveTo(d.x + rx * 0.85, d.y - ry * 0.25, d.x + rx * 1.05, d.y + ry * 0.55, d.x, d.y + ry);
                ctx.bezierCurveTo(d.x - rx * 1.05, d.y + ry * 0.55, d.x - rx * 0.85, d.y - ry * 0.25, d.x, d.y - ry);
            } else {
                ctx.ellipse(d.x, d.y, rx, ry, 0, 0, Math.PI * 2);
            }
            ctx.clip();

            // 물방울 안에 도시 그림을 뒤집어(볼록렌즈 굴절) 비춘다
            if (refReady && d.r >= 2.1) {
                const u = clamp(d.x / width, 0.06, 0.94);
                const v = clamp(d.y / height, 0.06, 0.94);
                const sampleW = 36;
                const sampleH = Math.min(26, refCanvas.height);
                const sx = clamp(u * refCanvas.width - sampleW * 0.5, 0, refCanvas.width - sampleW);
                const sy = clamp(v * refCanvas.height - sampleH * 0.5, 0, refCanvas.height - sampleH);
                ctx.save();
                ctx.translate(d.x, d.y);
                ctx.scale(1, -1);
                ctx.drawImage(refCanvas, sx, sy, sampleW, sampleH, -rx * 1.12, -ry * 1.12, rx * 2.24, ry * 2.24);
                ctx.restore();
            } else {
                ctx.fillStyle = "rgba(110, 136, 168, 0.34)";
                ctx.fillRect(d.x - rx, d.y - ry, rx * 2, ry * 2);
            }

            // 상단 약한 굴절 음영 + 하단 미세 도시 불빛 반사 (검은 줄·구슬 느낌 억제)
            const shade = ctx.createLinearGradient(d.x, d.y - ry, d.x, d.y + ry);
            shade.addColorStop(0, "rgba(16, 28, 46, 0.16)");
            shade.addColorStop(0.55, "rgba(16, 28, 46, 0.02)");
            shade.addColorStop(1, "rgba(232, 212, 178, 0.22)");
            ctx.fillStyle = shade;
            ctx.fillRect(d.x - rx, d.y - ry, rx * 2, ry * 2);

            // 상단 왼쪽 아주 작은 반사점
            if (d.r >= 2.2) {
                ctx.fillStyle = "rgba(235, 244, 255, 0.48)";
                ctx.beginPath();
                ctx.ellipse(d.x - rx * 0.28, d.y - ry * 0.28, Math.max(0.55, rx * 0.14), Math.max(0.45, ry * 0.11), -0.45, 0, Math.PI * 2);
                ctx.fill();
            }

            ctx.restore();
        }
    }

    function drawHeavySnow(ctx, mix, dtScale, tSec) {
        const active = Math.floor(heavyFlakes.length * mix);
        for (let i = 0; i < active; i += 1) {
            const p = heavyFlakes[i];
            p.y += p.vy * dtScale;
            p.x += (p.vx + Math.sin(tSec * 1.25 + p.phase) * p.sway) * dtScale;
            if (p.y > height + 18 || p.x > width + 24 || p.x < -24) {
                heavyFlakes[i] = makeHeavySnowflake(width, height, false);
                continue;
            }
            ctx.globalAlpha = p.alpha * mix;
            ctx.drawImage(flake, p.x - p.size / 2, p.y - p.size / 2, p.size, p.size);
        }
        ctx.globalAlpha = 1;
    }

    let lastTimeMs = 0;

    return {
        resize,
        /**
         * 현재 프레임의 날씨를 그리고, 기본 계절 파티클(꽃잎·빛망울·낙엽·약한 눈)에 곱할
         * 투명도 배율(0~1)을 반환한다.
         */
        step(ctx, timeMs) {
            const dtSec = lastTimeMs ? clamp((timeMs - lastTimeMs) / 1000, 0.004, 0.08) : 0.0167;
            lastTimeMs = timeMs;
            const dtScale = dtSec * 60;
            const tSec = timeMs * 0.001;

            const wantRain = weather.kind === "rain" ? 1 : 0;
            const wantHeavySnow = weather.kind === "snow" && weather.intensity === "heavy" ? 1 : 0;
            const fadeSpeed = 0.42; // 약 2.4초에 걸쳐 서서히 내리고 서서히 갠다

            if (rainMix < wantRain) rainMix = Math.min(wantRain, rainMix + fadeSpeed * dtSec);
            else if (rainMix > wantRain) rainMix = Math.max(wantRain, rainMix - fadeSpeed * dtSec);

            if (heavySnowMix < wantHeavySnow) heavySnowMix = Math.min(wantHeavySnow, heavySnowMix + fadeSpeed * dtSec);
            else if (heavySnowMix > wantHeavySnow) heavySnowMix = Math.max(wantHeavySnow, heavySnowMix - fadeSpeed * dtSec);

            picture.refresh();
            glowMix = clamp(glowMix + (picture.matchesHero() ? 2 : -4) * dtSec, 0, 1);

            if (rainMix > 0.01) {
                drawOvercast(ctx, rainMix, { sky: "32, 46, 65", mist: "118, 138, 162", depth: weather.intensity === "heavy" ? 1 : 0.92 });
                drawRainStreaks(ctx, rainMix, dtScale, tSec);
                drawGlassDroplets(ctx, rainMix, dtSec, tSec);
            }
            if (heavySnowMix > 0.01) {
                drawOvercast(ctx, heavySnowMix, { sky: "66, 78, 100", mist: "176, 190, 212", depth: 0.95 });
                drawHeavySnow(ctx, heavySnowMix, dtScale, tSec);
            }

            // 비가 오면 꽃잎·빛망울·낙엽은 쉰다. 함박눈 때는 약한 기본 눈도 겹치지 않게 줄인다.
            return clamp(1 - Math.max(rainMix, heavySnowMix * 0.7), 0, 1);
        }
    };
}
