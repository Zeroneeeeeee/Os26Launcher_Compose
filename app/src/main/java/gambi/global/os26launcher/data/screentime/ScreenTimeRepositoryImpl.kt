package gambi.global.os26launcher.data.screentime

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Process
import android.os.UserManager
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import gambi.global.os26launcher.core.coroutines.IoDispatcher
import gambi.global.os26launcher.core.permission.usageAccessGranted
import gambi.global.os26launcher.domain.category.AppCategoryGrouper
import gambi.global.os26launcher.domain.model.AppItem
import gambi.global.os26launcher.domain.model.CategoryGroup
import gambi.global.os26launcher.domain.repository.AppRepository
import gambi.global.os26launcher.domain.repository.LayoutRepository
import gambi.global.os26launcher.domain.screentime.AppUsage
import gambi.global.os26launcher.domain.screentime.ScreenTimeRepository
import gambi.global.os26launcher.domain.screentime.ScreenTimeSnapshot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/**
 * ST Task 4 — đọc thời gian dùng máy hôm nay từ `UsageStatsManager.queryEvents` (R5, cộng theo [ScreenTimeAggregator]) rồi ghép với danh sách app
 * của launcher: nhóm (Thư viện), tên hiển thị, app ẩn (R7).
 *
 * Chỉ tính package có biểu tượng khởi động của user chính (bỏ SystemUI, launcher khác, dịch vụ nền) và bỏ chính launcher này. App ẩn cộng vào
 * tổng và phần "khác", không bao giờ ra tên / nhóm. Không log tên app hay thời gian từng app.
 */
@Singleton
class ScreenTimeRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val appRepository: AppRepository,
    private val layoutRepository: LayoutRepository,
    @IoDispatcher private val io: CoroutineDispatcher
) : ScreenTimeRepository {

    override fun hasAccess(): Boolean = usageAccessGranted(context)

    override suspend fun today(): ScreenTimeSnapshot? = withContext(io) {
        if (!hasAccess()) return@withContext null
        val now = System.currentTimeMillis()
        val dayStart = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val events = try {
            readEvents(dayStart - LOOKBACK_MS, now) ?: return@withContext null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) { // SecurityException (quyền vừa bị thu hồi), user chưa mở khóa...
            Log.w(TAG, "queryEvents failed ${e.javaClass.name}")
            return@withContext null
        }
        val perApp = ScreenTimeAggregator.perAppHourly(events, dayStart, now, setOf(context.packageName))

        val apps = withTimeoutOrNull(APPS_WAIT_MS) { appRepository.apps.first { it.isNotEmpty() } }.orEmpty()
        val mainSerial = mainUserSerial()
        val appByPackage = HashMap<String, AppItem>()
        for (app in apps) if (app.key.userSerial == mainSerial) appByPackage.putIfAbsent(app.key.packageName, app)
        val hidden = (withTimeoutOrNull(APPS_WAIT_MS) { layoutRepository.hiddenApps.first() }.orEmpty())
            .filter { it.key.userSerial == mainSerial }
            .mapTo(HashSet()) { it.key.packageName }

        buildSnapshot(perApp, appByPackage, hidden, now)
    }

    /** Đổi khi danh sách app ẩn đổi (bỏ lần phát đầu): widget đọc lại ngay thay vì chờ nhịp 1 phút. */
    override val invalidations: Flow<Unit> = layoutRepository.hiddenApps
        .map { apps -> apps.mapTo(HashSet()) { it.key } }
        .distinctUntilChanged()
        .drop(1)
        .map { }

    private fun readEvents(from: Long, to: Long): List<ScreenTimeAggregator.Event>? {
        val usm = context.getSystemService(UsageStatsManager::class.java) ?: return null
        val raw = usm.queryEvents(from, to) ?: return null
        val out = ArrayList<ScreenTimeAggregator.Event>()
        val e = UsageEvents.Event()
        while (raw.hasNextEvent()) {
            raw.getNextEvent(e)
            when (e.eventType) {
                ScreenTimeAggregator.ACTIVITY_RESUMED, ScreenTimeAggregator.ACTIVITY_PAUSED, ScreenTimeAggregator.ACTIVITY_STOPPED,
                ScreenTimeAggregator.SCREEN_NON_INTERACTIVE, ScreenTimeAggregator.DEVICE_SHUTDOWN ->
                    out.add(ScreenTimeAggregator.Event(e.packageName.orEmpty(), e.className, e.eventType, e.timeStamp))
            }
        }
        return out
    }

    private fun buildSnapshot(
        perApp: Map<String, LongArray>,
        appByPackage: Map<String, AppItem>,
        hidden: Set<String>,
        now: Long
    ): ScreenTimeSnapshot {
        // Chỉ app có biểu tượng khởi động; app ẩn giữ để cộng tổng / "khác".
        val counted = perApp.filterKeys { it in appByPackage }
        val totalMs = counted.values.sumOf { it.sum() }
        val visible = counted.filterKeys { it !in hidden }

        val groupOf = visible.keys.associateWith { pkg -> appByPackage.getValue(pkg).let { AppCategoryGrouper.groupOf(it.category, it.isSystem) } }
        val groupTotals = HashMap<CategoryGroup, Long>()
        for ((pkg, hours) in visible) groupTotals.merge(groupOf.getValue(pkg), hours.sum()) { a, b -> a + b }
        val topGroups = groupTotals.entries.filter { it.value > 0 }
            .sortedByDescending { it.value }
            .take(ScreenTimeSnapshot.MAX_TOP_GROUPS)
            .map { it.key to it.value }
        val rankOf = topGroups.withIndex().associate { (i, g) -> g.first to i }

        val hourly = List(ScreenTimeAggregator.HOURS) { LongArray(ScreenTimeSnapshot.HOURLY_SLOTS) }
        for ((pkg, hours) in counted) {
            val slot = if (pkg in hidden) ScreenTimeSnapshot.OTHER_SLOT else rankOf[groupOf.getValue(pkg)] ?: ScreenTimeSnapshot.OTHER_SLOT
            for (h in hours.indices) hourly[h][slot] += hours[h]
        }

        val topApps = visible.entries.map { (pkg, hours) -> pkg to hours.sum() }
            .filter { it.second >= MIN_APP_MS }
            .sortedByDescending { it.second }
            .take(ScreenTimeSnapshot.MAX_TOP_APPS)
            .map { (pkg, ms) -> appByPackage.getValue(pkg).let { AppUsage(it.key, it.label, ms) } }

        return ScreenTimeSnapshot(totalMs, topGroups, hourly, topApps, now)
    }

    private fun mainUserSerial(): Long =
        context.getSystemService(UserManager::class.java)?.getSerialNumberForUser(Process.myUserHandle()) ?: 0L

    private companion object {
        const val TAG = "ScreenTime"

        /** Đọc thêm sự kiện trước 00:00 để biết app nào đang mở lúc nửa đêm (R5). */
        const val LOOKBACK_MS = 6 * 3_600_000L

        /** Chờ danh sách app tối đa chừng này (Home vừa khởi động). */
        const val APPS_WAIT_MS = 5_000L

        /** App dưới 1 giây không vào danh sách (iOS hiện tới giây: "24gi"). */
        const val MIN_APP_MS = 1_000L
    }
}
