import {
    FONT_FAMILY,
    HQ_STAGE_LAYOUT,
    clamp,
    createRng,
    easeIn,
    easeInOut,
    easeOut,
    makeCanvas,
    mix,
    smooth,
    span
} from "./company-stage-core.js";

/*
 * 사옥 위기·복구·운영중단·재가동 무대 렌더러.
 * 승인된 시안(crisis.js)의 색·시간·움직임·글자 크기를 그대로 따른다.
 * D.mode: "incident" | "fixed" | "stop" | "resume"
 */

export const CRISIS_DURATIONS = {
    incident: 5.4,
    fixed: 4.6,
    stop: 5.0,
    resume: 7.4
};

export function makeCrisisStage(cv, img, D, R = 2) {
    const W = cv._w;
    const H = cv._h;
    const x = cv.getContext("2d");
    const compact = W < 1120;
    const S = W - 1369;
    const PIC = compact ? H - 112 : H;
    const PW = compact ? Math.max(W * 1.02, PIC * 1.34 * 1200 / 675) : 740;
    const PH = PW * 675 / 1200;
    const PX = compact ? clamp((W - PW) / 2 - (D.tx - 0.5) * PW * 0.6, W - PW, 0) : -24 + S * 0.35;

    const lit = makeCanvas(PW * R, PH * R);
    const lx = lit.getContext("2d");
    const small = makeCanvas(PW / 3, PH / 3);
    const sx = small.getContext("2d");
    const fx = makeCanvas(W * R, H * R);
    const gx = fx.getContext("2d");
    const blur = makeCanvas(W / 3, H / 3);
    const bx = blur.getContext("2d");

    const CW = 150;
    const CH = 84;
    const cell = makeCanvas(CW, CH);
    const cx = cell.getContext("2d");
    const cd = cx.createImageData(CW, CH);
    const N = CW * CH;

    const rnd = createRng(7);
    const th = new Float32Array(N);
    const r2 = new Float32Array(N);
    const r3 = new Float32Array(N);
    const far = new Float32Array(N);
    const hit = [D.tx + D.tw * 0.12, mix(D.top, D.gate, 0.42)];

    for (let j = 0; j < CH; j++) {
        for (let i = 0; i < CW; i++) {
            const n = j * CW + i;
            const y = j / CH;
            const X = i / CW;
            th[n] = clamp((D.base - y) / (D.base - D.top)) * 0.80 + rnd() * 0.17;
            r2[n] = rnd();
            r3[n] = rnd();
            far[n] = Math.hypot((X - hit[0]) * 1.78, y - hit[1]) * 1.15 + rnd() * 0.10;
        }
    }

    const sparks = Array.from({ length: 70 }, () => {
        const a = rnd() * 6.283;
        const v = 30 + (rnd() ** 2) * 170;
        return { vx: Math.cos(a) * v, vy: Math.sin(a) * v - 50, l: 0.35 + rnd() * 0.8, s: 0.5 + rnd() };
    });
    const embers = Array.from({ length: 60 }, () => ({
        x: rnd() * 2 - 1,
        l: rnd() * 1.5,
        s: 0.4 + (rnd() ** 2) * 1.4,
        v: 0.5 + rnd() * 0.8,
        ph: rnd() * 6
    }));

    const mode = D.mode || "incident";
    const DUR = CRISIS_DURATIONS[mode] || 5.4;
    const CLOSE = D.joinOut ? DUR : DUR + 0.45;
    const beat = (t) => 0.5 + 0.5 * Math.sin(t * 4.4 - 1.2);
    // 앞선 정산 무대가 적자/미지급으로 어둡게 끝난 경우 그 창문 밝기에서 이어서 시작한다.
    const startCell = (n) => (D.endDim ? (1 - 0.9 * clamp((0.93 - r2[n]) / 0.06)) : 1);

    const cellAt = {
        incident(n, t) {
            const sb = startCell(n);
            const e = t - 1.0 - far[n] * 1.15;
            let b = sb;
            if (t > 0.72 && t < 1.0) b = sb * (0.45 + 0.55 * (Math.sin(t * 95 + (n % 3)) > -0.2 ? 1 : 0));
            if (e > 0) {
                b = e < 0.42
                    ? sb * (Math.sin(e * 60 + r2[n] * 9) > 0.1 ? 0.9 : 0.15) * (1 - e / 0.6)
                    : (r3[n] < 0.035 ? 0.35 * (Math.sin(t * 23 + r2[n] * 40) > 0.72 ? 1 : 0) : 0.02);
            }
            const red = r2[n] < 0.13 ? span(t, 2.2, 2.9) * (0.25 + 0.75 * beat(t)) : 0;
            return [Math.max(b, red * 0.9), red];
        },
        fixed(n, t) {
            const e = t - 0.75 - th[n] * 1.25;
            const on = clamp(e / 0.14);
            const red = r2[n] < 0.13 ? (1 - on) * (1 - span(t, 0.35, 0.75)) * (0.25 + 0.75 * beat(t + 2)) : 0;
            return [Math.max(0.02, red * 0.9, on * (1 + 0.5 * Math.exp(-Math.max(0, e) * 5))), red];
        },
        stop(n, t) {
            const sb = startCell(n);
            const e = t - 0.9 - (1 - th[n]) * 2.0 - r2[n] * 0.35;
            const last = th[n] < 0.10 && r3[n] < 0.5;
            let b = e < 0 ? sb : sb * clamp(1 - e / 0.28) * (Math.sin(e * 70) > -0.3 ? 1 : 0.4);
            if (last) b = mix(sb, Math.min(sb, 0.42), span(t, 1, 3.4));
            return [Math.max(0.012, b * mix(1, 0.8, span(t, 0.3, 1.4))), 0];
        },
        resume(n, t) {
            const first = Math.hypot((n % CW) / CW - D.tx, (((n / CW) | 0) / CH - mix(D.top, D.gate, 0.30)) * 0.9) < 0.018;
            const e = t - 2.2 - th[n] * 2.0;
            const on = clamp(e / 0.16);
            return [Math.max(0.012, first ? easeOut(span(t, 0.7, 1.3)) : 0, on * (1 + 0.4 * Math.exp(-Math.max(0, e) * 4))), 0];
        }
    }[mode];

    const cam = (t) => {
        const jolt = mode === "incident" && t > 1 ? 5 * Math.exp(-(t - 1) * 5) * Math.sin((t - 1) * 52) : 0;
        const z = mode === "resume"
            ? mix(1.10, 1, easeInOut(span(t, 1.7, 4.4)))
            : mode === "stop"
                ? 1 + 0.03 * smooth(span(t, 0, 5))
                : 1.0 + 0.025 * smooth(span(t, 0, 4.5));
        return {
            z,
            x: jolt,
            y: (compact ? -PH * 0.02 : -20) + jolt * 0.4 + (mode === "resume" ? mix(14, 0, easeInOut(span(t, 1.7, 4.4))) : 0)
        };
    };

    const P = (c, u, v) => [
        (u - D.cx) * PW * c.z + PX + D.cx * PW + c.x,
        (c.y + v * PH - PIC / 2) * c.z + PIC / 2
    ];

    function text(s, px, py, size, w, col, al, a = 1, ls = 0) {
        if (!s || a <= 0.002) return;
        x.globalAlpha = a;
        x.font = `${w} ${size}px ${FONT_FAMILY}`;
        if ("letterSpacing" in x) x.letterSpacing = `${ls}px`;
        x.textAlign = al;
        x.textBaseline = "alphabetic";
        x.fillStyle = col;
        x.fillText(s, px, py);
        if ("letterSpacing" in x) x.letterSpacing = "0px";
        x.globalAlpha = 1;
    }

    function para(s, px, py, size, lh, maxW, w, col, a) {
        if (!s || a <= 0.002) return;
        x.font = `${w} ${size}px ${FONT_FAMILY}`;
        let line = "";
        let k = 0;
        for (const word of s.split(" ")) {
            const next = line ? `${line} ${word}` : word;
            if (x.measureText(next).width > maxW && line) {
                text(line, px, py + lh * k++, size, w, col, "left", a);
                line = word;
                x.font = `${w} ${size}px ${FONT_FAMILY}`;
            } else {
                line = next;
            }
        }
        text(line, px, py + lh * k, size, w, col, "left", a);
    }

    return {
        T: { close: CLOSE },
        draw(t) {
            const c = cam(t);
            const wholeOpacity = clamp(
                (D.joinIn ? 1 : easeOut(span(t, 0, 0.45))) * (D.joinOut ? 1 : 1 - easeIn(span(t, DUR, CLOSE))),
                0, 1
            );
            if (cv.style) cv.style.opacity = String(wholeOpacity);
            const A = 1;
            const bad = mode === "incident" || mode === "stop";
            const col = mode === "incident" ? "#ff8d80" : mode === "stop" ? "#ffab6b" : "#8fe0b5";

            x.setTransform(R, 0, 0, R, 0, 0);
            x.clearRect(0, 0, W, H);
            x.save();
            x.globalAlpha = A;
            x.beginPath();
            x.roundRect(0, 0, W, H, 10);
            x.clip();
            x.fillStyle = "#070c18";
            x.fillRect(0, 0, W, H);

            const o = P(c, 0, 0);
            x.drawImage(img.night, o[0], o[1], PW * c.z, PH * c.z);

            const cold = mode === "incident"
                ? span(t, 1.1, 2.2) * 0.34
                : mode === "stop"
                    ? span(t, 1.2, 3.6) * 0.46
                    : mode === "fixed"
                        ? 0.34 * (1 - span(t, 0.8, 2))
                        : 0.46 * (1 - span(t, 2.2, 4.2));
            x.fillStyle = `rgba(4,8,18,${cold})`;
            x.fillRect(0, 0, W, H);

            const d = cd.data;
            for (let n = 0; n < N; n++) {
                const [b, r] = cellAt(n, t);
                const k = n * 4;
                d[k] = b * 255;
                d[k + 1] = b * 255 * (1 - 0.80 * r);
                d[k + 2] = b * 255 * (1 - 0.72 * r);
                d[k + 3] = 255;
            }
            cx.putImageData(cd, 0, 0);
            lx.globalCompositeOperation = "source-over";
            lx.drawImage(img.lit, 0, 0, lit.width, lit.height);
            lx.globalCompositeOperation = "multiply";
            lx.drawImage(cell, 0, 0, lit.width, lit.height);
            sx.globalCompositeOperation = "copy";
            sx.filter = "blur(3px)";
            sx.drawImage(lit, 0, 0, small.width, small.height);
            sx.filter = "none";

            const done = mode === "fixed"
                ? easeOut(span(t, 2.1, 2.8))
                : mode === "resume"
                    ? easeOut(span(t, 4.3, 5.1))
                    : 0;
            const pulse = done * Math.exp(-Math.max(0, t - (mode === "fixed" ? 2.4 : 4.7)) * 1.6);

            x.globalCompositeOperation = "lighter";
            x.drawImage(lit, o[0], o[1], PW * c.z, PH * c.z);
            x.globalAlpha = A * (0.5 + 0.28 * pulse);
            x.drawImage(small, o[0], o[1], PW * c.z, PH * c.z);
            x.globalAlpha = A;

            const crown = P(c, D.tx, D.top + 0.02);
            const mid = P(c, D.tx, 0.45);
            if (mode === "incident") {
                const k = span(t, 2.2, 2.9) * beat(t);
                const g = x.createRadialGradient(mid[0], mid[1], 0, mid[0], mid[1], 340);
                g.addColorStop(0, `rgba(255,50,36,${0.17 * k})`);
                g.addColorStop(1, "rgba(255,50,36,0)");
                x.fillStyle = g;
                x.fillRect(0, 0, W, H);
            }
            if (done > 0) {
                const g = x.createLinearGradient(0, crown[1] + 70, 0, crown[1] - 120);
                g.addColorStop(0, "rgba(255,205,120,0)");
                g.addColorStop(0.3, `rgba(255,214,140,${0.13 * done + 0.16 * pulse})`);
                g.addColorStop(1, "rgba(255,214,140,0)");
                x.save();
                x.filter = "blur(14px)";
                x.fillStyle = g;
                const hw = D.tw * PW / 2;
                x.beginPath();
                x.moveTo(crown[0] - hw, crown[1] + 70);
                x.lineTo(crown[0] + hw, crown[1] + 70);
                x.lineTo(crown[0] + hw * 2.6, crown[1] - 120);
                x.lineTo(crown[0] - hw * 2.6, crown[1] - 120);
                x.fill();
                x.restore();
            }

            x.globalCompositeOperation = "source-over";
            if (compact) {
                const v = x.createLinearGradient(0, PIC - 74, 0, PIC - 2);
                v.addColorStop(0, "rgba(7,12,24,0)");
                v.addColorStop(1, "rgba(7,12,24,1)");
                x.fillStyle = v;
                x.fillRect(0, PIC - 74, W, H - PIC + 74);
            } else {
                const v = x.createLinearGradient(470 + S, 0, 712 + S, 0);
                v.addColorStop(0, "rgba(7,12,24,0)");
                v.addColorStop(0.35, "rgba(7,12,24,.30)");
                v.addColorStop(0.7, "rgba(7,12,24,.80)");
                v.addColorStop(1, "rgba(7,12,24,1)");
                x.fillStyle = v;
                x.fillRect(470 + S, 0, W - 470 - S, H);
            }

            gx.setTransform(R, 0, 0, R, 0, 0);
            gx.clearRect(0, 0, W, H);
            gx.globalCompositeOperation = "lighter";
            gx.lineCap = "round";
            const h = P(c, hit[0], hit[1]);

            if (mode === "incident") {
                const bursts = [0.72, 0.98, 1.42];
                for (let bi = 0; bi < bursts.length; bi++) {
                    const q = t - bursts[bi];
                    if (q < 0 || q > 1.2) continue;
                    const f = Math.exp(-q * 13);
                    const g = gx.createRadialGradient(h[0], h[1], 0, h[0], h[1], 130);
                    g.addColorStop(0, `rgba(205,228,255,${0.9 * f})`);
                    g.addColorStop(0.25, `rgba(130,180,255,${0.35 * f})`);
                    g.addColorStop(1, "rgba(110,160,255,0)");
                    gx.fillStyle = g;
                    gx.fillRect(h[0] - 130, h[1] - 130, 260, 260);
                    sparks.forEach((m, i) => {
                        if ((i % 3) !== bi || q > m.l) return;
                        const pos = (z) => [h[0] + m.vx * z, h[1] + m.vy * z + 190 * z * z];
                        const a = pos(q);
                        const b = pos(Math.max(0, q - 0.05));
                        gx.strokeStyle = `rgba(255,226,180,${(1 - q / m.l) ** 1.3})`;
                        gx.lineWidth = m.s * 1.3;
                        gx.beginPath();
                        gx.moveTo(b[0], b[1]);
                        gx.lineTo(a[0], a[1]);
                        gx.stroke();
                    });
                }
            }

            if (mode === "fixed" || mode === "resume") {
                const t0 = mode === "fixed" ? 0.75 : 2.2;
                const dur = mode === "fixed" ? 1.25 : 2.0;
                const p = span(t, t0, t0 + dur);
                if (p > 0 && p < 1) {
                    const y = mix(D.base - 0.06, D.top, p);
                    const a = P(c, D.tx - D.tw * 0.62, y);
                    const b = P(c, D.tx + D.tw * 0.62, y);
                    const k = Math.sin(Math.PI * p) ** 0.5;
                    const g = gx.createLinearGradient(a[0], 0, b[0], 0);
                    g.addColorStop(0, "rgba(255,220,150,0)");
                    g.addColorStop(0.5, `rgba(255,240,205,${0.75 * k})`);
                    g.addColorStop(1, "rgba(255,220,150,0)");
                    gx.fillStyle = g;
                    gx.fillRect(a[0], a[1] - 1, b[0] - a[0], 2);
                }
                if (done > 0) {
                    for (const m of embers) {
                        const q = t - (mode === "fixed" ? 2.2 : 4.4) - m.l;
                        if (q < 0 || q > 1.9) continue;
                        const p2 = q / 1.9;
                        const ex = crown[0] + m.x * D.tw * PW * 0.6 + Math.sin(q * 2 + m.ph) * 9 + m.x * 22 * p2;
                        const ey = crown[1] + 70 - 150 * m.v * easeOut(p2);
                        gx.fillStyle = `rgba(255,222,150,${0.9 * Math.sin(Math.PI * p2)})`;
                        gx.beginPath();
                        gx.arc(ex, ey, m.s, 0, 7);
                        gx.fill();
                    }
                }
            }

            bx.globalCompositeOperation = "copy";
            bx.filter = "blur(4px)";
            bx.drawImage(fx, 0, 0, blur.width, blur.height);
            bx.filter = "none";
            x.globalCompositeOperation = "lighter";
            x.drawImage(fx, 0, 0, W, H);
            x.drawImage(blur, 0, 0, W, H);
            x.globalCompositeOperation = "source-over";

            const sh = x.createLinearGradient(0, 0, 0, 70);
            sh.addColorStop(0, "rgba(5,9,20,.75)");
            sh.addColorStop(1, "rgba(5,9,20,0)");
            x.fillStyle = sh;
            x.fillRect(0, 0, W, 70);
            x.restore();

            text(D.name || "내 기업", 26, 38, 21, 800, "#f4efe2", "left", A);

            const at = { incident: 1.25, fixed: 1.5, stop: 1.5, resume: 3.0 }[mode] || 1.25;
            const p = A * easeOut(span(t, at, at + 0.45));
            const p2 = A * easeOut(span(t, at + 0.35, at + 0.8));
            const L = compact ? 20 : 770 + S;
            const MW = compact ? W - 40 : Math.min(568, W - L - 24);

            if (compact) {
                text(D.chip, L, PIC + 10, 13, 800, col, "left", p);
                text(D.title, L, PIC + 38, W < 460 ? 22 : 26, 800, "#f7f1e2", "left", p);
                para(D.sub, L, PIC + 62, 14, 20, MW, 600, "#c9cfdb", p2);
                return;
            }

            x.font = `800 15px ${FONT_FAMILY}`;
            const cw = x.measureText(D.chip || "").width + 30;
            x.globalAlpha = p;
            x.strokeStyle = col;
            x.lineWidth = 1.4;
            x.beginPath();
            x.roundRect(L, 50, cw, 28, 14);
            x.stroke();
            x.globalAlpha = 1;
            text(D.chip, L + cw / 2, 69, 15, 800, col, "center", p);

            x.save();
            x.shadowColor = bad ? "rgba(255,110,90,.35)" : "rgba(110,230,170,.4)";
            x.shadowBlur = 18 * R;
            text(D.title, L + (1 - p) * 18, 130, 40, 800, "#f9f3e4", "left", p, -0.5);
            x.restore();
            para(D.sub, L, 166, 18, 27, MW, 600, "#cdd3de", p2);

            if (D.say && img.face) {
                const q = A * easeOut(span(t, at + 1.0, at + 1.5));
                const cy = 228;
                x.save();
                x.globalAlpha = q;
                x.beginPath();
                x.arc(L + 27, cy, 27, 0, 7);
                x.clip();
                x.drawImage(img.face, L, cy - 27, 54, 54);
                x.restore();
                x.globalAlpha = q;
                x.strokeStyle = "#ffd27a";
                x.lineWidth = 1.5;
                x.beginPath();
                x.arc(L + 27, cy, 27, 0, 7);
                x.stroke();
                x.globalAlpha = 1;
                text(D.who || "운영 담당 비서", L + 70, cy - 7, 14, 700, "#ffd27a", "left", q);
                text(D.say, L + 70, cy + 17, 18, 600, "#f3eee2", "left", q);
            } else if (D.say) {
                const q = A * easeOut(span(t, at + 1.0, at + 1.5));
                text(D.who || "운영 담당 비서", L, 221, 14, 700, "#ffd27a", "left", q);
                text(D.say, L, 245, 18, 600, "#f3eee2", "left", q);
            } else if (D.next) {
                text(D.next, L, H - 34, 17, 700, col, "left", A * easeOut(span(t, at + 0.8, at + 1.2)));
            }
        }
    };
}

export function buildCrisisStageData(crisis, { joinIn = false, joinOut = false, endDim = false } = {}) {
    const lv = Math.max(1, Math.min(5, Number(crisis.hqLevel || 1)));
    const layout = HQ_STAGE_LAYOUT[lv] || HQ_STAGE_LAYOUT[1];
    return {
        ...layout,
        mode: crisis.mode,
        name: crisis.name || document.querySelector(".company-band-name h2")?.textContent?.trim() || "내 기업",
        chip: crisis.chip || "",
        title: crisis.title || "",
        sub: crisis.sub || "",
        next: crisis.next || "",
        who: crisis.who || "",
        say: crisis.say || "",
        joinIn,
        joinOut,
        endDim
    };
}
