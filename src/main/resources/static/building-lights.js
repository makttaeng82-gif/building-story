const STORAGE_KEY = "buildingStory.vacantBuildings";

/** 지난번에 본 뒤로 입주·퇴거가 바뀐 건물은 불이 켜지거나 꺼지는 모습을 한 번 보여 준다. */
export async function showOccupancyChanges({ ready, isBlocked, waitReady } = {}) {
    const slots = [...document.querySelectorAll(".building-slot.owned")];
    if (!slots.length) return;
    let seen = {};
    try { seen = JSON.parse(window.sessionStorage.getItem(STORAGE_KEY)) || {}; } catch {}
    const still = window.matchMedia("(prefers-reduced-motion: reduce)").matches;
    // 처음 본 건물은 창이 열려 있어도 바로 적어 둔다.
    const first = slots.filter((slot) => seen[slot.dataset.buildingId] === undefined);
    first.forEach((slot) => { seen[slot.dataset.buildingId] = slot.classList.contains("is-vacant"); });
    if (first.length) try { window.sessionStorage.setItem(STORAGE_KEY, JSON.stringify(seen)); } catch {}

    // 바뀔 건물은 기다리는 동안 예전 모습을 먼저 깔고 어두운 그림도 미리 불러 둔다.
    const prepared = [];
    if (!still) {
        slots.forEach((slot) => {
            const vacant = slot.classList.contains("is-vacant");
            const before = seen[slot.dataset.buildingId];
            if (before === undefined || before === vacant) return;
            const entry = prepareBeforeState(slot, vacant);
            if (entry) prepared.push(entry);
        });
    }

    const restoreAll = () => {
        prepared.forEach(({ dark, created }) => {
            if (created) dark.remove();
            else dark.style.opacity = "";
        });
    };

    if (ready) await ready;
    if (typeof isBlocked === "function" && isBlocked()) {
        if (typeof waitReady !== "function") {
            restoreAll();
            return;
        }
        const ok = await waitReady();
        if (!ok || isBlocked()) {
            restoreAll();
            return;
        }
    }
    const activeSlots = slots.filter((slot) => slot.isConnected);
    if (!activeSlots.length) return;

    let latestSeen = {};
    try { latestSeen = JSON.parse(window.sessionStorage.getItem(STORAGE_KEY)) || {}; } catch {}
    activeSlots.forEach((slot) => {
        latestSeen[slot.dataset.buildingId] = slot.classList.contains("is-vacant");
    });
    try { window.sessionStorage.setItem(STORAGE_KEY, JSON.stringify(latestSeen)); } catch {}

    prepared.forEach((entry) => {
        if (entry.slot.isConnected) void fadeLights(entry);
    });
}

function prepareBeforeState(slot, vacant) {
    let dark = slot.querySelector(".building-image-dark");
    let created = false;
    let decodePromise = Promise.resolve();
    if (!dark) {
        const base = slot.querySelector(".building-image");
        if (!base) return null;
        dark = new Image();
        dark.className = "building-image-dark";
        dark.alt = "";
        dark.src = slot.dataset.darkImage;
        decodePromise = dark.decode().catch(() => {});
        base.after(dark);
        created = true;
    }
    dark.style.opacity = vacant ? "0" : "1";
    return { slot, dark, vacant, created, decodePromise };
}

async function fadeLights({ dark, vacant, decodePromise }) {
    await decodePromise;
    if (!dark.isConnected) return;
    const [from, to] = vacant ? [0, 1] : [1, 0];
    dark.style.opacity = "";
    await dark.animate({ opacity: [from, to] }, { duration: 1600, delay: 350, easing: "ease-in-out", fill: "both" }).finished.catch(() => {});
    if (!vacant) dark.remove();
}
