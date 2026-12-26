/*
 * 이벤트 창이나 전체 화면 장면이 열려 있을 때 배경 연출이 뒤에서 지나가지 않도록
 * 창이 모두 닫힐 때까지 기다리는 작은 판정·대기 도구.
 */

const PENDING_TITLE_PREFIX = "buildingStory.pendingTitle.";

/** 지금 연출을 보류해야 하는지(차단 창이 열려 있거나 화면을 떠나는 중인지) 판단한다. */
export function shouldDeferEffect({ blocked = false, aborted = false } = {}) {
    return Boolean(blocked || aborted);
}

/**
 * 차단 창이 모두 닫힐 때까지 기다린다.
 * - 처음부터 열려 있는 창이 없으면 지연 없이 즉시 true를 돌려준다.
 * - 기다리는 도중 화면 이동 등으로 중단되면 false를 돌려준다.
 * - 창 두 개가 이어서 열리는 틈새를 피하기 위해 닫힌 뒤 settleMs만큼 한 번 더 확인한다.
 */
export function waitForUnblocked({
    isBlocked = () => false,
    isAborted = () => false,
    pollMs = 120,
    settleMs = 120
} = {}) {
    if (isAborted()) return Promise.resolve(false);
    if (!isBlocked()) return Promise.resolve(true);

    return new Promise((resolve) => {
        let settling = false;
        const check = () => {
            if (isAborted()) return resolve(false);
            if (isBlocked()) {
                settling = false;
                globalThis.setTimeout(check, pollMs);
                return;
            }
            if (!settling && settleMs > 0) {
                settling = true;
                globalThis.setTimeout(check, settleMs);
                return;
            }
            resolve(true);
        };
        globalThis.setTimeout(check, pollMs);
    });
}

/**
 * 칭호 배너 문구를 차단 창이 떠 있는 동안 보관했다가 창이 닫힌 뒤 한 번만 꺼낸다.
 * 리로드로 창이 닫혀 서버 flash 문구가 사라져도 다음 화면에서 이어서 보여 준다.
 */
export function takePendingTitlePromotion(storage, playerKey, currentText, blocked) {
    const key = `${PENDING_TITLE_PREFIX}${playerKey || "default"}`;
    const trimmed = typeof currentText === "string" ? currentText.trim() : "";
    if (blocked) {
        if (trimmed && storage) {
            try { storage.setItem(key, trimmed); } catch {}
        }
        return null;
    }
    let stored = "";
    if (storage) {
        try {
            stored = storage.getItem(key) || "";
            if (stored) storage.removeItem(key);
        } catch {}
    }
    return trimmed || stored || null;
}
