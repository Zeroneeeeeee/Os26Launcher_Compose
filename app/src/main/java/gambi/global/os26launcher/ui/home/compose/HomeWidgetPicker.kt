package gambi.global.os26launcher.ui.home.compose

import gambi.global.os26launcher.core.designsystem.compose.LocalDsFontFamily
import android.graphics.Bitmap
import android.text.format.DateFormat
import android.view.animation.DecelerateInterpolator
import androidx.activity.ComponentActivity
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import gambi.global.os26launcher.R
import gambi.global.os26launcher.core.appwidget.AppWidgetAssets
import gambi.global.os26launcher.core.designsystem.compose.DsBottomSheetLayer
import gambi.global.os26launcher.core.designsystem.compose.LocalDsSheetClose
import gambi.global.os26launcher.core.designsystem.compose.DsSearchField
import gambi.global.os26launcher.core.designsystem.compose.DsTextStyles
import gambi.global.os26launcher.core.ui.GridMetrics
import gambi.global.os26launcher.domain.layout.AppWidgetSizePlanner
import gambi.global.os26launcher.domain.model.AppWidgetAppEntry
import gambi.global.os26launcher.domain.model.AppWidgetProviderEntry
import gambi.global.os26launcher.domain.model.WidgetKind
import gambi.global.os26launcher.domain.model.WidgetSize
import gambi.global.os26launcher.domain.repository.AppWidgetRepository
import gambi.global.os26launcher.ui.home.HomeViewModel
import gambi.global.os26launcher.ui.home.compose.today.TodayRecentsCard
import gambi.global.os26launcher.ui.widget.BatteryWidgetHub
import gambi.global.os26launcher.ui.widget.WidgetRenderers
import gambi.global.os26launcher.ui.widget.host.AppWidgetAddRequest
import java.text.Normalizer
import java.time.ZonedDateTime
import kotlin.math.abs
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.composed
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * P2-9 (REF a013dd8 `WidgetPickerController`) — bảng chọn widget kiểu iOS của Home Compose, qua host hộp thoại của Activity (bottom sheet DS3).
 *
 * Trang danh sách (cao 85% màn): ô tìm (lọc không phân biệt hoa thường / dấu), lưới gợi ý (mỗi loại widget tự vẽ một ô ở cỡ 2 × 2, xếp đôi;
 * "App gần đây" 4 × 2 ở hàng dưới, WF: cả bảng của Home), rồi danh sách app có widget (A–Z, bỏ gói chỉ còn app đã ẩn — P3-7). Bấm một ô / một app mở trang
 * chi tiết (bottom sheet thứ hai đè lên): pager các cỡ (hoặc các widget của app) nghiêng 3D theo độ vuốt, chấm trang, nút "Thêm tiện ích" xanh hệ
 * thống. Thêm xong thì đóng cả hai bảng.
 *
 * TV-3: [show] với `forToday = true` (viên "+" của Today): có "App gần đây", "Thêm" ghi vào CUỐI Today. TA (2026-11-27): bảng của Today có cả
 * widget của app khác; mỗi provider có trang 2 × 2 và/hoặc 4 × 2 (cỡ khối của Today) tuỳ provider cho phép, luồng gắn / cấu hình như Home.
 *
 * PG2 (F2, hướng B, chủ dự án 2026-11-23): bảng không còn là cửa sổ `Dialog` mà là lớp phủ vẽ bằng [Render] trong cây Compose của `HomeActivity`
 * (`DsBottomSheetLayer`), nên ở trang chi tiết, nhấn giữ khung xem trước của widget tự vẽ rồi kéo ([pickerCardDrag]) thì chính chuỗi chạm đó lái
 * phiên kéo "widget mới" của `HomeDragState` (REF `CardDragGesture` + `beginNewWidgetDrag`, G2c Task 13): bảng mờ đi, ảnh widget đúng cỡ ô theo
 * ngón tay, thả lên lưới thì `HomeViewModel.onNewWidgetDropped`; xong (nhận hay không) đóng cả hai bảng. WF Task 1: ô gợi ý ở trang danh sách
 * cũng kéo được như vậy. Widget của app khác vẫn chỉ "Thêm tiện ích"
 * (như XML: luồng gắn / cấu hình của hệ thống).
 */
