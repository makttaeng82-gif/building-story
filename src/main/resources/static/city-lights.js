import { createBuildingLights, loadImage } from "./deal-lights.js?v=4";
import { easeInOut, mix, reducedMotion, span } from "./scene-kit.js?v=1";

/*
 * 입주한 건물 수만큼 밝아지는 도시 그림.
 *
 * 멈춘 모습은 서버가 고른 그림(assets/title/evening)이다. 지난번에 본 뒤로 입주가 늘거나 줄었을 때만
 * 창문이 하나씩 켜지거나 꺼지는 모습을 한 번 보여 준다.
 */
const STORAGE_KEY = "buildingStory.cityLights";
// scripts/building-lights.py의 EVENINGS와 같아야 한다. 마지막은 원본 사진이다.
const LEVELS = [0.05, 0.155, 0.26, 0.365, 0.47, 0.575, 0.68, 0.785, 1.25];
const START = 0.35;
const END = 2.75;

export function cityPicture(city, stage) {
    return stage >= 8 ? `/assets/title/city-${city}.jpg` : `/assets/title/evening/city-${city}-${stage}.webp`;
}

/** ready는 건물 매매처럼 앞을 가리는 장면이 끝나면 풀리는 약속이다. */
export async function showCityLights(ready, { isBlocked, waitReady } = {}) {
    const hero = document.querySelector("[data-city-lights]");
    if (!hero) return;
    const { city } = hero.dataset;
    const stage = Number(hero.dataset.cityLights);
    let seen = {};
    try { seen = JSON.parse(window.sessionStorage.getItem(STORAGE_KEY)) || {}; } catch {}
    const before = seen[city];
    // 처음 본 도시는 창이 열려 있어도 바로 적어 둔다.
    if (!(before in LEVELS)) {
        try { window.sessionStorage.setItem(STORAGE_KEY, JSON.stringify({ ...seen, [city]: stage })); } catch {}
    }
    const shouldAnimate = (before in LEVELS) && before !== stage && !reducedMotion();

    const now = hero.style.backgroundImage;
    let picturesPromise = null;
    if (shouldAnimate) {
        // 기다리는 동안 예전 모습을 먼저 깔고 그림을 미리 불러와 창이 닫힐 때 되돌아가는 깜빡임을 막는다.
        hero.style.backgroundImage = `url("${cityPicture(city, before)}")`;
        picturesPromise = Promise.all([
            loadImage(cityPicture(city, 8)),
            loadImage(`/assets/title/lights/city-${city}.webp?v=2`),
            loadImage(cityPicture(city, stage))
        ]).catch((error) => {
            console.debug("[ignored]", error);
            return null;
        });
    }

    await ready;
    if (typeof isBlocked === "function" && isBlocked()) {
        if (typeof waitReady !== "function") {
            if (shouldAnimate) hero.style.backgroundImage = now;
            return;
        }
        const ok = await waitReady();
        if (!ok || isBlocked()) {
            if (shouldAnimate) hero.style.backgroundImage = now;
            return;
        }
    }
    if (!hero.isConnected) return;

    let latestSeen = {};
    try { latestSeen = JSON.parse(window.sessionStorage.getItem(STORAGE_KEY)) || {}; } catch {}
    try { window.sessionStorage.setItem(STORAGE_KEY, JSON.stringify({ ...latestSeen, [city]: stage })); } catch {}
    if (!shouldAnimate) return;

    const canvas = document.createElement("canvas");
    canvas.className = "city-lights-canvas";
    canvas.setAttribute("aria-hidden", "true");
    let lights = null;
    try {
        const pictures = await picturesPromise;
        if (pictures) lights = createBuildingLights(canvas, pictures[0], pictures[1]);
    } catch (error) { console.debug("[ignored]", error); }
    if (!lights || !hero.isConnected) {
        hero.style.backgroundImage = now;
        return;
    }

    const draw = (t) => {
        const ratio = Math.min(window.devicePixelRatio || 1, 2, 1920 / hero.clientWidth);
        const [w, h] = [Math.round(hero.clientWidth * ratio), Math.round(hero.clientHeight * ratio)];
        if (canvas.width !== w || canvas.height !== h) Object.assign(canvas, { width: w, height: h });
        // 그림(1344×756)을 center 46% / cover로 깐 배경과 같은 자리를 그린다.
        const aspect = w / h / (1344 / 756);
        const progress = easeInOut(span(t, START, END));
        lights.draw({
            lights: mix(LEVELS[before], LEVELS[stage], progress),
            rush: stage > before ? Math.min(1, (1 - progress) * 3) * Math.min(1, progress * 6) : 0,
            aspect: aspect * (1376 / 768), focus: 0, lift: -0.04 * (1 - Math.min(1, 1 / aspect)), shade: 0
        });
    };
    draw(0);
    hero.prepend(canvas);
    hero.style.backgroundImage = now;
    let start = null;
    const frame = async (time) => {
        if (!canvas.isConnected) return;
        start ??= time;
        const t = (time - start) / 1000;
        draw(Math.min(t, END));
        if (t < END) return void window.requestAnimationFrame(frame);
        await canvas.animate({ opacity: [1, 0] }, { duration: 300, fill: "forwards" }).finished.catch(() => {});
        canvas.remove();
        lights.dispose();
    };
    window.requestAnimationFrame(frame);
}
