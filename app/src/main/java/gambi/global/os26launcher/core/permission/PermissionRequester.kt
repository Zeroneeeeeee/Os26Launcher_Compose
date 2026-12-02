package gambi.global.os26launcher.core.permission

import android.Manifest
import android.app.AppOpsManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.ui.res.stringResource
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import gambi.global.os26launcher.R
import gambi.global.os26launcher.core.designsystem.compose.DsAlertDialog
import gambi.global.os26launcher.core.designsystem.compose.DsDialogHandle
import gambi.global.os26launcher.core.designsystem.compose.dsDialogs

/**
 * PM (2026-11-26) — quyền runtime app xin: Vị trí gần đúng (thời tiết), Danh bạ (tìm kiếm), Thông báo (thời tiết), Ảnh (widget Ảnh). [title] / [message] là nội
 * dung hộp xin quyền của app ([showPermissionDialog]); lời nhắn nói ngắn quyền dùng để làm gì (PA 2026-11-29: hộp này hiện TRƯỚC hộp hệ thống,
 * tên chuỗi `perm_blocked_*` giữ từ PM).
 */
enum class PermissionKind(
    val permission: String,
    internal val key: String,
    @StringRes val title: Int,
    @StringRes val message: Int,
    /** Quyền phụ xin cùng lúc; có [permission] HOẶC quyền này đều tính là đã cấp (ảnh: "Chọn ảnh" một phần trên Android 14+). */
    internal val partial: String? = null,
    /**
     * ST Task 3: quyền truy cập đặc biệt (không có hộp của hệ thống): người dùng bật ở màn Cài đặt riêng, app kiểm bằng `AppOpsManager`.
     * Hộp của app vẫn hiện trước (luật PA); "Cấp quyền" mở thẳng màn Cài đặt đó; không bao giờ "bị chặn".
     */
    internal val special: Boolean = false
) {
    LOCATION(Manifest.permission.ACCESS_COARSE_LOCATION, "location", R.string.perm_blocked_location_title, R.string.perm_blocked_location_message),
    CONTACTS(Manifest.permission.READ_CONTACTS, "contacts", R.string.perm_blocked_contacts_title, R.string.perm_blocked_contacts_message),

    /** PG (2026-11-27): thông báo thời tiết. Quyền runtime chỉ từ API 33; máy thấp hơn đừng xin qua lớp này (checkSelfPermission luôn từ chối). */
    NOTIFICATIONS(
        Manifest.permission.POST_NOTIFICATIONS, "notifications",
        R.string.perm_blocked_notifications_title, R.string.perm_blocked_notifications_message
    ),

    /** Widget Ảnh: đọc thư viện ảnh để hiện ảnh ngẫu nhiên. API 33+ READ_MEDIA_IMAGES (34+ chấp nhận cả quyền "ảnh đã chọn"), thấp hơn READ_EXTERNAL_STORAGE. */
    PHOTOS(
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) Manifest.permission.READ_MEDIA_IMAGES else Manifest.permission.READ_EXTERNAL_STORAGE,
        "photos",
        R.string.perm_blocked_photos_title, R.string.perm_blocked_photos_message,
        partial = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED else null
    ),

    /** CM (2026-12-02): widget Lịch 4 × 2 "Tiếp theo" đọc sự kiện hôm nay (`CalendarContract.Instances`). Chỉ xin khi người dùng chạm widget đó. */
    CALENDAR(Manifest.permission.READ_CALENDAR, "calendar", R.string.perm_blocked_calendar_title, R.string.perm_blocked_calendar_message),

    /** ST Task 3: widget Screen Time đọc thời gian dùng app hôm nay (`UsageStatsManager`). Quyền đặc biệt "Truy cập dữ liệu sử dụng". */
    USAGE_ACCESS(
        Manifest.permission.PACKAGE_USAGE_STATS, "usage",
        R.string.perm_blocked_usage_title, R.string.perm_blocked_usage_message,
        special = true
    );

    /** Đã có [permission] hoặc [partial] ([special]: theo `AppOpsManager`). Đọc được từ ngoài Activity (renderer widget). */
    fun isGranted(context: Context): Boolean {
        if (special) return usageAccessGranted(context)
        return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED ||
                (partial != null && ContextCompat.checkSelfPermission(context, partial) == PackageManager.PERMISSION_GRANTED)
    }
}

