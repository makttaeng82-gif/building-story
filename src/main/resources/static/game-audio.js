import {
    BGM_CATALOG,
    PREF_BGM,
    PREF_BGM_VOL,
    PREF_BGM_PLAYLIST,
    isBgmEnabled,
    isBgmShuffle,
    getBgmVolume,
    getBgmPlaylist
} from "./bgm-tracks.js?v=3";

/*
 * 건물주이야기 사운드 엔진.
 * 실제 녹음/생성 MP3 효과음(입금 · 경매 · 펫 3종 각 3바리에이션)을 우선 재생하며,
 * 재생 실패 또는 전용 파일이 없는 이벤트(지출 · 연간 결산)는 Web Audio API 소프트 톤으로 폴백한다.
 */
const PREF_SOUND_FX = "buildingStory.pref.soundFx";
const PREF_SOUND_VOL = "buildingStory.pref.soundVolume";

const SFX_CASH_GAIN = "/assets/sfx/cash-gain.mp3?v=2";
const SFX_AUCTION = "/assets/sfx/auction-gavel.mp3?v=2";
const SFX_UI_CLICK = "/assets/sfx/ui-click.mp3?v=1";
const SFX_PET_MAP = {
    ragdoll: [
        "/assets/sfx/pet-ragdoll-1.mp3",
        "/assets/sfx/pet-ragdoll-2.mp3",
        "/assets/sfx/pet-ragdoll-3.mp3"
    ],
    pomeranian: [
        "/assets/sfx/pet-pomeranian-1.mp3",
        "/assets/sfx/pet-pomeranian-2.mp3",
        "/assets/sfx/pet-pomeranian-3.mp3"
    ],
    piglet: [
        "/assets/sfx/pet-piglet-1.mp3",
        "/assets/sfx/pet-piglet-2.mp3",
        "/assets/sfx/pet-piglet-3.mp3"
    ]
};

const lastPetIndexBySpecies = {};
let audioCtx = null;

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
        // 저장값이 없으면 Number(null)이 0이 되어 무음이 되므로 기본 볼륨을 먼저 넣는다.
        const raw = Number(window.localStorage.getItem(PREF_SOUND_VOL) || 65);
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

