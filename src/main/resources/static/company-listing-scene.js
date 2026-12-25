import { loadImage } from "./deal-lights.js?v=3";
import { easeIn, easeInOut, easeOut, isSceneEnabled, mix, reducedMotion, shake, span } from "./scene-kit.js?v=1";

/*
 * 상장식 장면.
 *
 * 어두운 행사장에서 플레이어가 북을 친다. 북면이 떨리고 뒤 전광판에 회사 이름과 공모가가 켜지며 종이꽃이 날린다.
 * 첫 타북 뒤에도 북은 계속 칠 수 있다. 치지 않고 기다리면 저절로 한 번 친다.
 */
const W = 1344;
const H = 756;
const DRUM = { x: 671, y: 463, r: 131 };
const BOARD = { x0: 349, y0: 143, x1: 995, y1: 291 };
// 북채 그림에서 머리 한가운데 자리. company-listing-scene.css의 transform-origin과 같아야 한다.
const STICK_HEAD = [44, 46];
const AUTO_HIT = 7;
const SWING = 0.17;
const BOARD_AT = 0.7;
const COUNT = [0.95, 2.1];
const FACTS_AT = 2.1;
const END = 7.5;
const CUES = [[0.5, "hq-applause", 0.85], [1, "fanfare", 0.75]];
// 사진 기자의 플래시: 북을 친 뒤 시각과 그림 속 자리.
const FLASHES = [[0.95, 90, 640], [1.3, 1250, 655], [1.72, 230, 600], [2.15, 1130, 610], [2.8, 60, 650]];
const PAPER_COLORS = [[233, 196, 110], [246, 236, 212], [201, 152, 62], [178, 44, 44]];

const VERTEX = `#version 300 es
in vec2 p; out vec2 uv;
void main(){ uv=vec2(p.x*.5+.5,.5-p.y*.5); gl_Position=vec4(p,0.,1.); }`;
const FRAGMENT = `#version 300 es
precision highp float;
in vec2 uv; out vec4 o;
uniform sampler2D photo;
uniform float house,board,seed; uniform vec3 hits,flash;
const vec2 size=vec2(${W}.,${H}.);
// 친 뒤 age초의 북면 높이. 가운데에서 바깥으로 번지며 잦아든다.
float skin(float r,float age){
  if(age<0.) return 0.;
  float front=smoothstep(0.,.12,age*5.-r);
  return front*exp(-age*4.2)*(cos(r*8.-age*62.)*.62+cos(r*17.-age*105.)*.38)*(1.-r*r);
}
float height(float r){ return skin(r,hits.x)+skin(r,hits.y)+skin(r,hits.z); }
void main(){
  vec2 p=uv*size, d=(p-vec2(${DRUM.x}.,${DRUM.y}.))/${DRUM.r}.; float r=length(d), rim=1.-smoothstep(.95,1.,r), ring=0.;
  vec2 q=p;
  if(r<1.){
    float slope=(height(r+.015)-height(max(r-.015,0.)))/.03;
    vec2 out_=d/max(r,.001);
    q-=out_*slope*1.5*rim+d*height(r)*7.*rim;
    // 빛은 위에서 오므로 위로 기운 면이 밝다
    ring=slope*dot(out_,vec2(-.25,-.97))*.075*rim;
  }
  vec3 c=texture(photo,q/size).rgb;
  float l=dot(c,vec3(.3,.59,.11));
  // 불을 낮춘 행사장: 북을 비추는 조명만 남는다
  vec2 s=(p-vec2(${DRUM.x}.,${DRUM.y + 25}.))/vec2(330.,300.);
  float spot=exp(-dot(s,s)*1.5);
  vec3 dim=mix(c,vec3(l)*vec3(.72,.82,1.1),.35)*(.2+.95*spot);
  c=mix(dim,mix(c*1.12,c*.96,smoothstep(.3,.7,l)),house);
  c*=1.+ring;
  // 전광판
  vec2 b0=vec2(${BOARD.x0}.,${BOARD.y0}.),b1=vec2(${BOARD.x1}.,${BOARD.y1}.);
  vec2 away=max(max(b0-p,p-b1),0.); float inside=step(away.x+away.y,.0);
  vec2 cell=fract(p/3.)-.5; float dots=.72+.28*smoothstep(.5,.2,length(cell));
  vec2 m=(p-(b0+b1)*.5)/(b1-b0);
  vec3 lit=mix(vec3(.105,.075,.035),vec3(.045,.034,.02),smoothstep(0.,.55,length(m)))*dots*1.5;
  c=mix(c,lit,inside*board);
  float spill=exp(-length(away/vec2(150.,120.)))*(1.-inside)*board;
  float dark=1.-smoothstep(.12,.6,dot(c,vec3(.3,.59,.11)));
  c+=(c*2.1+vec3(.02,.011,.004))*vec3(1.,.67,.36)*spill*mix(.12,1.,dark);
  // 플래시
  vec2 f=(p-flash.xy)/vec2(190.,150.);
  c+=(c*2.2+.03)*flash.z*exp(-length(f))*vec3(.92,.97,1.1)+flash.z*vec3(.9,.95,1.)*exp(-dot(f,f)*110.);
  c+=c*flash.z*.22;
  vec2 v=uv-.5; c*=1.-.45*smoothstep(.18,.6,dot(v,v)*1.4);
  c+=(fract(sin(dot(gl_FragCoord.xy+seed,vec2(12.9898,78.233)))*43758.5453)-.5)/150.;
  o=vec4(c,1.);
}`;

