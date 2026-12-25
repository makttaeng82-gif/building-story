/*
 * 건물 사진의 창문을 층마다 켜고 끄는 WebGL 화면.
 *
 * 사진(assets/buildings)은 모두 불이 켜진 해질녘 그림이다. 창문 지도(assets/buildings/lights)의
 * 위 절반은 창문마다 켜지는 순서, 아래 절반은 건물 윤곽이다. 이 둘로 불 꺼진 모습을 계산하므로
 * 모든 창문이 켜졌을 때는 원본 사진과 똑같다.
 */
const PHOTO_W = 1376;
const PHOTO_H = 768;
const GLOW_W = 344;
const GLOW_H = 192;

const VERTEX = `#version 300 es
in vec2 p; out vec2 uv;
void main(){ uv=vec2(p.x*.5+.5,p.y*.5+.5); gl_Position=vec4(p,0.,1.); }`;

const WINDOWS = `#version 300 es
precision highp float;
in vec2 uv; out vec4 o;
uniform sampler2D photo,map;
uniform float lights,rush;
float order(vec2 v){ return texture(map,vec2(v.x,clamp(v.y,.004,.996)*.5)).r*.88; }
float outline(vec2 v){ return texture(map,vec2(v.x,.5+clamp(v.y,.004,.996)*.5)).r; }
float windowAt(vec3 c,float b){
  float l=dot(c,vec3(.3,.59,.11));
  return clamp(clamp((c.r-c.b-.06)/.2,0.,1.)*clamp((l-.28)/.3,0.,1.)*1.25,0.,1.)*b;
}
float lit(float t){ return smoothstep(t,t+.05,lights); }
float surge(float t){ return rush*lit(t)*(1.-smoothstep(t+.05,t+.2,lights)); }
`;

const GLOW = `${WINDOWS}
uniform float all;
void main(){
  vec3 c=texture(photo,uv).rgb; float m=windowAt(c,outline(uv)),t=order(uv),on=max(all,lit(t));
  o=vec4(c*m*on*(1.+(1.-all)*surge(t)),m*on);
}`;

const BLUR = `#version 300 es
precision highp float;
in vec2 uv; out vec4 o;
uniform sampler2D src; uniform vec2 dir;
void main(){
  vec4 s=vec4(0.); float w=0.;
  for(int i=-9;i<=9;i++){ float k=exp(-float(i*i)/40.); s+=texture(src,uv+dir*float(i)*1.4)*k; w+=k; }
  o=s/w;
}`;

const SCENE = `${WINDOWS}
uniform sampler2D glow,glowAll,before; uniform float base,built;
void main(){
  vec3 c=texture(photo,uv).rgb; float b=outline(uv),m=windowAt(c,b),t=order(uv),on=lit(t);
  float l=dot(c,vec3(.3,.59,.11));
  vec4 g=texture(glow,uv); float ga=texture(glowAll,uv).a;
  // 창에서 먼 벽은 번진 빛이 거의 없으므로, 모두 켜졌을 때는 원본 그대로가 되게 맞춘다
  float share=max(clamp(g.a/max(ga,.004),0.,1.),smoothstep(1.05,1.25,lights));
  // 불 꺼진 모습: 창은 어두운 유리, 벽과 바닥은 창에서 번진 빛이 빠진 저녁 빛
  float spill=clamp(clamp(ga*1.6,0.,1.)*1.1+b*.35,0.,.92);
  // 건물 옆 하늘은 창빛과 상관없으므로 거의 그대로 둔다
  spill*=1.-.9*(1.-b)*(1.-smoothstep(base-.2,base-.08,uv.y));
  vec3 dusk=mix(c,vec3(l*.40,l*.464,l*.608),spill);
  vec3 glass=vec3(.055+l*.10,.075+l*.13,.12+l*.18);
  vec3 wall=mix(dusk,c,share);
  vec3 pane=mix(glass,c*(1.+.55*surge(t)),on);
  vec3 r=mix(wall,pane,m);
  float busy=rush*smoothstep(0.,.05,lights)*(1.-smoothstep(1.,1.25,lights));
  r+=g.rgb*.32*busy;
  // 공사 중 그림이 위에서부터 걷히고 완성된 건물이 드러난다
  o=vec4(mix(texture(before,uv).rgb,r,smoothstep(uv.y-.07,uv.y+.07,built*1.14-.07)),1.);
}`;

