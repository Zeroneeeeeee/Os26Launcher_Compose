package gambi.global.os26launcher.data.apps

import kotlin.math.cbrt
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * GC 2026-11-30 (plan `GC-glass-icon-contrast.md` Task 2): tông xám trắng cho hình adaptive của kiểu Kính. Duotone theo độ sáng
 * (Task 1) làm hình nhiều màu thành khối trắng tinh và không tách được hai màu cùng độ sáng (đỏ / xanh lá). Ở đây:
 *  1. lấy mẫu hình theo lưới ~[SAMPLE_GRID] x [SAMPLE_GRID], đổi màu sang OKLab;
 *  2. k-means tối đa [MAX_CLUSTERS] cụm, khởi tạo tất định (không ngẫu nhiên: cùng icon luôn ra cùng bitmap);
 *  3. gộp cụm quá gần nhau ([MERGE_DIST]) hoặc quá ít mẫu ([MIN_SHARE]);
 *  4. cụm đông mẫu nhất nhận trắng, các cụm còn lại theo độ sáng giảm dần nhận bậc xám kế tiếp;
 *  5. tô lại từng điểm, giữ alpha; điểm ở mép giữa hai mảng nhận bậc trung gian ([EDGE_START]) để mép không răng cưa.
 * Còn 1 cụm (hình đơn sắc): duotone [lo]..[hi] như Task 1.
 *
 * [IconRenderer] gọi song song từ nhiều coroutine IO: mọi mảng làm việc là cục bộ của lời gọi; [SRGB_TO_LINEAR] chỉ đọc.
 */
internal object GlyphToneMapper {

