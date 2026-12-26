import { isSceneEnabled, reducedMotion, sceneMoney } from "./scene-kit.js?v=1";

/*
 * 사치품 전시장.
 *
 * 산 물건은 서버가 그려 준다. 여기서는 방금 산 물건 하나만 조명이 켜지며 나타나게 한다.
 * 구매하면 화면을 새로 받으므로 누를 때 무엇을 샀는지 맡겨 두고, 새 화면에 그 물건이 있을 때만 보여 준다.
 * 이벤트 창이 가리고 있으면 맡겨 둔 채로 두어, 창을 닫고 다시 받은 화면에서 보여 준다.
 */
const STORE_KEY = "buildingStory.luxuryBought";
const SHOW_MS = 3700;

/** 조명이 비출 자리를 물건 그림의 자리에서 구한다. */
export function spotFor({ left, top, width, height }) {
    return {
        x: left + width / 2,
        y: top + height * 0.45,
        rx: Math.max(width * 0.62, 9),
        ry: Math.max(height * 0.62, 18)
    };
}

function takeBought() {
    try {
        const key = window.sessionStorage.getItem(STORE_KEY);
        window.sessionStorage.removeItem(STORE_KEY);
        return key;
    } catch {
        return null;
    }
}

export function setupLuxuryScene({ covered = false } = {}) {
    const scene = document.querySelector("[data-luxury-scene]");
    if (!scene) return;
    document.querySelectorAll("[data-luxury-buy]").forEach((form) => {
        form.addEventListener("submit", (event) => {
            // 구매 확인창을 띄우는 첫 제출은 아직 산 것이 아니다.
            if (event.defaultPrevented) return;
            try {
                window.sessionStorage.setItem(STORE_KEY, form.dataset.luxuryBuy);
            } catch {}
        });
    });
    if (covered) return;
    const bought = takeBought();
    const item = bought && scene.querySelector(`.luxury-item[data-key="${CSS.escape(bought)}"]`);
    if (item) void showArrival(scene, item).catch(() => {});
}

async function showArrival(scene, item) {
    const stage = scene.querySelector(".luxury-stage");
    const scroller = scene.querySelector(".luxury-scroll");
    scroller.scrollLeft = item.offsetLeft + item.offsetWidth / 2 - scroller.clientWidth / 2;
    if (!isSceneEnabled() || reducedMotion()) return;

    item.loading = "eager";
    const room = scene.querySelector(".luxury-room");
    room.loading = "eager";
    await Promise.all([item.decode(), room.decode()]);
    if (!scene.offsetWidth) return;
    const view = scene.getBoundingClientRect();
    if (view.top < 0 || view.bottom > window.innerHeight) scene.scrollIntoView({ block: "center" });

    const percent = (value, whole) => (value / whole) * 100;
    const spot = spotFor({
        left: percent(item.offsetLeft, stage.offsetWidth),
        top: percent(item.offsetTop, stage.offsetHeight),
        width: percent(item.offsetWidth, stage.offsetWidth),
        height: percent(item.offsetHeight, stage.offsetHeight)
    });
    const dark = document.createElement("i");
    dark.className = "luxury-dark";
    Object.entries(spot).forEach(([name, value]) => dark.style.setProperty(`--${name}`, `${value}%`));
    const plate = document.createElement("p");
    plate.className = "luxury-plate";
    plate.setAttribute("role", "status");
    [["small", "새로 들어온 사치품"], ["b", item.alt], ["span", sceneMoney(Number(item.dataset.price))]].forEach(([tag, text]) => {
        const part = document.createElement(tag);
        part.textContent = text;
        plate.append(part);
    });
    item.classList.add("is-new");
    stage.append(dark);
    scene.append(plate);
    window.setTimeout(() => {
        dark.remove();
        plate.remove();
        item.classList.remove("is-new");
    }, SHOW_MS);
}