/**
 * ST Task 3 — app đã được bật "Truy cập dữ liệu sử dụng" chưa. `MODE_DEFAULT` (một số ROM chưa ghi app-op) thì theo quyền khai báo, như tài liệu
 * `UsageStatsManager`. Dùng chung cho [PermissionKind.USAGE_ACCESS] và `ScreenTimeRepository`.
 */
fun usageAccessGranted(context: Context): Boolean {
    val appOps = context.getSystemService(AppOpsManager::class.java) ?: return false
    val uid = Process.myUid()
    val pkg = context.packageName
    val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, uid, pkg)
    } else {
        @Suppress("DEPRECATION")
        appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, uid, pkg)
    }
    return when (mode) {
        AppOpsManager.MODE_ALLOWED -> true
        AppOpsManager.MODE_DEFAULT ->
            context.checkSelfPermission(Manifest.permission.PACKAGE_USAGE_STATS) == PackageManager.PERMISSION_GRANTED
        else -> false
    }
}

/**
 * PM R1, R5 — nhớ quyền nào ĐÃ bị người dùng từ chối rõ ràng (SharedPreferences `permission_denials`, khóa = [PermissionKind.key]; đọc đồng bộ
 * lúc bấm). Không lưu gì khác. Xem `docs/reference/config-schema.md`.
 */
object PermissionDenials {
    private const val FILE = "permission_denials"

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun wasDenied(context: Context, kind: PermissionKind): Boolean = prefs(context).getBoolean(kind.key, false)

    fun set(context: Context, kind: PermissionKind, denied: Boolean) {
        if (wasDenied(context, kind) != denied) prefs(context).edit().putBoolean(kind.key, denied).apply()
    }
}

/**
 * PM → PA (chủ dự án 2026-11-29) — xin một quyền theo luật chung của app:
 * - đã có quyền → [request] trả `true` ngay;
 * - chưa có → LUÔN hiện hộp của app trước ([showPermissionDialog]: tiêu đề + lý do ngắn, "Đóng" / "Cấp quyền"):
 *   - "Cấp quyền", chưa bị chặn → hộp của hệ thống; [request] trả kết quả của hộp hệ thống;
 *   - "Cấp quyền", bị chặn ([isBlocked]: đã từ chối rõ ràng và Android không hỏi nữa) → trang thông tin ứng dụng ([onOpenSettings]),
 *     [request] trả `false` (màn gọi đọc lại quyền ở `onResume`);
 *   - "Đóng" / Back → [request] trả `false`. Chạm ra ngoài hộp của app không làm gì.
 *   - Quyền đặc biệt ([PermissionKind.special], ST): "Cấp quyền" → màn Cài đặt của quyền đó ([onOpenSettings]), [request] trả `false` như
 *     ca bị chặn.
 *
 * "Từ chối rõ ràng" (R1): kết quả từ chối mà `shouldShowRequestPermissionRationale` trước HOẶC sau khi hỏi là true. Chạm ra ngoài hộp hệ thống
 * không đổi rationale nên không bị tính. Từ chối lần hai (Android 11+ chặn luôn): lần bấm sau hộp của app thêm dòng nhắc bật ở Cài đặt.
 *
 * Dựng lúc dựng Activity / màn (trước STARTED: `registerForActivityResult`). Lời gọi lại chờ kết quả không sống qua process death.
 *
 * [onSystemUi] (B21): gọi ngay khi sắp rời Activity sang màn của hệ thống (hộp xin quyền, trang thông tin ứng dụng), để Home bỏ qua lần
 * `onResume` kế tiếp (hộp "Đặt làm màn hình chính" hỏi mỗi lần Home resume).
 */