function createHall(canvas, photo) {
    const gl = canvas.getContext("webgl2", { alpha: false, antialias: false, powerPreference: "low-power" });
    if (!gl) return null;
    const program = gl.createProgram();
    for (const [type, source] of [[gl.VERTEX_SHADER, VERTEX], [gl.FRAGMENT_SHADER, FRAGMENT]]) {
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
    gl.bindTexture(gl.TEXTURE_2D, gl.createTexture());
    gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, gl.RGBA, gl.UNSIGNED_BYTE, photo);
    for (const [name, value] of [[gl.TEXTURE_WRAP_S, gl.CLAMP_TO_EDGE], [gl.TEXTURE_WRAP_T, gl.CLAMP_TO_EDGE], [gl.TEXTURE_MIN_FILTER, gl.LINEAR]]) {
        gl.texParameteri(gl.TEXTURE_2D, name, value);
    }
    const uniform = Object.fromEntries(["house", "board", "seed", "hits", "flash"].map((name) => [name, gl.getUniformLocation(program, name)]));
    return ({ house, board, hits, flash, seed }) => {
        gl.viewport(0, 0, canvas.width, canvas.height);
        gl.uniform1f(uniform.house, house);
        gl.uniform1f(uniform.board, board);
        gl.uniform1f(uniform.seed, seed);
        gl.uniform3f(uniform.hits, ...hits);
        gl.uniform3f(uniform.flash, ...flash);
        gl.drawArrays(gl.TRIANGLES, 0, 3);
    };
}

/** 전광판이 다 보이는 크기로 행사장을 화면에 놓는다. 넓은 화면은 가득 채우고, 좁은 화면은 위쪽에 둔다. */
function placeHall(width, height) {
    const scale = Math.min(Math.max(width / W, height / H), width / (BOARD.x1 - BOARD.x0 + 44));
    const tall = height - H * scale;
    return { scale, x: width / 2 - DRUM.x * scale, y: tall > 0 ? tall * 0.12 : tall * 0.4 };
}

/** 종이꽃 한 장씩의 떨어지는 길. 시각만 넣으면 자리가 나온다. */
function makePaper(count) {
    const rnd = (from, to) => from + Math.random() * (to - from);
    return Array.from({ length: count }, () => ({
        side: Math.random() < 0.5 ? -1 : 1,
        born: rnd(0.55, 1.15), reach: rnd(0.04, 0.62), rise: rnd(0.45, 1.05), fall: rnd(0.13, 0.24),
        sway: rnd(8, 34), swing: rnd(1.6, 3.4), phase: rnd(0, 6.3), spin: rnd(4, 11), turn: rnd(-2.4, 2.4),
        near: rnd(0, 1) ** 2.2, color: PAPER_COLORS[Math.floor(rnd(0, 3.35))]
    }));
}

