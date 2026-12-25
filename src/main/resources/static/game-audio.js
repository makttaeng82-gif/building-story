import {
    BGM_CATALOG,
    PREF_BGM,
    PREF_BGM_VOL,
    PREF_BGM_PLAYLIST,
    PREF_AMBIENT,
    PREF_SEASON_BACKDROP,
    PREF_SOUND_VOL,
    SCENE_DUCK_FACTOR,
    getBgmTrackScale,
    isBgmEnabled,
    isBgmShuffle,
    getBgmVolume,
    getBgmPlaylist,
    ambientContext,
    resolveAmbientKey
} from "./bgm-tracks.js?v=5";
import { createAmbientPlayer } from "./ambient-player.js?v=2";

/*
 * 건물주이야기 사운드 엔진.
 * 실제 녹음 효과음(입금 3단계 · 경매 · 도장 · 펫 3종 등)의 파일별 음량 보정과
 * /play 외곽 쉘과의 BGM·현장 소리·장면 덕킹 브릿지를 담당한다.
 */
const PREF_SOUND_FX = "buildingStory.pref.soundFx";

const SFX_AUCTION = "/assets/sfx/auction-gavel.mp3?v=2";
const SFX_UI_CLICK = "/assets/sfx/ui-click.mp3?v=1";

// 입금음 3단계: 1억원 미만 -> 작은 돈, 1억~100억 미만 -> 큰돈, 100억 이상 -> 아주 큰돈.
export const CASH_TIER_MID = 100_000_000;
export const CASH_TIER_BIG = 10_000_000_000;

export function cashGainSpec(amount) {
    const value = Number(amount);
    if (Number.isFinite(value) && value >= CASH_TIER_BIG) {
        return { url: "/assets/sfx/cash-big.mp3?v=1", volumeScale: 0.65, tier: "big" };
    }
    if (Number.isFinite(value) && value >= CASH_TIER_MID) {
        return { url: "/assets/sfx/cash-mid.mp3?v=1", volumeScale: 1.0, tier: "mid" };
    }
    return { url: "/assets/sfx/cash-small.mp3?v=1", volumeScale: 0.62, tier: "small" };
}

// loudness-table.md 실측 기준 파일별 보정 계수 (장면별 CUES 상대 세기 차이는 유지한다).
const SFX_CALIBRATION = {
    achieve: 0.86,
    "deal-door": 1.03,
    "deal-keys-down": 0.75,
    "deal-keys": 0.89,
    "deal-loss": 0.56,
    "deal-paper": 1.21,
    "deal-profit": 0.69,
    "deal-register": 0.96,
    fanfare: 0.59,
    "hq-applause": 0.85,
    "hq-hammer": 1.55,
    "ipo-drum": 0.63,
    "stamp-seal": 1.06,
    "trade-bell": 1.20
};

const SFX_PET_MAP = {
    ragdoll: [
        { url: "/assets/sfx/pet-ragdoll-1.mp3", volumeScale: 1.00 },
        { url: "/assets/sfx/pet-ragdoll-2.mp3", volumeScale: 1.00 },
        { url: "/assets/sfx/pet-ragdoll-3.mp3", volumeScale: 0.55 }
    ],
    pomeranian: [
        { url: "/assets/sfx/pet-pomeranian-1.mp3", volumeScale: 0.52 },
        { url: "/assets/sfx/pet-pomeranian-2.mp3", volumeScale: 0.65 },
        { url: "/assets/sfx/pet-pomeranian-3.mp3", volumeScale: 0.51 }
    ],
    piglet: [
        { url: "/assets/sfx/pet-piglet-1.mp3", volumeScale: 0.91 },
        { url: "/assets/sfx/pet-piglet-2.mp3", volumeScale: 1.00 },
        { url: "/assets/sfx/pet-piglet-3.mp3", volumeScale: 0.79 }
    ]
};

const lastPetIndexBySpecies = {};
let audioCtx = null;
let localDuckSetter = null;