class PermissionRequester(
    private val activity: ComponentActivity,
    val kind: PermissionKind,
    private val onSystemUi: () -> Unit = {}
) {

    private var pending: ((Boolean) -> Unit)? = null
    private var rationaleBefore = false
    private var askDialog: DsDialogHandle? = null

    private val launcher = activity.registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { _ ->
        val granted = isGranted() // có quyền phụ ([PermissionKind.partial]) cũng tính là cấp
        if (granted) {
            PermissionDenials.set(activity, kind, false)
        } else if (rationaleBefore || rationale()) {
            PermissionDenials.set(activity, kind, true)
        }
        val callback = pending
        pending = null
        callback?.invoke(granted)
    }

    fun isGranted(): Boolean = kind.isGranted(activity)

    /** Đã từ chối rõ ràng và Android không hiện hộp hỏi nữa (chỉ còn cấp ở trang thông tin ứng dụng). */
    fun isBlocked(): Boolean = !kind.special && !isGranted() && PermissionDenials.wasDenied(activity, kind) && !rationale()

    /**
     * Xin quyền; [onResult] nhận true khi đã có quyền, gọi đúng một lần (xem luật ở đầu lớp). [onOpenSettings] gọi khi người dùng bấm "Cấp quyền"
     * lúc quyền bị chặn (trang thông tin ứng dụng đã mở), để màn gọi biết mà đọc lại quyền ở `onResume`. Hộp của app đang mở thì lời gọi mới
     * nhận false ngay.
     */
    fun request(onOpenSettings: () -> Unit = {}, onResult: (Boolean) -> Unit = {}) {
        if (isGranted()) {
            PermissionDenials.set(activity, kind, false)
            onResult(true)
            return
        }
        if (askDialog != null) {
            onResult(false)
            return
        }
        val blocked = isBlocked()
        var callback: ((Boolean) -> Unit)? = onResult // còn khác null = chưa giao cho hộp hệ thống, đóng hộp thì trả false
        askDialog = showPermissionDialog(activity, kind, blocked) {
            if (kind.special) {
                // ST Task 3: không có hộp hệ thống; mở màn Cài đặt của quyền, màn gọi đọc lại ở onResume. Hộp đóng thì [onResult] nhận false.
                if (openUsageAccessSettings(activity)) {
                    onSystemUi()
                    onOpenSettings()
                }
            } else if (blocked) {
                if (openAppDetailsSettings(activity)) {
                    onSystemUi()
                    onOpenSettings()
                }
            } else {
                rationaleBefore = rationale()
                pending = callback
                callback = null
                onSystemUi()
                launcher.launch(listOfNotNull(kind.permission, kind.partial).toTypedArray())
            }
        }.also { d ->
            d.setOnDismissListener {
                askDialog = null
                val cb = callback
                callback = null
                cb?.invoke(false)
            }
        }
    }

    /** Đóng hộp của app nếu đang mở, không gọi lại [request] (gọi ở `onDestroy` của màn). */
    fun dismissDialog() {
        askDialog?.let { d ->
            d.setOnDismissListener(null)
            d.dismiss()
        }
        askDialog = null
    }

    private fun rationale(): Boolean = ActivityCompat.shouldShowRequestPermissionRationale(activity, kind.permission)
}

/**
 * PM (Y3, Y5, Y6) → PA — hộp xin quyền [kind] của app: tiêu đề + lý do ngắn (bị chặn thì thêm dòng nhắc bật ở Cài đặt), nút "Đóng" và
 * "Cấp quyền" ([onGrant] chạy ngay khi bấm, hộp tự đóng). Chạm ra ngoài không làm gì, không đóng; Back = "Đóng" (R3).
 */
fun showPermissionDialog(activity: ComponentActivity, kind: PermissionKind, blocked: Boolean, onGrant: () -> Unit): DsDialogHandle =
    activity.dsDialogs.show { handle ->
        val reason = stringResource(kind.message)
        DsAlertDialog(
            onDismiss = handle::dismiss,
            title = stringResource(kind.title),
            message = if (blocked) reason + "\n" + stringResource(R.string.perm_blocked_hint) else reason,
            positive = stringResource(R.string.perm_blocked_grant) to onGrant,
            negative = stringResource(R.string.ds_close) to {},
            cancelable = true,
            dismissOnClickOutside = false
        )
    }

/**
 * ST Task 3 — mở màn "Truy cập dữ liệu sử dụng". Thử kèm `package:` (Android 10+ nhiều máy mở thẳng trang của app), không được thì mở danh sách.
 * false = máy không có màn này.
 */
fun openUsageAccessSettings(activity: ComponentActivity): Boolean {
    val withPackage = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.fromParts("package", activity.packageName, null))
    for (intent in listOf(withPackage, Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))) {
        try {
            activity.startActivity(intent)
            return true
        } catch (e: ActivityNotFoundException) {
            // thử intent kế
        }
    }
    return false
}

/** Mở trang thông tin ứng dụng của launcher (nơi cấp quyền). false = máy không có màn này. */
fun openAppDetailsSettings(activity: ComponentActivity): Boolean = try {
    activity.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", activity.packageName, null)))
    true
} catch (e: ActivityNotFoundException) {
    false
}
