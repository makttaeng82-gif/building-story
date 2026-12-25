import { cityWeatherFor } from "./city-weather.js?v=1";

/*
 * 건물주이야기 BGM 트랙 카탈로그와 현장 소리(Ambient) 공통 설정.
 * /play 외곽 쉘(bgm-host.js)과 단독 화면(game-audio.js)이 같은 배율 표를 함께 쓴다.
 */
export const BGM_CATALOG = [
    { id: "bgm-1", label: "산뜻한 라운지", duration: "1:59", url: "/assets/bgm/bgm-1.mp3", volumeScale: 0.72 },
    { id: "bgm-2", label: "차분한 피아노", duration: "2:05", url: "/assets/bgm/bgm-2.mp3", volumeScale: 0.70 },
    { id: "bgm-3", label: "셋은 하나 (우정 락)", duration: "2:31", url: "/assets/bgm/bgm-3.mp3", volumeScale: 0.75 },
    { id: "bgm-4", label: "햄버거 도전 (펑크 랩)", duration: "2:01", url: "/assets/bgm/bgm-4.mp3", volumeScale: 0.76 },
    { id: "bgm-5", label: "오케스트라 마림바", duration: "2:09", url: "/assets/bgm/bgm-5.mp3", volumeScale: 0.65 },
    { id: "bgm-6", label: "일렉기타 그루브", duration: "1:36", url: "/assets/bgm/bgm-6.mp3", volumeScale: 0.72 },
    { id: "bgm-7", label: "재즈 펑크 라운지", duration: "2:57", url: "/assets/bgm/bgm-7.mp3", volumeScale: 0.47 },
    { id: "bgm-8", label: "어쿠스틱 발라드", duration: "2:02", url: "/assets/bgm/bgm-8.mp3", volumeScale: 0.86 },
    { id: "bgm-9", label: "시티 신스 팝", duration: "2:05", url: "/assets/bgm/bgm-9.mp3", volumeScale: 0.64 },
    { id: "bgm-10", label: "산뜻한 어쿠스틱", duration: "2:05", url: "/assets/bgm/bgm-10.mp3", volumeScale: 0.75 }
];

export const AMBIENT_TRACKS = {
    "city-evening": "/assets/ambient/city-evening.mp3",
    "city-rain": "/assets/ambient/city-rain.mp3",
    "winter-wind": "/assets/ambient/winter-wind.mp3",
    "office-quiet": "/assets/ambient/office-quiet.mp3"
};

// 현장 소리는 배경음악보다 확실히 작게(의식하면 들리는 수준) 깔고, 전체 화면 장면 중에는 35%로 낮춘다.
export const AMBIENT_BASE_SCALE = 0.24;
export const SCENE_DUCK_FACTOR = 0.35;

export const PREF_BGM = "buildingStory.pref.bgm";
export const PREF_BGM_VOL = "buildingStory.pref.bgmVolume";
export const PREF_BGM_PLAYLIST = "buildingStory.pref.bgmPlaylist";
export const PREF_BGM_SHUFFLE = "buildingStory.pref.bgmShuffle";
export const PREF_AMBIENT = "buildingStory.pref.ambient";
export const PREF_SEASON_BACKDROP = "buildingStory.pref.seasonBackdrop";
export const PREF_SOUND_VOL = "buildingStory.pref.soundVolume";
const PREF_BGM_KNOWN_IDS = "buildingStory.pref.bgmKnownIds";

export function getBgmTrackScale(trackId) {
    const found = BGM_CATALOG.find((t) => t.id === trackId);
    return found ? found.volumeScale : 0.72;
}

export function isBgmEnabled() {
    try {
        return window.localStorage.getItem(PREF_BGM) !== "off";
    } catch {
        return true;
    }
}

export function isAmbientEnabled() {
    try {
        return window.localStorage.getItem(PREF_AMBIENT) !== "off";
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

export function getSavedSoundVolume() {
    try {
        const saved = window.localStorage.getItem(PREF_SOUND_VOL);
        if (saved === null || !String(saved).trim()) return 0.65;
        const raw = Number(saved);
        if (Number.isFinite(raw) && raw >= 0) {
            const normalized = raw > 1 ? raw / 100 : raw;
            return Math.max(0, Math.min(1, normalized));
        }
    } catch {}
    return 0.65;
}

/** 그 화면의 현장 소리를 고를 값. 비가 그려지지 않는 설정이면 비 소리도 나지 않게 도시를 비운다. */
export function ambientContext(page) {
    const body = page?.body;
    let raining = !window.matchMedia?.("(prefers-reduced-motion: reduce)").matches;
    try { raining &&= window.localStorage.getItem(PREF_SEASON_BACKDROP) !== "off"; } catch {}
    return {
        viewMode: body?.dataset.viewMode || "",
        month: Number(body?.dataset.gameMonth || 0),
        elapsedDays: Number(body?.dataset.elapsedDays || 0),
        city: raining ? page?.querySelector("[data-city-lights]")?.dataset.city || "" : ""
    };
}

/** 현재 화면과 월(1~12), 도시·경과일에 맞는 현장 소리 키를 고른다. 주식 화면은 없다. */
export function resolveAmbientKey(viewMode, month, { city = "", elapsedDays = 0 } = {}) {
    if (viewMode === "city") {
        const m = Number(month);
        if (m === 12 || m === 1 || m === 2) {
            return "winter-wind";
        }
        if (city && Number(elapsedDays) > 0 && cityWeatherFor(city, elapsedDays, m).kind === "rain") {
            return "city-rain";
        }
        return "city-evening";
    }
    if (viewMode === "company" || viewMode === "headquarters") {
        return "office-quiet";
    }
    return null;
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
