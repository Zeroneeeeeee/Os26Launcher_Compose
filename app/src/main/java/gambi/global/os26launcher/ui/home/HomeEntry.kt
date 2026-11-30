package gambi.global.os26launcher.ui.home

import android.content.Context
import android.content.Intent

/**
 * HC Task 2 — mở lưới Home từ nơi khác trong app (Hero Card "Trải nghiệm"/"Khám phá ›", nút cuối Onboarding (ST)). Từ HC, mở app bằng icon vào
 * Cài đặt (task riêng); `HomeActivity` (singleTask) chạy ở task của nó: là launcher mặc định thì đây là màn Home của máy, chưa thì là
 * một task thường (Back đóng, về Cài đặt).
 */
object HomeEntry {
    /** HH: `HomeActivity` phủ màn "Xin chào" (`HomeHello`) tới khi Home hiện đủ. */
    const val EXTRA_HELLO = "gambi.global.os26launcher.extra.HELLO"

    fun open(context: Context) {
        context.startActivity(Intent(context, HomeActivity::class.java).putExtra(EXTRA_HELLO, true))
    }
}
