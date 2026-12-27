import { easeIn, easeInOut, easeOut, isSceneEnabled, mix, reducedMotion, span } from "./scene-kit.js?v=1";

/*
 * 올해의 AI 기업 시상식.
 *
 * 4위와 3위를 부른 뒤 남은 두 회사 이름이 뜨고, 헤매던 조명이 가운데로 모이면 트로피와 함께 대상이 나온다.
 * 무대를 누르면 발표로 바로 넘어간다.
 */
const FOURTH = 0.9;
const THIRD = 1.9;
const CALL = 3;
const REVEAL = 5.4;
const WORDS = REVEAL + 1.5;
const SECOND = REVEAL + 1.1;
const END = REVEAL + 7;
const PAPER_COLORS = [[233, 196, 110], [246, 236, 212], [201, 152, 62], [120, 150, 190]];

const VERTEX = `#version 300 es
in vec2 p; out vec2 uv; void main(){ uv=p; gl_Position=vec4(p,0.,1.); }`;
/* 금빛 우승컵을 광선으로 더듬어 그린다. 둘레의 조명 띠가 비쳐 금속으로 보인다. */
const TROPHY = `#version 300 es
precision highp float;
in vec2 uv; out vec4 o; uniform float turn,rise,warm;
mat2 rot(float a){ float c=cos(a),s=sin(a); return mat2(c,-s,s,c); }
float cyl(vec3 p,float r,float h,float k){ vec2 d=vec2(length(p.xz)-r+k,abs(p.y)-h+k); return min(max(d.x,d.y),0.)+length(max(d,0.))-k; }
float smin(float a,float b,float k){ float h=clamp(.5+.5*(b-a)/k,0.,1.); return mix(b,a,h)-k*h*(1.-h); }
float star(vec2 p,float r){ float a=mod(atan(p.x,p.y)+.6283,1.2566)-.6283; vec2 q=length(p)*vec2(cos(a),abs(sin(a))); vec2 e=vec2(.42*cos(.6283),.42*sin(.6283))*r-vec2(r,0.); q-=vec2(r,0.); return length(q-e*clamp(dot(q,e)/dot(e,e),0.,1.))*sign(e.x*q.y-e.y*q.x)*-1.; }
float bowl(float y){ float t=clamp((y+.18)/.96,0.,1.); return .07+.43*pow(t,.42)+.045*smoothstep(.86,1.,t); }
vec2 map(vec3 p){
  float base=cyl(p-vec3(0.,-.98,0.),.44,.13,.03);
  float r=length(p.xz);
  float gold=cyl(p-vec3(0.,-.81,0.),.35,.045,.02);
  gold=smin(gold,cyl(p-vec3(0.,-.55,0.),.065,.32,.02),.09);
  gold=smin(gold,length((p-vec3(0.,-.42,0.))*vec3(1.,1.7,1.))-.135,.03)*.85;
  float side=(r-bowl(p.y))*.72;
  if(p.z>0.) side-=.016*smoothstep(.022,-.022,star(p.xy-vec2(0.,.33),.2));
  float cup=max(max(side,p.y-.78),-.2-p.y);
  cup=max(cup,-max(r-bowl(p.y)+.035,.05-p.y));
  gold=smin(gold,cup,.05);
  vec3 h=vec3(abs(p.x)-.5,p.y-.4,p.z); h.y*=.82;
  float handle=length(vec2(length(h.xy)-.235,h.z))-.036;
  handle=max(handle,bowl(p.y)-.02-r);
  gold=min(gold,handle*.9);
  return base<gold?vec2(base,1.):vec2(gold,0.);
}
vec3 normal(vec3 p){ vec2 e=vec2(.004,0.); return normalize(vec3(map(p+e.xyy).x-map(p-e.xyy).x,map(p+e.yxy).x-map(p-e.yxy).x,map(p+e.yyx).x-map(p-e.yyx).x)); }
float box(vec3 d,vec3 at,float w,float h){ vec3 r=normalize(cross(vec3(0.,1.,0.),at)),u=cross(at,r); float z=dot(d,at); vec2 q=vec2(dot(d,r),dot(d,u))/max(z,.001); return step(0.,z)*smoothstep(w,w*.55,abs(q.x))*smoothstep(h,h*.6,abs(q.y)); }
vec3 room(vec3 d){
  vec3 c=mix(vec3(.2,.17,.15),vec3(.62,.58,.56),smoothstep(-.7,1.,d.y))*(.72+.28*smoothstep(-.6,.8,-d.x));
  c+=vec3(1.,.93,.8)*2.6*box(d,normalize(vec3(-.8,.45,.55)),.28,1.1);
  c+=vec3(.75,.86,1.)*1.7*box(d,normalize(vec3(.95,.3,.25)),.18,1.2);
  c+=vec3(1.,.95,.86)*2.2*box(d,normalize(vec3(.1,1.,.35)),.7,.22);
  c+=vec3(1.,.7,.4)*.5*smoothstep(-.2,-.9,d.y);
  return c;
}
void main(){
  vec3 ro=vec3(0.,.03,4.4), rd=normalize(vec3(uv*1.3,-4.4)); rd.yz*=rot(.05);
  float t=3.,hit=0.; vec2 m; vec3 p;
  for(int i=0;i<80;i++){ p=ro+rd*t; p.y-=rise; p.xz*=rot(turn); m=map(p); if(m.x<.0012){hit=1.;break;} t+=m.x*.9; if(t>6.)break; }
  if(hit<.5){ o=vec4(0.); return; }
  vec3 n=normal(p); n.xz*=rot(-turn);
  vec3 v=rd, r=reflect(v,n); float f=pow(1.-max(dot(-v,n),0.),5.);
  vec3 gold=mix(vec3(1.,.74,.33),vec3(1.,.94,.82),f)*mix(vec3(.82,.88,1.),vec3(1.),warm);
  vec3 c=m.y>.5 ? vec3(.012,.013,.017)+room(r)*(.05+.6*f) : gold*(room(r)*.86+.05*max(dot(n,normalize(vec3(-.5,.8,.6))),0.));
  if(m.y<.5) c*=mix(.7,1.,smoothstep(-.9,.1,p.y));
  c=c/(c+.72)*1.42; c=pow(c,vec3(.86));
  o=vec4(c,1.);
}`;
/* 어두운 무대, 위에서 내려오는 두 줄기 조명과 떠다니는 먼지. */
const LIGHT = `#version 300 es
precision highp float;
in vec2 uv; out vec4 o; uniform vec2 size,aim; uniform float time,open,warm,center;
float h(vec2 p){ return fract(sin(dot(p,vec2(127.1,311.7)))*43758.5453); }
float n(vec2 p){ vec2 i=floor(p),f=fract(p); f=f*f*(3.-2.*f); return mix(mix(h(i),h(i+vec2(1,0)),f.x),mix(h(i+vec2(0,1)),h(i+1.),f.x),f.y); }
float fog(vec2 p){ return n(p)*.55+n(p*2.1+7.)*.3+n(p*4.3+3.)*.15; }
float beam(vec2 p,vec2 from,vec2 to,float w){
  vec2 d=normalize(to-from),q=p-from; float along=dot(q,d),off=abs(dot(q,vec2(-d.y,d.x)));
  float width=.02+along*w; return step(0.,along)*exp(-pow(off/width,2.)*1.6)*(.95/(1.+along*1.1));
}
void main(){
  vec2 p=vec2(uv.x*size.x/size.y,uv.y); float a=size.x/size.y;
  vec3 tint=mix(vec3(.62,.74,1.),vec3(1.,.8,.5),warm);
  float smoke=fog(p*1.6+vec2(time*.05,-time*.03));
  vec2 l=vec2(-min(a,1.5)*.82,1.18), r=vec2(-l.x,l.y);
  float b=beam(p,l,vec2(aim.x,center),.085)+beam(p,r,vec2(aim.y,center),.085);
  float middle=beam(p,vec2(0.,1.25),vec2(0.,center),.2)*open;
  vec3 c=vec3(.016,.018,.03)+vec3(.02,.022,.034)*fog(p*.9);
  c+=tint*(b*.42+middle*.46)*(.12+smoke*1.25);
  float halo=exp(-dot(p-vec2(0.,center+.12),p-vec2(0.,center+.12))*3.2)*open;
  c+=tint*halo*.17;
  vec2 g=p*13.+vec2(time*.12,time*.2); vec2 id=floor(g); vec2 at=vec2(h(id),h(id+9.))*.7+.15;
  float mote=smoothstep(.055,.0,length(fract(g)-at))*step(.72,h(id+4.))*(.5+.5*sin(time*(1.+h(id))+h(id)*6.));
  c+=tint*mote*(b*.55+middle*.6);
  c*=1.-.3*smoothstep(.7,1.7,length(uv*vec2(.8,1.)));
  c+=(h(gl_FragCoord.xy+fract(time))-.5)/160.;
  o=vec4(c,1.);
}`;

