package gambi.global.os26launcher.core.appwidget

import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Picture
import android.graphics.Rect
import android.os.Build
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.FrameLayout
import android.widget.RemoteViews
import android.widget.TextView
import androidx.annotation.RequiresApi
import gambi.global.os26launcher.R
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * G3c Task 4 — host view với chữ lỗi của ta (tiếng Việt, qua `strings.xml`) thay cho "Problem loading widget" của hệ thống.
 *
 * B13 — bỏ padding mặc định (8dp mỗi cạnh) mà [AppWidgetHostView.setAppWidget] tự đặt: thẻ kính của ô đã là khung, padding làm nền widget lùi vào trong thẻ
 * (hai lớp khung) và ăn 16dp chiều cao của hàng lưới vốn thấp hơn Launcher3 (đo được, Live 4 API 30: widget Pulsar 4×1 còn 61dp, hàng nút bị cắt).
 * Hệ thống vẫn trừ padding mặc định khi báo cỡ, nên `HostedWidgetViews.onSized` cộng bù.
 *
 * B13 Task 2 — thu nhỏ cho vừa ô ([onLayout]): hàng lưới kiểu iOS thấp hơn hàng Launcher3, nhiều provider khai `minHeight` thấp hơn layout thật nên nội dung
 * tràn khỏi ô và bị cắt. Cách chung cho mọi widget: bố trí nội dung trong "hộp ảo" lớn hơn ô (ô / tỉ lệ), đo phần nội dung tràn ra ngoài hộp, lặp tới khi hết
 * tràn rồi thu đều cả hai trục (giữ tỉ lệ) về đúng ô. Widget vừa ô giữ tỉ lệ 1, bố trí như `FrameLayout` thường. Provider vẫn nhận cỡ ô thật.
 */
class OsAppWidgetHostView(context: Context) : AppWidgetHostView(context) {

    private val box = Rect()
    private val extent = Rect()
    private val placed = Rect()

    /**
     * Widget tự vẽ nền (view gốc có `background`, hoặc có view `@android:id/background` theo chuẩn Android 12+): ô bỏ thẻ kính, chỉ cắt góc. Hai lớp nền
     * khác bán kính thì góc kính lòi ra ngoài nền widget. Tính lại mỗi lần layout (provider đổi `RemoteViews` thì gốc đổi).
     */
    var hasOwnBackground: Boolean = false
        private set

    /** Báo cho ô Compose khi [hasOwnBackground] đổi. Một view mỗi id, nên chỉ ô đang giữ view đặt hàm này. */
    var onOwnBackgroundChanged: ((Boolean) -> Unit)? = null

    /** Gốc tự mang nền: ép gốc phủ kín hộp để nền phủ cả ô (vd Facebook ít tin: gốc `wrap_content`, nền đen chỉ cao bằng nội dung). */
    private var fillRoot = false

    override fun setAppWidget(appWidgetId: Int, info: AppWidgetProviderInfo?) {
        super.setAppWidget(appWidgetId, info)
        setPadding(0, 0, 0, 0)
    }

    override fun getErrorView(): View = TextView(context).apply {
        setText(R.string.aw_error_load)
        gravity = Gravity.CENTER
        setTextColor(Color.WHITE)
        textSize = 12f
    }