function ensureContext() {
    const AudioContextCtor = window.AudioContext || window.webkitAudioContext;
    if (!AudioContextCtor) return null;
    if (!audioCtx) {
        audioCtx = new AudioContextCtor();
    }
    if (audioCtx.state === "suspended") {
        audioCtx.resume().catch(() => {});
    }
    return audioCtx;
}

export function isSoundEnabled() {
    try {
        return window.localStorage.getItem(PREF_SOUND_FX) !== "off";
    } catch {
        return true;
    }
}

export function getSoundVolume() {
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

function playAudioFile(url, { volumeScale = 1, fallback = null } = {}) {
    try {
        const audio = new Audio(url);
        audio.volume = Math.max(0, Math.min(1, getSoundVolume() * volumeScale));
        const promise = audio.play();
        if (promise && typeof promise.catch === "function") {
            promise.catch(() => {
                if (typeof fallback === "function") fallback();
            });
        }
    } catch {
        if (typeof fallback === "function") fallback();
    }
}

function playTone(ctx, { freq, startOffset = 0, duration = 0.24, gain = 0.14, type = "sine", overtoneFreq = null }) {
    const now = ctx.currentTime + startOffset;
    const osc = ctx.createOscillator();
    const amp = ctx.createGain();
    const filter = ctx.createBiquadFilter();

    osc.type = type;
    osc.frequency.setValueAtTime(freq, now);

    filter.type = "lowpass";
    filter.frequency.setValueAtTime(2800, now);

    const vol = Math.max(0.0001, gain * getSoundVolume());
    amp.gain.setValueAtTime(0.0001, now);
    amp.gain.exponentialRampToValueAtTime(vol, now + 0.014);
    amp.gain.exponentialRampToValueAtTime(0.0001, now + duration);

    osc.connect(filter);
    filter.connect(amp);
    amp.connect(ctx.destination);

    osc.start(now);
    osc.stop(now + duration + 0.02);

    if (overtoneFreq) {
        const over = ctx.createOscillator();
        const overAmp = ctx.createGain();
        over.type = "triangle";
        over.frequency.setValueAtTime(overtoneFreq, now);
        overAmp.gain.setValueAtTime(0.0001, now);
        overAmp.gain.exponentialRampToValueAtTime(vol * 0.26, now + 0.01);
        overAmp.gain.exponentialRampToValueAtTime(0.0001, now + duration * 0.65);
        over.connect(overAmp);
        overAmp.connect(ctx.destination);
        over.start(now);
        over.stop(now + duration + 0.02);
    }
}

function playPetFallback() {
    const ctx = ensureContext();
    if (!ctx) return;
    playTone(ctx, { freq: 784, overtoneFreq: 1568, startOffset: 0.0, duration: 0.12, gain: 0.12 });
    playTone(ctx, { freq: 1174.7, overtoneFreq: 2349, startOffset: 0.06, duration: 0.22, gain: 0.14 });
}

function playAuctionFallback() {
    const ctx = ensureContext();
    if (!ctx) return;
    playTone(ctx, { freq: 523.25, overtoneFreq: 1046.5, startOffset: 0.0, duration: 0.14, gain: 0.16, type: "triangle" });
    playTone(ctx, { freq: 523.25, overtoneFreq: 1046.5, startOffset: 0.14, duration: 0.18, gain: 0.18, type: "triangle" });
}

/** assets/sfx의 녹음 효과음 하나를 재생한다. 파일별 보정 계수를 함께 곱한다. */
export function playSfx(name, volumeScale = 1) {
    if (!isSoundEnabled()) return;
    const calibrated = Math.max(0, Math.min(1, volumeScale * (SFX_CALIBRATION[name] ?? 1)));
    playAudioFile(`/assets/sfx/${name}.mp3`, { volumeScale: calibrated });
}

/**
 * 금액에 따른 3단계 입금음.
 * - playCashGainSound(true): 설정 미리 듣기(작은 돈)
 * - playCashGainSound(amount, force): 1억 미만 / 1억~100억 미만 / 100억 이상
 */
export function playCashGainSound(amountOrForce = 0, force = false) {
    const isForce = typeof amountOrForce === "boolean" ? amountOrForce : Boolean(force);
    const amount = typeof amountOrForce === "number" ? amountOrForce : 0;
    if (!isForce && !isSoundEnabled()) return;
    const spec = cashGainSpec(amount);
    playAudioFile(spec.url, { volumeScale: spec.volumeScale });
}

export function playCashLossSound(force = false) {
    if (!force && !isSoundEnabled()) return;
    playAudioFile("/assets/sfx/deal-register.mp3", { volumeScale: 0.43 });
}

export function playAuctionSound(force = false) {
    if (!force && !isSoundEnabled()) return;
    playAudioFile(SFX_AUCTION, { volumeScale: 1.0, fallback: playAuctionFallback });
}

let lastUiClickAt = 0;

/** 모든 버튼의 공통 클릭음. 연타할 때 겹치지 않도록 45ms 안에는 다시 재생하지 않는다. */
export function playUiClickSound(force = false) {
    if (!force && !isSoundEnabled()) return;
    const now = typeof performance !== "undefined" ? performance.now() : Date.now();
    if (now - lastUiClickAt < 45) return;
    lastUiClickAt = now;
    playAudioFile(SFX_UI_CLICK, { volumeScale: 0.45 });
}

export function playPetHappySound(speciesOrForce = "ragdoll", force = false) {
    let species = "ragdoll";
    let shouldForce = force;
    if (typeof speciesOrForce === "boolean") {
        shouldForce = speciesOrForce;
    } else if (typeof speciesOrForce === "string" && SFX_PET_MAP[speciesOrForce]) {
        species = speciesOrForce;
    }
    if (!shouldForce && !isSoundEnabled()) return;

    const list = SFX_PET_MAP[species] || SFX_PET_MAP.ragdoll;
    const lastIdx = lastPetIndexBySpecies[species];
    let idx = Math.floor(Math.random() * list.length);
    if (list.length > 1 && idx === lastIdx) {
        idx = (idx + 1 + Math.floor(Math.random() * (list.length - 1))) % list.length;
    }
    lastPetIndexBySpecies[species] = idx;
    const item = list[idx];
    playAudioFile(item.url, { volumeScale: item.volumeScale, fallback: playPetFallback });
}

export function playAnnualFanfareSound(force = false) {
    if (!force && !isSoundEnabled()) return;
    playAudioFile("/assets/sfx/fanfare.mp3", { volumeScale: 0.50 });
}

/** 전체 화면 장면이 열리거나 닫힐 때 배경음악·현장 소리 덕킹 상태를 알린다. */
export function setSceneAudioDuck(ducked) {
    const flag = Boolean(ducked);
    // 화면이 열리면서 시작하는 장면은 바깥 쉘이 이 화면을 받아들인 뒤에 이 표시를 읽는다.
    document.documentElement.toggleAttribute("data-scene-duck", flag);
    if (window.top !== window) {
        try {
            window.top.postMessage({ type: "buildingStory:sceneDuck", ducked: flag }, window.location.origin);
        } catch {}
    } else if (typeof localDuckSetter === "function") {
        localDuckSetter(flag);
    }
}

/* ============================================================================
 * 배경음악 (BGM)·현장 소리 브릿지 — /play 외곽 쉘 내부에서는 window.top으로 메시지 전달(0ms 무중단),
 * 단독 페이지(?direct=1)에서는 로컬 폴백 재생을 수행한다.
 * ============================================================================ */
export function setupBackgroundMusic() {
    const miniToggle = document.querySelector("[data-bgm-mini-toggle]");
    const miniNext = document.querySelector("[data-bgm-mini-next]");
    const miniNowPlaying = document.querySelector("[data-bgm-now-playing]");

    function syncMiniUi(trackLabel = "") {
        const enabled = isBgmEnabled();
        if (miniToggle) {
            miniToggle.classList.toggle("is-muted", !enabled);
            miniToggle.setAttribute("aria-pressed", String(enabled));
            const labelPart = trackLabel ? ` · ${trackLabel}` : "";
            miniToggle.title = enabled ? `배경음악 켜짐${labelPart} (클릭해 음소거)` : "배경음악 꺼짐 (클릭해 재생)";
        }
        if (miniNowPlaying) {
            miniNowPlaying.textContent = enabled ? (trackLabel || "배경음악 재생 중") : "배경음악 꺼짐";
        }
    }
    syncMiniUi();

    const insideShell = window.top !== window;
    if (insideShell) {
        const postToHost = (payload) => {
            try {
                window.top.postMessage(payload, window.location.origin);
            } catch {}
        };
        const sendGesture = () => {
            postToHost({ type: "buildingStory:bgmGesture" });
            document.removeEventListener("pointerdown", sendGesture, true);
            document.removeEventListener("keydown", sendGesture, true);
        };
        document.addEventListener("pointerdown", sendGesture, true);
        document.addEventListener("keydown", sendGesture, true);

        miniToggle?.addEventListener("click", () => {
            const nextEnabled = !isBgmEnabled();
            try {
                window.localStorage.setItem(PREF_BGM, nextEnabled ? "on" : "off");
            } catch {}
            const prefCheckbox = document.querySelector(`[data-pref-toggle="${PREF_BGM}"]`);
            if (prefCheckbox) prefCheckbox.checked = nextEnabled;
            syncMiniUi();
            postToHost({ type: "buildingStory:bgmSettings", key: PREF_BGM });
        });

        miniNext?.addEventListener("click", () => {
            if (!isBgmEnabled()) {
                try {
                    window.localStorage.setItem(PREF_BGM, "on");
                } catch {}
                const prefCheckbox = document.querySelector(`[data-pref-toggle="${PREF_BGM}"]`);
                if (prefCheckbox) prefCheckbox.checked = true;
            }
            postToHost({ type: "buildingStory:bgmNextTrack" });
        });

        window.addEventListener("message", (event) => {
            if (event.origin !== window.location.origin) return;
            if (event.data?.type === "buildingStory:bgmState") {
                syncMiniUi(event.data.trackLabel || "");
                window.dispatchEvent(new CustomEvent("buildingStory:bgmState", {
                    detail: {
                        trackId: event.data.trackId || "",
                        trackLabel: event.data.trackLabel || "",
                        enabled: Boolean(event.data.enabled)
                    }
                }));
            }
        });

        window.addEventListener("buildingStory:settingsChanged", (event) => {
            const key = event.detail?.key;
            if (key === PREF_BGM || key === PREF_BGM_VOL || key === PREF_BGM_PLAYLIST || key === PREF_AMBIENT || key === PREF_SOUND_VOL) {
                syncMiniUi();
                postToHost({ type: "buildingStory:bgmSettings", key });
            } else if (key === PREF_SEASON_BACKDROP) {
                postToHost({ type: "buildingStory:ambientContext", ...ambientContext(document) });
            }
        });
        window.addEventListener("buildingStory:bgmPlayTrack", (event) => {
            if (event.detail?.trackId) {
                postToHost({ type: "buildingStory:bgmPlayTrack", trackId: event.detail.trackId });
            }
        });
        window.addEventListener("buildingStory:dayAdvanced", () => {
            postToHost({ type: "buildingStory:ambientContext", ...ambientContext(document) });
        });
        window.addEventListener("pagehide", () => {
            postToHost({ type: "buildingStory:sceneDuck", ducked: false });
        });
        postToHost({ type: "buildingStory:ambientContext", ...ambientContext(document) });
        postToHost({ type: "buildingStory:bgmQueryState" });
        return;
    }

    // 단독 진입(?direct=1) 시 로컬 폴백 재생
    const trackById = new Map(BGM_CATALOG.map((t) => [t.id, t]));
    const audio = new Audio();
    audio.preload = "auto";
    const localAmbient = createAmbientPlayer();
    let currentTrackId = getBgmPlaylist()[0] || BGM_CATALOG[0]?.id;
    let localDuckFactor = 1;

    function applyVolume() {
        audio.volume = Math.max(0, Math.min(1, getBgmVolume() * getBgmTrackScale(currentTrackId) * localDuckFactor));
    }

    localDuckSetter = (ducked) => {
        localDuckFactor = ducked ? SCENE_DUCK_FACTOR : 1;
        applyVolume();
        localAmbient.setDuck(ducked);
    };

    function pickNextLocalTrack() {
        const list = getBgmPlaylist();
        if (list.length === 0) return BGM_CATALOG[0]?.id;
        if (isBgmShuffle() && list.length > 1) {
            const candidates = list.filter((id) => id !== currentTrackId);
            return candidates[Math.floor(Math.random() * candidates.length)] || list[0];
        }
        const idx = list.indexOf(currentTrackId);
        return list[(idx + 1) % list.length];
    }

    function playTrack(trackId) {
        const track = trackById.get(trackId) || BGM_CATALOG[0];
        if (!track) return;
        currentTrackId = track.id;
        audio.src = track.url;
        applyVolume();
        syncMiniUi(track.label);
        window.dispatchEvent(new CustomEvent("buildingStory:bgmState", {
            detail: { trackId: track.id, trackLabel: track.label, enabled: isBgmEnabled() }
        }));
        if (isBgmEnabled()) {
            audio.play().catch(() => {});
        }
    }

    audio.addEventListener("ended", () => {
        playTrack(pickNextLocalTrack());
    });

    miniToggle?.addEventListener("click", () => {
        const nextEnabled = !isBgmEnabled();
        try {
            window.localStorage.setItem(PREF_BGM, nextEnabled ? "on" : "off");
        } catch {}
        if (nextEnabled) audio.play().catch(() => {});
        else audio.pause();
        syncMiniUi(trackById.get(currentTrackId)?.label || "");
    });

    miniNext?.addEventListener("click", () => {
        playTrack(pickNextLocalTrack());
    });

    playTrack(currentTrackId);
    window.addEventListener("buildingStory:settingsChanged", (event) => {
        const key = event.detail?.key;
        if (key === PREF_BGM) {
            if (isBgmEnabled()) audio.play().catch(() => {});
            else audio.pause();
            syncMiniUi(trackById.get(currentTrackId)?.label || "");
        } else if (key === PREF_BGM_VOL) {
            applyVolume();
        } else if (key === PREF_AMBIENT || key === PREF_SOUND_VOL) {
            localAmbient.syncSettings();
        } else if (key === PREF_SEASON_BACKDROP) {
            syncLocalAmbient();
        } else if (key === PREF_BGM_PLAYLIST) {
            const list = getBgmPlaylist();
            if (!list.includes(currentTrackId) && list.length > 0) {
                playTrack(list[0]);
            }
        }
    });
    window.addEventListener("buildingStory:bgmPlayTrack", (event) => {
        if (event.detail?.trackId) playTrack(event.detail.trackId);
    });

    const unlockAmbient = () => localAmbient.unlock();
    document.addEventListener("pointerdown", unlockAmbient, { capture: true, once: true });
    document.addEventListener("keydown", unlockAmbient, { capture: true, once: true });
    const syncLocalAmbient = () => {
        const context = ambientContext(document);
        void localAmbient.setTrack(resolveAmbientKey(context.viewMode, context.month, context));
    };
    window.addEventListener("buildingStory:dayAdvanced", syncLocalAmbient);
    syncLocalAmbient();
}

const COMPANY_SOUNDS = { tick: ["deal-paper", 0.45], warn: ["deal-loss", 0.45], stamp: ["stamp-seal", 0.85] };

/** 기업 화면에서 고르거나 결재할 때의 소리. tone: "stamp" | "warn" | "tick" */
export function playCompanyStampSound(tone = "stamp") {
    playSfx(...COMPANY_SOUNDS[tone]);
}
