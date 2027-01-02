package com.xenoorigin.xenion.ui.world

/** The 3D world's shaders (OpenGL ES 2.0). Light is worked out in real amounts and squeezed at the end. */
internal object WorldShaders {
    /** Light to screen colour, the way a camera does it: bright things ease into white instead of clipping. */
    private const val GRADE = """
        precision highp float;
        vec3 grade(vec3 c) { c *= 0.8; c = (c * (2.51 * c + 0.03)) / (c * (2.43 * c + 0.59) + 0.14); return pow(clamp(c, 0.0, 1.0), vec3(0.4545)); }
    """

    /** What the sky looks like in a direction (above the horizon), for the sky itself and the pond's mirror. */
    private const val SKY_AT = """
        uniform vec3 uZenith; uniform vec3 uHorizon; uniform vec3 uSun; uniform vec3 uSunC;
        vec3 skyAt(vec3 d) {
            float h = clamp(d.y, 0.0, 1.0);
            vec3 c = mix(uHorizon, uZenith, 1.0 - pow(1.0 - h, 3.2));
            float s = max(dot(d, uSun), 0.0);
            return c + uSunC * (pow(s, 5.0) * 0.07 + pow(s, 40.0) * 0.12);
        }
    """

    const val WORLD_VERTEX = """
        uniform mat4 uProj; uniform mat4 uView; uniform mat4 uModel; uniform float uTime; uniform vec3 uSpin; uniform float uGrow;
        attribute vec3 aPos; attribute vec2 aUv; attribute vec2 aLight; attribute float aFace; attribute float aSway;
        uniform float uTiles; uniform vec2 uLightSize; uniform vec4 uBall;
        varying vec2 vUv; varying vec2 vLight; varying vec3 vPos; varying vec3 vNormal; varying float vSoft; varying float vFar; varying vec4 vHome;
        void main() {
            // which picture and which light square this side belongs to, so the fragment shader can stay inside them
            vHome = vec4(floor(aUv * uTiles) / uTiles, floor(aLight * uLightSize / 8.0) * 8.0 / uLightSize);
            vec3 p = aPos;
            if (aSway > 0.0) {
                float w = sin(uTime * 1.7 + p.x * 0.045 + p.z * 0.06) + 0.5 * sin(uTime * 2.9 + p.z * 0.11);
                p.x += w * aSway; p.z += w * aSway * 0.6;
            }
            // while an island comes together, each ring of blocks rises into place a moment after the one inside it
            if (uGrow < 1.0) {
                float g = clamp(uGrow * 2.2 - length(p.xz) * 0.0034, 0.0, 1.0); g = 1.0 - (1.0 - g) * (1.0 - g) * (1.0 - g);
                p.y -= (1.0 - g) * 420.0;
            }
            float f = aFace; vSoft = 0.0;
            bool bunch = f > 15.5;
            if (bunch) f -= 16.0;
            if (f > 7.5) { f -= 8.0; vSoft = 1.0; }
            vec3 n = f < 0.5 ? vec3(0.0, 1.0, 0.0) : f < 1.5 ? vec3(0.0, -1.0, 0.0) : f < 2.5 ? vec3(0.0, 0.0, 1.0) : f < 3.5 ? vec3(0.0, 0.0, -1.0) : f < 4.5 ? vec3(1.0, 0.0, 0.0) : f < 5.5 ? vec3(-1.0, 0.0, 0.0) : vec3(0.0, 1.0, 0.0);
            if (f > 5.5) vSoft = 2.0;
            if (bunch) vSoft = 3.0;
            vec4 w4 = uModel * vec4(p, 1.0);
            vNormal = normalize((uModel * vec4(n, 0.0)).xyz);
            // planets are lit as the round things they are, with only a hint of each block's own sides
            if (uBall.w > 0.0) vNormal = normalize(mix(vNormal, normalize(w4.xyz - uBall.xyz), uBall.w));
            vPos = w4.xyz; vUv = aUv; vLight = aLight;
            vec4 e = uView * w4;
            vFar = -e.z;
            gl_Position = uProj * e;
        }
    """

