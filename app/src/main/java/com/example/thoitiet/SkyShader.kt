package com.example.thoitiet

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.RuntimeShader
import android.graphics.Shader
import androidx.annotation.RequiresApi

/**
 * Hieu ung troi ve bang GPU (Android 13+). Tab thoi tiet duoc coi nhu nhin qua o kinh: mua roi ben ngoai,
 * giot nuoc dong tren kinh be cong canh phia sau roi chay xuong. Ket qua la mau da nhan san do trong
 * (premultiplied) de phu len tranh. Moi thu tinh thang tu thoi gian nen khong luu trang thai.
 */
@RequiresApi(33)
internal class SkyShader(private val density: Float) {
    private val shader = RuntimeShader(CODE)
    private val paint = Paint().also { it.shader = shader }
    private var sharp: Bitmap? = null
    private val placed = Matrix()

    /** Canh phia sau kinh; [matrix] dua anh ve dung cho, tinh tu goc tren trai cua vung ve. */
    fun behind(bitmap: Bitmap, matrix: Matrix) {
        if (bitmap === sharp && matrix == placed) return
        if (bitmap !== sharp) soft = blur(bitmap)
        sharp = bitmap
        placed.set(matrix)
        shader.setInputShader("photo", source(bitmap, matrix))
        val small = soft!!
        val grow = Matrix(matrix).apply { preScale(bitmap.width / small.width.toFloat(), bitmap.height / small.height.toFloat()) }
        shader.setInputShader("blurred", source(small, grow))
    }

    private var soft: Bitmap? = null

    // Thu nho dan tung nua de moi diem la trung binh that cua vung quanh no
    private fun blur(bitmap: Bitmap): Bitmap {
        var small = bitmap
        while (small.width > 48) small = Bitmap.createScaledBitmap(small, small.width / 2, maxOf(1, small.height / 2), true)
        return small
    }