function drawPaper(ctx, papers, t, width, height) {
    ctx.clearRect(0, 0, width, height);
    for (const paper of papers) {
        const age = t - paper.born;
        if (age <= 0) continue;
        // 양옆에서 터져 올라갔다가 공기에 멈춘 뒤 흔들리며 떨어진다.
        const burst = 1 - Math.exp(-age * 2.6);
        const x = width * (0.5 + paper.side * (0.54 - paper.reach * burst)) + Math.sin(age * paper.swing + paper.phase) * paper.sway * burst;
        const y = height * (0.98 - paper.rise * burst + paper.fall * Math.max(0, age - 0.35) ** 1.15);
        if (y > height + 20) continue;
        const flip = Math.cos(age * paper.spin + paper.phase);
        const size = mix(4.5, 12, paper.near) * Math.max(0.7, Math.min(1.25, width / 1300));
        const light = 0.42 + 0.58 * Math.abs(flip) ** 1.5;
        ctx.save();
        ctx.translate(x, y);
        ctx.rotate(paper.phase + age * paper.turn);
        ctx.globalAlpha = Math.min(1, age * 12) * (1 - span(t, END - 1.4, END)) * mix(1, 0.72, paper.near);
        ctx.filter = paper.near > 0.62 ? `blur(${(paper.near - 0.5) * 3.4}px)` : "none";
        ctx.fillStyle = `rgb(${paper.color.map((value) => Math.round(value * light)).join()})`;
        ctx.fillRect(-size / 2, -size * 0.8 * Math.abs(flip), size, size * 1.6 * Math.abs(flip) + 0.6);
        ctx.restore();
    }
}