    /**
     * Blocks: the picture lit by the sun (with the shadows and spots of light from the light map, and
     * the player's own moving shadow), the sky, light bounced from below, and lanterns.
     */
    private const val BLOCKS = GRADE + """
        uniform sampler2D uTex; uniform sampler2D uLightMap;
        uniform vec3 uSun; uniform vec3 uSunC; uniform vec3 uAbove; uniform vec3 uBelow; uniform vec3 uFog; uniform vec4 uPlayer; uniform vec4 uFriends[3];
        uniform vec3 uBounce; uniform float uLamps; uniform float uFogStart; uniform float uFogEnd; uniform float uBaked; uniform float uGlow; uniform float uTiles; uniform vec2 uLightSize; uniform vec3 uEmit;
        varying vec4 vHome; varying vec2 vUv; varying vec2 vLight; varying vec3 vPos; varying vec3 vNormal; varying float vSoft; varying float vFar;
        float shadeOf(vec4 who, vec3 p) {
            if (who.w < 0.5) return 1.0;
            vec3 a = who.xyz + vec3(0.0, 3.5, 0.0); vec3 d = vec3(0.0, 24.0, 0.0); vec3 r = p - a;
            float g = dot(uSun, d); float c = dot(uSun, r); float f = dot(d, r);
            float u = clamp((f - g * c) / max(576.0 - g * g, 1.0), 0.0, 1.0);
            float t = u * g - c;
            if (t < 0.0) return 1.0;
            float away = length(r + t * uSun - u * d);
            float soft = 1.0 + t * 0.045;
            return smoothstep(4.4 - soft, 4.4 + soft, away);
        }
        // the dark right under someone's feet
        float underOf(vec4 who, vec3 p) {
            vec3 d = p - who.xyz;
            return 1.0 - 0.55 * who.w * exp(-dot(d.xz, d.xz) / 34.0) * smoothstep(7.0, 0.0, abs(d.y));
        }
        float under(vec3 p) { return underOf(uPlayer, p) * underOf(uFriends[0], p) * underOf(uFriends[1], p) * underOf(uFriends[2], p); }
        float playerShade(vec3 p) { return shadeOf(uPlayer, p) * shadeOf(uFriends[0], p) * shadeOf(uFriends[1], p) * shadeOf(uFriends[2], p); }
        void main() {
            float hair = 0.03 / uTiles;
            vec4 c = texture2D(uTex, clamp(vUv, vHome.xy + hair, vHome.xy + 1.0 / uTiles - hair));
            HOLES
            vec3 base = c.rgb * c.rgb * (0.35 + 0.65 * c.rgb);
            base = mix(vec3(dot(base, vec3(0.3, 0.59, 0.11))), base, 0.86);
            // wide patches a little lighter or darker, so a meadow is not one flat colour
            base *= 1.0 + 0.10 * uBaked * sin(vPos.x * 0.027 + 1.7 * sin(vPos.z * 0.021)) * sin(vPos.z * 0.031 + 1.3 * sin(vPos.x * 0.017));
            vec4 lm = texture2D(uLightMap, clamp(vLight, vHome.zw + 0.5 / uLightSize, vHome.zw + 7.5 / uLightSize));
            vec3 n = normalize(vNormal);
            float facing = dot(n, uSun);
            float sun = vSoft > 2.5 ? 0.42 + 0.58 * max(facing, 0.0) : vSoft > 1.5 ? 0.72 : vSoft > 0.5 ? 0.30 + 0.70 * max(facing, 0.0) : max(facing, 0.0);
            sun *= uBaked > 0.5 ? lm.r * playerShade(vPos) : 1.0;
            float open = lm.g * lm.g * 0.5 + lm.g * 0.5;
            vec3 light = uSunC * sun + mix(uBelow, uAbove, 0.5 + 0.5 * n.y) * open;
            light += uBounce * lm.a;
            light *= uBaked > 0.5 ? under(vPos) : 1.0;
            // warm close to a lantern, easing off before it turns everything yellow
            light += vec3(1.0, 0.60, 0.30) * uLamps * lm.b / (1.0 + 0.75 * lm.b * uLamps);
            vec3 col = base * light;
            col += base * lm.b * lm.b * 1.8 * uGlow;
            col += uEmit * (0.3 + 0.9 * base);
            float far = clamp((vFar - uFogStart) / (uFogEnd - uFogStart), 0.0, 1.0);
            col = mix(col, uFog, far * far * 0.85);
            gl_FragColor = vec4(grade(col), 1.0);
        }
    """

