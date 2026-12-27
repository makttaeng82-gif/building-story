import { clamp, easeIn, easeInOut, easeOut, mix, span } from "./scene-kit.js?v=1";

/*
 * 기업 정산일·신기록 무대 렌더러.
 * 경과 시간 t(초) 하나로 사옥 야경, 창문 점등, 비단 빛줄기, 장부, 신기록 폭죽을 전부 그린다.
 * 시안(stage.js)의 색·시간·움직임·글자 크기를 그대로 유지한다.
 */

export const HQ_STAGE_LAYOUT = {
    1: { cx: 0.52, tx: 0.61, tw: 0.24, top: 0.08, base: 0.88, gate: 0.80 },
    2: { cx: 0.50, tx: 0.53, tw: 0.17, top: 0.08, base: 0.90, gate: 0.84 },
    3: { cx: 0.50, tx: 0.36, tw: 0.14, top: 0.07, base: 0.86, gate: 0.82 },
    4: { cx: 0.45, tx: 0.535, tw: 0.16, top: 0.08, base: 0.86, gate: 0.80 },
    5: { cx: 0.485, tx: 0.50, tw: 0.11, top: 0.08, base: 0.90, gate: 0.72 }
};

const GREEN = "#8fe0b5";
const ORANGE = "#ffab6b";
const RED_UNPAID = "#ff8a80";
const FONT_FAMILY = "'Pretendard Variable', Pretendard, 'Malgun Gothic', sans-serif";

const smooth = (p) => p * p * (3 - 2 * p);

function createRng(seed) {
    let s = seed | 0;
    return () => {
        s = (Math.imul(s ^ (s >>> 15), 1 | s) + 0x6D2B79F5) | 0;
        return ((s ^ (s >>> 14)) >>> 0) / 4294967296;
    };
}

function makeCanvas(w, h) {
    const c = document.createElement("canvas");
    c.width = Math.max(1, Math.ceil(w));
    c.height = Math.max(1, Math.ceil(h));
    return c;
}

/** 서버 MoneyText.format과 동일한 게임 금액 표기 ("45조7166억원", "3조5473억원"). */
export function formatStageMoney(amount) {
    if (!Number.isFinite(amount)) return "0원";
    const abs = Math.floor(Math.abs(amount));
    if (abs === 0) return "0원";
    const jo = Math.floor(abs / 1e12);
    const eok = Math.floor((abs % 1e12) / 1e8);
    const man = Math.floor((abs % 1e8) / 1e4);
    if (jo > 0) return `${jo}조${eok ? `${eok}억` : ""}원`;
    if (eok > 0) return `${eok}억${man ? `${man}만` : ""}원`;
    if (man > 0) return `${man}만원`;
    return `${abs}원`;
}

/**
 * 무대 렌더러 생성.
 * @param {HTMLCanvasElement} cv - `_w`, `_h` 논리 크기가 설정된 대상 캔버스
 * @param {{ night: HTMLImageElement, lit: HTMLImageElement }} img - 불 꺼진 사옥과 창문 불빛 그림
 * @param {object} D - 무대 데이터 (HQ_STAGE_LAYOUT + name, period, open, net, in, out, inSum, outSum, rec?)
 * @param {number} R - 디바이스 픽셀 배율
 */