export async function setupListingScene({ playSfx, syncGamePauseState }) {
    const dialog = document.querySelector("[data-company-listing-scene]");
    if (!dialog) return;
    const part = Object.fromEntries([...dialog.querySelectorAll("[data-listing]")].map((el) => [el.dataset.listing, el]));
    const price = Number(dialog.dataset.price);
    part.name.style.setProperty("--listing-fit", Math.min(1, 6.4 / part.name.textContent.trim().length));
    part.close.addEventListener("click", () => dialog.close());
    dialog.addEventListener("close", () => {
        dialog.remove();
        syncGamePauseState();
    });

    const view = (zoom = 1, dx = 0, dy = 0) => {
        const { scale, x, y } = placeHall(dialog.clientWidth, dialog.clientHeight);
        part.set.classList.toggle("is-floating", y > 0);
        part.set.style.setProperty("--listing-scale", scale);
        // 확대할 때는 북을 화면 가운데로 끌어온다.
        const pull = Math.min(1, (zoom - 1) / 0.3);
        const [cx, cy] = [DRUM.x * scale + x, DRUM.y * scale + y];
        const focusY = Math.max(mix(cy, dialog.clientHeight * 0.46, pull),
            y > 0 ? 0 : dialog.clientHeight - (H - DRUM.y) * scale * zoom);
        part.set.style.transform = `translate(${cx - DRUM.x * scale * zoom + dx}px, ${focusY - DRUM.y * scale * zoom + dy}px) scale(${scale * zoom})`;
        return scale;
    };
    const showStill = () => {
        dialog.showModal();
        syncGamePauseState();
        view();
        window.addEventListener("resize", () => { if (dialog.isConnected) view(); });
        part.close.focus({ preventScroll: true });
    };
    if (!isSceneEnabled() || reducedMotion()) return showStill();
    let hall = null;
    try {
        const pictures = await Promise.race([
            Promise.all([loadImage(part.photo.src), loadImage(part.stick.src)]),
            new Promise((resolve) => window.setTimeout(resolve, 2500))
        ]);
        if (pictures) hall = createHall(part.view, pictures[0]);
    } catch {}
    if (!hall) return showStill();

    for (const name of ["view", "drum", "stick", "paper", "hint"]) part[name].hidden = false;
    part.board.style.opacity = 0;
    part.facts.style.visibility = "hidden";
    dialog.showModal();
    syncGamePauseState();
    part.drum.focus({ preventScroll: true });

    const paper = part.paper.getContext("2d");
    const papers = makePaper(Math.round(Math.min(170, 70 + dialog.clientWidth / 12)));
    const swings = [];
    const pending = [];
    let first = null;
    let cue = 0;
    let start = null;
    let clock = 0;

    // 누르면 북채가 내려가 닿는 순간 북이 울린다.
    const strike = () => {
        if (swings.length && clock - swings.at(-1) < 0.16) return;
        swings.push(clock);
        pending.push(clock + SWING);
        window.setTimeout(() => { if (dialog.isConnected) playSfx("ipo-drum", first === null || clock - first < 0.3 ? 1 : 0.7); }, SWING * 1000 - 15);
    };
    part.drum.addEventListener("click", strike);
    dialog.addEventListener("cancel", (event) => {
        if (first !== null && clock - first > FACTS_AT) return;
        event.preventDefault();
        if (!swings.length) strike();
    });

    const draw = (now) => {
        if (!dialog.isConnected) return;
        start ??= now;
        clock = (now - start) / 1000;
        if (!swings.length && clock >= AUTO_HIT) strike();
        while (pending.length && clock >= pending[0]) {
            first ??= pending[0];
            pending.shift();
        }
        const t = first === null ? -1 : clock - first;
        while (cue < CUES.length && t >= CUES[cue][0]) playSfx(...CUES[cue++].slice(1));

        const ages = swings.map((at) => clock - at - SWING).filter((age) => age >= 0).slice(-3).reverse();
        const last = ages[0] ?? 9;
        const back = easeInOut(span(t, 0.1, 1.5));
        const jolt = shake(last, 0, 9, 58, 9);
        const scale = view(mix(1.3 + 0.03 * easeInOut(span(clock, 0, 5)), 1, back), jolt * 0.35, jolt);
        const [w, h] = [Math.min(1920, Math.round(W * scale * (window.devicePixelRatio || 1))), 0];
        if (part.view.width !== w) Object.assign(part.view, { width: w, height: Math.round(w * H / W) });

        // 전광판은 두 번 깜박이고 켜진다.
        const board = t < BOARD_AT ? 0 : t < BOARD_AT + 0.05 ? 0.7 : t < BOARD_AT + 0.11 ? 0.12 : t < BOARD_AT + 0.16 ? 0.85 : t < BOARD_AT + 0.2 ? 0.4 : 1;
        const flash = FLASHES.find(([at]) => t >= at && t < at + 0.26);
        const wake = 0.16 * Math.exp(-last * 7);
        hall({
            house: mix(0, 0.86, easeInOut(span(t, 0.25, 1.4))) + wake, board, seed: clock % 1,
            hits: [0, 1, 2].map((index) => ages[index] ?? -1),
            flash: flash ? [flash[1], flash[2], (1 - span(t, flash[0], flash[0] + 0.26)) ** 2] : [0, 0, 0]
        });
        part.board.style.opacity = board;
        if (t >= 0) part.price.textContent = Math.round(price * easeOut(span(t, ...COUNT))).toLocaleString("ko-KR");

        // 북채: 들고 있다가 내리치고, 튕겨 올라온다. 멀어질수록 작아지고 선명해진다.
        const since = swings.length ? clock - swings.at(-1) : null;
        const raised = since === null ? 1 : since < SWING ? 1 - easeIn(since / SWING) : easeOut(span(since, SWING, SWING + 0.42));
        const sway = Math.sin(clock * 1.7) * 0.9;
        const leave = easeInOut(span(t, 0.75, 1.5));
        const fast = since !== null && since < SWING ? Math.sin(Math.PI * since / SWING) : 0;
        // 좁은 화면에서도 들어 올린 북채 머리가 보이게 한다.
        const lift = Math.min(236, dialog.clientWidth / 2 / (scale * 1.3) - 48);
        const head = [DRUM.x + 6 + raised * lift + leave * 170, DRUM.y + 4 - raised * 118 + leave * 330];
        part.stick.style.transform = `translate(${head[0] - STICK_HEAD[0]}px, ${head[1] - STICK_HEAD[1]}px) rotate(${raised * 25 + sway * raised}deg) scale(${1.12 + raised * 0.42})`;
        part.stick.style.filter = `brightness(${mix(0.86, 0.72, raised)}) drop-shadow(${-3 - raised * 26}px ${4 + raised * 34}px ${2 + raised * 16}px rgb(0 0 0 / ${0.62 - raised * 0.34})) blur(${fast * 2.4}px)`;
        part.stick.style.opacity = easeOut(span(clock, 0.15, 0.7)) * (since !== null && since < 0.6 ? 1 : 1 - leave);

        dialog.style.opacity = easeOut(span(clock, 0, 0.35));
        part.hint.style.opacity = easeOut(span(clock, 0.5, 1)) * (1 - span(since ?? 0, 0, 0.2));
        const show = easeOut(span(t, FACTS_AT, FACTS_AT + 0.6));
        if (show > 0 && part.facts.style.visibility) {
            part.facts.style.visibility = "";
            part.close.focus({ preventScroll: true });
        }
        part.facts.style.opacity = show;
        part.facts.style.transform = `translateY(${(1 - show) * 24}px)`;

        if (part.paper.width !== dialog.clientWidth || part.paper.height !== dialog.clientHeight) {
            Object.assign(part.paper, { width: dialog.clientWidth, height: dialog.clientHeight });
        }
        if (t > 0 && t < END + 0.1) drawPaper(paper, papers, t, part.paper.width, part.paper.height);
        window.requestAnimationFrame(draw);
    };
    window.requestAnimationFrame(draw);
}