    /** For pictures with holes. */
    val WORLD_FRAGMENT = BLOCKS.replace("HOLES", """if (c.a < 0.5) discard;
            if (vSoft > 2.5) {
                // a bunch of leaves: square pieces missing towards its edge
                vec2 q = floor((vUv - vHome.xy) * uTiles * 16.0); vec2 o = (q - 7.5) / 8.0;
                if (length(o) + 0.42 * fract(sin(dot(q + vHome.xy * 61.0, vec2(12.9898, 78.233))) * 43758.5453) > 1.02) discard;
            }""")
    /** For whole pictures: without holes the graphics chip can skip what is hidden behind something else. */
    val WHOLE_FRAGMENT = BLOCKS.replace("HOLES", "")

    /**
     * The square planets (see [Planets.box]). [uBuilt]: how many of its pieces are there; the next ones
     * drop onto it one by one. [uRound] lets each side catch a little light like the round thing it stands for.
     */
    const val BOX_VERTEX = """
        uniform mat4 uProj; uniform mat4 uView; uniform mat4 uModel; uniform float uBuilt; uniform float uRound;
        attribute vec3 aPos; attribute vec2 aOn; attribute vec2 aSide; attribute vec3 aFace; attribute float aTurn;
        varying vec2 vOn; varying vec2 vSide; varying vec3 vNormal; varying vec3 vPos;
        void main() {
            float g = uBuilt >= 1.0 ? 1.0 : clamp((uBuilt * 1.12 - aTurn) * 9.0, 0.0, 1.0);
            vec4 w = uModel * vec4(aPos + aFace * (1.0 - g) * (1.0 - g) * 0.45, 1.0);
            vNormal = (uModel * vec4(mix(aFace, aPos, uRound), 0.0)).xyz;
            vOn = aOn; vSide = aSide; vPos = w.xyz;
            gl_Position = g <= 0.0 ? vec4(0.0, 0.0, -9.0, 1.0) : uProj * uView * w;
        }
    """

    /** Its map: squares with clean edges at any size ([uSharp]: how many dots of the screen one covers), water that mirrors the sun, and fire. */
    const val BOX_FRAGMENT = GRADE + """
        uniform sampler2D uTex; uniform float uSharp; uniform float uSquares; uniform vec3 uSun; uniform vec3 uSunC; uniform vec3 uAbove; uniform vec3 uBelow;
        uniform vec3 uCam; uniform vec3 uAir; uniform float uGlow;
        varying vec2 vOn; varying vec2 vSide; varying vec3 vNormal; varying vec3 vPos;
        void main() {
            // between two squares the colours meet within one dot of the screen instead of jumping
            vec2 t = vOn - 0.5; vec2 f = floor(t);
            t = clamp(f + 0.5 + clamp((t - f - 0.5) * uSharp + 0.5, 0.0, 1.0), 0.5, uSquares - 0.5);
            vec4 c = texture2D(uTex, vSide + t / (uSquares * 4.0));
            vec3 base = c.rgb * c.rgb * (0.35 + 0.65 * c.rgb);
            vec3 n = normalize(vNormal); vec3 v = normalize(uCam - vPos);
            float wet = clamp(1.0 - abs(c.a - 0.75) * 5.0, 0.0, 1.0); float fire = clamp(1.0 - c.a * 2.2, 0.0, 1.0);
            vec3 light = uSunC * max(dot(n, uSun), 0.0) + mix(uBelow, uAbove, 0.5 + 0.5 * n.y);
            vec3 col = base * light;
            col += uSunC * pow(max(dot(n, normalize(uSun + v)), 0.0), 46.0) * wet * 0.35;
            col += base * fire * uGlow;
            // thin air along its edges
            vec2 e = abs(vOn / uSquares * 2.0 - 1.0);
            col += uAir * pow(max(e.x, e.y), 9.0);
            gl_FragColor = vec4(grade(col), 1.0);
        }
    """

    /** As far away as things can be: drawn last, only where nothing else is. */
    const val SKY_VERTEX = """
        attribute vec2 aP; varying vec2 vP;
        void main() { vP = aP; gl_Position = vec4(aP, 1.0, 1.0); }
    """

