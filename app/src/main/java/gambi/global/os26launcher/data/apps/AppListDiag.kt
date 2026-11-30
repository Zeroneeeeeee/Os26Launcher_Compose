package gambi.global.os26launcher.data.apps

import android.content.Context
import android.os.Process
import android.os.SystemClock
import android.os.UserManager
import android.util.Log
import gambi.global.os26launcher.BuildConfig

/**
 * ST Task 6 (chủ dự án 2026-11-30) — chẩn đoán "khởi động lại máy thì mất hết danh sách app" (máy sếp, chưa tái hiện). Ghi log dọc đường nạp
 * danh sách app → ghép bố cục Home, tag [TAG], mỗi dòng kèm thời gian từ lúc máy khởi động (`up`), pid (tiến trình có chạy lại không) và user đã
 * mở khóa chưa. Chỉ ghi số lượng và tên package (≤ [MAX_PKGS]), không ghi nhãn app. Script đọc: `tools/debug/app-list-diag.ps1`.
 *
 * Lỗi giả lập ([consumeFault], R10): CHỈ bản debug, bật bằng `adb shell am broadcast -a gambi.global.os26launcher.AL_FAULT --es mode throw|empty|off`
 * (`debug/AppListDiagReceiver`); dùng một lần ở lần nạp danh sách app kế tiếp rồi tự xóa. Bản release không đọc khóa này.
 *
 * Chưa đổi hành vi nào của luồng nạp: các chỗ gọi chỉ ghi log rồi làm tiếp như cũ.
 */
object AppListDiag {
    const val TAG = "AppListDiag"
    private const val PREFS = "app_list_diag"
    private const val KEY_FAULT = "fault"
    private const val MAX_PKGS = 5

    enum class Fault { THROW, EMPTY }

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var lastAssemble: String? = null

    /** `LauncherApp.onCreate`, trước mọi việc khác. */
    fun init(context: Context) {
        appContext = context.applicationContext
        log("process start")
    }

    fun log(event: String) {
        Log.i(TAG, "$event | up=${SystemClock.elapsedRealtime()} pid=${Process.myPid()} unlocked=${unlocked()}")
    }

    /** Như [log] nhưng bỏ qua nếu trùng hệt dòng trước (ghép bố cục chạy mỗi lần DB đổi). */
    fun logAssemble(event: String) {
        if (event == lastAssemble) return
        lastAssemble = event
        log(event)
    }

    /** Tối đa [MAX_PKGS] tên package, cộng số còn lại. */
    fun pkgs(names: Collection<String>): String {
        val head = names.take(MAX_PKGS).joinToString(",")
        return if (names.size > MAX_PKGS) "$head,+${names.size - MAX_PKGS}" else head
    }

    /** Lỗi giả lập đang chờ (bản debug), đọc xong là xóa. */
    fun consumeFault(context: Context): Fault? {
        if (!BuildConfig.DEBUG) return null
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val fault = when (prefs.getString(KEY_FAULT, null)) {
            "throw" -> Fault.THROW
            "empty" -> Fault.EMPTY
            else -> return null
        }
        prefs.edit().remove(KEY_FAULT).commit()
        log("fault injected $fault")
        return fault
    }

    /** `debug/AppListDiagReceiver`: [mode] = throw | empty | off. */
    fun setFault(context: Context, mode: String?) {
        if (!BuildConfig.DEBUG) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (mode == "throw" || mode == "empty") prefs.edit().putString(KEY_FAULT, mode).commit()
        else prefs.edit().remove(KEY_FAULT).commit()
        log("fault armed mode=$mode")
    }

    private fun unlocked(): String {
        val ctx = appContext ?: return "?"
        return try {
            ctx.getSystemService(UserManager::class.java)?.isUserUnlocked?.toString() ?: "?"
        } catch (e: Exception) {
            "?"
        }
    }
}
