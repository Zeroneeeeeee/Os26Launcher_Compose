package gambi.global.os26launcher.domain.today

import gambi.global.os26launcher.domain.model.AppWidgetRef
import gambi.global.os26launcher.domain.model.WidgetKind
import kotlinx.coroutines.flow.Flow

/**
 * TV-3 — một widget trên Today View. Không có hàng `launcher_items`: danh sách Today lưu riêng ([TodayWidgetsRepository]).
 *
 * [id] nằm trong dải riêng >= [ID_BASE] (2^40, xa mọi id tự tăng của Room) để các kho đánh theo `itemId` (địa điểm thời tiết, ảnh của widget Ảnh)
 * dùng được nguyên như widget trên Home mà không bao giờ trùng một hàng thật. [kindId] là `WidgetKind.id` hoặc [RECENTS] (thẻ app gần đây, chỉ có
 * trên Today). [wide] = rộng 4 ô (4 × 2), không thì 2 × 2; ST4 (2026-12-02): [tall] = 4 × 4 (luôn kèm [wide]).
 *
 * TA (2026-11-27): [kindId] = [APP] là widget của app khác: [appWidgetId] do `AppWidgetHost` cấp, [provider] là provider đã gắn (cả hai khác null).
 * Id host của các widget này phải được giữ khi quét id mồ côi (`LayoutReconciler`) và giải phóng khi gỡ (`RemoveTodayWidgetUseCase`).
 */
data class TodayWidget(
    val id: Long,
    val kindId: String,
    val wide: Boolean,
    val appWidgetId: Int? = null,
    val provider: AppWidgetRef? = null,
    /**
     * SS Task 6: con của ngăn xếp ([kindId] = [STACK]); rỗng với widget thường. Con cùng cỡ, giữ id riêng (dải Today): widget tự vẽ, hoặc (SA) widget
     * của app khác ([isAppWidget]).
     */
    val children: List<TodayWidget> = emptyList(),
    /** ST4: 4 × 4 (cao 2 khối + khe dọc); luôn đi cùng [wide]. Con của ngăn xếp cùng cỡ với ngăn xếp. */
    val tall: Boolean = false
) {
    val spanX: Int get() = if (wide) 4 else 2
    val spanY: Int get() = if (tall) 4 else 2
    val isRecents: Boolean get() = kindId == RECENTS
    val isStack: Boolean get() = kindId == STACK

    /** TA: widget của app khác (có id host + provider). */
    val isAppWidget: Boolean get() = kindId == APP && appWidgetId != null && provider != null

    /** Loại widget tự vẽ; null với thẻ app gần đây (WF: `WidgetKind.RECENTS` chỉ dùng cho lưới Home, Today vẫn đi nhánh [isRecents]). */
    val builtin: WidgetKind? get() = WidgetKind.fromId(kindId)?.takeIf { it != WidgetKind.RECENTS }

    /**
     * SS vòng sửa 5: loại dùng khi xét gộp và dựng ngăn xếp. Khác [builtin] ở chỗ GỒM `WidgetKind.RECENTS`: "App gần đây" gộp được như trên
     * Home (con recents trong ngăn xếp vẽ qua `HomeRecentsWidget`); null với widget app và ngăn xếp.
     */
    val stackKind: WidgetKind? get() = WidgetKind.fromId(kindId)

    companion object {
        const val RECENTS = "recents"

        /** TA: mã loại của widget app khác (không trùng `WidgetKind.id` nào). */
        const val APP = "app"

        /** SS Task 6: mã loại của ngăn xếp widget (chỉ dùng trong kho và [TodayWidget.isStack], không phải `WidgetKind`). */
        const val STACK = "s"

        /** Đầu dải id của widget Today (xem kdoc lớp). */
        const val ID_BASE = 1L shl 40

        fun isTodayId(id: Long): Boolean = id >= ID_BASE

        /**
         * Bộ mặc định khi chưa lưu gì (chủ dự án 2026-11-20): app gần đây 4 × 2, Thời tiết + Lịch 2 × 2, Đồng hồ 4 × 2. CK (2026-12-02 15:20): Đồng hồ
         * số 4 × 2 bỏ khỏi bảng chọn → mặc định đổi sang Giờ quốc tế 4 × 2. WC W5 (chủ dự án 2026-12-02 15:33): ô 4 × 2 cuối là widget Ảnh thay
         * Giờ quốc tế; chỉ máy chưa sửa Today (khóa `widgets` vắng) thấy thay đổi. Id mới `ID_BASE + 5` (không dùng lại `+ 4` của Giờ quốc tế, để widget
         * Ảnh không đọc nhầm cấu hình còn sót theo id cũ, vd thành phố trong `clock_cities`).
         */
        val DEFAULT = listOf(
            TodayWidget(ID_BASE + 1, RECENTS, wide = true),
            TodayWidget(ID_BASE + 2, WidgetKind.WEATHER.id, wide = false),
            TodayWidget(ID_BASE + 3, WidgetKind.CALENDAR.id, wide = false),
            TodayWidget(ID_BASE + 5, WidgetKind.PHOTO.id, wide = true) // WC W5
        )

        /** Id cấp cho widget thêm mới bắt đầu từ đây (chừa chỗ cho bộ mặc định). */
        const val FIRST_FREE_ID = ID_BASE + 100

        /** Mã loại [kindId] có hợp lệ không (dữ liệu lạ của bản khác bị bỏ khi đọc). */
        fun isKnownKind(kindId: String): Boolean = kindId == RECENTS || kindId == APP || WidgetKind.fromId(kindId) != null
    }
}