    /** The whole background: sky, sun, stars, the sea of clouds under the island, and deep space higher up. */
    const val SKY_FRAGMENT = GRADE + SKY_AT + """
        uniform mat4 uTurn; uniform vec4 uLens; uniform vec3 uCam; uniform vec3 uCloud; uniform vec3 uCloudS; uniform vec3 uTint;
        uniform float uTime; uniform float uStars; uniform float uSpace; uniform sampler2D uNoise;
        varying vec2 vP;
        float cell(vec3 p) { return fract(sin(dot(p, vec3(12.9898, 78.233, 37.719))) * 43758.5453); }
        void main() {
            vec3 d = normalize((uTurn * vec4((vP.x - uLens.z) * uLens.x, vP.y * uLens.y, -1.0, 0.0)).xyz);
            vec3 c = skyAt(d);
            float s = max(dot(d, uSun), 0.0);
            float under = clamp(-d.y, 0.0, 1.0);
            if (d.y < 0.0 && uSpace < 1.0) {
                float t = (uCam.y + 300.0) / max(under, 0.015);
                vec2 p = uCam.xz + d.xz * t;
                vec2 q = p / 2600.0 + vec2(uTime * 0.0016, uTime * 0.0007);
                float a = texture2D(uNoise, q).r; float b = texture2D(uNoise, q * 3.1 + 0.37).r;
                float puff = a * 0.68 + b * 0.32;
                float thick = smoothstep(0.40, 0.66, puff);
                float toSun = texture2D(uNoise, q + uSun.xz * 0.022).r * 0.68 + texture2D(uNoise, (q + uSun.xz * 0.008) * 3.1 + 0.37).r * 0.32;
                float lit = clamp(0.52 + (puff - toSun) * 3.4, 0.0, 1.0);
                vec3 sea = mix(uZenith * 0.85 + uHorizon * 0.12, mix(uCloudS, uCloud, lit), thick);
                c = mix(c, sea, smoothstep(0.0, 0.16, under) * exp(-t / 5200.0));
            }
            float veil = 0.0;
            if (d.y > 0.0 && uSpace < 1.0) {
                // clouds overhead: soft heaps, lit from the sun's side
                vec2 p = (uCam.xz + d.xz * (1100.0 / (d.y + 0.10))) / 5200.0 + vec2(uTime * 0.0011, uTime * 0.0005);
                float a = texture2D(uNoise, p).r * 0.62 + texture2D(uNoise, p * 2.7 + 0.31).r * 0.38;
                float b = texture2D(uNoise, p + uSun.xz * 0.03).r * 0.62 + texture2D(uNoise, (p + uSun.xz * 0.012) * 2.7 + 0.31).r * 0.38;
                veil = smoothstep(0.50, 0.70, a) * smoothstep(0.02, 0.16, d.y) * (1.0 - uSpace);
                vec3 lit = mix(mix(uCloudS, uHorizon, 0.25), uCloud, clamp(0.45 + (a - b) * 3.6, 0.0, 1.0)) + uSunC * pow(s, 24.0) * 0.5;
                c = mix(c, lit, veil * 0.88);
            }
            c += uSunC * smoothstep(0.99935, 0.99965, s) * 5.0 * step(0.0, d.y + 0.02) * (1.0 - veil);
            if (uStars > 0.01) {
                // a round point here and there, some bigger, a few warm or cold
                vec3 q = d * 95.0; vec3 g = floor(q); float r = cell(g); float r2 = fract(r * 317.0);
                float size = 0.10 + 0.26 * r2 * r2;
                float star = step(0.985, r) * smoothstep(size, size * 0.25, length(q - g - 0.5)) * (0.7 + 0.3 * sin(uTime * 1.6 + r * 9000.0)) * (0.35 + r2);
                c += mix(vec3(1.0, 0.86, 0.72), vec3(0.78, 0.88, 1.0), r2) * star * uStars * 1.5 * max(smoothstep(-0.02, 0.25, d.y), uSpace) * (1.0 - veil);
            }
            if (uSpace > 0.0) {
                float band = dot(d, normalize(vec3(0.35, 0.82, 0.30)));
                float dust = texture2D(uNoise, vec2(atan(d.z, d.x) * 0.55, band * 0.9)).r * texture2D(uNoise, d.xz * 0.8 + 0.2).r;
                c += (uTint * 0.55 + vec3(0.03, 0.03, 0.05)) * exp(-band * band * 7.0) * smoothstep(0.12, 0.62, dust) * uSpace;
            }
            gl_FragColor = vec4(grade(c), 1.0);
        }
    """

