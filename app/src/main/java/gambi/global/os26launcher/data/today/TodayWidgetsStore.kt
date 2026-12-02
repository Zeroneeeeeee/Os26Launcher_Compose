package gambi.global.os26launcher.data.today

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import gambi.global.os26launcher.domain.layout.StackPlanner
import gambi.global.os26launcher.domain.layout.TodayFlowPlanner
import gambi.global.os26launcher.domain.model.AppWidgetRef
import gambi.global.os26launcher.domain.model.WidgetKind
import gambi.global.os26launcher.domain.today.TodayWidget
import gambi.global.os26launcher.domain.today.TodayWidgetsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

// Delegate ở CẤP FILE (bài học DataStoreModule). File riêng `today_widgets`: không đụng khóa cài đặt chung (config-schema.md).
private val Context.todayWidgetsDataStore: DataStore<Preferences> by preferencesDataStore(name = "today_widgets")

/**
 * TV-3 — lưu danh sách widget của Today View thành một chuỗi `id|kind|w;id|kind|n;...` (w = 4 × 2, n = 2 × 2; ST4: l = 4 × 4, chỉ loại cho cỡ đó,
 * bản trước ST4 đọc `l` thành 2 × 2) và id kế tiếp. SS Task 6: ngăn xếp
 * là `id|s|w|cid:kind,cid:kind` (xem [readStack]); chuỗi cũ không có mục này nên đọc như trước. SA: con widget app là
 * `cid:app:appWidgetId:package:class:userSerial`.
 * Mục hỏng hoặc loại lạ bị bỏ khi đọc. Khóa [WIDGETS] chưa có = chưa sửa lần nào: phát bộ mặc định.
 *
 * TA: widget app khác ghi 7 trường `id|app|w|appWidgetId|package|class|userSerial` (tên gói / lớp Java không chứa `|` hay `;`). Bản cũ chỉ nhận
 * mục 3 trường nên bỏ qua các mục này. Ba dạng (3 trường, 4 trường loại `s`, 7 trường loại `app`) không lẫn nhau.
 */