function painter(canvas, fragment, names) {
    const gl = canvas.getContext("webgl2", { alpha: true, premultipliedAlpha: true, antialias: false, powerPreference: "low-power" });
    if (!gl) return null;
    const program = gl.createProgram();
    for (const [type, source] of [[gl.VERTEX_SHADER, VERTEX], [gl.FRAGMENT_SHADER, fragment]]) {
        const shader = gl.createShader(type);
        gl.shaderSource(shader, source);
        gl.compileShader(shader);
        gl.attachShader(program, shader);
    }
    gl.linkProgram(program);
    if (!gl.getProgramParameter(program, gl.LINK_STATUS)) return null;
    gl.useProgram(program);
    gl.bindBuffer(gl.ARRAY_BUFFER, gl.createBuffer());
    gl.bufferData(gl.ARRAY_BUFFER, new Float32Array([-1, -1, 3, -1, -1, 3]), gl.STATIC_DRAW);
    const at = gl.getAttribLocation(program, "p");
    gl.enableVertexAttribArray(at);
    gl.vertexAttribPointer(at, 2, gl.FLOAT, false, 0, 0);
    const places = names.map((name) => gl.getUniformLocation(program, name));
    return (...values) => {
        gl.viewport(0, 0, canvas.width, canvas.height);
        values.forEach((value, index) => (Array.isArray(value) ? gl.uniform2f(places[index], ...value) : gl.uniform1f(places[index], value)));
        gl.drawArrays(gl.TRIANGLES, 0, 3);
    };
}