    /** The pond: it mirrors the sky, more the flatter you look at it, with small moving waves; and water falling. */
    const val WATER_FRAGMENT = GRADE + SKY_AT + """
        uniform sampler2D uLightMap; uniform sampler2D uNoise; uniform vec3 uCam; uniform vec3 uAbove; uniform vec3 uWater; uniform vec3 uFog; uniform vec4 uPlayer;
        uniform float uTime; uniform float uFogStart; uniform float uFogEnd;
        varying vec2 vUv; varying vec2 vLight; varying vec3 vPos; varying vec3 vNormal; varying float vSoft; varying float vFar;
        void main() {
            vec3 lm = texture2D(uLightMap, vLight).rgb;
            vec3 v = normalize(vPos - uCam);
            vec3 body = uWater * uWater * (uAbove * (0.35 + 0.65 * lm.g) + uSunC * lm.r * 0.32);
            vec3 col; float a;
            if (vNormal.y < 0.5) {
                float line = texture2D(uNoise, vec2((vPos.x + vPos.z) * 0.02, vPos.y * 0.003 + uTime * 0.28)).r;
                col = mix(body, (uAbove + uSunC * 0.3) * 0.9, smoothstep(0.42, 0.72, line));
                a = 0.8 * smoothstep(-150.0, 0.0, vPos.y);
            } else {
                vec2 q = vPos.xz / 110.0; float t = uTime * 0.014;
                float h0 = texture2D(uNoise, q + vec2(t, t * 0.6)).r + texture2D(uNoise, q * 2.1 - vec2(t, t * 0.4)).r;
                float hx = texture2D(uNoise, q + vec2(t + 0.012, t * 0.6)).r + texture2D(uNoise, q * 2.1 - vec2(t - 0.012, t * 0.4)).r;
                float hz = texture2D(uNoise, q + vec2(t, t * 0.6 + 0.012)).r + texture2D(uNoise, q * 2.1 - vec2(t, t * 0.4 - 0.012)).r;
                vec3 n = normalize(vec3((h0 - hx) * 1.1, 1.0, (h0 - hz) * 1.1));
                vec3 r = reflect(v, n); r.y = abs(r.y);
                float f = 0.05 + 0.95 * pow(1.0 - max(dot(-v, n), 0.0), 5.0);
                col = mix(body, skyAt(r) * (0.45 + 0.55 * lm.g), f) + uSunC * pow(max(dot(r, uSun), 0.0), 180.0) * 2.5 * lm.r;
                a = mix(0.66, 0.97, f);
            }
            float far = clamp((vFar - uFogStart) / (uFogEnd - uFogStart), 0.0, 1.0);
            gl_FragColor = vec4(grade(mix(col, uFog, far * far * 0.85)), a);
        }
    """

    /** Small flat pieces that face you: petals, leaves, snow (kind 0), soft lights (kind 1), a planet's thin air (kind 2) and light in big squares (kind 3). */
    const val BIT_VERTEX = """
        uniform mat4 uProj; uniform mat4 uView;
        attribute vec3 aPos; attribute vec2 aCorner; attribute vec4 aColor; attribute vec3 aKind;
        varying vec4 vColor; varying vec2 vAt; varying float vKind;
        void main() {
            vec4 e = uView * vec4(aPos, 1.0);
            e.xy += aCorner;
            vColor = aColor; vAt = aKind.xy; vKind = aKind.z;
            gl_Position = uProj * e;
        }
    """
    const val BIT_FRAGMENT = GRADE + """
        uniform vec3 uSunV;
        varying vec4 vColor; varying vec2 vAt; varying float vKind;
        void main() {
            float r = length(vAt);
            if (vKind < 0.5) gl_FragColor = vec4(grade(vColor.rgb) * vColor.a, vColor.a);
            else if (vKind < 1.5) {
                float a = vColor.a * pow(max(0.0, 1.0 - r), 2.2);
                gl_FragColor = vec4(vColor.rgb * a, 0.0);
            } else if (vKind > 2.5) {
                vec2 q = (floor(vAt * 13.0) + 0.5) / 13.0;
                float a = floor(pow(max(0.0, 1.0 - length(q)), 1.7) * 14.0) / 14.0;
                gl_FragColor = vec4(vColor.rgb * a * vColor.a, 0.0);
            } else {
                // a planet's air: brightest right at its edge, gone a little way out, stronger on the sunny side
                float rim = pow(clamp((1.0 - r) / 0.28, 0.0, 1.0), 2.2) * smoothstep(0.45, 0.72, r) * 0.8;
                float side = 0.25 + 0.75 * clamp(dot(normalize(vAt + 0.0001), normalize(uSunV.xy + 0.0001)) * 0.5 + 0.5 + uSunV.z * 0.2, 0.0, 1.0);
                gl_FragColor = vec4(vColor.rgb * rim * side * vColor.a, 0.0);
            }
        }
    """
}