    private fun source(bitmap: Bitmap, matrix: Matrix) =
        BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
            filterMode = BitmapShader.FILTER_MODE_LINEAR
            setLocalMatrix(matrix)
        }

    /** [tint] la do bao hoa roi he so do, xanh la, xanh duong, khop voi bo loc mau cua tranh. */
    fun draw(canvas: Canvas, area: RectF, sky: Sky, time: Float, full: Boolean, tint: FloatArray) {
        if (sharp == null) return
        val w = area.width() / density
        val h = area.height() / density
        shader.setFloatUniform("size", w, h)
        shader.setFloatUniform("density", density)
        shader.setFloatUniform("time", time)
        shader.setFloatUniform("kind", sky.effect.ordinal.toFloat())
        shader.setFloatUniform("rain", sky.rain)
        shader.setFloatUniform("snow", sky.snow)
        shader.setFloatUniform("frost", sky.frost)
        shader.setFloatUniform("damp", sky.damp)
        shader.setFloatUniform("lean", Tilt.x)
        shader.setFloatUniform("wet", if (sky.wet) 1f else 0f)
        shader.setFloatUniform("tilt", (sky.wind / 60f).coerceIn(0.03f, 1.5f))
        shader.setFloatUniform("gale", sky.gale)
        shader.setFloatUniform("full", if (full) 1f else 0f)
        val sun = sky.sun
        shader.setFloatUniform("sunny", sun?.x ?: 0.88f, sun?.y ?: 0f, sun?.low ?: 0f, sun?.cloud ?: 0f)
        shader.setFloatUniform("disc", if (sun?.disc == true && full) sun.risen else 0f)
        shader.setFloatUniform("night", if (sky.light == Sky.Light.NIGHT) 1f else 0f)
        shader.setFloatUniform("tint", tint)
        val strike = if (sky.effect == Sky.Effect.STORM) Sky.lightning(time) else null
        shader.setFloatUniform("strike", strike?.flash ?: 0f, strike?.bolt ?: 0f, strike?.x ?: 0f, strike?.seed ?: 0f)
        // Trang chi ve khi nen la mau tron; tranh dem thuong da co trang san
        val moon = sky.moon
        shader.setFloatUniform("moon", moon?.phase ?: -1f, moon?.path ?: 0f, moon?.let { Sky.lit(it.phase) * (1 - 0.94f * (sky.shade?.cover ?: 0f)) } ?: 0f)
        val shade = sky.shade
        shader.setFloatUniform("shade", shade?.x ?: 0f, -(shade?.y ?: 0f), shade?.r ?: 0f, if (shade == null) 0f else if (shade.solar) 1f else 2f)
        shader.setFloatUniform("hidden", shade?.cover ?: 0f)
        canvas.save()
        canvas.translate(area.left, area.top)
        canvas.drawRect(0f, 0f, area.width(), area.height(), paint)
        canvas.restore()
    }

    private companion object {
        // Don vi trong shader la dp; u la vi tri diem dang ve
        const val CODE = """
            uniform float2 size;
            uniform float density;
            uniform float time;
            uniform float kind;
            uniform float rain;
            uniform float wet;
            uniform float snow;
            uniform float frost;
            uniform float damp;
            uniform float lean;
            uniform float tilt;
            uniform float gale;
            uniform float full;
            uniform float4 sunny;
            uniform float disc;
            uniform float4 shade;
            uniform float hidden;
            uniform float night;
            uniform float4 tint;
            uniform float4 strike;
            uniform float3 moon;
            uniform shader photo;
            uniform shader blurred;

            float hash(float2 p) {
                float3 q = fract(float3(p.x, p.y, p.x) * 0.1031);
                q += dot(q, q.yzx + 33.33);
                return fract((q.x + q.y) * q.z);
            }
            float2 hash2(float2 p) { return float2(hash(p), hash(p + 71.7)); }

            float noise(float2 p) {
                float2 i = floor(p);
                float2 f = fract(p);
                f = f * f * (3.0 - 2.0 * f);
                return mix(mix(hash(i), hash(i + float2(1.0, 0.0)), f.x),
                           mix(hash(i + float2(0.0, 1.0)), hash(i + float2(1.0, 1.0)), f.x), f.y);
            }
            float fbm(float2 p) {
                float v = 0.0;
                float a = 0.5;
                for (int i = 0; i < 5; i++) {
                    v += a * noise(p);
                    p = float2(p.x * 1.6 + p.y * 1.2, p.y * 1.6 - p.x * 1.2) + 17.3;
                    a *= 0.5;
                }
                return v;
            }

            float3 relight(float3 c) {
                float grey = dot(c, float3(0.213, 0.715, 0.072));
                return clamp(mix(float3(grey), c, tint.x) * tint.yzw, 0.0, 1.0);
            }
            float3 scene(float2 u) { return relight(float3(photo.eval(clamp(u, float2(0.0), size) * density).rgb)); }
            float3 haze(float2 u) {
                float r = 9.0;
                float3 c = float3(blurred.eval((u + float2(r, r)) * density).rgb) + float3(blurred.eval((u + float2(-r, r)) * density).rgb)
                         + float3(blurred.eval((u + float2(r, -r)) * density).rgb) + float3(blurred.eval((u - float2(r, r)) * density).rgb);
                return relight(c * 0.25);
            }

            // Phu mau c voi do dam a len ket qua dang co
            float4 over(float4 base, float3 c, float a) {
                a = clamp(a, 0.0, 1.0);
                return float4(c * a, a) + base * (1.0 - a);
            }

            // Mat giot nuoc: xy la do nghieng cua mat giot, z la do phu
            float3 bead(float2 d, float r, float seed) {
                if (r < 0.35) return float3(0.0);
                // Meo nhe cho khoi tron nhu ve bang compa; phan duoi nang hon phan tren
                d.x += r * 0.11 * sin(d.y / r * 1.9 + seed * 6.3);
                d.y += r * 0.08 * sin(d.x / r * 2.3 + seed * 11.0);
                d.x *= 1.0 + 0.22 * clamp(-d.y / r, -0.4, 1.0);
                float l = length(d) / r;
                return float3(d / r, 1.0 - smoothstep(1.0 - 0.9 / r, 1.0, l));
            }

            float3 keep(float3 a, float3 b) { return b.z > a.z ? b : a; }

            // Giot dong li ti: lon dan len roi mat khi bi giot khac cuon di
            float3 beads(float2 u, float cell, float amount, float salt) {
                float2 g = u / cell;
                float2 id = floor(g);
                float age = time * (0.02 + 0.03 * hash(id + salt)) + hash(id + salt + 5.0);
                float turn = floor(age);
                float life = fract(age);
                float2 key = id + salt + turn * 3.7;
                if (hash(key + 9.0) > amount) return float3(0.0);
                float big = hash(key + 2.0);
                float r = cell * mix(0.10, 0.34, big * big) * smoothstep(0.0, 0.3, life) * (1.0 - smoothstep(0.96, 1.0, life));
                float2 center = 0.5 + (hash2(key) - 0.5) * 0.3;
                return bead((g - id - center) * cell, r, big);
            }

            // Giot nang chay xuong: di roi khung, duong di ngoan ngoeo, de lai vet uot va hat nho phia sau.
            // w la vet uot (cho do kinh sach hoi nuoc)
            float4 runner(float2 u, float2 cell, float amount, float salt) {
                float column = floor(u.x / cell.x);
                float seed = hash(float2(column, salt));
                // Moi giot luc nhanh luc cham khac nhau nhung khong bao gio chay nguoc len
                float pace = time + 1.5 * sin(time * 0.37 + seed * 31.0) + 0.9 * sin(time * 0.83 + seed * 17.0);
                float run = pace * (0.09 + 0.17 * seed) * (rain > 0.0 ? 0.75 + 0.5 * rain : 0.45) + seed * 40.0;
                float beat = 6.2832 * (2.0 + floor(seed * 2.0));
                run += -sin(run * beat) / beat * 0.97 - sin(run * 6.2832) / 6.2832 * 0.5;
                float y = u.y / cell.y - run;
                float row = floor(y);
                float f = y - row;
                float2 key = float2(column, row) + salt;
                if (hash(key) > amount) return float4(0.0);
                float weight = hash(key + 4.0);
                float r = mix(2.6, 5.6, weight);
                // Duong di chi phu thuoc do cao nen vet nam dung cho giot da qua
                float path = (noise(float2(u.y / 46.0, column * 7.1 + salt)) - 0.5) * 0.62
                           + (noise(float2(u.y / 13.0, column * 3.3 + salt)) - 0.5) * 0.16;
                float x = u.x - (column + 0.5 + path) * cell.x;
                float below = (f - 0.86) * cell.y;
                float2 d = float2(x, below);
                // Dang chay thi keo dai ve phia tren
                d.y *= below < 0.0 ? 0.62 : 1.05;
                float3 drop = bead(d, r, weight);
                float up = clamp(-below / (cell.y * 0.8), 0.0, 1.0);
                float behind = step(below, 0.0);
                float width = r * mix(0.85, 0.30, up);
                float trail = behind * (1.0 - smoothstep(width * 0.6, width, abs(x))) * (1.0 - up) * (1.0 - up);
                // Hat nho sot lai doc vet
                float step_ = 8.5;
                float slot = floor(u.y / step_);
                float some = hash(float2(slot, column + salt));
                float left = behind * step(0.45, some) * r * 0.42 * some * (1.0 - up) * smoothstep(0.0, 0.10, up);
                float3 small = bead(float2(x + (some - 0.7) * r * 0.5, (fract(u.y / step_) - 0.5) * step_), left, some);
                return float4(keep(drop, small), max(trail, drop.z));
            }

            // Mua roi ben ngoai: vet dai do mat (va ong kinh) nhin hat roi nhanh
            float streaks(float2 u, float gap, float len, float speed, float amount, float salt) {
                // Gio giat tung con lam man mua nga nghieng
                u.x += u.y * tilt * (0.85 + 0.30 * noise(float2(time * 0.6, salt)) + gale * (0.16 * sin(time * 0.9) + 0.09 * sin(time * 2.3 + 1.0)));
                float column = floor(u.x / gap);
                float seed = hash(float2(column, salt));
                float y = (u.y - time * speed * (0.85 + 0.3 * seed)) / (len * 5.0) + seed * 37.0;
                float2 key = float2(column, floor(y) + salt);
                if (hash(key) > amount) return 0.0;
                float f = fract(y) * 5.0 - hash(key + 3.0) * 4.0;
                float along = smoothstep(0.0, 0.75, f) * (1.0 - smoothstep(0.85, 1.0, f));
                float x = abs(fract(u.x / gap) - 0.25 - 0.5 * hash(key + 6.0)) * gap;
                float thin = (0.45 + len * 0.012) * sqrt(1.0 + tilt * tilt);
                return along * (1.0 - smoothstep(thin * 0.3, thin, x));
            }

            // Tia set gay khuc: duong gap nhieu tang, co nhanh re
            float bolt(float2 u) {
                float seed = strike.w * 13.0;
                float end = size.y * mix(0.42, 0.62, hash(float2(seed, 1.0)));
                float path = strike.z * size.x + (noise(float2(u.y / 70.0, seed)) - 0.5) * 90.0
                    + (noise(float2(u.y / 19.0, seed + 5.0)) - 0.5) * 30.0 + (noise(float2(u.y / 5.0, seed + 9.0)) - 0.5) * 9.0;
                float d = abs(u.x - path);
                float fade = 1.0 - smoothstep(end * 0.7, end, u.y);
                float light = ((1.0 - smoothstep(0.9, 2.4, d)) + 0.62 * exp(-d / 6.0) + 0.30 * exp(-d / 34.0)) * fade;
                for (int i = 0; i < 3; i++) {
                    float k = float(i);
                    float from = end * (0.18 + 0.22 * k);
                    float go = u.y - from;
                    float reach = end * 0.34;
                    float side = hash(float2(seed, k + 20.0)) > 0.5 ? 1.0 : -1.0;
                    float x = path + side * go * (0.45 + 0.4 * hash(float2(seed, k + 30.0))) + (noise(float2(u.y / 8.0, seed + k * 7.0)) - 0.5) * 14.0 * smoothstep(0.0, 20.0, go);
                    float b = abs(u.x - x);
                    float on = step(0.0, go) * (1.0 - smoothstep(reach * 0.4, reach, go));
                    light += on * (0.8 * (1.0 - smoothstep(0.5, 1.5, b)) + 0.28 * exp(-b / 5.0));
                }
                return light;
            }

            // Canh nhin xuyen qua giot nuoc: lon nguoc, vien toi, dom sang phia nguon sang
            float3 glassDrop(float2 u, float3 drop, float flash) {
                float2 n = drop.xy;
                float l = min(length(n), 1.0);
                float2 at = u - n * (22.0 + 60.0 * l * l);
                float3 c = mix(scene(at), haze(at), 0.35);
                // Troi nam lon xuong duoi nen day giot sang, dinh giot toi
                c *= 0.72 + 0.62 * smoothstep(-0.7, 0.9, n.y);
                c += 0.10 * smoothstep(0.1, 0.9, n.y) * (1.0 - 0.6 * night);
                c *= 1.0 - 0.50 * pow(l, 5.0);
                float shine = 1.0 - smoothstep(0.08, 0.24, length(n - float2(-0.34, -0.42)));
                c += shine * mix(0.75, 0.40, night);
                return clamp(c + flash * 0.5, 0.0, 1.0);
            }

            float4 rainOut(float2 u, float edge) {
                float flash = strike.x;
                float4 o = float4(0.0);
                float3 sky = haze(u);
                // Mua xa thi mo nhu man suong, mua gan thi thua va ro
                float veil = (0.05 + rain * 0.27) * (0.65 + 0.7 * fbm(float2(u.x / 150.0 + time * 0.12, u.y / 420.0 - time * 0.5)));
                float3 pale = mix(sky, mix(float3(0.74, 0.80, 0.85), float3(0.20, 0.25, 0.34), night), 0.55);
                // Bao thi troi sam lai
                o = over(o, sky * 0.42 + float3(0.02, 0.03, 0.04), gale * 0.42 * edge);
                o = over(o, pale, veil * edge);
                // Mua phun chi co hat nho roi cham; mua cang to hat cang lon, dai va nhanh
                float fast = mix(0.55, 1.15, rain);
                float far = streaks(u, 5.0, 15.0 * mix(0.45, 1.2, rain), 620.0 * fast, 0.16 + 0.62 * rain, 1.0);
                float mid = streaks(u, 11.0, 30.0 * mix(0.6, 1.2, rain), 880.0 * fast, 0.90 * max(rain - 0.18, 0.0), 2.0);
                float near = streaks(u, 27.0, 58.0 * mix(0.7, 1.25, rain), 1250.0 * fast, 1.10 * max(rain - 0.45, 0.0) + 0.3 * gale, 3.0);
                float3 drops = mix(sky, float3(0.90, 0.95, 1.0), mix(0.72, 0.48, night));
                o = over(o, drops, (far * 0.20 + mid * 0.30 + near * 0.36) * (0.60 + 0.65 * rain) * (1.0 + 0.9 * gale) * edge);
                if (gale > 0.0) {
                    // Man nuoc trang bi gio quat ngang thanh tung dot
                    float2 q = float2(u.x + u.y * tilt * 0.7 + time * mix(260.0, 520.0, gale), u.y * 1.6);
                    float sheet = smoothstep(0.42, 0.78, fbm(float2(q.x / 330.0, q.y / 190.0)));
                    float fine = 0.55 + 0.9 * noise(float2(q.x / 26.0, (u.y - u.x * 0.35) / 5.0));
                    o = over(o, pale, sheet * fine * gale * (0.26 + 0.44 * rain) * edge);
                }
                if (strike.x > 0.0) {
                    // May sang bung quanh cho set danh, phan xa toi hon
                    float2 c = float2(strike.z * size.x, 0.0);
                    float clouds = 0.45 + 0.9 * fbm(u / 95.0 + strike.w);
                    float glow = exp(-length((u - c) / float2(size.x * 0.8, size.y * 0.42))) * clouds;
                    o = over(o, float3(0.80, 0.86, 1.0), flash * (0.12 + 0.62 * glow) * edge);
                    o = over(o, float3(0.95, 0.96, 1.0), strike.y * bolt(u) * edge);
                }
                return o;
            }

            float4 pane(float4 o, float2 u, float edge) {
                float power = max(max(rain, wet * 0.42), damp * 0.30);
                float falling = step(0.01, rain);
                // Gio manh day dong nuoc tren kinh xien theo
                float2 g = u + float2(u.y * (gale * 0.42 - lean * 0.5), 0.0);
                float4 a = runner(g, float2(46.0, 250.0), falling > 0.5 ? 0.02 + 0.84 * rain * rain : 0.10, 11.0);
                float4 b = runner(g + float2(19.0, 0.0), float2(33.0, 170.0), falling > 0.5 ? 0.03 + 0.66 * rain * rain : 0.06, 23.0);
                float clear = max(a.w, b.w);
                // Hoi nuoc mong tren mat kinh, giot chay qua thi lau sach
                float mist = falling * (0.22 + 0.24 * rain) * (0.75 + 0.5 * noise(u / 60.0));
                // Nom: hoi nuoc phu loang lo ca tam kinh, day hon o duoi thap
                if (damp > 0.0) mist = max(mist, damp * (0.30 + 0.55 * fbm(u / 110.0 + 3.0)) * mix(0.75, 1.0, u.y / size.y));
                float3 soft = haze(u);
                if (rain > 0.72) {
                    // Mua rat to: nuoc trai thanh mang chay lien tuc, canh phia sau gon song
                    float film = smoothstep(0.72, 1.0, rain);
                    float2 q = float2(g.x / 34.0, g.y / 120.0 - time * 1.5);
                    float wave = noise(q) * 0.65 + noise(q * 2.3 + 5.0) * 0.35 - 0.5;
                    float side = noise(q + float2(0.12, 0.0)) * 0.65 + noise(q * 2.3 + float2(5.28, 5.0)) * 0.35 - 0.5;
                    float3 c = scene(u + float2((side - wave) * 260.0, wave * 46.0)) + 0.9 * max(wave - side, 0.0);
                    o = over(o, c, film * (0.34 + 1.3 * abs(wave)) * edge);
                }
                o = over(o, soft * 0.94 + 0.05 * (1.0 - night), mist * (1.0 - clear) * edge);
                // Mang nuoc con lai tren vet chay bat sang nhe
                o = over(o, float3(0.92, 0.96, 1.0), clear * clear * mix(0.13, 0.07, night) * edge);
                float3 drop = keep(a.xyz, b.xyz);
                float free = 1.0 - smoothstep(0.02, 0.3, clear);
                drop = keep(drop, beads(u, 27.0, 0.74 * max(power - 0.12, 0.0), 31.0) * float3(1.0, 1.0, free));
                drop = keep(drop, beads(u + 7.0, 13.0, 0.06 + 0.52 * power, 47.0) * float3(1.0, 1.0, free));
                drop = keep(drop, beads(u + 3.0, 6.5, 0.20 + 0.30 * power + 0.35 * damp, 59.0) * float3(1.0, 1.0, free * 0.8));
                if (drop.z > 0.01) o = over(o, glassDrop(u, drop, strike.x), drop.z * edge * 0.94);
                return o;
            }

            // Troi lanh: suong gia ket tinh tu mep kinh vao, canh nhanh nhu duong xi
            float4 rime(float4 o, float2 u, float edge) {
                float2 near = min(u, size - u);
                float e = min(near.x, near.y * 1.6);
                float reach = min(mix(5.0, 40.0, frost), min(size.x, size.y) * 0.12);
                // Giua man hinh khong bao gio co suong, khoi tinh cho nhe may
                if (e > reach * 1.8) return o;
                float grow = 1.0 - smoothstep(0.0, reach, e + (fbm(u / 38.0) - 0.5) * reach * 1.5);
                grow *= edge;
                if (grow <= 0.0) return o;
                float2 bend = float2(noise(u / 17.0), noise(u / 17.0 + 9.0)) * 9.0;
                float2 q = u + bend;
                float needles = 0.0;
                for (int i = 0; i < 3; i++) {
                    float turn = 0.35 + float(i) * 1.0472;
                    float2 r = float2(q.x * cos(turn) + q.y * sin(turn), q.y * cos(turn) - q.x * sin(turn));
                    needles = max(needles, (1.0 - smoothstep(0.03, 0.16, abs(noise(float2(r.x / 26.0, r.y / 3.4) + float(i) * 13.0) - 0.5))));
                }
                float spark = step(0.985, hash(floor(u / 1.6))) * (0.5 + 0.5 * sin(time * 1.7 + hash(floor(u / 1.6) + 4.0) * 40.0));
                float3 c = mix(float3(0.90, 0.95, 1.0), float3(0.55, 0.64, 0.80), night);
                o = over(o, mix(haze(u), c, 0.45), grow * 0.40 * frost);
                return over(o, c, grow * (0.12 + 0.55 * needles + spark) * mix(0.35, 0.70, frost));
            }

            // Bong tuyet dap vao kinh: con nguyen canh mot luc roi tan thanh giot nuoc
            float4 landed(float4 o, float2 u, float edge) {
                float cell = mix(92.0, 58.0, snow);
                float2 id = floor(u / cell);
                float age = time * (0.05 + 0.04 * hash(id + 3.0)) + hash(id + 7.0);
                float life = fract(age);
                float2 key = id + floor(age) * 5.3;
                if (hash(key + 2.0) > mix(0.22, 0.72, snow)) return o;
                float2 d = (u / cell - id - 0.5 - (hash2(key) - 0.5) * 0.6) * cell;
                float big = hash(key + 8.0);
                float r = mix(4.0, 9.0, big);
                float l = length(d);
                float turn = abs(mod(atan(d.y, d.x) + big * 6.3, 1.0472) - 0.5236);
                float2 arm = float2(l * cos(turn), l * sin(turn));
                float star = (1.0 - smoothstep(0.35, 0.95, arm.y)) * (1.0 - smoothstep(r - 0.8, r, arm.x));
                // Hai cap nhanh con tren moi canh
                float twig = abs(arm.y - abs(fract(arm.x / (r * 0.42)) - 0.15) * 2.2);
                star = max(star, (1.0 - smoothstep(0.3, 0.9, twig)) * step(r * 0.35, arm.x) * (1.0 - smoothstep(r * 0.80, r * 0.95, arm.x)) * 0.8);
                float whole = smoothstep(0.0, 0.04, life) * (1.0 - smoothstep(0.30, 0.55, life));
                o = over(o, mix(float3(1.0), float3(0.75, 0.82, 0.95), night), star * whole * 0.92 * edge);
                float3 drop = bead(d, r * 0.5 * smoothstep(0.34, 0.60, life) * (1.0 - smoothstep(0.94, 1.0, life)), big);
                if (drop.z > 0.01) o = over(o, glassDrop(u, drop, 0.0), drop.z * 0.9 * edge);
                return o;
            }

            // La bi gio bao cuon bay ngang, xoay lat lien tuc
            float4 leaves(float4 o, float2 u, float edge) {
                for (int i = 0; i < 3; i++) {
                    float k = float(i);
                    float cell = 105.0 + 50.0 * k;
                    float2 p = u;
                    p.x += time * (210.0 + 130.0 * k) * (0.6 + 0.6 * gale);
                    p.y -= time * (26.0 + 14.0 * k) + sin(time * 1.3 + k * 2.0 + u.x / 160.0) * 16.0;
                    float2 id = floor(p / cell);
                    float2 key = id + k * 41.0;
                    if (hash(key) > 0.16 + 0.40 * gale) continue;
                    float2 d = (p / cell - id - 0.5 - (hash2(key + 2.0) - 0.5) * 0.6) * cell;
                    float spin = time * (3.0 + 5.0 * hash(key + 3.0)) + hash(key + 5.0) * 6.3;
                    d = float2(d.x * cos(spin) + d.y * sin(spin), d.y * cos(spin) - d.x * sin(spin));
                    float long_ = (4.2 + 2.6 * k) * (0.75 + 0.5 * hash(key + 11.0));
                    float wide = long_ * (0.12 + 0.34 * abs(sin(spin * 1.7 + 1.0)));
                    // Hai cung tron giao nhau thanh hinh la nhon hai dau
                    float x = clamp(d.x / long_, -1.0, 1.0);
                    float body = 1.0 - smoothstep(wide * (1.0 - x * x) - 0.5, wide * (1.0 - x * x) + 0.5, abs(d.y));
                    body *= step(abs(d.x), long_);
                    float3 c = mix(float3(0.24, 0.36, 0.14), float3(0.52, 0.40, 0.16), hash(key + 7.0)) * (0.75 + 0.4 * abs(sin(spin)));
                    c *= 1.0 - 0.35 * (1.0 - smoothstep(0.2, 0.7, abs(d.y)));
                    o = over(o, c * mix(1.0, 0.45, night), body * 0.88 * edge);
                }
                return o;
            }

            float4 snowfall(float2 u, float edge) {
                float4 o = float4(0.0);
                o = over(o, mix(float3(0.88, 0.91, 0.95), float3(0.30, 0.35, 0.46), night), mix(0.03, 0.34, snow) * (0.7 + 0.6 * noise(u / 110.0 + float2(time * 0.08, -time * 0.12))) * edge);
                for (int i = 0; i < 7; i++) {
                    float k = float(i) / 6.0;
                    float cell = mix(15.0, 120.0, k * k);
                    // Bong gan roi nhanh va dat gio nhieu hon bong xa
                    float2 p = u;
                    p.x += time * min(tilt, 0.9) * mix(40.0, 170.0, k) + sin(time * 0.35 + k * 9.0) * mix(4.0, 16.0, k);
                    // Xoay gio lam tung dam bong dat qua dat lai khong deu
                    p.x += (noise(float2(u.y / 130.0 + time * 0.22, k * 7.0 + time * 0.13)) - 0.5) * mix(14.0, 60.0, k) * (0.6 + 0.8 * snow);
                    p.y -= time * mix(17.0, 78.0, k) * mix(0.8, 1.25, snow);
                    float2 id = floor(p / cell);
                    float2 key = id + float(i) * 19.0;
                    if (hash(key + 8.0) > mix(0.13, 0.86, snow)) continue;
                    float big = hash(key + 5.0);
                    float r = mix(0.8, 6.5, k * k) * (0.7 + 0.6 * big) * mix(0.75, 1.20, snow);
                    float2 center = 0.5 + (hash2(key) - 0.5) * 0.45;
                    center.x += 0.16 * sin(time * (0.7 + big) + big * 6.3);
                    float2 d = (p / cell - id - center) * cell;
                    float turn = atan(d.y, d.x) + time * (big - 0.5);
                    float l = length(d) * (1.0 + 0.05 * sin(turn * 3.0) + 0.03 * sin(turn * 7.0 + big * 9.0));
                    // Ngoai tam net thi nhoe: bong rat gan mo va trong hon
                    float blur = 0.45 + 0.50 * abs(k - 0.45);
                    float a = (1.0 - smoothstep(r * (1.0 - blur), r * (1.0 + blur), l)) * mix(0.85, 0.42, k);
                    o = over(o, mix(float3(1.0), float3(0.72, 0.78, 0.90), night * 0.6), a * edge);
                }
                return o;
            }

            float4 fog(float2 u, float edge) {
                float2 p = u / 210.0;
                float drift = time * 0.022;
                float bend = fbm(p * 1.4 + float2(drift * 0.7, 3.0));
                float back = fbm(float2(p.x * 0.8 - drift, p.y * 2.1) + bend * 0.9);
                float front = fbm(float2(p.x * 1.3 - drift * 2.3, p.y * 3.2 + 9.0) + bend * 0.6);
                float v = u.y / size.y;
                // Suong la hoi nuoc lanh nen dong o thap, thua dan len cao
                float low = mix(0.35, 1.0, smoothstep(0.05, 0.75, v));
                float a = (0.20 + 0.75 * smoothstep(0.28, 0.72, back)) * low * 0.62 + 0.40 * smoothstep(0.45, 0.80, front) * low;
                float3 c = mix(haze(u), mix(float3(0.88, 0.90, 0.92), float3(0.24, 0.28, 0.36), night), 0.68);
                return over(float4(0.0), c, min(a, mix(0.80, 0.52, full)) * edge);
            }

            float4 clouds(float2 u, float edge) {
                float2 p = float2(u.x / 230.0 - time * (0.006 + tilt * 0.02), u.y / 120.0);
                float bend = fbm(p + 4.0);
                float body = fbm(p + bend * 0.8);
                float lit = fbm(p + bend * 0.8 + float2(0.05, 0.10));
                float v = u.y / size.y;
                float a = smoothstep(0.36, 0.74, body) * (1.0 - smoothstep(0.12, mix(0.95, 0.50, full), v));
                float side = clamp(0.62 + (body - lit) * 3.2, 0.0, 1.0);
                float3 c = mix(float3(0.46, 0.51, 0.57), float3(0.90, 0.92, 0.94), side);
                c = mix(c, c * float3(0.22, 0.26, 0.38), night);
                return over(float4(0.0), c, a * 0.50 * edge);
            }

            float4 sun(float2 u, float edge) {
                float2 d = u - sunny.xy * size;
                float r = max(length(d), 0.001);
                float low = sunny.z;
                float cloud = sunny.w;
                // Cang thap anh sang xanh cang bi khong khi tan mat, con lai vang cam
                float3 c = mix(float3(1.0, 0.975, 0.90), float3(1.0, 0.64, 0.32), low);
                // May troi ngang thi nang tu tu diu xuong roi sang lai; troi quang thi sang deu
                float open = 1.0 - cloud * 0.62 * smoothstep(0.35, 0.75, noise(float2(time * 0.07, 2.0)));
                // Quang sang do hoi am va bui: ruc sat mat troi, giam rat nhanh roi loang rong ra ca vom troi
                float halo = 0.50 * exp(-r / 24.0) + 0.27 * exp(-r / 90.0) + mix(0.26, 0.17, low) * exp(-r / 340.0);
                halo += low * 0.20 * exp(-abs(d.y) / 120.0) * exp(-abs(d.x) / 420.0);
                float eaten = abs(shade.w - 1.0) < 0.5 ? hidden : 0.0;
                open *= 1.0 - 0.94 * eaten;
                // Nhat thuc che gan het thi troi toi sam lai nhu chap toi
                float4 o = over(float4(0.0), float3(0.015, 0.03, 0.09), 0.80 * eaten * eaten * eaten);
                o = over(o, c, halo * open);
                float2 way = d / r;
                if (cloud > 0.0) {
                    // Chum tia chi co khi nang lot qua ke may, xoe ra tu mat troi va troi cham theo may
                    float ray = noise(way * 5.0 + float2(time * 0.03, 1.0)) * 0.62 + noise(way * 12.0 - float2(time * 0.04, 7.0)) * 0.38;
                    float beam = smoothstep(0.50, 0.78, ray) * smoothstep(26.0, 130.0, r) * exp(-r / 300.0);
                    o = over(o, c, beam * 0.30 * cloud * open);
                }
                if (disc > 0.0 && shade.w > 0.5) {
                    // Nhin nhu qua kinh loc: thay ro vien mat troi va vet khuyet do mat trang che
                    float R = 22.0;
                    float2 q = d / R;
                    float l = length(q);
                    float m = length(q - shade.xy);
                    float away = smoothstep(-0.03, 0.03, m - shade.z);
                    float whole = smoothstep(0.985, 1.0, eaten) * step(1.0, shade.z);
                    // Che kin thi hien vanh nhat hoa trang ngoc voi cac dai sang toe ra
                    float2 dir = q / max(l, 0.001);
                    float plume = 0.55 + 0.9 * noise(dir * 3.0 + 5.0) * noise(dir * 7.0 + float2(time * 0.02, 1.0)) + 0.25 * abs(dir.x);
                    float corona = exp(-max(l - 1.0, 0.0) * (2.1 / plume)) * away;
                    o = over(o, float3(0.93, 0.96, 1.0), (0.85 * corona + 0.25 * exp(-l * 0.55)) * whole * disc);
                    o = over(o, float3(0.01, 0.015, 0.04), (1.0 - away) * 0.92 * whole * disc);
                    o = over(o, mix(float3(1.0, 0.93, 0.70), float3(1.0, 0.72, 0.38), low), (1.0 - smoothstep(0.96, 1.04, l)) * away * disc);
                } else if (disc > 0.0) {
                    // Nguon sang qua manh nen mat thay quang chay trang, khong thay ro vien; luc thap moi hien tron dia
                    float R = mix(13.0, 17.0, low);
                    float3 core = mix(float3(1.0), float3(1.0, 0.86, 0.62), low);
                    float turn = atan(d.y, d.x);
                    float spike = pow(abs(cos(turn * 3.0 + 0.3)), 46.0) * exp(-r / 34.0) * (1.0 - 0.75 * low);
                    o = over(o, core, spike * 0.50 * open * disc);
                    o = over(o, core, (1.0 - smoothstep(R - mix(7.0, 1.2, low), R + mix(6.0, 1.0, low), r)) * mix(1.0, 0.86, low) * mix(1.0, open, 0.5) * disc);
                }
                // Bui chi loe len khi gan huong nang
                for (int i = 0; i < 2; i++) {
                    float k = float(i);
                    float cell = 74.0 + 50.0 * k;
                    float2 p = u + float2(time * (3.0 + 2.0 * k), -time * (1.6 + k) + sin(time * 0.3 + k) * 6.0);
                    float2 id = floor(p / cell);
                    float2 at = (p / cell - id - 0.5 - (hash2(id + k * 31.0) - 0.5) * 0.7) * cell;
                    float blink = 0.5 + 0.5 * sin(time * 0.9 + hash(id) * 40.0);
                    float s = 0.7 + 1.0 * hash(id + 3.0);
                    o = over(o, c, (1.0 - smoothstep(s * 0.3, s * 1.5, length(at))) * blink * 0.42 * exp(-r / 210.0) * open);
                }
                return o * edge;
            }

            // Mau cau vong theo goc nhin (do): vong chinh 40.5 tim den 42.4 do, vong phu 50.5 do den 53.5 tim
            float3 spectrum(float x) {
                // Tim, cham, lam, luc, vang, cam, do noi lien nhau
                float3 c = float3(0.50, 0.22, 0.95);
                c = mix(c, float3(0.20, 0.42, 1.0), smoothstep(0.08, 0.26, x));
                c = mix(c, float3(0.16, 0.86, 0.45), smoothstep(0.28, 0.46, x));
                c = mix(c, float3(1.0, 0.92, 0.25), smoothstep(0.48, 0.64, x));
                c = mix(c, float3(1.0, 0.55, 0.14), smoothstep(0.66, 0.80, x));
                c = mix(c, float3(1.0, 0.20, 0.16), smoothstep(0.80, 0.94, x));
                return c * smoothstep(-0.18, 0.18, x) * (1.0 - smoothstep(0.88, 1.18, x));
            }

            float4 rainbow(float2 u, float edge) {
                // Tam vong nam duoi chan troi, doi dien mat troi
                float2 center = full > 0.5 ? float2(size.x * 0.30, size.y * 0.60) : float2(size.x * 0.42, size.y * 1.18);
                float radius = full > 0.5 ? min(size.x * 0.98, size.y * 0.47) : min(size.x * 0.62, size.y * 0.98);
                float2 d = u - center;
                float angle = length(d) / radius * 42.0;
                float up = -d.y / max(length(d), 1.0);
                // Cho dam cho nhat tuy man mua con lai, hai chan mo dan
                float veil = (0.62 + 0.55 * fbm(u / 130.0 + time * 0.01)) * smoothstep(-0.05, 0.42, up) * (0.92 + 0.08 * sin(time * 0.4));
                float3 one = spectrum((angle - 39.7) / 3.1);
                float3 two = spectrum((54.0 - angle) / 4.6);
                float inside = 0.11 * (1.0 - smoothstep(39.0, 41.5, angle)) * smoothstep(14.0, 39.0, angle);
                float dark = 0.10 * smoothstep(42.4, 44.0, angle) * (1.0 - smoothstep(48.5, 50.5, angle));
                float4 o = over(float4(0.0), float3(0.10, 0.13, 0.20), dark * veil * edge);
                o = over(o, float3(1.0), inside * veil * edge);
                float3 c = (one * 0.50 + two * 0.15) * veil * edge;
                // Anh sang cong them vao troi, khong che canh phia sau
                float a = max(c.r, max(c.g, c.b));
                return float4(o.rgb * (1.0 - a) + c, o.a * (1.0 - a) + a);
            }

            float4 stars(float2 u, float edge) {
                float4 o = float4(0.0);
                float v = u.y / size.y;
                float high = 1.0 - smoothstep(0.25, mix(0.80, 0.52, full), v);
                // Sao chi hien o cho troi toi, khong nam de len nui, nha, may sang trong tranh
                float seen = dot(haze(u), float3(0.30, 0.59, 0.11));
                float dark = 1.0 - smoothstep(0.26, 0.50, seen);
                float dim = moon.x < 0.0 ? 1.0 : 0.70 - 0.54 * moon.z;
                float band = (u.x - size.x * 0.25) * 0.55 + (u.y - size.y * 0.16) * 0.83;
                float milk = exp(-band * band / 5200.0) * smoothstep(0.34, 0.78, fbm(u / 58.0)) * (1.0 - 0.6 * smoothstep(0.5, 0.7, fbm(u / 30.0 + 40.0)));
                o = over(o, float3(0.70, 0.76, 0.95), milk * 0.20 * high * dark * dim * edge);
                for (int i = 0; i < 4; i++) {
                    float k = float(i);
                    float cell = 11.0 + 13.0 * k;
                    float2 id = floor(u / cell);
                    float2 key = id + k * 23.0;
                    float2 at = (u / cell - id - 0.5 - (hash2(key) - 0.5) * 0.7) * cell;
                    // Sao mo thi nhieu, sao sang thi rat it
                    float light = pow(hash(key + 4.0), 5.0);
                    float heat = hash(key + 6.0);
                    float3 c = heat < 0.5 ? mix(float3(0.72, 0.82, 1.0), float3(1.0), heat * 2.0) : mix(float3(1.0), float3(1.0, 0.80, 0.58), heat * 2.0 - 1.0);
                    // Cang gan chan troi khong khi cang day nen cang nhap nhay
                    float shake = 0.12 + 0.50 * smoothstep(0.0, 0.5, v);
                    float blink = 1.0 - shake * (0.5 + 0.5 * sin(time * (1.5 + 3.0 * heat) + heat * 50.0) * sin(time * (0.7 + 2.0 * light) + 9.0 * heat));
                    float s = 0.40 + 0.22 * k * (0.5 + light);
                    float l = length(at);
                    float a = (exp(-l * l / (s * s)) + 0.22 * light * exp(-l / (s * 2.6))) * mix(0.25, 1.0, light) * blink;
                    o = over(o, c, a * high * dark * dim * edge);
                }
                // Lau lau co mot vet sao bang
                float slot = floor(time / 17.0);
                float age = time - slot * 17.0 - 3.0 - 9.0 * hash(float2(slot, 1.0));
                if (age > 0.0 && age < 0.9) {
                    float2 from = float2(size.x * (0.35 + 0.6 * hash(float2(slot, 2.0))), size.y * 0.02 + size.y * 0.12 * hash(float2(slot, 3.0)));
                    float2 way = normalize(float2(-1.0, 0.42 + 0.3 * hash(float2(slot, 4.0))));
                    float2 d = u - from - way * age * 330.0;
                    float along = dot(d, -way);
                    float across = abs(d.x * way.y - d.y * way.x);
                    float tail = step(0.0, along) * exp(-along / 34.0) * (1.0 - smoothstep(0.3, 1.3, across));
                    o = over(o, float3(0.94, 0.97, 1.0), tail * sin(age / 0.9 * 3.1416) * dark * edge);
                }
                if (moon.x >= 0.0 && full > 0.5) {
                    float rise = edge * clamp(min(moon.y, 1.0 - moon.y) / 0.02, 0.0, 1.0);
                    float2 at = float2(size.x * (0.10 + 0.80 * moon.y), size.y * (0.165 - 0.085 * sin(moon.y * 3.1416)));
                    float R = 29.0;
                    float2 d = (u - at) / R;
                    float l = length(d);
                    float3 glow = float3(0.86, 0.90, 1.0);
                    o = over(o, glow, moon.z * (0.46 * exp(-max(l - 1.0, 0.0) * 1.1) + 0.20 * exp(-max(l - 1.0, 0.0) * 0.28)) * rise);
                    // Ram thi sang ca vung troi, trang khuyet thi gan nhu khong
                    o = over(o, glow, moon.z * moon.z * 0.24 * exp(-l * 0.16) * rise);
                    if (l < 1.05) {
                        float2 q = float2(d.x * 0.94 + d.y * 0.34, d.y * 0.94 - d.x * 0.34);
                        float z = sqrt(max(1.0 - l * l, 0.0));
                        float turn = moon.x * 6.2832;
                        float light = smoothstep(-0.03, 0.16, q.x * sin(turn) - z * cos(turn));
                        float sea = smoothstep(0.42, 0.66, fbm(q * 1.7 + 8.0));
                        float3 c = min(float3(1.10, 1.08, 1.02) * (0.88 + 0.22 * fbm(q * 7.0)) * (1.0 - 0.20 * sea) * (0.86 + 0.14 * z), float3(1.0));
                        if (shade.w > 1.5) {
                            // Bong trai dat an dan vao; anh sang be cong qua khi quyen nhuom phan do thanh mau dong
                            float deep = length(d - shade.xy) / shade.z;
                            float inside = 1.0 - smoothstep(0.93, 1.03, deep);
                            float3 copper = mix(float3(0.50, 0.17, 0.08), float3(0.86, 0.42, 0.22), smoothstep(0.0, 1.0, deep));
                            c = mix(c, c * copper, inside);
                        }
                        float disc = 1.0 - smoothstep(0.97, 1.03, l);
                        // Chi ve phan duoc chieu sang; phan toi trong suot, thay troi phia sau nhu nhin that
                        o = over(o, c, disc * light * rise);
                    }
                }
                return o;
            }

            half4 main(float2 p) {
                float2 u = p / density;
                // Kin man hinh thi mo dan o mep tren va duoi cho khoi thay duong cat
                float edge = mix(1.0, smoothstep(0.0, 26.0, u.y) * smoothstep(0.0, 26.0, size.y - u.y), full);
                float4 o = float4(0.0);
                if (kind < 0.5) o = float4(0.0);
                else if (kind < 1.5) o = sun(u, edge);
                else if (kind < 2.5) o = stars(u, edge);
                else if (kind < 4.5) o = rainOut(u, edge);
                else if (kind < 5.5) o = fog(u, edge);
                else if (kind < 6.5) o = snowfall(u, edge);
                else if (kind < 7.5) o = clouds(u, edge);
                else o = rainbow(u, edge);
                if (gale > 0.0) o = leaves(o, u, edge);
                if (rain > 0.0 || wet > 0.5 || damp > 0.0) o = pane(o, u, edge);
                if (snow > 0.0) o = landed(o, u, edge);
                if (frost > 0.0) o = rime(o, u, edge);
                o = clamp(o, 0.0, 1.0);
                return half4(half3(min(o.rgb, float3(o.a))), half(o.a));
            }
        """
    }
}