    /**
     * Gọi `super` trước: từ API 31 `AppWidgetHostView.onLayout` tính cỡ hiện tại để chọn `RemoteViews` theo cỡ (responsive) và tự thay view lỗi khi layout
     * ném lỗi (đọc mã nguồn AOSP); bỏ qua nó thì mất cả hai. Sau đó đặt lại từng con trong hộp ảo `ô / s` theo đúng luật `FrameLayout` (lề, `layout_gravity`),
     * rồi thu `s` quanh góc trên trái của ô. Bắt đầu từ `s = 1` mỗi lần layout (nội dung đổi có thể hết tràn); tối đa [MAX_PASSES] lần thu, không dưới
     * [MIN_SCALE] (dưới mức này chấp nhận cắt phần còn lại thay vì chữ quá nhỏ). Lỗi khi đặt lại: trả con về tỉ lệ 1 và layout thường.
     */
    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        val w = right - left - paddingLeft - paddingRight
        val h = bottom - top - paddingTop - paddingBottom
        if (w <= 0 || h <= 0) return
        detectBackground()
        for (i in 0 until childCount) {
            val child = getChildAt(i)
            if (child.visibility == View.GONE) continue
            try {
                fit(child, w, h)
            } catch (e: RuntimeException) {
                Log.w(TAG, "fit failed ${e.javaClass.name}")
                child.scaleX = 1f
                child.scaleY = 1f
                super.onLayout(true, left, top, right, bottom)
                return
            }
        }
    }

    override fun updateAppWidget(remoteViews: RemoteViews?) {
        super.updateAppWidget(remoteViews)
        pixelsDirty = true
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        pixelsDirty = true
    }

    private fun detectBackground() {
        val root = if (childCount == 1) getChildAt(0) else null
        val chain = root?.let { backgroundChain(it) }
        val declared = chain != null || root?.findViewById<View>(android.R.id.background)?.background != null
        fillRoot = chain != null
        if (chain != null) stretch(chain)
        if (declared) {
            pixelOpaque = false
            setOwnBackground(true)
            return
        }
        setOwnBackground(pixelOpaque)
        // Nền là ẢNH (ImageView `src`: QR ShopeePay, Lazada...) không lộ qua `background`: đo pixel thật sau khi vẽ xong.
        if (pixelsDirty && !samplePosted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            samplePosted = true
            post(sampleRunnable)
        }
    }

    /**
     * Chuỗi view từ [root] đi xuống qua các vỏ chỉ có MỘT con đang hiện, dừng ở view đầu tiên có `background`; null nếu không có. Vd Facebook: gốc
     * `FrameLayout` phủ ô không nền, con `LinearLayout` `wrap_content` mang nền đen.
     */
    private fun backgroundChain(root: View): List<View>? {
        val chain = ArrayList<View>(MAX_CHAIN)
        var v: View = root
        while (chain.size < MAX_CHAIN) {
            if (v.visibility != View.VISIBLE) return null
            chain.add(v)
            if (v.background != null) return chain
            if (v !is ViewGroup || v is AdapterView<*>) return null
            var only: View? = null
            for (i in 0 until v.childCount) {
                val c = v.getChildAt(i)
                if (c.visibility == View.GONE) continue
                // Vỏ rỗng cao/rộng 0 (Facebook có một FrameLayout trống cạnh nền) không tính là con thứ hai.
                if (v.width > 0 && v.height > 0 && (c.width == 0 || c.height == 0)) continue
                if (only != null) return null
                only = c
            }
            v = only ?: return null
        }
        return null
    }

    /** Ép các view dưới gốc trong [chain] phủ kín cha, để nền phủ cả ô thay vì chỉ cao bằng nội dung. Gốc đã được [layoutInBox] đo `EXACTLY`. */
    private fun stretch(chain: List<View>) {
        for (i in 1 until chain.size) {
            val lp = chain[i].layoutParams ?: continue
            if (lp.width != ViewGroup.LayoutParams.MATCH_PARENT || lp.height != ViewGroup.LayoutParams.MATCH_PARENT) {
                lp.width = ViewGroup.LayoutParams.MATCH_PARENT
                lp.height = ViewGroup.LayoutParams.MATCH_PARENT
                chain[i].layoutParams = lp
            }
        }
    }

    private fun setOwnBackground(own: Boolean) {
        if (own != hasOwnBackground) {
            hasOwnBackground = own
            onOwnBackgroundChanged?.invoke(own)
        }
    }

    private var pixelsDirty = true
    private var samplePosted = false
    private var pixelOpaque = false
    private val sampleRunnable = Runnable {
        samplePosted = false
        if (width <= 0 || height <= 0 || Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return@Runnable
        pixelsDirty = false
        pixelOpaque = try {
            opaqueCoverage() >= OPAQUE_COVERAGE
        } catch (e: RuntimeException) {
            Log.w(TAG, "sample failed ${e.javaClass.name}")
            false
        }
        val root = if (childCount == 1) getChildAt(0) else null
        if (root?.let { backgroundChain(it) } == null && root?.findViewById<View>(android.R.id.background)?.background == null) setOwnBackground(pixelOpaque)
    }

    /**
     * Tỉ lệ pixel gần đục ở vùng giữa (bỏ [SAMPLE_MARGIN] mỗi cạnh để bỏ qua góc bo của chính widget). Vẽ view vào [Picture] rồi dựng bitmap phần cứng
     * nhỏ (widget có hardware bitmap thì canvas phần mềm ném lỗi), sao về bộ nhớ để đọc pixel.
     */
    @RequiresApi(Build.VERSION_CODES.P)
    private fun opaqueCoverage(): Float {
        val picture = Picture()
        draw(picture.beginRecording(width, height))
        picture.endRecording()
        val hw = Bitmap.createBitmap(picture, SAMPLE_PX, SAMPLE_PX, Bitmap.Config.HARDWARE)
        val bmp = hw.copy(Bitmap.Config.ARGB_8888, false)
        hw.recycle()
        val from = (SAMPLE_PX * SAMPLE_MARGIN).toInt()
        val to = SAMPLE_PX - from
        var opaque = 0
        var total = 0
        for (y in from until to) {
            for (x in from until to) {
                if (Color.alpha(bmp.getPixel(x, y)) >= OPAQUE_ALPHA) opaque++
                total++
            }
        }
        bmp.recycle()
        return if (total == 0) 0f else opaque.toFloat() / total
    }

    private fun fit(child: View, w: Int, h: Int) {
        val slop = resources.displayMetrics.density // tràn dưới 1dp (làm tròn) không tính
        var s = 1f
        var pass = 0
        while (true) {
            val bw = (w / s).roundToInt()
            val bh = (h / s).roundToInt()
            layoutInBox(child, bw, bh)
            val ratio = fitRatio(child, slop)
            if (ratio >= 1f || pass == MAX_PASSES || s <= MIN_SCALE) break
            s = max(MIN_SCALE, s * ratio)
            pass++
        }
        // Thu quanh góc trên trái của Ô (không phải của con: con có thể lệch trong hộp vì lề / gravity).
        child.pivotX = (paddingLeft - child.left).toFloat()
        child.pivotY = (paddingTop - child.top).toFloat()
        child.scaleX = s
        child.scaleY = s
    }

    /** Đo và đặt [child] trong hộp `bw × bh` ở góc trên trái của vùng nội dung, theo luật `FrameLayout` (lề, `layout_gravity`). */
    private fun layoutInBox(child: View, bw: Int, bh: Int) {
        box.set(paddingLeft, paddingTop, paddingLeft + bw, paddingTop + bh)
        val spec = { size: Int -> View.MeasureSpec.makeMeasureSpec(size, View.MeasureSpec.EXACTLY) }
        val lp = child.layoutParams as? FrameLayout.LayoutParams
        if (fillRoot) {
            val mw = (lp?.leftMargin ?: 0) + (lp?.rightMargin ?: 0)
            val mh = (lp?.topMargin ?: 0) + (lp?.bottomMargin ?: 0)
            child.measure(spec(max(0, bw - mw)), spec(max(0, bh - mh)))
        } else {
            // Padding của ta là 0 (setAppWidget), nên đo theo hộp chính là đo theo hộp + padding.
            measureChildWithMargins(child, spec(bw + paddingLeft + paddingRight), 0, spec(bh + paddingTop + paddingBottom), 0)
        }
        // -1 = FrameLayout.LayoutParams.UNSPECIFIED_GRAVITY (hằng có từ API 24); FrameLayout coi như TOP | START.
        val gravity = if (lp == null || lp.gravity == -1) Gravity.TOP or Gravity.START else lp.gravity
        val container = Rect(
            box.left + (lp?.leftMargin ?: 0),
            box.top + (lp?.topMargin ?: 0),
            box.right - (lp?.rightMargin ?: 0),
            box.bottom - (lp?.bottomMargin ?: 0)
        )
        Gravity.apply(gravity, child.measuredWidth, child.measuredHeight, container, placed, layoutDirection)
        child.layout(placed.left, placed.top, placed.right, placed.bottom)
    }

    /**
     * Tỉ lệ cần thu để mọi view đang hiện nằm gọn trong hộp: `min(hộp / vùng phủ)` theo hai trục, 1 nếu không tràn. Vùng phủ = hợp khung của con và mọi
     * view con cháu đang VISIBLE (toạ độ trong host). Không đi vào `AdapterView` (ListView / GridView / StackView...): con của nó tràn là do cuộn, không phải
     * do thiếu chỗ.
     */
    private fun fitRatio(child: View, slop: Float): Float {
        extent.set(box)
        accumulate(child, 0, 0)
        val overX = extent.width() - box.width()
        val overY = extent.height() - box.height()
        if (overX <= slop && overY <= slop) return 1f
        return min(box.width().toFloat() / extent.width(), box.height().toFloat() / extent.height())
    }

    private fun accumulate(v: View, dx: Int, dy: Int) {
        if (v.visibility != View.VISIBLE) return
        val l = dx + v.left
        val t = dy + v.top
        if (v.width > 0 && v.height > 0) extent.union(l, t, l + v.width, t + v.height)
        if (v is ViewGroup && v !is AdapterView<*>) {
            for (i in 0 until v.childCount) accumulate(v.getChildAt(i), l - v.scrollX, t - v.scrollY)
        }
    }

    private companion object {
        const val TAG = "OsAppWidgetHostView"

        /** Không thu nhỏ hơn mức này: chữ 14sp còn ~8,4sp. Đổi sau khi đo trên máy. */
        const val MIN_SCALE = 0.6f

        /** Số lần thu tối đa mỗi lần layout (hộp lớn hơn có thể làm view `match_parent` lớn theo và tràn tiếp). */
        const val MAX_PASSES = 3

        const val MAX_CHAIN = 4
        const val SAMPLE_PX = 48
        const val SAMPLE_MARGIN = 0.12f
        const val OPAQUE_ALPHA = 0xE0
        /** Vùng giữa đục ít nhất chừng này thì coi widget tự có nền (chữ trên nền trong suốt chỉ phủ vài phần trăm). */
        const val OPAQUE_COVERAGE = 0.9f
    }
}