/** TV-3 — danh sách widget của Today View, theo thứ tự hiện. Chưa lưu gì thì phát [TodayWidget.DEFAULT]. */
interface TodayWidgetsRepository {
    val widgets: Flow<List<TodayWidget>>

    /**
     * Thêm widget tự vẽ / "App gần đây" ([kindId] = [TodayWidget.APP] bị bỏ qua: dùng [addAppWidget]). 4 × 2 vào CUỐI danh sách; 2 × 2 lấp nửa
     * trống đầu tiên (hàng chỉ có một 2 × 2 bên trái), không có thì vào cuối (chủ dự án 2026-11-30). [addAppWidget] cùng luật. ST4: [tall] = 4 × 4
     * (kèm [wide]), vào cuối như 4 × 2; loại không cho cỡ 4 × 4 thì bỏ qua.
     */
    suspend fun add(kindId: String, wide: Boolean, tall: Boolean = false)

    /** TA: thêm widget app đã gắn (và cấu hình xong), cùng luật chỗ thêm với [add]. Ném nếu không ghi được (nơi gọi giải phóng id). */
    suspend fun addAppWidget(appWidgetId: Int, provider: AppWidgetRef, wide: Boolean)

    /**
     * Xóa widget / ngăn xếp [id], hoặc một con của ngăn xếp (SS: còn 1 con thì con về đúng chỗ ngăn xếp, hết con thì xóa ngăn xếp). Trả các
     * widget đã xóa (ngăn xếp: mọi con) để nơi gọi dọn cấu hình theo id và tài nguyên riêng (TA: id host của widget app).
     */
    suspend fun remove(id: Long): List<TodayWidget>

    /**
     * SS Task 6: thả widget [draggedId] vào giữa widget / ngăn xếp [targetId] cùng cỡ: tạo ngăn xếp tại chỗ đích (id mới) hoặc thêm vào cuối ngăn
     * xếp. Trả id ngăn xếp; null nếu không gộp được (khác cỡ, đủ 10). SA: widget tự vẽ và widget app khác đều gộp được, trộn lẫn.
     */
    suspend fun stack(draggedId: Long, targetId: Long): Long?

    /**
     * SA Q6: thêm widget app đã gắn xong ([appWidgetId], [provider]) vào cuối ngăn xếp [stackId] (cỡ ngăn xếp). Trả id con mới; null nếu không thêm
     * được (ngăn xếp không còn, đủ 10): nơi gọi giải phóng id host.
     */
    suspend fun addAppWidgetToStack(stackId: Long, appWidgetId: Int, provider: AppWidgetRef): Long?

    /** SS Task 6: thêm widget tự vẽ [kindId] (mới) vào cuối ngăn xếp [stackId]. Trả id widget mới; null nếu không thêm được. */
    suspend fun addToStack(stackId: Long, kindId: String): Long?

    /** SS Task 6: đặt lại thứ tự con của ngăn xếp [stackId] theo [ids]. */
    suspend fun reorderStack(stackId: Long, ids: List<Long>)

    /** Đặt lại thứ tự theo [ids]; id không có trong danh sách bị bỏ qua, widget không có trong [ids] giữ ở cuối theo thứ tự cũ. */
    suspend fun reorder(ids: List<Long>)

    /**
     * Bản Compose (2026-11-21) — chuyển dữ liệu Today cũ (hàng Room `container = TODAY` của bản Compose trước khi port kho này): ghi [kinds]
     * (theo thứ tự, `kindId` + rộng) làm danh sách Today NẾU kho chưa từng được ghi. Trả true nếu đã ghi; false nếu kho đã có dữ liệu (không đụng).
     */
    suspend fun importLegacy(kinds: List<Pair<String, Boolean>>): Boolean
}
