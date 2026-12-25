import {
    AMBIENT_TRACKS,
    AMBIENT_BASE_SCALE,
    SCENE_DUCK_FACTOR,
    isAmbientEnabled,
    getSavedSoundVolume
} from "./bgm-tracks.js?v=4";

/*
 * 무이음 현장 소리(Ambient) 재생기.
 * Web Audio API AudioBufferSourceNode로 틈 없이 반복하고(파일 자체가 처음과 끝이 이어지게 만들어져 있다),
 * 화면 전환 시 1초 크로스페이드와 전체 화면 장면 중 부드러운 음량 낮춤(덕킹)을 처리한다.
 */
const CROSSFADE_SEC = 1.0;
const DUCK_RAMP_SEC = 0.35;

export function createAmbientPlayer() {
    let ctx = null;
    let masterGain = null;
    let activeKey = null;
    let desiredKey = null;
    let activeNode = null; // { source, gain }
    let ducked = false;
    let suspended = false;
    let loadSeq = 0;
    const bufferCache = new Map();

    function ensureAudio() {
        const AudioContextCtor = window.AudioContext || window.webkitAudioContext;
        if (!AudioContextCtor) return null;
        if (!ctx) {
            ctx = new AudioContextCtor();
            masterGain = ctx.createGain();
            masterGain.gain.value = targetMasterGain();
            masterGain.connect(ctx.destination);
        }
        return ctx;
    }

    function targetMasterGain() {
        if (!isAmbientEnabled() || suspended) return 0;
        const base = getSavedSoundVolume() * AMBIENT_BASE_SCALE;
        return Math.max(0, Math.min(1, base * (ducked ? SCENE_DUCK_FACTOR : 1)));
    }

    function rampMaster(sec = 0.12) {
        if (!ctx || !masterGain) return;
        const now = ctx.currentTime;
        masterGain.gain.cancelScheduledValues(now);
        masterGain.gain.setValueAtTime(masterGain.gain.value, now);
        masterGain.gain.linearRampToValueAtTime(targetMasterGain(), now + Math.max(0.02, sec));
    }

    function stopNodeImmediate(node) {
        if (!node) return;
        try {
            node.gain.gain.cancelScheduledValues(ctx.currentTime);
            node.gain.gain.setValueAtTime(0, ctx.currentTime);
            node.source.stop();
        } catch {}
    }

    function fadeOutNode(node, fadeSec) {
        if (!node || !ctx) return;
        const now = ctx.currentTime;
        try {
            node.gain.gain.cancelScheduledValues(now);
            node.gain.gain.setValueAtTime(node.gain.gain.value, now);
            node.gain.gain.linearRampToValueAtTime(0, now + fadeSec);
            node.source.stop(now + fadeSec + 0.06);
        } catch {}
    }

    async function loadBuffer(key) {
        if (bufferCache.has(key)) return bufferCache.get(key);
        const url = AMBIENT_TRACKS[key];
        if (!url) return null;
        const audioCtx = ensureAudio();
        if (!audioCtx) return null;
        const resp = await fetch(url);
        if (!resp.ok) return null;
        const arr = await resp.arrayBuffer();
        const decoded = await audioCtx.decodeAudioData(arr);
        bufferCache.set(key, decoded);
        return decoded;
    }

    async function setTrack(key) {
        desiredKey = key && AMBIENT_TRACKS[key] ? key : null;
        if (!isAmbientEnabled() || suspended) {
            stopImmediate();
            return;
        }
        if (desiredKey === activeKey) return;
        const seq = ++loadSeq;
        if (!desiredKey) {
            const prev = activeNode;
            activeNode = null;
            activeKey = null;
            fadeOutNode(prev, CROSSFADE_SEC);
            return;
        }
        const audioCtx = ensureAudio();
        if (!audioCtx) return;
        try {
            const buffer = await loadBuffer(desiredKey);
            if (!buffer || seq !== loadSeq || !isAmbientEnabled() || suspended) return;
            const prev = activeNode;
            const src = audioCtx.createBufferSource();
            src.buffer = buffer;
            src.loop = true;
            const gain = audioCtx.createGain();
            const now = audioCtx.currentTime;
            gain.gain.setValueAtTime(0, now);
            gain.gain.linearRampToValueAtTime(1, now + CROSSFADE_SEC);
            src.connect(gain);
            gain.connect(masterGain);
            src.start(now);
            activeNode = { source: src, gain };
            activeKey = desiredKey;
            fadeOutNode(prev, CROSSFADE_SEC);
            if (audioCtx.state === "suspended") {
                audioCtx.resume().catch(() => {});
            }
        } catch {}
    }

    function stopImmediate() {
        loadSeq += 1;
        stopNodeImmediate(activeNode);
        activeNode = null;
        activeKey = null;
    }

    function syncSettings() {
        if (!isAmbientEnabled() || suspended) {
            stopImmediate();
            return;
        }
        rampMaster(0.12);
        if (desiredKey && desiredKey !== activeKey) {
            void setTrack(desiredKey);
        }
    }

    function setDuck(nextDucked) {
        const flag = Boolean(nextDucked);
        if (ducked === flag) return;
        ducked = flag;
        rampMaster(DUCK_RAMP_SEC);
    }

    function unlock() {
        if (ctx && ctx.state === "suspended" && isAmbientEnabled() && !suspended) {
            ctx.resume().catch(() => {});
        }
        if (desiredKey && !activeKey && isAmbientEnabled() && !suspended) {
            void setTrack(desiredKey);
        }
    }

    function suspendAll(flag) {
        suspended = Boolean(flag);
        if (suspended) stopImmediate();
        else if (desiredKey && isAmbientEnabled()) void setTrack(desiredKey);
    }

    return { setTrack, stopImmediate, syncSettings, setDuck, unlock, suspendAll };
}
