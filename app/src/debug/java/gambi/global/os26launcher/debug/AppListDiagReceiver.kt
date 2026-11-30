package gambi.global.os26launcher.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import gambi.global.os26launcher.data.apps.AppListDiag

/**
 * ST Task 6 — CHỈ BẢN DEBUG. Đặt lỗi giả lập cho lần nạp danh sách app kế tiếp ([AppListDiag.consumeFault]):
 * `adb shell am broadcast -f 32 -a gambi.global.os26launcher.AL_FAULT -p gambi.global.os26launcher --es mode throw|empty|off`
 * (`-f 32` = FLAG_INCLUDE_STOPPED_PACKAGES: nhận cả khi app vừa bị force-stop). Khai trong src/debug/AndroidManifest.xml, bảo vệ như CP.
 */
class AppListDiagReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        AppListDiag.setFault(context, intent.getStringExtra("mode"))
    }
}