/** 종이꽃 한 장씩의 떨어지는 길. 천장에서 흩어져 저마다 흔들리며 내려온다. */
function makePaper(count) {
    const rnd = (from, to) => from + Math.random() * (to - from);
    return Array.from({ length: count }, () => ({
        x: rnd(-0.05, 1.05), born: rnd(0, 2.6), fall: rnd(0.13, 0.26), sway: rnd(14, 46), swing: rnd(1, 2.4), phase: rnd(0, 6.3),
        spin: rnd(3, 9), turn: rnd(-1.8, 1.8), size: rnd(5, 11), color: PAPER_COLORS[Math.floor(rnd(0, 4))]
    }));
}

function drawPaper(ctx, papers, t, width, height) {
    ctx.clearRect(0, 0, width, height);
    for (const paper of papers) {
        const age = t - paper.born;
        const y = height * (paper.fall * age - 0.04);
        if (age <= 0 || y > height + 20) continue;
        const flip = Math.cos(age * paper.spin + paper.phase);
        const light = 0.42 + 0.58 * Math.abs(flip) ** 1.5;
        ctx.save();
        ctx.translate(width * paper.x + Math.sin(age * paper.swing + paper.phase) * paper.sway, y);
        ctx.rotate(paper.phase + age * paper.turn);
        ctx.globalAlpha = 1 - span(t, END - REVEAL - 1.4, END - REVEAL);
        ctx.fillStyle = `rgb(${paper.color.map((value) => Math.round(value * light)).join()})`;
        ctx.fillRect(-paper.size / 2, -paper.size * 0.8 * Math.abs(flip), paper.size, paper.size * 1.6 * Math.abs(flip) + 0.6);
        ctx.restore();
    }
}