const VIEW = `#version 300 es
precision highp float;
in vec2 uv; out vec4 o;
uniform sampler2D scene; uniform vec2 center,span; uniform float blur,shade,seed;
void main(){
  vec2 q=center+(vec2(uv.x,1.-uv.y)-.5)*span; vec3 c;
  float outside=max(max(-q.x,q.x-1.),max(-q.y,q.y-1.));
  q.y=max(q.y,.002);
  float r=blur+clamp(outside*60.,0.,14.);
  if(r<.4) c=texture(scene,q).rgb;
  else {
    vec3 s=vec3(0.); float w=0.,lod=max(0.,log2(r*.42));
    for(int i=0;i<40;i++){
      float f=float(i),a=f*2.39996,d=sqrt((f+.5)/40.)*r;
      vec3 t=textureLod(scene,q+vec2(cos(a),sin(a))*d/vec2(${PHOTO_W}.,${PHOTO_H}.),lod).rgb;
      float k=1.+3.*pow(max(t.r,max(t.g,t.b)),4.); s+=t*k; w+=k;
    }
    c=s/w;
  }
  c*=1.-smoothstep(0.,.5,outside)*.75;
  vec2 v=uv-.5; c*=1.-shade*smoothstep(.16,.62,dot(v,v)*1.5);
  c+=(fract(sin(dot(gl_FragCoord.xy+seed,vec2(12.9898,78.233)))*43758.5453)-.5)/160.;
  o=vec4(c,1.);
}`;

export function loadImage(url) {
    return new Promise((resolve, reject) => {
        const image = new Image();
        image.onload = () => resolve(image);
        image.onerror = () => reject(new Error(`그림을 불러오지 못했습니다: ${url}`));
        image.src = url;
    });
}

/** 창문 지도의 윤곽 절반에서 건물이 차지하는 범위(0~1)를 읽는다. */
function buildingBounds(map) {
    const w = 96;
    const h = 54;
    const canvas = document.createElement("canvas");
    canvas.width = w;
    canvas.height = h;
    const ctx = canvas.getContext("2d");
    ctx.drawImage(map, 0, map.height / 2, map.width, map.height / 2, 0, 0, w, h);
    const px = ctx.getImageData(0, 0, w, h).data;
    let [x0, y0, x1, y1] = [w, h, 0, 0];
    for (let y = 0; y < h; y++) {
        for (let x = 0; x < w; x++) {
            if (px[(y * w + x) * 4] < 128) continue;
            x0 = Math.min(x0, x);
            x1 = Math.max(x1, x + 1);
            y0 = Math.min(y0, y);
            y1 = Math.max(y1, y + 1);
        }
    }
    return { x0: x0 / w, y0: y0 / h, x1: x1 / w, y1: y1 / h };
}