internal class HomeWidgetPicker(
    private val activity: ComponentActivity,
    private val viewModel: HomeViewModel,
    private val pagerInfo: HomePagerInfo,
    private val repository: AppWidgetRepository,
    private val assets: AppWidgetAssets,
    private val icons: HomeIcons,
    private val startAppWidget: (AppWidgetAddRequest) -> Boolean,
    /** P3-7: gói chỉ còn app đã ẩn (packageName, userSerial): widget của chúng không được lộ trong bảng chọn. */
    private val hiddenOnlyPackages: suspend () -> Set<Pair<String, Long>> = { emptySet() },
    /** WC W3: vừa thêm widget Ảnh bằng nút "Thêm" (Home, Today, ngăn xếp): `HomeActivity` hỏi quyền đọc ảnh nếu chưa có. Thả bằng kéo đi đường riêng. */
    private val onPhotoWidgetAdded: () -> Unit = {}
) {
    // PG2: trạng thái của lớp phủ (trước đây là hai DsDialogHandle). Đọc trong [Render].
    private var open by mutableStateOf(false)

    /** WF Task 1 Step 3: `HomeActivity.dispatchTouchEvent` bỏ qua bộ vuốt Thư viện / Today khi bảng đang mở. */
    val isOpen: Boolean get() = open
    private var detail by mutableStateOf<DetailContent?>(null)

    /** PG2: đang kéo một thẻ ra lưới: bảng mờ về 0 (Q4) nhưng vẫn ở trong composition để cử chỉ của thẻ không bị huỷ. */
    private var dragging by mutableStateOf(false)
    private var tempIdSeq = 0L

    /** TV-3: bảng mở từ viên "+" của Today View. */
    private var forToday = false

    /** SS Task 5: bảng mở từ "+" của chế độ Sửa ngăn xếp: chỉ widget tự vẽ ở cỡ của ngăn xếp, "Thêm" ghi vào cuối ngăn xếp, không kéo. */
    private var forStack: StackPickTarget? = null

    /** SS Task 5: ngăn xếp nhận widget từ bảng chọn. */
    data class StackPickTarget(val stackId: Long, val spanX: Int, val spanY: Int)

    /** PG2: nội dung trang chi tiết đang mở (trước đây dựng thẳng trong `dsDialogs.show`). */
    private class DetailContent(
        val name: @Composable () -> String,
        val icon: @Composable (Modifier) -> Unit,
        val pages: List<DetailPage>,
        val start: Int
    )

    /** Một ô gợi ý của bảng (WF: "App gần đây" là [WidgetKind.RECENTS], trước là `kind = null`). */
    private data class Featured(val kind: WidgetKind, val size: WidgetSize)

    /** P2-9e: mục "Thêm tiện ích" của menu "Sửa" (Home); TV-3: viên "+" của Today ([forToday] = true). */
    fun show(forToday: Boolean = false, forStack: StackPickTarget? = null) {
        if (open) return
        this.forToday = forToday
        this.forStack = forStack
        detail = null
        dragging = false
        open = true
    }

    /**
     * PG2: vẽ bảng (gọi một lần trong `setContent` của `HomeActivity`, trên các lớp khác). Trang chi tiết đè lên trang danh sách; Back đóng lớp trên
     * cùng trước (BackHandler của lớp khai báo sau được hỏi trước). Cùng cửa sổ Home nên edit mode đã ẩn thanh trạng thái (C19 không cần xử lý riêng).
     */
    @Composable
    fun Render() {
        if (!open) return
        // PD (chủ dự án 2026-11-25): đang kéo thì cả hai bảng TRƯỢT XUỐNG (`retracted`, vẫn trong composition), thay cho mờ alpha của PG2.
        Box(Modifier.fillMaxSize()) {
            DsBottomSheetLayer(onDismiss = ::closeAll, showClose = false, maxHeightFraction = GALLERY_MAX_FRACTION, retracted = dragging) {
                Gallery(Modifier.weight(1f))
            }
            val d = detail
            if (d != null) {
                androidx.compose.runtime.key(d) {
                    DsBottomSheetLayer(
                        onDismiss = { if (detail === d) detail = null },
                        showClose = false,
                        maxHeightFraction = DETAIL_MAX_FRACTION,
                        retracted = dragging
                    ) {
                        Detail(d.name, d.icon, d.pages, d.start.coerceIn(0, d.pages.lastIndex), onClose = { if (detail === d) detail = null })
                    }
                }
            }
            // PG2 (ngón thứ hai, chủ dự án 2026-11-23): đang kéo thì bảng chỉ trượt đi (PD; trước là mờ về 0) nhưng vẫn phủ màn; ngón MỚI chạm lớp mờ /
            // thân sheet sẽ đóng bảng → cử chỉ của thẻ bị huỷ → widget mất. Lớp trên cùng này nuốt mọi ngón mới; ngón đang kéo đã gắn với khung
            // xem trước từ lúc nhấn xuống nên không đi qua đây.
            if (dragging) {
                Box(
                    Modifier.fillMaxSize().pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false).consume()
                            do {
                                val event = awaitPointerEvent()
                                event.changes.forEach { it.consume() }
                            } while (event.changes.any { it.pressed })
                        }
                    }
                )
            }
        }
    }

    /** `HomeActivity`: thoát edit mode (của Home lẫn của Today) thì đóng bảng. */
    fun onEditMode(editMode: Boolean) {
        if (!editMode) closeIfOpen()
    }

    /** B10 (FX2): nút Home và thoát edit mode đóng bảng. An toàn khi gọi nhiều lần. P2-9: đóng cả bảng chi tiết. */
    fun closeIfOpen() {
        detail = null
        open = false
        dragging = false
    }

    /** Thêm xong: đóng cả hai bảng. */
    private fun closeAll() = closeIfOpen()

    /** Cỡ ô lưới hiện hành (dp) cho [AppWidgetSizePlanner]; null khi chưa đo được. */
    private fun grid(): AppWidgetSizePlanner.Grid? {
        val state = viewModel.uiState.value
        val density = activity.resources.displayMetrics.density
        val c = GridMetrics.from(state.grid, state.showLabels).measure(pagerInfo.pagerWidth, pagerInfo.pagerHeight, density) ?: return null
        if (c.cellWidth <= 0 || c.cellHeight <= 0 || density <= 0f) return null
        return AppWidgetSizePlanner.Grid(c.cellWidth / density, c.cellHeight / density, c.gutterX / density, c.gutterY / density)
    }

    // PG2: `HideStatusBarOfSheet` (C19) bỏ: bảng vẽ trong cửa sổ Home, edit mode của Home đã ẩn thanh trạng thái.

    // ---- P2-9a: trang danh sách (tìm kiếm, lưới gợi ý, danh sách nguồn) ----

    /** PD: cả bảng cao đúng [GALLERY_MAX_FRACTION] màn ([modifier] = `weight(1f)` trong vùng nội dung của `DsBottomSheetLayer`). */
    @Composable
    private fun Gallery(modifier: Modifier) {
        var query by remember { mutableStateOf("") }
        val q = normalize(query)
        val context = androidx.compose.ui.platform.LocalResources.current
        Column(modifier.fillMaxWidth().padding(top = 12.dp)) {
            DsSearchField(query, { query = it }, stringResource(R.string.wp_search_hint), Modifier.fillMaxWidth())
            Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(top = GAP)) {
                // Lưới gợi ý: ô 2×2 xếp đôi, ô 4×2 chiếm cả hàng; hàng không còn ô nào khớp chuỗi tìm thì ẩn cả hàng.
                // WF Task 1: "App gần đây" có ở cả bảng của Home. SS Task 5: bảng của ngăn xếp chỉ có loại cho phép cỡ của ngăn xếp.
                val featured = forStack?.let { t ->
                    // CK: mỗi nhóm một ô: kiểu của nhóm có trong bảng chọn ([familyVariants]) ở cỡ ngăn xếp (nhóm Đồng hồ ưu tiên chính CLOCK).
                    val size = WidgetSize(t.spanX, t.spanY)
                    WidgetKind.entries.filter { it.family == it }.mapNotNull { fam ->
                        val offered = familyVariants(fam).filter { it.second == size }.map { it.first }
                        val kind = if (fam in offered) fam else offered.firstOrNull()
                        kind?.let { Featured(it, size) }
                    }
                } ?: FEATURED
                val visible = featured.filter { f ->
                    q.isEmpty() || listOf(context.getString(kindNameRes(f.kind)), context.getString(variantTitleRes(f.kind, f.size)))
                        .any { normalize(it).contains(q) }
                }
                packFeatured(visible).forEach { row ->
                    Row(Modifier.fillMaxWidth().padding(bottom = GAP * 2), horizontalArrangement = Arrangement.spacedBy(GAP * 2)) {
                        row.forEach { f -> FeaturedCell(f, Modifier.weight(if (f.size.spanX >= 4) 2f else 1f)) }
                        if (row.size == 1 && row[0].size.spanX < 4) Spacer(Modifier.weight(1f)) // ô 2×2 lẻ: nửa phải trống
                    }
                }
                // Danh sách nguồn: app có widget (A–Z, tải nền). TA (2026-11-27): có ở cả bảng của Today. SA Q6: bảng mở cho ngăn xếp có cả widget app
                // (chỉ app có widget đặt được đúng cỡ ngăn xếp, [stackRequest]).
                if (repository.isSupported) AppList(q)
            }
        }
    }

    /** Xếp ô gợi ý thành hàng như REF `buildGallery`: 4×2 một hàng riêng; 2×2 ghép đôi theo thứ tự. */
    private fun packFeatured(list: List<Featured>): List<List<Featured>> {
        val rows = ArrayList<List<Featured>>()
        var pending: Featured? = null
        for (f in list) {
            if (f.size.spanX >= 4) {
                pending?.let { rows.add(listOf(it)) }
                pending = null
                rows.add(listOf(f))
            } else if (pending == null) {
                pending = f
            } else {
                rows.add(listOf(pending, f))
                pending = null
            }
        }
        pending?.let { rows.add(listOf(it)) }
        return rows
    }

    /**
     * Ô gợi ý: bản xem trước + tên loại + tên biến thể. Bấm -> trang chi tiết đúng cỡ đó. WF Task 1: bảng của Home thì nhấn giữ cả ô rồi kéo ra lưới
     * ([pickerCardDrag], như khung xem trước của trang chi tiết): widget đúng cỡ của ô. Di trước khi giữ đủ lâu thì vẫn cuộn danh sách / bấm như cũ.
     */
    @Composable
    private fun FeaturedCell(f: Featured, modifier: Modifier) {
        val name = stringResource(kindNameRes(f.kind))
        val variant = stringResource(variantTitleRes(f.kind, f.size))
        val primary = colorResource(R.color.ds_text_primary)
        Column(
            modifier
                .semantics(mergeDescendants = true) { contentDescription = "$name, $variant" }
                .clickable(interactionSource = null, indication = null, role = Role.Button) {
                    openDetail(DetailSource.Builtin(f.kind, f.size)) // CK: mở trang (kiểu, cỡ) của ô trong nhóm
                }
                // Đứng TRONG clickable: pass Main đi từ trong ra, cử chỉ kéo thấy sự kiện trước; arm xong nó tiêu thụ hết nên clickable huỷ (không mở chi tiết).
                .then(if (forToday || forStack != null) Modifier else Modifier.pickerCardDrag(f.kind, f.size)), // PG2 (QĐ 3): bảng của Today / ngăn xếp không kéo
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Preview(f.kind, f.size, Modifier.fillMaxWidth())
            BasicText(
                name,
                style = TextStyle(fontFamily = LocalDsFontFamily.current, color = primary, fontSize = 13.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
                modifier = Modifier.padding(top = GAP)
            )
            BasicText(variant, style = TextStyle(fontFamily = LocalDsFontFamily.current, color = primary.copy(alpha = 0.6f), fontSize = 12.sp, textAlign = TextAlign.Center))
        }
    }

    @Composable
    private fun AppList(q: String) {
        val apps by produceState<List<AppWidgetAppEntry>?>(null) {
            val hidden = hiddenOnlyPackages() // P3-7
            val target = forStack
            value = repository.catalog()
                .filterNot { (it.packageName to it.userSerial) in hidden }
                .filter { app -> target == null || app.providers.any { stackRequest(it, target) != null } } // SA Q6
                .sortedBy { it.appLabel.lowercase() }
        }
        apps.orEmpty().filter { q.isEmpty() || normalize(it.appLabel).contains(q) }.forEach { app ->
            androidx.compose.runtime.key(app.packageName, app.userSerial) { ProviderRow(app) }
        }
    }

    /** Hàng nguồn: icon + tên + gạch dưới; cao ≥ 56 dp. */
    @Composable
    private fun ProviderRow(app: AppWidgetAppEntry) {
        val iconPx = with(LocalDensity.current) { ROW_ICON.roundToPx() }
        val icon by produceState<Bitmap?>(null, app.packageName) { value = assets.appIcon(app.packageName, iconPx) }
        val primary = colorResource(R.color.ds_text_primary)
        Column(Modifier.fillMaxWidth()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = ROW_HEIGHT)
                    .semantics(mergeDescendants = true) { contentDescription = app.appLabel }
                    .clickable(interactionSource = null, indication = null, role = Role.Button) { openDetail(DetailSource.App(app)) },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(ROW_ICON)) { icon?.let { Image(it.asImageBitmap(), null, modifier = Modifier.size(ROW_ICON)) } }
                Spacer(Modifier.width(GAP * 2))
                BasicText(
                    app.appLabel,
                    style = TextStyle(fontFamily = LocalDsFontFamily.current, color = primary, fontSize = 16.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
            Box(Modifier.padding(start = ROW_ICON + GAP * 2).fillMaxWidth().height(0.5.dp).background(primary.copy(alpha = 0.12f)))
        }
    }

    /**
     * Bản xem trước trong bảng: widget Ảnh dùng một hình nền có sẵn của app làm ảnh mẫu; "App gần đây" vẽ bằng dữ liệu THẬT (app mở gần đây, nền phẳng
     * `widget_preview_bg`, không bấm được); loại khác vẽ bằng chính `WidgetRenderer` (dữ liệu mẫu). Cao theo tỉ lệ cỡ.
     */
    @Composable
    private fun Preview(kind: WidgetKind, size: WidgetSize, modifier: Modifier) {
        val ratio = size.spanX.toFloat() / size.spanY
        val bg = colorResource(R.color.widget_preview_bg)
        when (kind) {
            WidgetKind.RECENTS -> Box(modifier.aspectRatio(ratio)) {
                val apps by viewModel.todayApps.collectAsState()
                TodayRecentsCard( // WC W4: không nhãn
                    columns = if (size.spanX >= 4) 4 else 2,
                    apps = apps ?: emptyList(),
                    icons = icons,
                    interactive = false,
                    flatColor = bg
                )
            }

            WidgetKind.PHOTO -> Box(modifier.aspectRatio(ratio)) {
                androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
                    Image(
                        // WC W3 (chủ dự án 2026-12-02): ảnh mặc định cắt từ wp_night_street, bản theo cỡ (trước: wp_ios27_1_thumb, WI).
                        painterResource(if (size.spanX >= 4) R.drawable.ph_default_wide else R.drawable.ph_default_square),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(minOf(maxWidth, maxHeight) * 0.12f))
                    )
                }
            }

            else -> RendererPreview(kind, size, modifier.aspectRatio(ratio))
        }
    }

    @Composable
    private fun RendererPreview(kind: WidgetKind, size: WidgetSize, modifier: Modifier) {
        val context = LocalContext.current
        val renderer = remember(kind, size) { WidgetRenderers.create(context, kind, size.spanX, size.spanY, sample = true) }
        val bg = colorResource(R.color.widget_preview_bg)
        val locale = androidx.compose.ui.text.intl.Locale.current.platformLocale
        var prepared by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
        // BW (chủ dự án 2026-11-25): xem trước Pin dùng dữ liệu thật: bảng mở thì hub nghe pin; số đổi ([BatteryWidgetHub.version]) thì vẽ lại.
        val battery = kind == WidgetKind.BATTERY
        if (battery) {
            androidx.compose.runtime.DisposableEffect(Unit) {
                BatteryWidgetHub.acquire(context)
                onDispose { BatteryWidgetHub.release() }
            }
        }
        var preparedVersion by remember { mutableStateOf(-1) }
        // CK (15:01): đồng hồ có kim giây: bản xem trước cũng chạy mỗi giây như widget thật (bảng chọn chỉ mở khi màn đang hiện).
        var second by remember { androidx.compose.runtime.mutableIntStateOf(0) }
        if (renderer.ticksEverySecond()) {
            LaunchedEffect(renderer) {
                while (true) {
                    kotlinx.coroutines.delay(1000L - System.currentTimeMillis() % 1000L + 15L)
                    second++
                }
            }
        }
        Canvas(modifier) {
            val w = this.size.width.toInt()
            val h = this.size.height.toInt()
            val version = (if (battery) BatteryWidgetHub.version.intValue else 0) + second // CK: đổi mỗi giây với đồng hồ có kim giây
            if (w > 0 && h > 0 && (prepared != androidx.compose.ui.unit.IntSize(w, h) || preparedVersion != version)) {
                renderer.prepare(w, h, density, ZonedDateTime.now(), locale, DateFormat.is24HourFormat(context))
                prepared = androidx.compose.ui.unit.IntSize(w, h)
                preparedVersion = version
            }
            val r = minOf(this.size.width, this.size.height) * 0.12f
            drawRoundRect(renderer.cardColor()?.let { androidx.compose.ui.graphics.Color(it) } ?: bg, cornerRadius = CornerRadius(r, r)) // CK: nền đặc của đồng hồ
            drawIntoCanvas { renderer.draw(it.nativeCanvas) }
        }
    }

    // ---- P2-9b/9c: trang chi tiết (bottom sheet thứ hai đè lên bảng danh sách) ----

    private sealed class DetailSource {
        /** WF: gồm cả "App gần đây" (RECENTS). CK: trang = mọi (kiểu, cỡ) của nhóm `kind.family` ([familyVariants]); mở ở ([kind], [size]). */
        class Builtin(val kind: WidgetKind, val size: WidgetSize? = null) : DetailSource()
        class App(val app: AppWidgetAppEntry) : DetailSource()
    }

    /** Một trang của pager chi tiết. [add] null = không thêm được (widget app quá lớn); trả true nếu đã thêm / luồng thêm đã bắt đầu. */
    private class DetailPage(
        val title: @Composable () -> String,
        val description: @Composable () -> String,
        val preview: @Composable (Modifier) -> Unit,
        /** Cỡ của widget tự vẽ (bề ngang khung xem trước theo cỡ); null = widget của app khác (ảnh xem trước tự đo). */
        val previewSize: WidgetSize?,
        val add: (() -> Boolean)?,
        /** PG2: loại widget tự vẽ kéo được ra lưới từ khung xem trước (cỡ = [previewSize]); null = không kéo (bảng của Today, widget app). */
        val dragKind: WidgetKind? = null
    )

    private fun openDetail(source: DetailSource) {
        if (detail != null) return
        val start: Int
        val pages: List<DetailPage>
        val name: @Composable () -> String
        val icon: @Composable (Modifier) -> Unit
        when (source) {
            is DetailSource.Builtin -> {
                val family = source.kind.family
                name = { stringResource(kindNameRes(family)) }
                icon = { m -> Preview(family, WidgetSize(2, 2), m) }
                val target = forStack
                val variants = familyVariants(family).filter { (_, s) -> target == null || (s.spanX == target.spanX && s.spanY == target.spanY) }
                start = variants.indexOfFirst { (k, s) -> k == source.kind && (source.size == null || s == source.size) }.coerceAtLeast(0)
                pages = variants.map { (kind, size) ->
                    DetailPage(
                        title = { stringResource(variantTitleRes(kind, size)) },
                        description = { stringResource(variantDescRes(kind, size)) },
                        preview = { m -> Preview(kind, size, m) },
                        previewSize = size,
                        dragKind = if (forToday || target != null) null else kind, // PG2 (QĐ 3): bảng của Today / ngăn xếp không kéo ra lưới
                        add = {
                            if (target != null) viewModel.addWidgetToStackFromEditor(kind, target.stackId) // SS Task 5: thêm vào cuối ngăn xếp
                            else if (forToday) viewModel.addTodayWidget(kind.id, size.spanX >= 4, size.spanY >= 4) // TV-3: thêm vào cuối Today (RECENTS.id = TodayWidget.RECENTS)
                            else viewModel.onAddWidget(kind, size.spanX, size.spanY, pagerInfo.currentPage)
                            if (kind == WidgetKind.PHOTO) onPhotoWidgetAdded() // WC W3
                            true
                        }
                    )
                }
            }

            is DetailSource.App -> {
                val app = source.app
                start = 0
                name = { app.appLabel }
                icon = { m ->
                    val px = with(LocalDensity.current) { HEADER_ICON.roundToPx() }
                    val bmp by produceState<Bitmap?>(null, app.packageName) { value = assets.appIcon(app.packageName, px) }
                    Box(m) { bmp?.let { Image(it.asImageBitmap(), null, modifier = Modifier.fillMaxSize()) } }
                }
                val g = grid()
                val target = forStack
                pages = if (target != null) stackAppPages(app, target) else if (forToday) todayAppPages(app) else app.providers.map { provider ->
                    val size = if (g != null) AppWidgetSizePlanner.plan(provider, g).firstOrNull() else null
                    DetailPage(
                        title = { app.appLabel },
                        description = {
                            if (size != null) stringResource(R.string.widget_size_label, size.spanX, size.spanY)
                            else stringResource(R.string.aw_too_large)
                        },
                        preview = { m -> AppPreview(provider, m) },
                        previewSize = null,
                        add = size?.let { sz -> { startAppWidget(provider, sz) } }
                    )
                }
            }
        }
        if (pages.isEmpty()) return
        detail = DetailContent(name, icon, pages, start)
    }

    @Composable
    private fun AppPreview(provider: AppWidgetProviderEntry, modifier: Modifier) {
        val density = LocalDensity.current
        val maxW = with(density) { PREVIEW_APP_MAX_W.roundToPx() }
        val maxH = with(density) { PREVIEW_APP_MAX_H.roundToPx() }
        val bmp by produceState<Bitmap?>(null, provider.ref) { value = assets.preview(provider.ref, maxW, maxH) }
        Box(modifier.widthIn(max = PREVIEW_APP_MAX_W).heightIn(max = PREVIEW_APP_MAX_H)) {
            bmp?.let { Image(it.asImageBitmap(), null, contentScale = ContentScale.Fit) }
        }
    }

    @Composable
    private fun Detail(
        name: @Composable () -> String,
        icon: @Composable (Modifier) -> Unit,
        pages: List<DetailPage>,
        start: Int,
        onClose: () -> Unit
    ) {
        val primary = colorResource(R.color.ds_text_primary)
        val pager = rememberPagerState(initialPage = start) { pages.size }
        // P2-9d: vào trang chi tiết, khung xem trước phóng nhẹ từ nhỏ ra.
        val enter = remember { Animatable(0f) }
        LaunchedEffect(Unit) { enter.animateTo(1f, tween(ENTER_MS, easing = DecelerateEasing)) }
        Column(Modifier.fillMaxWidth().padding(top = GAP)) {
            // Đầu trang: icon + tên + nút đóng (vùng chạm 48 dp, nút tròn 32 dp như DsBottomSheet).
            Row(verticalAlignment = Alignment.CenterVertically) {
                icon(Modifier.size(HEADER_ICON))
                BasicText(
                    name(),
                    style = TextStyle(fontFamily = LocalDsFontFamily.current, color = primary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold), // PK: chữ đầu trang nhỏ như iOS 26
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(start = GAP * 2)
                )
                val closeLabel = stringResource(R.string.wp_close)
                // WC W1 (chủ dự án 2026-12-02): X trượt sheet xuống như vuốt / Back (hàm đóng có hoạt ảnh của DsBottomSheetLayer), không gỡ ngay.
                val sheetClose = LocalDsSheetClose.current ?: onClose
                Box(
                    Modifier
                        .size(TOUCH)
                        .semantics { contentDescription = closeLabel }
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClick = sheetClose),
                    contentAlignment = Alignment.Center
                ) {
                    Box(Modifier.size(32.dp).background(colorResource(R.color.ds_surface_control), CircleShape), contentAlignment = Alignment.Center) {
                        Image(
                            painterResource(R.drawable.ds_ic_close),
                            contentDescription = null,
                            colorFilter = ColorFilter.tint(primary),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            // Pager các cỡ: tiêu đề + mô tả trên, ảnh xem trước giữa; nghiêng 3D theo độ vuốt (P2-9b, chỉnh tay theo video).
            // PD: trang chi tiết tối đa [DETAIL_MAX_FRACTION] màn: pager cao [PAGER_HEIGHT], co lại khi không đủ chỗ (máy màn thấp).
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth().weight(1f, fill = false)) {
                val previewW = maxWidth
                val pagerH = if (constraints.hasBoundedHeight) minOf(PAGER_HEIGHT, maxHeight) else PAGER_HEIGHT
                HorizontalPager(
                    state = pager,
                    beyondViewportPageCount = 1,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(pagerH)
                        .graphicsLayer {
                            val s = ENTER_SCALE + (1f - ENTER_SCALE) * enter.value
                            scaleX = s
                            scaleY = s
                            alpha = enter.value
                        }
                ) { index ->
                    val page = pages[index]
                    Column(
                        Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val p = ((pager.currentPage - index) + pager.currentPageOffsetFraction).let { -it }.coerceIn(-1f, 1f)
                                cameraDistance = size.width * CAMERA_DISTANCE_FACTOR / density // View: px; Compose nhân với mật độ
                                transformOrigin = TransformOrigin(if (p < 0) 1f else 0f, 0.5f)
                                rotationY = -p * TILT_DEG
                                val sc = 1f - abs(p) * TILT_SCALE
                                scaleX = sc
                                scaleY = sc
                                alpha = 1f - abs(p) * TILT_FADE
                            },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // PK (iOS 26): tiêu đề kiểu lớn, mô tả xám nhỏ hơn dưới nó.
                        BasicText(
                            page.title(),
                            style = TextStyle(fontFamily = LocalDsFontFamily.current, color = primary, fontSize = 24.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = GAP * 3, bottom = GAP)
                        )
                        BasicText(
                            page.description(),
                            style = TextStyle(fontFamily = LocalDsFontFamily.current, color = primary.copy(alpha = 0.6f), fontSize = 15.sp, textAlign = TextAlign.Center),
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                            val shown = page.previewSize
                            val m = if (shown != null) {
                                val byWidth = previewW * if (shown.spanX >= 4) PREVIEW_WIDE_FRACTION else PREVIEW_SMALL_FRACTION
                                // ST4: thẻ cao (4 × 4) không vượt chiều cao còn lại của trang (máy màn thấp: thẻ nào cũng co theo chiều cao).
                                val byHeight = maxHeight * (PREVIEW_HEIGHT_FILL * shown.spanX / shown.spanY)
                                Modifier.width(if (constraints.hasBoundedHeight) minOf(byWidth, byHeight) else byWidth)
                            } else Modifier
                            val kind = page.dragKind
                            // PK: khung xem trước của trang đang hiện tự nghiêng 3D; chạm thì về phẳng trước lúc PG2 vào kéo.
                            Box(Modifier.idleTilt(active = index == pager.currentPage, shadow = shown != null)) {
                                page.preview(if (kind != null && shown != null) m.pickerCardDrag(kind, shown) else m)
                            }
                        }
                    }
                }
            }
            // Chấm trang (ẩn khi chỉ một trang).
            Row(
                Modifier.fillMaxWidth().height(24.dp).graphicsLayer { alpha = if (pages.size > 1) 1f else 0f },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                pages.indices.forEach { i ->
                    Box(
                        Modifier
                            .padding(horizontal = 4.dp)
                            .size(7.dp)
                            .background(primary.copy(alpha = if (i == pager.currentPage) 0.9f else 0.25f), CircleShape)
                    )
                }
            }
            // Nút thêm: luôn xanh hệ thống (chủ dự án chốt), cao 52 dp; chữ đậm 16 sp (chữ lớn WCAG).
            val action = pages[pager.currentPage].add
            Row(
                Modifier
                    .padding(top = GAP)
                    .fillMaxWidth()
                    .height(ADD_HEIGHT)
                    .graphicsLayer { alpha = if (action != null) 1f else 0.4f }
                    .clip(RoundedCornerShape(26.dp))
                    .background(colorResource(R.color.wp_add_blue))
                    .clickable(interactionSource = null, indication = null, enabled = action != null, role = Role.Button) { if (action?.invoke() == true) closeAll() },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(painterResource(R.drawable.wp_ic_add), null, colorFilter = ColorFilter.tint(Color.White), modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                BasicText(stringResource(R.string.wp_add_widget), style = TextStyle(fontFamily = LocalDsFontFamily.current, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold))
            }
        }
    }

    /**
     * PK (chủ dự án 2026-12-02, theo màn "Thêm tiện ích" của iOS 26) — khung xem trước tự nghiêng 3D chậm rãi khi [active] (trang đang hiện): mỗi
     * lượt chọn góc ngẫu nhiên trong ±[IDLE_TILT_DEG] cho cả trục X và Y (khác góc hiện tại ít nhất [IDLE_TILT_MIN_CHANGE] biên độ), trượt tới đó
     * trong [IDLE_TILT_MIN_MS]–[IDLE_TILT_MAX_MS], rồi lượt kế. Có ngón tay đang nhấn trên khung (đọc ở pass Initial, KHÔNG tiêu thụ: pager, kéo
     * PG2, bấm vẫn như cũ), trang không còn hiện, hoặc máy tắt hoạt ảnh (thang thời lượng = 0) thì về phẳng trong
     * `min(`[IDLE_TILT_FLATTEN_MS]`, longPressTimeout)`: phẳng xong trước lúc PG2 vào kéo nên ảnh kéo và điểm bắt ngón tay đúng như trước.
     * [shadow]: bóng mềm hình thẻ widget (bo 12 % cạnh ngắn); widget app không có (ảnh xem trước tự đo, không biết hình).
     */
    private fun Modifier.idleTilt(active: Boolean, shadow: Boolean): Modifier = composed {
        val context = LocalContext.current
        val reduceMotion = remember {
            android.provider.Settings.Global.getFloat(context.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        }
        val flattenMs = minOf(IDLE_TILT_FLATTEN_MS.toLong(), androidx.compose.ui.platform.LocalViewConfiguration.current.longPressTimeoutMillis).toInt()
        val rx = remember { Animatable(0f) }
        val ry = remember { Animatable(0f) }
        var pressed by remember { mutableStateOf(false) }
        LaunchedEffect(active, pressed, reduceMotion) {
            if (!active || pressed || reduceMotion) {
                val back = tween<Float>(flattenMs, easing = androidx.compose.animation.core.FastOutSlowInEasing)
                kotlinx.coroutines.coroutineScope {
                    launch { rx.animateTo(0f, back) }
                    launch { ry.animateTo(0f, back) }
                }
                return@LaunchedEffect
            }
            while (true) {
                val spec = tween<Float>(
                    kotlin.random.Random.nextInt(IDLE_TILT_MIN_MS, IDLE_TILT_MAX_MS + 1),
                    easing = androidx.compose.animation.core.FastOutSlowInEasing
                )
                val tx = nextTiltAngle(rx.value)
                val ty = nextTiltAngle(ry.value)
                kotlinx.coroutines.coroutineScope {
                    launch { rx.animateTo(tx, spec) }
                    launch { ry.animateTo(ty, spec) }
                }
            }
        }
        val elevation = with(LocalDensity.current) { IDLE_TILT_SHADOW.toPx() }
        this
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val e = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                        pressed = e.changes.any { it.pressed }
                    }
                }
            }
            .graphicsLayer {
                rotationX = rx.value
                rotationY = ry.value
                cameraDistance = size.width * CAMERA_DISTANCE_FACTOR / density // như hiệu ứng vuốt trang
                if (shadow) {
                    shadowElevation = elevation
                    shape = RoundedCornerShape(12) // % cạnh ngắn = bo thẻ widget (`widgetRadius`)
                    clip = false
                }
            }
    }

    /** PK: góc đích kế tiếp trong ±[IDLE_TILT_DEG], cách [current] ít nhất [IDLE_TILT_MIN_CHANGE] × biên độ (thử vài lần, không được thì đổi dấu). */
    private fun nextTiltAngle(current: Float): Float {
        repeat(4) {
            val a = (kotlin.random.Random.nextFloat() * 2f - 1f) * IDLE_TILT_DEG
            if (abs(a - current) >= IDLE_TILT_DEG * IDLE_TILT_MIN_CHANGE) return a
        }
        return if (current >= 0f) -IDLE_TILT_DEG * 0.6f else IDLE_TILT_DEG * 0.6f
    }

    /**
     * PG2 — cử chỉ trên khung xem trước ở trang chi tiết (REF `CardDragGesture`), WF: cả ô gợi ý ở trang danh sách. Giữ đủ `longPressTimeout`
     * trong touch slop thì rung và "arm". Di quá slop TRƯỚC khi arm: không phải của ta (danh sách cuộn, pager chi tiết lật trang, sheet kéo xuống,
     * hoặc nhả tay = bấm).
     *
     * PD (chủ dự án 2026-11-25): arm là vào phiên kéo NGAY, chưa cần di: mở phiên kéo widget mới ở `HomeDragState` tại vị trí ngón (toạ độ gốc cửa
     * sổ, cùng hệ với lưới), cả hai bảng trượt xuống ([dragging] → `retracted`). Từ đó tiêu thụ mọi sự kiện; mỗi lần di → `move`, nhấc ngón đó
     * → `drop` (nhả tại chỗ = thả vào ô dưới ngón, Q1), cử chỉ bị huỷ → `cancel`. Kéo xong (nhận hay không) đóng cả hai bảng (như XML
     * `onNewWidgetDragFinished`). Nút nhận cú nhấn xuống nhận tiếp mọi sự kiện kể cả khi bảng đã trượt đi, nên bảng không bị gỡ khỏi composition.
     */
    private fun Modifier.pickerCardDrag(kind: WidgetKind, size: WidgetSize): Modifier = composed {
        val haptic = LocalHapticFeedback.current
        val coords = remember { arrayOfNulls<LayoutCoordinates>(1) }
        this
            .onGloballyPositioned { coords[0] = it }
            .pointerInput(kind, size) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val slop = viewConfiguration.touchSlop
                    var last = down.position
                    // null = giữ đủ lâu trong slop (arm); true = nhấc tay / di quá slop / bị nút khác tiêu thụ trước đó.
                    val notArmed = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                        while (true) {
                            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                            if (change == null || !change.pressed || change.isConsumed ||
                                (change.position - down.position).getDistance() > slop
                            ) break
                            last = change.position
                        }
                        true
                    }
                    if (notArmed != null) return@awaitEachGesture
                    val drag = pagerInfo.drag ?: return@awaitEachGesture
                    val c0 = coords[0]?.takeIf { it.isAttached } ?: return@awaitEachGesture
                    val start = c0.localToRoot(last)
                    if (!drag.startNewWidget(kind, size, TEMP_ID_BASE - (++tempIdSeq), start)) return@awaitEachGesture
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    dragging = true
                    drag.move(start) // tính ô đích ngay: nhả tại chỗ cũng thả đúng ô dưới ngón
                    var finished = false
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                            event.changes.forEach { it.consume() }
                            if (change == null || !change.pressed) {
                                drag.drop()
                                finished = true
                                break
                            }
                            val c = coords[0]?.takeIf { it.isAttached } ?: continue
                            drag.move(c.localToRoot(change.position)) // bảng đang trượt: toạ độ trong và gốc của nút cùng dịch, vị trí gốc vẫn đúng
                        }
                    } finally {
                        if (!finished) drag.cancel()
                        closeAll()
                    }
                }
            }
    }

    /**
     * SA Q6 — yêu cầu thêm [provider] vào CUỐI ngăn xếp [t] (cỡ = cỡ ngăn xếp), hoặc null nếu provider không đặt được đúng cỡ đó. Ngăn xếp Home: đúng
     * `spanX × spanY` ([AppWidgetSizePlanner.fits]); ngăn xếp Today: cùng luật khối của bảng Today ([todayAppPages]: rộng ≥ 3 ô là khối 4 × 2).
     */
    private fun stackRequest(provider: AppWidgetProviderEntry, t: StackPickTarget): AppWidgetAddRequest? {
        if (gambi.global.os26launcher.domain.today.TodayWidget.isTodayId(t.stackId)) {
            val tg = todayGrid() ?: return null
            val wide = t.spanX >= 4
            val fits = AppWidgetSizePlanner.plan(provider, tg.grid, maxSpanX = TODAY_COLUMNS, maxSpanY = 2).any { (it.spanX >= 3) == wide }
            if (!fits) return null
            return AppWidgetAddRequest(
                provider = provider.ref,
                spanX = t.spanX,
                spanY = t.spanY,
                widthDp = if (wide) tg.wideDp else tg.narrowDp,
                heightDp = tg.heightDp,
                preferredPageIndex = 0,
                toStackId = t.stackId
            )
        }
        val g = grid() ?: return null
        if (!AppWidgetSizePlanner.fits(provider, g, t.spanX, t.spanY)) return null
        return AppWidgetAddRequest(
            provider = provider.ref,
            spanX = t.spanX,
            spanY = t.spanY,
            widthDp = AppWidgetSizePlanner.spanDp(t.spanX, g.cellWidthDp, g.gutterXDp),
            heightDp = AppWidgetSizePlanner.spanDp(t.spanY, g.cellHeightDp, g.gutterYDp),
            preferredPageIndex = pagerInfo.currentPage,
            toStackId = t.stackId
        )
    }

    /** SA Q6 — trang chi tiết của một app ở bảng mở cho ngăn xếp: mỗi provider đặt được đúng cỡ ngăn xếp một trang ("Thêm" vào cuối ngăn xếp). */
    private fun stackAppPages(app: AppWidgetAppEntry, t: StackPickTarget): List<DetailPage> =
        app.providers.mapNotNull { provider ->
            val request = stackRequest(provider, t) ?: return@mapNotNull null
            DetailPage(
                title = { app.appLabel },
                description = { stringResource(R.string.widget_size_label, t.spanX, t.spanY) },
                preview = { m -> AppPreview(provider, m) },
                previewSize = null,
                add = { startAppWidget(request) }
            )
        }

    /**
     * TA — cỡ khối Today theo dp: lưới [AppWidgetSizePlanner.Grid] mà 2 ô ngang = khối 2 × 2, 4 ô = khối 4 × 2, 2 ô dọc = chiều cao khối (cùng phép
     * với `TodayPage`: `todayLayoutCells` + `todayBlockPx`), và cỡ dp (rộng 4 × 2, rộng 2 × 2, cao). null khi chưa đo được lưới.
     */
    private class TodayGrid(val grid: AppWidgetSizePlanner.Grid, val wideDp: Int, val narrowDp: Int, val heightDp: Int)

    private fun todayGrid(): TodayGrid? {
        val state = viewModel.uiState.value
        val density = activity.resources.displayMetrics.density
        if (density <= 0f) return null
        val c = GridMetrics.from(state.grid, state.showLabels).copy(columns = TODAY_COLUMNS)
            .measure(pagerInfo.pagerWidth, pagerInfo.pagerHeight, density) ?: return null
        val lc = gambi.global.os26launcher.ui.home.compose.today.todayLayoutCells(c)
        val (wide, narrow, height) = gambi.global.os26launcher.ui.home.compose.today.todayBlockPx(lc).let { Triple(it[0], it[1], it[2]) }
        if (lc.cellWidth <= 0 || height <= 0) return null
        val gap = lc.gutterX / density
        val grid = AppWidgetSizePlanner.Grid(lc.cellWidth / density, (height - lc.gutterX) / 2f / density, gap, gap)
        return TodayGrid(grid, (wide / density).toInt(), (narrow / density).toInt(), (height / density).toInt())
    }

    /**
     * TA — trang chi tiết của một app ở bảng của Today: mỗi provider một trang cho từng cỡ khối nó vừa (2 × 2 nếu có cỡ rộng ≤ 2 ô, 4 × 2 nếu có cỡ rộng
     * ≥ 3 ô, theo [AppWidgetSizePlanner] trên lưới Today, cao tối đa 2 ô), cỡ mặc định của provider đứng trước. Không vừa cỡ nào: một trang "quá lớn".
     */
    private fun todayAppPages(app: AppWidgetAppEntry): List<DetailPage> {
        val tg = todayGrid()
        return app.providers.flatMap { provider ->
            val sizes = if (tg != null) AppWidgetSizePlanner.plan(provider, tg.grid, maxSpanX = TODAY_COLUMNS, maxSpanY = 2) else emptyList()
            val variants = sizes.map { it.spanX >= 3 }.distinct() // mặc định của provider đứng đầu danh sách của planner
            if (tg == null || variants.isEmpty()) {
                listOf(
                    DetailPage(
                        title = { app.appLabel },
                        description = { stringResource(R.string.aw_too_large) },
                        preview = { m -> AppPreview(provider, m) },
                        previewSize = null,
                        add = null
                    )
                )
            } else variants.map { wide ->
                val spanX = if (wide) 4 else 2
                DetailPage(
                    title = { app.appLabel },
                    description = { stringResource(R.string.widget_size_label, spanX, 2) },
                    preview = { m -> AppPreview(provider, m) },
                    previewSize = null,
                    add = {
                        startAppWidget(
                            AppWidgetAddRequest(
                                provider = provider.ref,
                                spanX = spanX,
                                spanY = 2,
                                widthDp = if (wide) tg.wideDp else tg.narrowDp,
                                heightDp = tg.heightDp,
                                preferredPageIndex = 0,
                                toToday = true
                            )
                        )
                    }
                )
            }
        }
    }

    /** Bấm "Thêm" của widget app: dựng yêu cầu (cỡ dp của khung, trang đang xem) và bắt đầu luồng thêm. Trả true nếu luồng đã bắt đầu. */
    private fun startAppWidget(entry: AppWidgetProviderEntry, size: WidgetSize): Boolean {
        val g = grid() ?: return false
        return startAppWidget(
            AppWidgetAddRequest(
                provider = entry.ref,
                spanX = size.spanX,
                spanY = size.spanY,
                widthDp = AppWidgetSizePlanner.spanDp(size.spanX, g.cellWidthDp, g.gutterXDp),
                heightDp = AppWidgetSizePlanner.spanDp(size.spanY, g.cellHeightDp, g.gutterYDp),
                preferredPageIndex = pagerInfo.currentPage
            )
        )
    }

    /** So khớp không phân biệt hoa thường và dấu (tiếng Việt: "dong ho" khớp "Đồng hồ"). */
    private fun normalize(s: String): String =
        Normalizer.normalize(s.trim().lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .replace('đ', 'd')

    private fun variantTitleRes(kind: WidgetKind, size: WidgetSize): Int {
        val wide = size.spanX >= 4
        return when (kind) {
            WidgetKind.RECENTS -> if (wide) R.string.today_recents_wide_title else R.string.today_recents_small_title // TV-3
            WidgetKind.CLOCK -> if (wide) R.string.wp_clock_wide_title else R.string.wp_clock_small_title
            WidgetKind.CLOCK_DIGITAL -> R.string.wp_clock_wide_title // CK: cùng kiểu "Đồng hồ số" với bản 4 × 2
            WidgetKind.CLOCK_CITY -> R.string.wp_clock_city_title
            WidgetKind.CLOCK_WORLD -> R.string.wp_clock_world_title
            WidgetKind.CALENDAR -> if (wide) R.string.wp_calendar_wide_title else R.string.wp_calendar_small_title // CM: "Tiếp theo" / "Ngày"
            WidgetKind.CALENDAR_MONTH -> R.string.wp_calendar_month_title
            WidgetKind.WEATHER -> if (wide) R.string.wp_weather_wide_title else R.string.wp_weather_small_title
            WidgetKind.PHOTO -> if (wide) R.string.wp_photo_wide_title else R.string.wp_photo_small_title
            WidgetKind.BATTERY -> R.string.wp_battery_small_title // BW: chỉ 2 × 2
            WidgetKind.SCREEN_TIME -> when { // ST; ST4: 4 × 4
                size.spanY >= 4 -> R.string.wp_screen_time_large_title
                wide -> R.string.wp_screen_time_wide_title
                else -> R.string.wp_screen_time_small_title
            }
        }
    }

    private fun variantDescRes(kind: WidgetKind, size: WidgetSize): Int {
        val wide = size.spanX >= 4
        return when (kind) {
            WidgetKind.RECENTS -> if (wide) R.string.today_recents_wide_desc else R.string.today_recents_small_desc // TV-3
            WidgetKind.CLOCK -> if (wide) R.string.wp_clock_wide_desc else R.string.wp_clock_small_desc
            WidgetKind.CLOCK_DIGITAL -> R.string.wp_clock_small_desc // CK
            WidgetKind.CLOCK_CITY -> R.string.wp_clock_city_desc
            WidgetKind.CLOCK_WORLD -> R.string.wp_clock_world_desc
            WidgetKind.CALENDAR -> if (wide) R.string.wp_calendar_wide_desc else R.string.wp_calendar_small_desc
            WidgetKind.CALENDAR_MONTH -> R.string.wp_calendar_month_desc
            WidgetKind.WEATHER -> if (wide) R.string.wp_weather_wide_desc else R.string.wp_weather_small_desc
            WidgetKind.PHOTO -> if (wide) R.string.wp_photo_wide_desc else R.string.wp_photo_small_desc
            WidgetKind.BATTERY -> R.string.wp_battery_small_desc
            WidgetKind.SCREEN_TIME -> when { // ST; ST4: 4 × 4
                size.spanY >= 4 -> R.string.wp_screen_time_large_desc
                wide -> R.string.wp_screen_time_wide_desc
                else -> R.string.wp_screen_time_small_desc
            }
        }
    }

    private fun kindNameRes(kind: WidgetKind): Int = widgetKindNameRes(kind)

    /**
     * CK — các trang (kiểu, cỡ) của nhóm [family] theo thứ tự iOS 26. Nhóm Đồng hồ: Đồng hồ số 2 × 2, Đồng hồ kim ("III") 2 × 2, Thành phố, Giờ quốc
     * tế 2 × 2, 4 × 2 (chủ dự án 2026-12-02 15:20: bỏ Đồng hồ số 4 × 2 khỏi bảng chọn; widget đã đặt vẫn hiện). Nhóm khác: mọi cỡ của chính nó.
     */
    private fun familyVariants(family: WidgetKind): List<Pair<WidgetKind, WidgetSize>> = when (family) {
        WidgetKind.CLOCK -> listOf(
            WidgetKind.CLOCK_DIGITAL to WidgetSize(2, 2),
            WidgetKind.CLOCK to WidgetSize(2, 2),
            WidgetKind.CLOCK_CITY to WidgetSize(2, 2),
            WidgetKind.CLOCK_WORLD to WidgetSize(2, 2),
            WidgetKind.CLOCK_WORLD to WidgetSize(4, 2)
        )
        // CM: thứ tự iOS 26: Ngày 2 × 2, Tháng 2 × 2, Tiếp theo 4 × 2.
        WidgetKind.CALENDAR -> listOf(
            WidgetKind.CALENDAR to WidgetSize(2, 2),
            WidgetKind.CALENDAR_MONTH to WidgetSize(2, 2),
            WidgetKind.CALENDAR to WidgetSize(4, 2)
        )
        else -> family.sizes.map { family to it }
    }

    private companion object {
        // P2-9: bảng chọn widget kiểu iOS (chỉnh tay theo video). TV-3 (chủ dự án 2026-11-20): Thời tiết và Ảnh 2×2 cùng hàng; "App gần đây" 4×2 ở
        // hàng dưới (WF Task 1, chủ dự án 2026-11-25: có ở cả bảng của Home, trước chỉ bảng của Today). Cỡ ở trang chi tiết: `WidgetKind.sizes`.
        // BW (chủ dự án 2026-11-25): Pin 2×2 vào chỗ Ảnh (cạnh Thời tiết); Ảnh chuyển 4×2, đặt trên "App gần đây".
        // WC W2 (chủ dự án 2026-12-02): "App gần đây" và "Thời gian sử dụng" về 2×2, cùng một hàng, nằm TRÊN Ảnh 4×2 (packFeatured ghép đôi theo thứ tự).
        val FEATURED = listOf(
            Featured(WidgetKind.CLOCK, WidgetSize(2, 2)),
            Featured(WidgetKind.CALENDAR, WidgetSize(2, 2)),
            Featured(WidgetKind.WEATHER, WidgetSize(2, 2)),
            Featured(WidgetKind.BATTERY, WidgetSize(2, 2)),
            Featured(WidgetKind.RECENTS, WidgetSize(2, 2)),
            Featured(WidgetKind.SCREEN_TIME, WidgetSize(2, 2)), // ST: trang chi tiết có đủ 2 × 2, 4 × 2, 4 × 4
            Featured(WidgetKind.PHOTO, WidgetSize(4, 2))
        )

        /** TA: lưới Today luôn 4 cột (như `HomeActivity.TODAY_COLUMNS`). */
        const val TODAY_COLUMNS = 4

        val GAP: Dp = 6.dp // widget_picker_gap của REF
        val ROW_HEIGHT: Dp = 56.dp
        val ROW_ICON: Dp = 32.dp
        val HEADER_ICON: Dp = 26.dp // PK: đầu trang nhỏ như iOS 26 (trước 32 dp)
        val TOUCH: Dp = 48.dp
        val PAGER_HEIGHT: Dp = 360.dp
        val ADD_HEIGHT: Dp = 52.dp
        const val PREVIEW_SMALL_FRACTION = 0.45f
        const val PREVIEW_WIDE_FRACTION = 0.9f

        /** ST4: khung xem trước cao tối đa chừng này chiều cao còn lại của trang chi tiết (dưới tiêu đề + mô tả). */
        const val PREVIEW_HEIGHT_FILL = 0.92f
        val PREVIEW_APP_MAX_W: Dp = 300.dp
        val PREVIEW_APP_MAX_H: Dp = 220.dp
        const val TILT_DEG = 28f

        // PK — nghiêng tự động của khung xem trước (CHỈNH TAY theo ảnh mẫu iOS 26).
        const val IDLE_TILT_DEG = 15f // chủ dự án 2026-12-02 13:53 (thử 10°, 20°)
        const val IDLE_TILT_MIN_CHANGE = 0.4f
        const val IDLE_TILT_MIN_MS = 4000 // chủ dự án 2026-12-02 14:01: chậm còn một nửa (trước 2000–3000 ms)
        const val IDLE_TILT_MAX_MS = 6000
        const val IDLE_TILT_FLATTEN_MS = 180 // ≤ longPressTimeout (thường 400–500 ms): phẳng trước lúc vào kéo
        val IDLE_TILT_SHADOW: Dp = 14.dp
        const val TILT_SCALE = 0.12f
        const val TILT_FADE = 0.5f
        const val CAMERA_DISTANCE_FACTOR = 12f
        const val ENTER_SCALE = 0.85f
        const val ENTER_MS = 260
        /** PD (chủ dự án 2026-11-25): cao tối đa của cả bảng (gồm tay nắm, lề, thanh điều hướng) theo phần cao màn. */
        const val GALLERY_MAX_FRACTION = 0.85f
        const val DETAIL_MAX_FRACTION = 0.80f


        /** PG2: id tạm của widget mới đang kéo (âm, xa mọi id Room và các hằng âm khác: -1 app con thư mục, ContainerId, DOCK_GAP). */
        const val TEMP_ID_BASE = -(1L shl 40)
        val DecelerateEasing = Easing { DecelerateInterpolator().getInterpolation(it) }
    }
}

/** Tên hiển thị của loại widget tự vẽ (bảng chọn, SS: nhãn dưới widget trong chế độ Sửa ngăn xếp). */
internal fun widgetKindNameRes(kind: WidgetKind): Int = when (kind) {
    WidgetKind.RECENTS -> R.string.today_recents_name // TV-3
    WidgetKind.CLOCK, WidgetKind.CLOCK_DIGITAL, WidgetKind.CLOCK_CITY, WidgetKind.CLOCK_WORLD -> R.string.widget_name_clock // CK: cả nhóm
    WidgetKind.CALENDAR, WidgetKind.CALENDAR_MONTH -> R.string.widget_name_calendar // CM: cả nhóm
    WidgetKind.WEATHER -> R.string.weather_name
    WidgetKind.PHOTO -> R.string.ph_name // G3b
    WidgetKind.BATTERY -> R.string.widget_battery_name // BW
    WidgetKind.SCREEN_TIME -> R.string.widget_screen_time_name // ST
}
