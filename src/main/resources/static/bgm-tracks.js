/*
 * 건물주이야기 BGM 트랙 카탈로그 (추후 BGM 추가 시 이 배열에 1줄만 추가하면 자동 반영).
 */
export const BGM_CATALOG = [
    { id: "bgm-1", label: "산뜻한 라운지", duration: "1:59", url: "/assets/bgm/bgm-1.mp3" },
    { id: "bgm-2", label: "차분한 피아노", duration: "2:05", url: "/assets/bgm/bgm-2.mp3" },
    { id: "bgm-3", label: "셋은 하나 (우정 락)", duration: "2:31", url: "/assets/bgm/bgm-3.mp3" },
    { id: "bgm-4", label: "햄버거 도전 (펑크 랩)", duration: "2:01", url: "/assets/bgm/bgm-4.mp3" },
    { id: "bgm-5", label: "오케스트라 마림바", duration: "2:09", url: "/assets/bgm/bgm-5.mp3" },
    { id: "bgm-6", label: "일렉기타 그루브", duration: "1:36", url: "/assets/bgm/bgm-6.mp3" },
    { id: "bgm-7", label: "재즈 펑크 라운지", duration: "2:57", url: "/assets/bgm/bgm-7.mp3" },
    { id: "bgm-8", label: "어쿠스틱 발라드", duration: "2:02", url: "/assets/bgm/bgm-8.mp3" },
    { id: "bgm-9", label: "시티 신스 팝", duration: "2:05", url: "/assets/bgm/bgm-9.mp3" },
    { id: "bgm-10", label: "산뜻한 어쿠스틱", duration: "2:05", url: "/assets/bgm/bgm-10.mp3" }
];

export const PREF_BGM = "buildingStory.pref.bgm";
export const PREF_BGM_VOL = "buildingStory.pref.bgmVolume";
export const PREF_BGM_PLAYLIST = "buildingStory.pref.bgmPlaylist";
export const PREF_BGM_SHUFFLE = "buildingStory.pref.bgmShuffle";
const PREF_BGM_KNOWN_IDS = "buildingStory.pref.bgmKnownIds";

export function isBgmEnabled() {
    try {
        return window.localStorage.getItem(PREF_BGM) !== "off";
    } catch {
        return true;
    }
}

export function isBgmShuffle() {
    try {
        return window.localStorage.getItem(PREF_BGM_SHUFFLE) === "on";
    } catch {
        return false;
    }
}

export function setBgmShuffle(enabled) {
    try {
        window.localStorage.setItem(PREF_BGM_SHUFFLE, enabled ? "on" : "off");
    } catch {}
    return Boolean(enabled);
}

export function getBgmVolume() {
    try {
        const saved = window.localStorage.getItem(PREF_BGM_VOL);
        if (!saved?.trim()) return 0.4;
        const raw = Number(saved);
        if (Number.isFinite(raw) && raw >= 0) {
            const normalized = raw > 1 ? raw / 100 : raw;
            return Math.max(0, Math.min(1, normalized));
        }
    } catch {}
    return 0.4;
}

export function getBgmPlaylist() {
    const allIds = BGM_CATALOG.map((t) => t.id);
    const validIds = new Set(allIds);
    try {
        const raw = window.localStorage.getItem(PREF_BGM_PLAYLIST);
        if (raw) {
            const parsed = JSON.parse(raw);
            if (Array.isArray(parsed)) {
                let filtered = parsed.filter((id) => validIds.has(id));
                const knownRaw = window.localStorage.getItem(PREF_BGM_KNOWN_IDS);
                const knownSet = new Set(knownRaw ? JSON.parse(knownRaw) : ["bgm-1", "bgm-2", "bgm-3", "bgm-4"]);
                const newlyAdded = allIds.filter((id) => !knownSet.has(id));
                if (newlyAdded.length > 0) {
                    const merged = [...new Set([...filtered, ...newlyAdded])];
                    window.localStorage.setItem(PREF_BGM_PLAYLIST, JSON.stringify(merged));
                    window.localStorage.setItem(PREF_BGM_KNOWN_IDS, JSON.stringify(allIds));
                    filtered = merged;
                }
                if (filtered.length > 0) {
                    return filtered;
                }
            }
        }
        window.localStorage.setItem(PREF_BGM_KNOWN_IDS, JSON.stringify(allIds));
    } catch {}
    return allIds;
}

export function saveBgmPlaylist(ids) {
    const allIds = BGM_CATALOG.map((t) => t.id);
    const validIds = new Set(allIds);
    const filtered = (Array.isArray(ids) ? ids : []).filter((id) => validIds.has(id));
    try {
        window.localStorage.setItem(PREF_BGM_PLAYLIST, JSON.stringify(filtered));
        window.localStorage.setItem(PREF_BGM_KNOWN_IDS, JSON.stringify(allIds));
    } catch {}
    return filtered;
}