export function makeSettlementStage(cv, img, D, R = 2) {
    const W = cv._w;
    const H = cv._h;
    const ctx = cv.getContext("2d");
    const compact = W < 1120;
    const S = W - 1369;
    const rnd = createRng(7);

    // 넓은 화면은 왼쪽 사옥·오른쪽 장부, 좁은 화면은 위 사옥·아래 합계
    const PIC = compact ? H - 112 : H;
    const PW = compact ? Math.max(W * 1.02, (PIC * 1.34 * 1200) / 675) : 740;
    const PH = (PW * 675) / 1200;
    const PX = compact ? clamp((W - PW) / 2 - (D.tx - 0.5) * PW * 0.6, W - PW, 0) : -24 + S * 0.35;

    const litCanvas = makeCanvas(PW * R, PH * R);
    const lx = litCanvas.getContext("2d");
    const smallCanvas = makeCanvas(PW / 3, PH / 3);
    const sx = smallCanvas.getContext("2d");

    const lightsCanvas = makeCanvas(W * R, H * R);
    const gx = lightsCanvas.getContext("2d");
    const blurCanvas = makeCanvas(W / 3, H / 3);
    const bx = blurCanvas.getContext("2d");

    const CW = 150;
    const CH = 84;
    const cellCanvas = makeCanvas(CW, CH);
    const cx = cellCanvas.getContext("2d");
    const cellData = cx.createImageData(CW, CH);
    const th = new Float32Array(CW * CH);
    const r2 = new Float32Array(CW * CH);
    for (let j = 0; j < CH; j++) {
        for (let i = 0; i < CW; i++) {
            const n = j * CW + i;
            const y = j / CH;
            th[n] = clamp((D.base - y) / (D.base - D.top)) * 0.80 + rnd() * 0.17;
            r2[n] = rnd();
        }
    }

    const T = { in0: 0.55, inGap: 0.34, out0: 2.35, outGap: 0.24, sum: 3.75, rec: 5.35, end: 6.2, close: 6.65 };
    if (D.rec) {
        T.end = T.rec + 4.1;
        T.close = T.end + 0.45;
    }

    const L0 = 770 + S;
    const L1 = 1034 + S;
    const O0 = 1082 + S;
    const O1 = 1338 + S;
    const ROW = 33;
    const TOP = 64;

    const flows = [];
    const safeInSum = Math.max(1, D.inSum || 0);
    const safeOutSum = Math.max(1, D.outSum || 0);
    (D.in || []).forEach((it, k) => {
        flows.push({
            dir: 1,
            at: T.in0 + k * T.inGap + 0.16,
            dur: 0.95,
            y: TOP + 34 + k * ROW - 6,
            w: clamp(0.55 + (it.v / safeInSum) * 1.1, 0.6, 1.4)
        });
    });

    const exits = [[-46, 0.60, 0.34], [-46, 0.50, 0.55], [-46, 0.68, 0.72], [-46, 0.42, 0.2]];
    (D.out || []).forEach((it, k) => {
        if (it.unpaid) return;
        flows.push({
            dir: -1,
            at: T.out0 + k * T.outGap,
            dur: 0.95,
            to: exits[k % 4],
            w: clamp(0.7 + (it.v / safeOutSum) * 1.2, 0.75, 1.4)
        });
    });

    flows.forEach((f) => {
        f.p = Array.from({ length: 70 }, () => ({
            late: rnd() ** 1.3 * 0.42,
            off: rnd() * 2 - 1,
            ph: rnd() * 6.3,
            sz: 0.5 + rnd() ** 3 * 1.9,
            sp: 0.85 + rnd() * 0.3
        }));
    });

    const embers = Array.from({ length: 60 }, () => ({
        x: rnd() * 2 - 1,
        l: rnd() * 1.5,
        s: 0.4 + rnd() ** 2 * 1.4,
        v: 0.5 + rnd() * 0.8,
        ph: rnd() * 6
    }));

    const HUES = [[255, 190, 84], [255, 120, 96], [92, 226, 164], [255, 214, 140], [110, 170, 255]];
    const sky = compact
        ? [[0.22, 0.36], [0.80, 0.30], [0.36, 0.20], [0.70, 0.46], [0.16, 0.24], [0.86, 0.18], [0.5, 0.16], [0.26, 0.44], [0.74, 0.26]]
        : [[0.10, 0.40], [0.395, 0.34], [0.17, 0.22], [0.35, 0.17], [0.06, 0.24], [0.43, 0.50], [0.13, 0.46], [0.36, 0.30], [0.21, 0.36]];

    const shells = D.rec
        ? sky.map(([u, v], i) => ({
            x: u * W,
            y: v * PIC,
            at: T.rec + 0.1 + i * 0.31 + (i % 3) * 0.07,
            c: HUES[i % 5],
            c2: HUES[(i + 1) % 5],
            R: (compact ? 56 : 80) * (0.8 + rnd() * 0.45),
            p: Array.from({ length: 190 }, (_, k) => {
                const a = rnd() * 6.283;
                const z = Math.sqrt(1 - (rnd() * 2 - 1) ** 2);
                return {
                    dx: Math.cos(a) * z,
                    dy: Math.sin(a) * z,
                    f: 0.82 + rnd() * 0.3,
                    l: 1 + rnd() * 0.75,
                    ph: rnd() * 6,
                    s: 0.5 + rnd() * 0.8,
                    in: k % 4 === 0
                };
            })
        }))
        : [];

    const cam = (t) => {
        const up = easeInOut(span(t, 0.35, 2.5));
        const z = mix(1.14, 1, easeInOut(span(t, 0, 2.8))) + 0.012 * smooth(span(t, 3.7, 6.6));
        return {
            z,
            y: compact ? mix(-(PH - PIC) * 0.95, -PH * 0.02, up) : mix(-(PH - H) + 2, -20, up)
        };
    };

    const project = (c, u, v) => [
        (PX + u * PW - D.cx * PW - PX) * c.z + PX + D.cx * PW,
        (c.y + v * PH - PIC / 2) * c.z + PIC / 2
    ];

    const bezier = (a, b, c, d, k) => {
        const m = 1 - k;
        return [
            m * m * m * a[0] + 3 * m * m * k * b[0] + 3 * m * k * k * c[0] + k * k * k * d[0],
            m * m * m * a[1] + 3 * m * m * k * b[1] + 3 * m * k * k * c[1] + k * k * k * d[1]
        ];
    };

    function drawText(s, px, py, size, weight, col, align, alpha = 1, ls = 0) {
        ctx.globalAlpha = alpha;
        ctx.font = `${weight} ${size}px ${FONT_FAMILY}`;
        ctx.letterSpacing = `${ls}px`;
        ctx.textAlign = align;
        ctx.textBaseline = "alphabetic";
        ctx.fillStyle = col;
        ctx.fillText(s, px, py);
        ctx.letterSpacing = "0px";
        ctx.globalAlpha = 1;
    }

    return {
        T,
        draw(t) {
            const c = cam(t);
            const open = easeOut(span(t, 0, 0.45));
            const shut = easeIn(span(t, T.end, T.close));
            const baseAlpha = open * (1 - shut);

            ctx.setTransform(R, 0, 0, R, 0, 0);
            ctx.clearRect(0, 0, W, H);
            ctx.save();
            ctx.globalAlpha = baseAlpha;
            ctx.beginPath();
            ctx.roundRect(0, 0, W, H, 10);
            ctx.clip();
            ctx.fillStyle = "#070c18";
            ctx.fillRect(0, 0, W, H);

            // 1) 불 꺼진 사옥
            const o = project(c, 0, 0);
            ctx.drawImage(img.night, o[0], o[1], PW * c.z, PH * c.z);

            // 2) 창문: 아래층부터 켜지고, 나갈 때 띄엄띄엄 꺼졌다가, 돈이 남으면 다시 전부 켜진다
            const good = D.net >= 0 && !(D.unpaidAmount > 0);
            const up = smooth(span(t, T.in0 + 0.75, T.out0 + 0.05));
            const dim = smooth(span(t, T.out0 + 0.25, T.sum - 0.05));
            const fin = good ? easeOut(span(t, T.sum, T.sum + 0.7)) : 0;
            const lv = up * 1.08;
            const data = cellData.data;
            for (let n = 0; n < th.length; n++) {
                let b = clamp((lv - th[n]) / 0.05);
                const fl = b > 0 && b < 1 ? 0.6 + 0.4 * Math.sin(t * 70 + n) : 1;
                b *= fl;
                const cut = clamp((dim * (good ? 0.62 : 0.93) - r2[n]) / 0.06) * (1 - clamp((fin * 1.1 - th[n] * 0.9) / 0.1));
                b *= 1 - 0.9 * cut;
                const g = b * 255;
                data[n * 4] = g;
                data[n * 4 + 1] = g;
                data[n * 4 + 2] = g;
                data[n * 4 + 3] = 255;
            }
            cx.putImageData(cellData, 0, 0);
            lx.globalCompositeOperation = "source-over";
            lx.drawImage(img.lit, 0, 0, litCanvas.width, litCanvas.height);
            lx.globalCompositeOperation = "multiply";
            lx.imageSmoothingEnabled = true;
            lx.drawImage(cellCanvas, 0, 0, litCanvas.width, litCanvas.height);
            sx.globalCompositeOperation = "copy";
            sx.filter = "blur(3px)";
            sx.drawImage(litCanvas, 0, 0, smallCanvas.width, smallCanvas.height);
            sx.filter = "none";

            ctx.globalCompositeOperation = "lighter";
            ctx.drawImage(litCanvas, o[0], o[1], PW * c.z, PH * c.z);
            const pulse = good ? Math.exp(-Math.max(0, t - T.sum - 0.35) * 1.6) * span(t, T.sum + 0.05, T.sum + 0.35) : 0;
            ctx.globalAlpha = baseAlpha * (0.50 + 0.28 * pulse);
            ctx.drawImage(smallCanvas, o[0], o[1], PW * c.z, PH * c.z);
            ctx.globalAlpha = baseAlpha;

            // 3) 돈이 남으면 사옥 위로 빛이 솟는다
            const crown = project(c, D.tx, D.top + 0.02);
            const gate = project(c, D.cx, D.gate);
            if (fin > 0) {
                const grad = ctx.createLinearGradient(0, crown[1] + 70, 0, crown[1] - 120);
                grad.addColorStop(0, "rgba(255,205,120,.0)");
                grad.addColorStop(0.3, `rgba(255,214,140,${0.13 * fin + 0.16 * pulse})`);
                grad.addColorStop(1, "rgba(255,214,140,0)");
                ctx.save();
                ctx.filter = "blur(14px)";
                ctx.fillStyle = grad;
                const hw = (D.tw * PW) / 2;
                ctx.beginPath();
                ctx.moveTo(crown[0] - hw, crown[1] + 70);
                ctx.lineTo(crown[0] + hw, crown[1] + 70);
                ctx.lineTo(crown[0] + hw * 2.6, crown[1] - 120);
                ctx.lineTo(crown[0] - hw * 2.6, crown[1] - 120);
                ctx.fill();
                ctx.restore();

                const rad = ctx.createRadialGradient(crown[0], crown[1] + 90, 0, crown[0], crown[1] + 90, 300);
                rad.addColorStop(0, `rgba(255,196,104,${0.09 * fin + 0.15 * pulse})`);
                rad.addColorStop(1, "rgba(255,196,104,0)");
                ctx.fillStyle = rad;
                ctx.fillRect(0, 0, W, H);
            }

            // 글자 자리의 어둠. 빛은 이 위에 얹어 경계가 생기지 않게 한다
            ctx.globalCompositeOperation = "source-over";
            if (compact) {
                const v = ctx.createLinearGradient(0, PIC - 74, 0, PIC - 2);
                v.addColorStop(0, "rgba(7,12,24,0)");
                v.addColorStop(1, "rgba(7,12,24,1)");
                ctx.fillStyle = v;
                ctx.fillRect(0, PIC - 74, W, H - PIC + 74);
            } else {
                const v = ctx.createLinearGradient(470 + S, 0, 712 + S, 0);
                v.addColorStop(0, "rgba(7,12,24,0)");
                v.addColorStop(0.35, "rgba(7,12,24,.30)");
                v.addColorStop(0.7, "rgba(7,12,24,.80)");
                v.addColorStop(1, "rgba(7,12,24,1)");
                ctx.fillStyle = v;
                ctx.fillRect(470 + S, 0, W - 470 - S, H);
            }

            // 4) 빛줄기 + 불꽃 + 신기록 폭죽
            ctx.globalCompositeOperation = "lighter";
            gx.setTransform(R, 0, 0, R, 0, 0);
            gx.clearRect(0, 0, W, H);
            gx.globalCompositeOperation = "lighter";
            gx.lineCap = "round";

            for (const f of flows) {
                const q = t - f.at;
                if (q < 0 || q > f.dur + 0.9) continue;
                let a, b, e, g;
                if (f.dir > 0) {
                    a = compact ? [W + 20, PIC * 0.18 + (f.y - 90) * 0.8] : [758 + S, f.y];
                    b = [a[0] - (compact ? W * 0.18 : 138), a[1] - 14];
                    e = [gate[0] + 190, gate[1] + 30 + (f.y - 100) * 0.35];
                    g = [gate[0] + 6, gate[1]];
                } else {
                    const z = project(c, 0, f.to[1]);
                    const s0 = project(c, D.tx - D.tw * 0.3, mix(D.top, D.gate, f.to[2]));
                    a = s0;
                    b = [s0[0] - 90, s0[1] - 46];
                    e = [f.to[0] + 150, z[1] - 34];
                    g = [f.to[0], z[1]];
                }
                const col = f.dir > 0 ? [150, 240, 190] : [255, 150, 80];
                const hot = f.dir > 0 ? [232, 255, 240] : [255, 226, 196];
                const tail = 0.62;
                const head = easeInOut(span(q, 0, f.dur)) * (1 + tail);

                const at = (k, off, ph) => {
                    const p = bezier(a, b, e, g, k);
                    const n = bezier(a, b, e, g, Math.min(1, k + 0.01));
                    const dx = n[0] - p[0];
                    const dy = n[1] - p[1];
                    const len = Math.hypot(dx, dy) || 1;
                    const w = (off + Math.sin(k * 7 + ph + t * 2.2) * 4) * Math.sin(Math.PI * clamp(k)) ** 0.75;
                    return [p[0] - (dy / len) * w, p[1] + (dx / len) * w];
                };
                const life = (k) => clamp(k * 9) * clamp((1 - k) * 14);

                for (let s = 0; s < 9; s++) {
                    const N = 48;
                    const hd = head - (s % 3) * 0.035 - (s > 5 ? 0.05 : 0);
                    const off = (s - 4) * 3.1 * f.w;
                    const ph = s * 1.7;
                    let pv = null;
                    for (let i = 0; i <= N; i++) {
                        const k = hd - tail * (1 - i / N);
                        if (k < 0 || k > 1) {
                            pv = null;
                            continue;
                        }
                        const pt = at(k, off, ph);
                        if (pv) {
                            const u = i / N;
                            const mid = 1 - Math.abs(s - 4) / 5.5;
                            gx.strokeStyle = `rgba(${s === 4 ? hot : col},${(s === 4 ? 0.95 : 0.55) * mid * u ** 1.6 * life(k)})`;
                            gx.lineWidth = (s === 4 ? 2.1 : 1.15) * f.w * (0.25 + 0.75 * u);
                            gx.beginPath();
                            gx.moveTo(pv[0], pv[1]);
                            gx.lineTo(pt[0], pt[1]);
                            gx.stroke();
                        }
                        pv = pt;
                    }
                }

                for (const m of f.p) {
                    const k0 = span(q, m.late, m.late + f.dur * m.sp);
                    if (k0 <= 0 || k0 >= 1) continue;
                    const k = easeInOut(k0) * 0.6 + k0 * 0.4;
                    const off = m.off * 17 * f.w;
                    const tl = 0.035 + 0.05 * Math.sin(Math.PI * k0);
                    let pv = at(Math.max(0, k - tl), off, m.ph);
                    for (let i = 1; i <= 5; i++) {
                        const pt = at(Math.max(0, k - tl * (1 - i / 5)), off, m.ph);
                        gx.strokeStyle = `rgba(${m.sz > 1.5 ? hot : col},${0.75 * (i / 5) ** 2 * life(k)})`;
                        gx.lineWidth = m.sz * 0.62 * (i / 5);
                        gx.beginPath();
                        gx.moveTo(pv[0], pv[1]);
                        gx.lineTo(pt[0], pt[1]);
                        gx.stroke();
                        pv = pt;
                    }
                    gx.fillStyle = `rgba(${hot},${0.9 * life(k)})`;
                    gx.beginPath();
                    gx.arc(pv[0], pv[1], m.sz * 0.55, 0, Math.PI * 2);
                    gx.fill();
                }

                if (f.dir > 0) {
                    const h = Math.exp(-(((q - f.dur * 0.9) / 0.22) ** 2));
                    if (h > 0.02) {
                        const r = gx.createRadialGradient(gate[0], gate[1], 0, gate[0], gate[1], 60);
                        r.addColorStop(0, `rgba(255,236,190,${0.26 * h})`);
                        r.addColorStop(0.4, `rgba(255,205,120,${0.10 * h})`);
                        r.addColorStop(1, "rgba(255,205,120,0)");
                        gx.fillStyle = r;
                        gx.fillRect(gate[0] - 70, gate[1] - 70, 140, 140);
                    }
                }
            }

            if (good && t > T.sum) {
                for (const m of embers) {
                    const q = t - T.sum - 0.1 - m.l;
                    if (q < 0 || q > 1.9) continue;
                    const p = q / 1.9;
                    const ex = crown[0] + m.x * D.tw * PW * 0.6 + Math.sin(q * 2 + m.ph) * 9 + m.x * 22 * p;
                    const ey = crown[1] + 70 - 150 * m.v * easeOut(p);
                    gx.fillStyle = `rgba(255,222,150,${0.9 * Math.sin(Math.PI * p)})`;
                    gx.beginPath();
                    gx.arc(ex, ey, m.s, 0, Math.PI * 2);
                    gx.fill();
                }
            }

            for (const h of shells) {
                const upDur = 0.42;
                const q = t - h.at - upDur;
                if (q < 0 && q > -upDur) {
                    const p = easeOut(1 + q / upDur);
                    const y0 = PIC * 0.92;
                    const g = gx.createLinearGradient(0, mix(y0, h.y, p), 0, mix(y0, h.y, Math.max(0, p - 0.3)));
                    g.addColorStop(0, `rgba(255,240,210,${0.85 * (1 - p * 0.5)})`);
                    g.addColorStop(1, `rgba(${h.c},0)`);
                    gx.strokeStyle = g;
                    gx.lineWidth = 1.5;
                    gx.beginPath();
                    gx.moveTo(h.x, mix(y0, h.y, p));
                    gx.lineTo(h.x, mix(y0, h.y, Math.max(0, p - 0.3)));
                    gx.stroke();
                }
                if (q < 0 || q > 1.9) continue;
                const fl = Math.exp(-q * 7);
                const g = gx.createRadialGradient(h.x, h.y, 0, h.x, h.y, h.R * 2.4);
                g.addColorStop(0, `rgba(${h.c},${0.34 * fl + 0.10 * Math.exp(-q * 1.8)})`);
                g.addColorStop(1, `rgba(${h.c},0)`);
                gx.fillStyle = g;
                gx.fillRect(h.x - h.R * 2.4, h.y - h.R * 2.4, h.R * 4.8, h.R * 4.8);

                const pos = (m, z) => {
                    const e = (1 - Math.exp(-3.6 * z)) * h.R * m.f * (m.in ? 0.55 : 1);
                    return [h.x + m.dx * e, h.y + m.dy * e + 15 * z * z];
                };
                for (const m of h.p) {
                    const z = q / m.l;
                    if (z >= 1) continue;
                    const al = (1 - z) ** 1.5 * (q > 0.7 ? 0.55 + 0.45 * Math.sin(t * 34 + m.ph) : 1);
                    let pv = pos(m, Math.max(0, q - 0.30));
                    for (let i = 1; i <= 4; i++) {
                        const pt = pos(m, Math.max(0, q - 0.30 * (1 - i / 4)));
                        gx.strokeStyle = `rgba(${m.in ? h.c2 : h.c},${al * (i / 4) ** 2 * 0.9})`;
                        gx.lineWidth = m.s * 1.25 * (i / 4);
                        gx.beginPath();
                        gx.moveTo(pv[0], pv[1]);
                        gx.lineTo(pt[0], pt[1]);
                        gx.stroke();
                        pv = pt;
                    }
                }
            }

            bx.globalCompositeOperation = "copy";
            bx.filter = "blur(4px)";
            bx.drawImage(lightsCanvas, 0, 0, blurCanvas.width, blurCanvas.height);
            bx.filter = "none";

            ctx.drawImage(lightsCanvas, 0, 0, W, H);
            ctx.drawImage(blurCanvas, 0, 0, W, H);
            ctx.globalAlpha = 0.7 * baseAlpha;
            ctx.drawImage(blurCanvas, 0, 0, W, H);
            ctx.globalCompositeOperation = "source-over";
            ctx.globalAlpha = baseAlpha;

            const sh = ctx.createLinearGradient(0, 0, 0, 70);
            sh.addColorStop(0, "rgba(5,9,20,.75)");
            sh.addColorStop(1, "rgba(5,9,20,0)");
            ctx.fillStyle = sh;
            ctx.fillRect(0, 0, W, 70);
            ctx.restore();

            // 6) 글자
            ctx.save();
            const A = baseAlpha;
            const rp = D.rec ? easeOut(span(t, T.rec + 0.12, T.rec + 0.6)) : 0;
            const A2 = A * (D.rec ? 1 - smooth(span(t, T.rec - 0.2, T.rec + 0.12)) : 1);

            drawText(D.name, 26, 38, 21, 800, "#f4efe2", "left", A);
            ctx.font = `800 21px ${FONT_FAMILY}`;
            const nw = ctx.measureText(D.name).width;
            drawText(D.period, 26 + nw + 12, 38, 15, 600, "#c3cad8", "left", A);

            const drawList = (rows, l, r, title, col, at0, gap, sign) => {
                const a = A2 * easeOut(span(t, at0 - 0.15, at0 + 0.2));
                drawText(title, l, TOP - 22, 15, 700, "#b9c1d1", "left", a);
                const got = rows.reduce((acc, it, k) => acc + (it.unpaid ? 0 : it.v * easeOut(span(t, at0 + k * gap, at0 + k * gap + 0.5))), 0);
                if (got >= 1e4) {
                    drawText(sign + formatStageMoney(got), r, TOP - 22, 17, 800, col, "right", a);
                }
                ctx.globalAlpha = a * 0.5;
                ctx.fillStyle = col;
                ctx.fillRect(l, TOP - 11, (r - l) * easeOut(span(t, at0 - 0.1, at0 + 0.45)), 1);
                ctx.globalAlpha = 1;
                rows.forEach((it, k) => {
                    const q = t - at0 - k * gap;
                    const p = easeOut(span(q, 0, 0.32));
                    if (p <= 0) return;
                    const yy = TOP + 18 + k * ROW;
                    const dx = (1 - p) * (sign === "+" ? 26 : -26);
                    const hot = Math.exp(-Math.max(0, q - 0.1) * 4);
                    const itemCol = it.unpaid ? RED_UNPAID : col;
                    const itemSign = it.unpaid ? "" : sign;
                    drawText(it.n, l + dx, yy, 17, it.unpaid ? 700 : 600, it.unpaid ? RED_UNPAID : "#e6eaf2", "left", A2 * p);
                    ctx.save();
                    if (hot > 0.05) {
                        ctx.shadowColor = itemCol;
                        ctx.shadowBlur = 22 * hot * R;
                    }
                    drawText(itemSign + formatStageMoney(it.v), r + dx, yy, 19, 800, itemCol, "right", A2 * p);
                    ctx.restore();
                });
            };

            if (compact) {
                if (rp > 0) {
                    const y = PIC + 31;
                    drawText("신기록", 20, y - 21, 13, 800, "#ffd27a", "left", A * rp);
                    drawText(D.rec.title, 66, y - 21, 13, 700, "#f3ead6", "left", A * rp);
                    drawText(D.rec.value, 20, y + 2, W < 460 ? 20 : 24, 800, "#ffe6ae", "left", A * rp);
                    if (W >= 460) {
                        drawText(D.rec.sub, W - 20, y + 2, 14, 600, "#c9cfdb", "right", A * rp);
                    }
                }
                const m = 20;
                const mid = W / 2 + 8;
                const sumUp = (rows, at0, gap) => rows.reduce((n, it, k) => n + (it.unpaid ? 0 : it.v * easeOut(span(t, at0 + k * gap, at0 + k * gap + 0.5))), 0);
                const fs = W < 460 ? 16 : 19;
                const gi = sumUp(D.in || [], T.in0, T.inGap);
                const go = sumUp(D.out || [], T.out0, T.outGap);
                const ai = A2 * easeOut(span(t, T.in0 - 0.15, T.in0 + 0.2));
                const ao = A2 * easeOut(span(t, T.out0 - 0.15, T.out0 + 0.2));
                const y1 = PIC + 31;

                drawText("받은 돈", m, y1 - 21, 13, 700, "#b9c1d1", "left", ai);
                if (gi >= 1e4) drawText("+" + formatStageMoney(gi), m, y1, fs, 800, GREEN, "left", ai);
                const outTitle = D.unpaidAmount > 0 ? `낸 돈 · 못 낸 돈 ${formatStageMoney(D.unpaidAmount)}` : "낸 돈";
                drawText(outTitle, mid, y1 - 21, 13, 700, D.unpaidAmount > 0 ? RED_UNPAID : "#b9c1d1", "left", ao);
                if (go >= 1e4) drawText("-" + formatStageMoney(go), mid, y1, fs, 800, ORANGE, "left", ao);

                const p = easeOut(span(t, T.sum, T.sum + 0.42));
                if (p > 0) {
                    const col = good ? GREEN : ORANGE;
                    const y2 = H - 20;
                    const label = D.unpaidAmount > 0
                        ? "못 낸 돈이 남았습니다"
                        : good ? "이번 달 남은 돈" : "이번 달 모자란 돈";
                    drawText(label, m, y2 - 34, 14, 700, D.unpaidAmount > 0 ? RED_UNPAID : "#dfe5ef", "left", A * p);
                    ctx.save();
                    ctx.shadowColor = good ? "rgba(110,230,170,.65)" : "rgba(255,140,70,.5)";
                    ctx.shadowBlur = (8 + 28 * Math.exp(-(t - T.sum) * 2.2)) * R;
                    const netStr = D.net === 0 ? "0원" : (D.net > 0 ? "+" : "-") + formatStageMoney(Math.abs(D.net) * mix(0.86, 1, easeOut(span(t, T.sum, T.sum + 0.6))));
                    drawText(netStr, m, y2, W < 460 ? 30 : 36, 800, col, "left", A * p, -0.5);
                    ctx.restore();
                }
                ctx.restore();
                return;
            }

            drawList(D.in || [], L0, L1, "받은 돈", GREEN, T.in0, T.inGap, "+");
            drawList(D.out || [], O0, O1, "낸 돈", ORANGE, T.out0, T.outGap, "-");

            if (rp > 0) {
                const k = 1 + 0.10 * (1 - rp);
                ctx.globalAlpha = A * rp;
                const pw = 78;
                ctx.strokeStyle = "#ffd27a";
                ctx.lineWidth = 1.4;
                ctx.beginPath();
                ctx.roundRect(L0, 38, pw, 27, 14);
                ctx.stroke();
                ctx.globalAlpha = 1;
                drawText("신기록", L0 + pw / 2, 57, 15, 800, "#ffd27a", "center", A * rp);
                drawText(D.rec.title, L0 + pw + 13, 58, 18, 700, "#f3ead6", "left", A * rp);
                ctx.save();
                ctx.translate(L0, 124);
                ctx.scale(k, k);
                const gg = ctx.createLinearGradient(0, -44, 0, 6);
                gg.addColorStop(0, "#fff6dc");
                gg.addColorStop(1, "#ffc861");
                ctx.shadowColor = "rgba(255,196,96,.6)";
                ctx.shadowBlur = (10 + 30 * Math.exp(-(t - T.rec - 0.1) * 1.8)) * R;
                drawText(D.rec.value, 0, 0, 52, 800, gg, "left", A * rp, -0.5);
                ctx.restore();
                drawText(D.rec.sub, L0, 160, 17, 600, "#c9cfdb", "left", A * easeOut(span(t, T.rec + 0.45, T.rec + 0.85)));
            }

            // 7) 법인현금과 이번 달 남은 돈 / 모자란 돈
            const c1 = (D.in || []).reduce((acc, it, k) => acc + it.v * easeOut(span(t, T.in0 + k * T.inGap + 0.7, T.in0 + k * T.inGap + 1.25)), 0);
            const c2 = (D.out || []).reduce((acc, it, k) => acc + (it.unpaid ? 0 : it.v * easeOut(span(t, T.out0 + k * T.outGap, T.out0 + k * T.outGap + 0.6))), 0);
            const nowCash = t >= T.sum ? D.open + D.net : Math.max(0, D.open + c1 - c2);
            const ba = A * easeOut(span(t, 0.3, 0.6));
            const by = H - 28;
            ctx.globalAlpha = ba * 0.16;
            ctx.fillStyle = "#fff";
            ctx.fillRect(L0, by - 62, O1 - L0, 1);
            ctx.globalAlpha = 1;
            drawText("법인현금", L0, by - 32, 15, 600, "#b9c1d1", "left", ba);
            drawText(formatStageMoney(nowCash), L0, by, 25, 800, "#fff6e0", "left", ba);

            const s = span(t, T.sum, T.sum + 0.42);
            if (s > 0) {
                const p = easeOut(s);
                const col = good ? GREEN : ORANGE;
                const k = 1 + 0.16 * (1 - p);
                const sumLabel = D.unpaidAmount > 0
                    ? "못 낸 돈이 남았습니다"
                    : good ? "이번 달 남은 돈" : "이번 달 모자란 돈";
                drawText(sumLabel, O1, by - 41, 16, 700, D.unpaidAmount > 0 ? RED_UNPAID : "#dfe5ef", "right", A * p);
                ctx.save();
                ctx.translate(O1, by);
                ctx.scale(k, k);
                const netStr = D.net === 0 ? "0원" : (D.net > 0 ? "+" : "-") + formatStageMoney(Math.abs(D.net) * mix(0.86, 1, easeOut(span(t, T.sum, T.sum + 0.6))));
                ctx.shadowColor = good ? "rgba(110,230,170,.65)" : "rgba(255,140,70,.5)";
                ctx.shadowBlur = (10 + 34 * Math.exp(-(t - T.sum) * 2.2)) * R;
                drawText(netStr, 0, 3, 44, 800, col, "right", A * p, -0.5);
                ctx.restore();
            }
            ctx.restore();
        }
    };
}