function playCashGainFallback() {
    const ctx = ensureContext();
    if (!ctx) return;
    playTone(ctx, { freq: 1046.5, overtoneFreq: 2093, startOffset: 0.0, duration: 0.22, gain: 0.13 });
    playTone(ctx, { freq: 1318.5, overtoneFreq: 2637, startOffset: 0.065, duration: 0.24, gain: 0.13 });
    playTone(ctx, { freq: 1568.0, overtoneFreq: 3136, startOffset: 0.13, duration: 0.34, gain: 0.15 });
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

/** assets/sfx의 녹음 효과음 하나를 재생한다. name은 확장자를 뺀 파일 이름. */
export function playSfx(name, volumeScale = 1) {
    if (!isSoundEnabled()) return;
    playAudioFile(`/assets/sfx/${name}.mp3`, { volumeScale });
}

export function playCashGainSound(force = false) {
    if (!force && !isSoundEnabled()) return;
    playAudioFile(SFX_CASH_GAIN, { volumeScale: 0.85, fallback: playCashGainFallback });
}

export function playCashLossSound(force = false) {
    if (!force && !isSoundEnabled()) return;
    const ctx = ensureContext();
    if (!ctx) return;
    // 또렷하고 부드러운 우드 마림바 하강 2음 (E5 → B4 + 따뜻한 배음)
    playTone(ctx, { freq: 659.25, overtoneFreq: 1318.5, startOffset: 0.0, duration: 0.19, gain: 0.17, type: "triangle" });
    playTone(ctx, { freq: 493.88, overtoneFreq: 987.77, startOffset: 0.085, duration: 0.28, gain: 0.16, type: "triangle" });
}

export function playAuctionSound(force = false) {
    if (!force && !isSoundEnabled()) return;
    playAudioFile(SFX_AUCTION, { volumeScale: 0.9, fallback: playAuctionFallback });
}

let lastUiClickAt = 0;

/** 모든 버튼의 공통 클릭음. 연타할 때 겹치지 않도록 45ms 안에는 다시 재생하지 않는다. */
export function playUiClickSound(force = false) {
    if (!force && !isSoundEnabled()) return;
    const now = typeof performance !== "undefined" ? performance.now() : Date.now();
    if (now - lastUiClickAt < 45) return;
    lastUiClickAt = now;
    playAudioFile(SFX_UI_CLICK, { volumeScale: 0.4 });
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
    playAudioFile(list[idx], { volumeScale: 0.85, fallback: playPetFallback });
}

export function playAnnualFanfareSound(force = false) {
    if (!force && !isSoundEnabled()) return;
    const ctx = ensureContext();
    if (!ctx) return;
    // 새해 결산 리포트 따뜻한 4화음
    playTone(ctx, { freq: 523.25, overtoneFreq: 1046.5, startOffset: 0.0, duration: 0.28, gain: 0.12 });
    playTone(ctx, { freq: 659.25, overtoneFreq: 1318.5, startOffset: 0.09, duration: 0.28, gain: 0.12 });
    playTone(ctx, { freq: 783.99, overtoneFreq: 1568.0, startOffset: 0.18, duration: 0.32, gain: 0.13 });
    playTone(ctx, { freq: 1046.5, overtoneFreq: 2093.0, startOffset: 0.28, duration: 0.48, gain: 0.16 });
}

/* ============================================================================
 * 배경음악 (BGM) 브릿지 — /play 외곽 쉘 내부에서는 window.top으로 메시지 전달(0ms 무중단),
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
            if (key === PREF_BGM || key === PREF_BGM_VOL || key === PREF_BGM_PLAYLIST) {
                syncMiniUi();
                postToHost({ type: "buildingStory:bgmSettings", key });
            }
        });
        window.addEventListener("buildingStory:bgmPlayTrack", (event) => {
            if (event.detail?.trackId) {
                postToHost({ type: "buildingStory:bgmPlayTrack", trackId: event.detail.trackId });
            }
        });
        postToHost({ type: "buildingStory:bgmQueryState" });
        return;
    }

    // 단독 진입(?direct=1) 시 로컬 폴백 재생
    const trackById = new Map(BGM_CATALOG.map((t) => [t.id, t]));
    const audio = new Audio();
    audio.preload = "auto";
    let currentTrackId = getBgmPlaylist()[0] || BGM_CATALOG[0]?.id;

    function applyVolume() {
        audio.volume = Math.max(0, Math.min(1, getBgmVolume() * 0.72));
    }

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
}

/**
 * 기업 경영 결재·가결·채용·면담용 촉각 효과음 (Web Audio 합성, 기존 음소거·볼륨 설정 준수).
 * tone: "good" | "landslide" | "warn" | "tick"
 */
export function playCompanyStampSound(tone = "good") {
    if (!isSoundEnabled()) return;
    const ctx = ensureContext();
    if (!ctx) return;
    const vol = Math.max(0.05, getSoundVolume() * 0.22);
    if (tone === "tick") {
        playTone(ctx, { freq: 523.25, startOffset: 0, duration: 0.09, gain: vol * 0.7, type: "triangle" });
        playTone(ctx, { freq: 659.25, startOffset: 0.05, duration: 0.11, gain: vol * 0.8, type: "triangle" });
        return;
    }
    if (tone === "warn") {
        playTone(ctx, { freq: 220, startOffset: 0, duration: 0.16, gain: vol * 0.85, type: "sawtooth" });
        playTone(ctx, { freq: 185, startOffset: 0.12, duration: 0.22, gain: vol * 0.7, type: "triangle" });
        return;
    }
    // 도장 '탁!' 타격음 + 상승 화음
    playTone(ctx, { freq: 145, startOffset: 0, duration: 0.07, gain: vol * 1.0, type: "triangle" });
    playTone(ctx, { freq: 523.25, startOffset: 0.05, duration: 0.14, gain: vol * 0.75, type: "sine" });
    playTone(ctx, { freq: 659.25, startOffset: 0.11, duration: 0.16, gain: vol * 0.8, type: "sine" });
    if (tone === "landslide") {
        playTone(ctx, { freq: 783.99, startOffset: 0.17, duration: 0.22, gain: vol * 0.9, type: "sine" });
        playTone(ctx, { freq: 1046.5, startOffset: 0.23, duration: 0.28, gain: vol * 0.85, type: "triangle" });
    }
}
