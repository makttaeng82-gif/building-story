const STORAGE_KEY = "buildingStory.vacantBuildings";

/** 지난번에 본 뒤로 입주·퇴거가 바뀐 건물은 불이 켜지거나 꺼지는 모습을 한 번 보여 준다. */
export async function showOccupancyChanges({ ready, isBlocked, waitReady } = {}) {
    const slots = [...document.querySelectorAll(".building-slot.owned")];
    if (!slots.length) return;
    if (ready) await ready;
    if (typeof isBlocked === "function" && isBlocked()) {
        if (typeof waitReady !== "function") return;
        const ok = await waitReady();
        if (!ok || isBlocked()) return;
    }
    const activeSlots = slots.filter((slot) => slot.isConnected);
    if (!activeSlots.length) return;
    let seen = {};
    try { seen = JSON.parse(window.sessionStorage.getItem(STORAGE_KEY)) || {}; } catch {}
    const still = window.matchMedia("(prefers-reduced-motion: reduce)").matches;
    activeSlots.forEach((slot) => {
        const vacant = slot.classList.contains("is-vacant");
        const before = seen[slot.dataset.buildingId];
        seen[slot.dataset.buildingId] = vacant;
        if (!still && before !== undefined && before !== vacant) fadeLights(slot, vacant);
    });
    try { window.sessionStorage.setItem(STORAGE_KEY, JSON.stringify(seen)); } catch {}
}

async function fadeLights(slot, vacant) {
    let dark = slot.querySelector(".building-image-dark");
    if (!dark) {
        dark = new Image();
        dark.className = "building-image-dark";
        dark.alt = "";
        dark.src = slot.dataset.darkImage;
        await dark.decode().catch(() => {});
        slot.querySelector(".building-image").after(dark);
    }
    const [from, to] = vacant ? [0, 1] : [1, 0];
    await dark.animate({ opacity: [from, to] }, { duration: 1600, delay: 350, easing: "ease-in-out", fill: "both" }).finished;
    if (!vacant) dark.remove();
}