    /**
     * Tô lại [px] (ARGB không premultiply, như `Bitmap.getPixels` trả về; [width] x [height]) tại chỗ thành tông xám trắng.
     * Trả số cụm sau khi gộp (1 = đã dùng duotone [lo]..[hi]).
     */
    fun map(px: IntArray, width: Int, height: Int, lo: Int, hi: Int): Int {
        // 1. Lấy mẫu theo lưới, bỏ điểm mép mờ.
        val step = maxOf(1, width / SAMPLE_GRID)
        val cap = ((width + step - 1) / step) * ((height + step - 1) / step)
        val sl = FloatArray(cap)
        val sa = FloatArray(cap)
        val sb = FloatArray(cap)
        val lab = FloatArray(3)
        var n = 0
        var y = 0
        while (y < height) {
            var x = 0
            while (x < width) {
                val c = px[y * width + x]
                if ((c ushr 24) >= SAMPLE_ALPHA) {
                    toOklab(c, lab)
                    sl[n] = lab[0]; sa[n] = lab[1]; sb[n] = lab[2]
                    n++
                }
                x += step
            }
            y += step
        }
        if (n < MIN_SAMPLES) {
            applyDuotone(px, lo, hi)
            return 1
        }

        // 2a. Khởi tạo tất định: tâm đầu xa trung bình mẫu nhất, mỗi tâm sau là mẫu xa tâm gần nhất của nó nhất. Bằng nhau thì
        // lấy mẫu đứng trước (so sánh ">" chặt).
        val cl = FloatArray(MAX_CLUSTERS)
        val ca = FloatArray(MAX_CLUSTERS)
        val cb = FloatArray(MAX_CLUSTERS)
        var ml = 0f; var ma = 0f; var mb = 0f
        for (i in 0 until n) { ml += sl[i]; ma += sa[i]; mb += sb[i] }
        ml /= n; ma /= n; mb /= n
        var first = 0
        var firstDist = -1f
        for (i in 0 until n) {
            val d = dist2(sl[i], sa[i], sb[i], ml, ma, mb)
            if (d > firstDist) { firstDist = d; first = i }
        }
        cl[0] = sl[first]; ca[0] = sa[first]; cb[0] = sb[first]
        var k = 1
        while (k < MAX_CLUSTERS) {
            var pick = -1
            var pickDist = 0f
            for (i in 0 until n) {
                var near = Float.MAX_VALUE
                for (j in 0 until k) near = minOf(near, dist2(sl[i], sa[i], sb[i], cl[j], ca[j], cb[j]))
                if (near > pickDist) { pickDist = near; pick = i }
            }
            if (pick < 0) break // mọi mẫu trùng một tâm có sẵn
            cl[k] = sl[pick]; ca[k] = sa[pick]; cb[k] = sb[pick]
            k++
        }

        // 2b. k-means (Lloyd), dừng sớm khi không mẫu nào đổi cụm.
        val assign = IntArray(n) { -1 }
        val count = IntArray(MAX_CLUSTERS)
        val sumL = FloatArray(MAX_CLUSTERS)
        val sumA = FloatArray(MAX_CLUSTERS)
        val sumB = FloatArray(MAX_CLUSTERS)
        for (iter in 0 until ITERATIONS) {
            var changed = false
            for (i in 0 until n) {
                val j = nearest(sl[i], sa[i], sb[i], cl, ca, cb, k)
                if (assign[i] != j) { assign[i] = j; changed = true }
            }
            if (!changed) break
            count.fill(0); sumL.fill(0f); sumA.fill(0f); sumB.fill(0f)
            for (i in 0 until n) {
                val j = assign[i]
                count[j]++; sumL[j] += sl[i]; sumA[j] += sa[i]; sumB[j] += sb[i]
            }
            for (j in 0 until k) if (count[j] > 0) {
                cl[j] = sumL[j] / count[j]; ca[j] = sumA[j] / count[j]; cb[j] = sumB[j] / count[j]
            }
        }
        count.fill(0)
        for (i in 0 until n) count[assign[i]]++

        // 3. Gộp: cặp tâm gần nhất dưới MERGE_DIST trước, rồi cụm ít mẫu nhất dưới MIN_SHARE vào cụm gần nó nhất.
        val minCount = MIN_SHARE * n
        val mergeDist2 = MERGE_DIST * MERGE_DIST
        while (k > 1) {
            var pi = -1; var pj = -1
            var pairDist = Float.MAX_VALUE
            for (i in 0 until k) for (j in i + 1 until k) {
                val d = dist2(cl[i], ca[i], cb[i], cl[j], ca[j], cb[j])
                if (d < pairDist) { pairDist = d; pi = i; pj = j }
            }
            if (pairDist < mergeDist2) {
                k = merge(pi, pj, k, cl, ca, cb, count)
                continue
            }
            var small = 0
            for (j in 1 until k) if (count[j] < count[small]) small = j
            if (count[small] >= minCount) break
            var into = -1
            var intoDist = Float.MAX_VALUE
            for (j in 0 until k) if (j != small) {
                val d = dist2(cl[small], ca[small], cb[small], cl[j], ca[j], cb[j])
                if (d < intoDist) { intoDist = d; into = j }
            }
            k = merge(into, small, k, cl, ca, cb, count)
        }
        if (k == 1) {
            applyDuotone(px, lo, hi)
            return 1
        }

        // 4. Tông: cụm đông nhất trắng (bằng nhau: cụm đứng trước), còn lại theo L của tâm giảm dần.
        val tone = IntArray(k)
        var biggest = 0
        for (j in 1 until k) if (count[j] > count[biggest]) biggest = j
        tone[biggest] = TONE_WHITE
        val rest = (0 until k).filter { it != biggest }.sortedByDescending { cl[it] }
        val palette = if (k == 2) intArrayOf(TONE_2_LOW) else intArrayOf(TONE_3_MID, TONE_3_LOW)
        rest.forEachIndexed { idx, j -> tone[j] = palette[idx] }

        // 5. Tô lại từng điểm. Glyph vector có nhiều mảng màu đặc liền nhau: điểm cùng ARGB với điểm trước dùng lại kết quả.
        var prevIn = 0
        var prevOut = 0
        var hasPrev = false
        for (i in px.indices) {
            val c = px[i]
            val alpha = c ushr 24
            if (alpha == 0) continue
            if (hasPrev && c == prevIn) { px[i] = prevOut; continue }
            toOklab(c, lab)
            var j1 = 0; var j2 = -1
            var d1 = Float.MAX_VALUE; var d2 = Float.MAX_VALUE
            for (j in 0 until k) {
                val d = dist2(lab[0], lab[1], lab[2], cl[j], ca[j], cb[j])
                if (d < d1) { d2 = d1; j2 = j1; d1 = d; j1 = j } else if (d < d2) { d2 = d; j2 = j }
            }
            val ratio = if (d2 > 0f) sqrt(d1) / sqrt(d2) else 0f
            val t = smoothstep(EDGE_START, 1f, ratio) * 0.5f
            val rgb = if (t > 0f && j2 >= 0) lerpRgb(tone[j1], tone[j2], t) else tone[j1]
            val out = (alpha shl 24) or (rgb and 0xFFFFFF)
            px[i] = out
            prevIn = c; prevOut = out; hasPrev = true
        }
        return k
    }

    /** Gộp cụm [b] vào [a] (tâm trung bình theo số mẫu), dời cụm cuối vào chỗ [b]. Trả số cụm mới. */
    private fun merge(a: Int, b: Int, k: Int, cl: FloatArray, ca: FloatArray, cb: FloatArray, count: IntArray): Int {
        val wa = count[a]
        val wb = count[b]
        val w = wa + wb
        if (w > 0) {
            cl[a] = (cl[a] * wa + cl[b] * wb) / w
            ca[a] = (ca[a] * wa + ca[b] * wb) / w
            cb[a] = (cb[a] * wa + cb[b] * wb) / w
        }
        count[a] = w
        val last = k - 1
        if (b != last) {
            cl[b] = cl[last]; ca[b] = ca[last]; cb[b] = cb[last]; count[b] = count[last]
        }
        return last
    }

    private fun nearest(l: Float, a: Float, b: Float, cl: FloatArray, ca: FloatArray, cb: FloatArray, k: Int): Int {
        var best = 0
        var bestDist = Float.MAX_VALUE
        for (j in 0 until k) {
            val d = dist2(l, a, b, cl[j], ca[j], cb[j])
            if (d < bestDist) { bestDist = d; best = j }
        }
        return best
    }