/** before는 완성 전 모습을 담은 같은 구도의 그림(없어도 된다). WebGL2를 쓸 수 없으면 null을 돌려준다. */
export function createBuildingLights(canvas, photo, map, before = photo) {
    const gl = canvas.getContext("webgl2", { alpha: false, antialias: false, powerPreference: "low-power" });
    if (!gl) return null;

    const program = (fragment) => {
        const id = gl.createProgram();
        for (const [type, source] of [[gl.VERTEX_SHADER, VERTEX], [gl.FRAGMENT_SHADER, fragment]]) {
            const shader = gl.createShader(type);
            gl.shaderSource(shader, source);
            gl.compileShader(shader);
            gl.attachShader(id, shader);
        }
        gl.bindAttribLocation(id, 0, "p");
        gl.linkProgram(id);
        if (!gl.getProgramParameter(id, gl.LINK_STATUS)) throw new Error("창문 화면을 준비하지 못했습니다.");
        const at = {};
        return { id, at: (name) => (at[name] ??= gl.getUniformLocation(id, name)) };
    };
    const texture = (wrap, min, source, w, h) => {
        const id = gl.createTexture();
        gl.bindTexture(gl.TEXTURE_2D, id);
        if (source) gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, gl.RGBA, gl.UNSIGNED_BYTE, source);
        else gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, w, h, 0, gl.RGBA, gl.UNSIGNED_BYTE, null);
        gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_S, wrap);
        gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_T, wrap);
        gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MIN_FILTER, min);
        gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MAG_FILTER, gl.LINEAR);
        return id;
    };
    const target = (w, h, wrap = gl.CLAMP_TO_EDGE, min = gl.LINEAR) => {
        const tex = texture(wrap, min, null, w, h);
        const fbo = gl.createFramebuffer();
        gl.bindFramebuffer(gl.FRAMEBUFFER, fbo);
        gl.framebufferTexture2D(gl.FRAMEBUFFER, gl.COLOR_ATTACHMENT0, gl.TEXTURE_2D, tex, 0);
        return { tex, fbo, w, h };
    };

    const quad = gl.createBuffer();
    gl.bindBuffer(gl.ARRAY_BUFFER, quad);
    gl.bufferData(gl.ARRAY_BUFFER, new Float32Array([-1, -1, 3, -1, -1, 3]), gl.STATIC_DRAW);
    gl.enableVertexAttribArray(0);
    gl.vertexAttribPointer(0, 2, gl.FLOAT, false, 0, 0);

    const passes = { glow: program(GLOW), blur: program(BLUR), scene: program(SCENE), view: program(VIEW) };
    const photoTex = texture(gl.CLAMP_TO_EDGE, gl.LINEAR, photo);
    const beforeTex = texture(gl.CLAMP_TO_EDGE, gl.LINEAR, before);
    const mapTex = texture(gl.CLAMP_TO_EDGE, gl.LINEAR, map);
    const glow = target(GLOW_W, GLOW_H);
    const glowAll = target(GLOW_W, GLOW_H);
    const swap = target(GLOW_W, GLOW_H);
    const scene = target(PHOTO_W, PHOTO_H, gl.MIRRORED_REPEAT, gl.LINEAR_MIPMAP_LINEAR);

    const run = (pass, out, textures, uniforms) => {
        gl.bindFramebuffer(gl.FRAMEBUFFER, out ? out.fbo : null);
        gl.viewport(0, 0, out ? out.w : canvas.width, out ? out.h : canvas.height);
        gl.useProgram(pass.id);
        Object.entries(textures).forEach(([name, tex], unit) => {
            gl.activeTexture(gl.TEXTURE0 + unit);
            gl.bindTexture(gl.TEXTURE_2D, tex);
            gl.uniform1i(pass.at(name), unit);
        });
        Object.entries(uniforms).forEach(([name, value]) => {
            if (Array.isArray(value)) gl.uniform2f(pass.at(name), value[0], value[1]);
            else gl.uniform1f(pass.at(name), value);
        });
        gl.drawArrays(gl.TRIANGLES, 0, 3);
    };
    const renderGlow = (out, lights, all, rush = 1) => {
        run(passes.glow, out, { photo: photoTex, map: mapTex }, { lights, all, rush });
        run(passes.blur, swap, { src: out.tex }, { dir: [1 / GLOW_W, 0] });
        run(passes.blur, out, { src: swap.tex }, { dir: [0, 1 / GLOW_H] });
    };
    renderGlow(glowAll, 0, 1);

    const bounds = buildingBounds(map);
    let drawn = "";

    /**
     * lights 0(모두 꺼짐)~1.25(모두 켜짐), built 0(완성 전 그림)~1(완성된 건물), blur 초점 흐림(사진 픽셀), zoom 확대,
     * rush 막 켜진 창이 더 밝게 타오르는 정도(0이면 멈춘 저녁 풍경), aspect 화면 가로/세로, focus 1이면 건물 중심·0이면 사진 중심에 맞춘다. middle(0~1)을 주면 그 가로 위치에 맞춘다.
     */
    function draw({ lights, rush = 1, built = 1, blur = 0, zoom = 1, aspect, focus = 1, middle = null, lift = 0, shade = 0.5, seed = 0 }) {
        if (drawn !== `${lights} ${built} ${rush}`) {
            renderGlow(glow, lights, 0, rush);
            run(passes.scene, scene, { photo: photoTex, map: mapTex, glow: glow.tex, glowAll: glowAll.tex, before: beforeTex }, { lights, rush, base: bounds.y1, built });
            gl.bindTexture(gl.TEXTURE_2D, scene.tex);
            gl.generateMipmap(gl.TEXTURE_2D);
            drawn = `${lights} ${built} ${rush}`;
        }
        const photoAspect = PHOTO_W / PHOTO_H;
        let sx = Math.min(1, aspect / photoAspect);
        let sy = Math.min(1, photoAspect / aspect);
        const need = 1 + (Math.max(1, (bounds.x1 - bounds.x0) / 0.88 / sx) - 1) * focus;
        sx = sx * need / zoom;
        sy = sy * need / zoom;
        const wanted = middle ?? 0.5 + ((bounds.x0 + bounds.x1) / 2 - 0.5) * focus;
        const cx = sx < 1 ? Math.max(sx / 2, Math.min(1 - sx / 2, wanted)) : 0.5;
        const cy = sy < 1 ? Math.max(sy / 2, Math.min(1 - sy / 2, 0.5 + lift)) : 0.5 + lift;
        run(passes.view, null, { scene: scene.tex }, { center: [cx, cy], span: [sx, sy], blur, shade, seed });
    }

    return {
        draw,
        dispose: () => gl.getExtension("WEBGL_lose_context")?.loseContext()
    };
}