@Singleton
class TodayWidgetsStore @Inject constructor(
    @ApplicationContext private val context: Context
) : TodayWidgetsRepository {

    override val widgets: Flow<List<TodayWidget>> = context.todayWidgetsDataStore.data
        .map(::read)
        .distinctUntilChanged()

    override suspend fun add(kindId: String, wide: Boolean, tall: Boolean) {
        if (!TodayWidget.isKnownKind(kindId) || kindId == TodayWidget.APP) return
        if (tall && WidgetKind.fromId(kindId)?.allows(4, 4) != true) return // ST4
        append { id -> TodayWidget(id, kindId, wide || tall, tall = tall) }
    }

    override suspend fun addAppWidget(appWidgetId: Int, provider: AppWidgetRef, wide: Boolean) {
        append { id -> TodayWidget(id, TodayWidget.APP, wide, appWidgetId, provider) }
    }

    private suspend fun append(make: (Long) -> TodayWidget) {
        context.todayWidgetsDataStore.edit { p ->
            val id = (p[NEXT_ID] ?: TodayWidget.FIRST_FREE_ID).coerceAtLeast(TodayWidget.FIRST_FREE_ID)
            p[NEXT_ID] = id + 1
            val list = read(p)
            val added = make(id)
            val at = if (added.wide) list.size else TodayFlowPlanner.firstHalfGap(list.map { TodayFlowPlanner.Item(it.wide, it.tall) }) // ST4
            p[WIDGETS] = encode(list.toMutableList().apply { add(at, added) })
        }
    }

    override suspend fun remove(id: Long): List<TodayWidget> {
        val removed = ArrayList<TodayWidget>()
        context.todayWidgetsDataStore.edit { p ->
            removed.clear()
            p[WIDGETS] = encode(read(p).mapNotNull { w ->
                when {
                    w.id == id -> {
                        removed += w
                        removed += w.children
                        null
                    }
                    // SS: con của ngăn xếp; còn 1 con thì con thay chỗ ngăn xếp (giải tán như thư mục), hết thì bỏ ngăn xếp.
                    w.isStack && w.children.any { it.id == id } -> {
                        removed += w.children.filter { it.id == id }
                        val rest = w.children.filterNot { it.id == id }
                        when (rest.size) {
                            0 -> null
                            1 -> rest[0]
                            else -> w.copy(children = rest)
                        }
                    }
                    else -> w
                }
            })
        }
        return removed
    }

    override suspend fun stack(draggedId: Long, targetId: Long): Long? {
        var result: Long? = null
        context.todayWidgetsDataStore.edit { p ->
            result = null
            val list = read(p)
            val dragged = list.firstOrNull { it.id == draggedId } ?: return@edit
            val target = list.firstOrNull { it.id == targetId } ?: return@edit
            // SA: nguồn / đích là widget tự vẽ hoặc widget app (trộn được); ngăn xếp làm nguồn thì không. Vòng sửa 5: "App gần đây" gộp được.
            if (draggedId == targetId || (dragged.stackKind == null && !dragged.isAppWidget) || dragged.wide != target.wide || dragged.tall != target.tall) return@edit
            val merged = when {
                target.isStack -> {
                    if (target.children.size >= StackPlanner.MAX_ITEMS) return@edit
                    target.copy(children = target.children + dragged)
                }
                target.stackKind != null || target.isAppWidget -> {
                    val id = (p[NEXT_ID] ?: TodayWidget.FIRST_FREE_ID).coerceAtLeast(TodayWidget.FIRST_FREE_ID)
                    p[NEXT_ID] = id + 1
                    TodayWidget(id, TodayWidget.STACK, target.wide, children = listOf(target, dragged), tall = target.tall)
                }
                else -> return@edit
            }
            p[WIDGETS] = encode(list.mapNotNull { w ->
                when (w.id) {
                    draggedId -> null
                    targetId -> merged
                    else -> w
                }
            })
            result = merged.id
        }
        return result
    }

    override suspend fun addToStack(stackId: Long, kindId: String): Long? {
        var result: Long? = null
        context.todayWidgetsDataStore.edit { p ->
            result = null
            val list = read(p)
            val stack = list.firstOrNull { it.id == stackId && it.isStack } ?: return@edit
            val kind = WidgetKind.fromId(kindId) ?: return@edit
            if (stack.children.size >= StackPlanner.MAX_ITEMS || !kind.allows(stack.spanX, stack.spanY)) return@edit
            val id = (p[NEXT_ID] ?: TodayWidget.FIRST_FREE_ID).coerceAtLeast(TodayWidget.FIRST_FREE_ID)
            p[NEXT_ID] = id + 1
            val child = TodayWidget(id, kindId, stack.wide, tall = stack.tall)
            p[WIDGETS] = encode(list.map { if (it.id == stackId) it.copy(children = it.children + child) else it })
            result = id
        }
        return result
    }

    override suspend fun addAppWidgetToStack(stackId: Long, appWidgetId: Int, provider: AppWidgetRef): Long? {
        var result: Long? = null
        context.todayWidgetsDataStore.edit { p ->
            result = null
            val list = read(p)
            val stack = list.firstOrNull { it.id == stackId && it.isStack } ?: return@edit
            if (stack.children.size >= StackPlanner.MAX_ITEMS || appWidgetId <= 0) return@edit
            val id = (p[NEXT_ID] ?: TodayWidget.FIRST_FREE_ID).coerceAtLeast(TodayWidget.FIRST_FREE_ID)
            p[NEXT_ID] = id + 1
            val child = TodayWidget(id, TodayWidget.APP, stack.wide, appWidgetId, provider, tall = stack.tall)
            p[WIDGETS] = encode(list.map { if (it.id == stackId) it.copy(children = it.children + child) else it })
            result = id
        }
        return result
    }

    override suspend fun reorderStack(stackId: Long, ids: List<Long>) {
        context.todayWidgetsDataStore.edit { p ->
            p[WIDGETS] = encode(read(p).map { w ->
                if (w.id != stackId || !w.isStack) return@map w
                val byId = w.children.associateBy { it.id }
                val ordered = ids.distinct().mapNotNull { byId[it] }
                w.copy(children = ordered + w.children.filterNot { c -> ordered.any { it.id == c.id } })
            })
        }
    }

    override suspend fun reorder(ids: List<Long>) {
        context.todayWidgetsDataStore.edit { p ->
            val current = read(p)
            val byId = current.associateBy { it.id }
            val ordered = ids.distinct().mapNotNull { byId[it] }
            val rest = current.filterNot { w -> ordered.any { it.id == w.id } }
            p[WIDGETS] = encode(ordered + rest)
        }
    }

    override suspend fun importLegacy(kinds: List<Pair<String, Boolean>>): Boolean {
        var written = false
        context.todayWidgetsDataStore.edit { p ->
            if (p[WIDGETS] != null) return@edit // đã có dữ liệu của kho này: không ghi đè
            var id = (p[NEXT_ID] ?: TodayWidget.FIRST_FREE_ID).coerceAtLeast(TodayWidget.FIRST_FREE_ID)
            val list = kinds.filter { TodayWidget.isKnownKind(it.first) && it.first != TodayWidget.APP }.map { (kind, wide) -> TodayWidget(id++, kind, wide) }
            p[NEXT_ID] = id
            p[WIDGETS] = encode(list)
            written = true
        }
        return written
    }

    private fun read(p: Preferences): List<TodayWidget> {
        val raw = p[WIDGETS] ?: return TodayWidget.DEFAULT
        if (raw.isEmpty()) return emptyList()
        return raw.split(';').mapNotNull { entry ->
            val parts = entry.split('|')
            if (parts.size == 4 && parts[1] == TodayWidget.STACK) return@mapNotNull readStack(parts) // SS Task 6
            if (parts.size != 3 && parts.size != APP_PARTS) return@mapNotNull null
            val id = parts[0].toLongOrNull()?.takeIf(TodayWidget::isTodayId) ?: return@mapNotNull null
            val kind = parts[1].takeIf(TodayWidget::isKnownKind) ?: return@mapNotNull null
            val tall = parts[2] == LARGE // ST4: 4 × 4, chỉ widget tự vẽ cho cỡ đó
            if (tall && (kind == TodayWidget.APP || WidgetKind.fromId(kind)?.allows(4, 4) != true)) return@mapNotNull null
            val wide = parts[2] == WIDE || tall
            if (kind == TodayWidget.APP) {
                if (parts.size != APP_PARTS) return@mapNotNull null
                val appWidgetId = parts[3].toIntOrNull()?.takeIf { it > 0 } ?: return@mapNotNull null
                val pkg = parts[4].takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                val serial = parts[6].toLongOrNull() ?: return@mapNotNull null
                TodayWidget(id, kind, wide, appWidgetId, AppWidgetRef(pkg, parts[5], serial))
            } else {
                if (parts.size != 3) return@mapNotNull null
                TodayWidget(id, kind, wide, tall = tall)
            }
        }.distinctBy { it.id }
    }

    /**
     * SS Task 6: ngăn xếp `id|s|w/n|cid:kind,cid:kind,...`. Con hỏng / loại lạ / không phải widget tự vẽ ở cỡ đó bị bỏ; còn 1 con thì đọc thành
     * widget thường ở chỗ ngăn xếp, không còn con nào thì bỏ cả mục. SA: con widget app `cid:app:appWidgetId:package:class:userSerial` (đủ 6 phần).
     * Vòng sửa 5: con `cid:recents` ("App gần đây") hợp lệ.
     */
    private fun readStack(parts: List<String>): TodayWidget? {
        val id = parts[0].toLongOrNull()?.takeIf(TodayWidget::isTodayId) ?: return null
        val tall = parts[2] == LARGE // ST4
        val wide = parts[2] == WIDE || tall
        val children = parts[3].split(',').mapNotNull { c ->
            val cid = c.substringBefore(':').toLongOrNull()?.takeIf(TodayWidget::isTodayId) ?: return@mapNotNull null
            val kind = c.substringAfter(':', "")
            if (kind.startsWith(TodayWidget.APP + ":")) { // SA
                val f = c.split(':')
                if (f.size != CHILD_APP_PARTS) return@mapNotNull null
                val appWidgetId = f[2].toIntOrNull()?.takeIf { it > 0 } ?: return@mapNotNull null
                val pkg = f[3].takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                val serial = f[5].toLongOrNull() ?: return@mapNotNull null
                return@mapNotNull TodayWidget(cid, TodayWidget.APP, wide, appWidgetId, AppWidgetRef(pkg, f[4], serial), tall = tall)
            }
            val builtin = WidgetKind.fromId(kind)?.takeIf { it.allows(if (wide) 4 else 2, if (tall) 4 else 2) } ?: return@mapNotNull null
            TodayWidget(cid, builtin.id, wide, tall = tall)
        }.distinctBy { it.id }.take(StackPlanner.MAX_ITEMS)
        return when (children.size) {
            0 -> null
            1 -> children[0]
            else -> TodayWidget(id, TodayWidget.STACK, wide, children = children, tall = tall)
        }
    }

    private fun encode(list: List<TodayWidget>): String =
        list.joinToString(";") { w ->
            val size = when {
                w.tall -> LARGE // ST4
                w.wide -> WIDE
                else -> NARROW
            }
            when {
                w.isStack -> "${w.id}|${TodayWidget.STACK}|$size|" + w.children.joinToString(",") { c ->
                    val ref = c.provider
                    if (c.isAppWidget && ref != null) "${c.id}:${TodayWidget.APP}:${c.appWidgetId}:${ref.packageName}:${ref.className}:${ref.userSerial}" // SA
                    else "${c.id}:${c.kindId}"
                }
                // TA: widget app khác, 7 trường
                w.kindId == TodayWidget.APP && w.appWidgetId != null && w.provider != null -> {
                    val ref: AppWidgetRef = w.provider
                    "${w.id}|${w.kindId}|$size|${w.appWidgetId}|${ref.packageName}|${ref.className}|${ref.userSerial}"
                }
                else -> "${w.id}|${w.kindId}|$size"
            }
        }

    private companion object {
        val WIDGETS = stringPreferencesKey("widgets")
        val NEXT_ID = longPreferencesKey("next_id")
        const val WIDE = "w"
        const val NARROW = "n"
        const val LARGE = "l" // ST4: 4 × 4
        const val APP_PARTS = 7 // TA: id|app|w|appWidgetId|package|class|userSerial
        const val CHILD_APP_PARTS = 6 // SA: cid:app:appWidgetId:package:class:userSerial
    }
}