    /** Duotone theo độ sáng, cùng công thức với `IconRenderer.duotoneFilter`: kênh = lo + luma x (hi - lo), giữ alpha. */
    private fun applyDuotone(px: IntArray, lo: Int, hi: Int) {
        for (i in px.indices) {
            val c = px[i]
            val alpha = c ushr 24
            if (alpha == 0) continue
            val luma = (LUMA_R * ((c shr 16) and 0xFF) + LUMA_G * ((c shr 8) and 0xFF) + LUMA_B * (c and 0xFF)) / 255f
            px[i] = (alpha shl 24) or (lerpRgb(lo, hi, luma) and 0xFFFFFF)
        }
    }

    /** sRGB -> OKLab (Björn Ottosson, 2020), vào [out] = (L, a, b). */
    private fun toOklab(c: Int, out: FloatArray) {
        val r = SRGB_TO_LINEAR[(c shr 16) and 0xFF]
        val g = SRGB_TO_LINEAR[(c shr 8) and 0xFF]
        val b = SRGB_TO_LINEAR[c and 0xFF]
        val l = cbrt(0.4122214708f * r + 0.5363325363f * g + 0.0514459929f * b)
        val m = cbrt(0.2119034982f * r + 0.6806995451f * g + 0.1073969566f * b)
        val s = cbrt(0.0883024619f * r + 0.2817188376f * g + 0.6299787005f * b)
        out[0] = 0.2104542553f * l + 0.7936177850f * m - 0.0040720468f * s
        out[1] = 1.9779984951f * l - 2.4285922050f * m + 0.4505937099f * s
        out[2] = 0.0259040371f * l + 0.7827717662f * m - 0.8086757660f * s
    }

    private fun dist2(l1: Float, a1: Float, b1: Float, l2: Float, a2: Float, b2: Float): Float {
        val dl = l1 - l2
        val da = a1 - a2
        val db = b1 - b2
        return dl * dl + da * da + db * db
    }

    private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    /** Nội suy từng kênh RGB của [from] tới [to] theo [t] (0..1); byte alpha của kết quả là 0. */
    private fun lerpRgb(from: Int, to: Int, t: Float): Int {
        fun ch(shift: Int): Int {
            val a = (from shr shift) and 0xFF
            val b = (to shr shift) and 0xFF
            return (a + (b - a) * t + 0.5f).toInt().coerceIn(0, 255)
        }
        return (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }

    /** Bảng sRGB 8 bit -> tuyến tính, dựng một lần lúc khởi tạo object, chỉ đọc. */
    private val SRGB_TO_LINEAR = FloatArray(256) { i ->
        val v = i / 255f
        if (v <= 0.04045f) v / 12.92f else ((v + 0.055f) / 1.055f).pow(2.4f)
    }

    // CHỈNH TAY (GC, phân cụm glyph kiểu Kính). Đổi bất kỳ số nào dưới đây thì tăng GLASS_RENDER_VERSION (IconRenderer.kt), nếu
    // không cache đĩa giữ bitmap cũ.
    private const val MAX_CLUSTERS = 3        // GC Q5: cụm thứ 4 cần bậc xám tối hơn, chìm vào tấm kính
    private const val SAMPLE_GRID = 48        // lấy mẫu theo lưới ~48 x 48 điểm
    private const val SAMPLE_ALPHA = 128      // chỉ lấy mẫu điểm alpha >= mức này (bỏ điểm mép mờ)
    private const val MIN_SAMPLES = 16        // ít mẫu hơn: coi là 1 cụm (duotone)
    private const val ITERATIONS = 8          // số vòng k-means tối đa
    private const val MERGE_DIST = 0.10f      // hai tâm cách nhau (OKLab) dưới mức này thì gộp
    private const val MIN_SHARE = 0.04f       // cụm chiếm ít hơn tỉ lệ này của mẫu thì gộp vào cụm gần nhất
    private const val EDGE_START = 0.6f       // tỉ số d1 / d2 bắt đầu nội suy bậc xám ở mép giữa hai mảng
    private const val TONE_WHITE = 0xFFFFFFFF.toInt() // GC Q6: cụm đông nhất
    // GC Task 3: chủ dự án thấy vài icon mảng xám đậm quá, giảm tương phản giữa các mảng (cũ C8CDD4 / D8DCE2 / AEB4BD)
    private const val TONE_2_LOW = 0xFFD6DAE0.toInt() // 2 cụm: bậc thứ hai
    private const val TONE_3_MID = 0xFFE2E5EA.toInt() // 3 cụm: bậc thứ hai
    private const val TONE_3_LOW = 0xFFC6CBD2.toInt() // 3 cụm: bậc thứ ba

    // Như IconRenderer (LUMA_*), để 1 cụm nhìn như duotone của Task 1.
    private const val LUMA_R = 0.299f
    private const val LUMA_G = 0.587f
    private const val LUMA_B = 0.114f
}