export function setupAwardScene({ playSfx, syncGamePauseState }) {
    const dialog = document.querySelector("[data-company-award-scene]");
    if (!dialog) return;
    const part = Object.fromEntries([...dialog.querySelectorAll("[data-award]")].map((el) => [el.dataset.award, el]));
    const ranks = Object.fromEntries([...dialog.querySelectorAll("[data-award-rank]")].map((el) => [el.dataset.awardRank, el]));
    const won = dialog.dataset.won === "true";
    part.close.addEventListener("click", () => dialog.close());
    dialog.addEventListener("close", () => {
        window.fetch("/companies/award/read", { method: "POST", keepalive: true }).catch(() => {});
        dialog.remove();
        syncGamePauseState();
    });

    const trophy = painter(part.trophy, TROPHY, ["turn", "rise", "warm"]);
    const light = painter(part.light, LIGHT, ["size", "aim", "time", "open", "warm", "center"]);
    if (!trophy) part.trophy.hidden = true;
    const drawLight = (time, aim, open, warm) => {
        if (!light) return;
        // 빛은 흐릿하므로 화면보다 거칠게 그려도 된다.
        const scale = Math.min(1, 900 / dialog.clientWidth);
        const [w, h] = [Math.round(dialog.clientWidth * scale), Math.round(dialog.clientHeight * scale)];
        if (part.light.width !== w || part.light.height !== h) Object.assign(part.light, { width: w, height: h });
        const box = part.trophy.getBoundingClientRect();
        const center = trophy ? 1 - 2 * (box.top + box.height / 2) / dialog.clientHeight : 0.2;
        light([w, h], aim, time, open, warm, center);
    };

    if (!isSceneEnabled() || reducedMotion()) {
        dialog.showModal();
        syncGamePauseState();
        trophy?.(0.35, 0, won ? 1 : 0.35);
        drawLight(1, [0, 0], 1, won ? 1 : 0.35);
        part.close.focus({ preventScroll: true });
        return;
    }

    part.call.hidden = false;
    part.result.style.opacity = 0;
    part.words.style.opacity = 0;
    part.close.style.visibility = "hidden";
    for (const row of Object.values(ranks)) row.style.opacity = 0;
    dialog.showModal();
    syncGamePauseState();

    const paper = part.paper.getContext("2d");
    const papers = won ? makePaper(Math.round(Math.min(150, 60 + dialog.clientWidth / 14))) : [];
    const cues = [[FOURTH, "deal-paper", 0.5], [THIRD, "deal-paper", 0.5], [REVEAL, "hq-applause", won ? 0.95 : 0.6]];
    if (won) cues.push([REVEAL + 0.15, "fanfare", 0.8]);
    let start = null;
    let clock = 0;
    const skip = () => { if (start !== null && clock < REVEAL) start -= (REVEAL - clock) * 1000; };
    dialog.addEventListener("click", (event) => { if (!event.target.closest("button")) skip(); });
    dialog.addEventListener("cancel", (event) => {
        if (clock >= WORDS) return;
        event.preventDefault();
        skip();
    });

    const show = (el, from, drop = 14) => {
        const p = easeOut(span(clock, from, from + 0.55));
        el.style.opacity = p;
        el.style.transform = p < 1 ? `translateY(${(1 - p) * drop}px)` : "";
    };
    const draw = (now) => {
        if (!dialog.isConnected) return;
        start ??= now;
        clock = (now - start) / 1000;
        // 건너뛴 소리는 한꺼번에 울리지 않게 버린다.
        while (cues.length && clock >= cues[0][0]) {
            const [at, name, volume] = cues.shift();
            if (clock - at < 0.4) playSfx(name, volume);
        }
        const gather = easeInOut(span(clock, REVEAL - 0.75, REVEAL));
        const open = easeOut(span(clock, REVEAL - 0.1, REVEAL + 0.7));
        const seek = (seed) => (Math.sin(clock * 1.25 + seed) * 0.62 + Math.sin(clock * 2.07 + seed * 2.3) * 0.3) * (1 - gather);
        dialog.style.opacity = easeOut(span(clock, 0, 0.5));
        drawLight(clock, [seek(0.4), seek(3.1)], open * (0.86 + 0.14 * Math.sin(clock * 0.9)), won ? mix(0.35, 1, open) : 0.35);

        show(ranks[4], FOURTH);
        show(ranks[3], THIRD);
        show(ranks[2], SECOND);
        show(part.words, WORDS);
        const call = easeOut(span(clock, CALL, CALL + 0.6)) * (1 - easeIn(span(clock, REVEAL - 0.35, REVEAL)));
        part.call.style.opacity = call;
        const rise = easeOut(span(clock, REVEAL, REVEAL + 0.9));
        part.result.style.opacity = rise;
        part.result.style.transform = rise < 1 ? `translateY(${(1 - rise) * 26}px) scale(${mix(0.93, 1, rise)})` : "";
        if (clock >= REVEAL) trophy?.(mix(-2.6, 0, easeOut(span(clock, REVEAL, REVEAL + 2.6))) + Math.sin((clock - REVEAL) * 0.5) * 0.42, 0, won ? 1 : 0.35);
        if (clock >= WORDS && part.close.style.visibility) {
            part.close.style.visibility = "";
            part.close.focus({ preventScroll: true });
        }
        if (won && clock >= REVEAL && clock < END + 0.1) {
            if (part.paper.width !== dialog.clientWidth || part.paper.height !== dialog.clientHeight) {
                Object.assign(part.paper, { width: dialog.clientWidth, height: dialog.clientHeight });
            }
            drawPaper(paper, papers, clock - REVEAL, part.paper.width, part.paper.height);
        }
        window.requestAnimationFrame(draw);
    };
    window.requestAnimationFrame(draw);
}
