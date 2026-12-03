package gambi.global.os26launcher.ui.home.compose

import gambi.global.os26launcher.core.designsystem.compose.LocalDsFontFamily
import android.graphics.Picture
import android.os.Build
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import gambi.global.os26launcher.R
import gambi.global.os26launcher.core.appwidget.OsAppWidgetHostView
import gambi.global.os26launcher.core.designsystem.DsCorner
import gambi.global.os26launcher.core.designsystem.DsSurface
import gambi.global.os26launcher.core.glass.compose.dsGlass
import gambi.global.os26launcher.domain.model.PlacedAppWidget
import gambi.global.os26launcher.ui.widget.host.HostedWidgetViews

/** JH3c — sổ host view của widget app, do Activity cung cấp (start/stopListening theo vòng đời Activity, `clear()` ở onDestroy). */
val LocalHostedWidgets: ProvidableCompositionLocal<HostedWidgetViews?> = staticCompositionLocalOf { null }

/**
 * JH3c Task 2 — widget của app khác (bản Compose của `IconCellView.bindAppWidget`): cùng thẻ kính với widget tự vẽ (bo `min × 0.12`), nội dung là
 * `AppWidgetHostView` do [HostedWidgetViews] cấp (một view mỗi id, giữ qua các lần trang rời màn hình, plan D6), lùi vào `aw_card_inset`. Provider vắng
 * (gỡ, tắt, id vô hiệu) thì hiện chữ "không dùng được"; hàng không bị xóa (G3c D14).
 */
@Composable
internal fun HomeAppWidgetCell(widget: PlacedAppWidget, stackHover: Boolean = false, gapXPx: Int? = null, gapYPx: Int = 0) {
    // SA: đích gộp ngăn xếp: tấm kính phóng sau thẻ như widget tự vẽ ([StackHoverCard]).
    if (gapXPx == null) { // Today, trang của ngăn xếp: ô đã là khung thẻ
        StackHoverCard(stackHover) { AppWidgetCellContent(widget) }
        return
    }
    // SA R2: trên lưới Home cùng khung với widget tự vẽ và ngăn xếp ([cardFrame]): 2 × 2 / 4 × 2 / 4 × 4 (ST4) là thẻ vuông kiểu iOS, cỡ khác cả vùng ô.
    StackFramed(widget.position.spanX, widget.position.spanY, gapXPx, gapYPx) { StackHoverCard(stackHover) { AppWidgetCellContent(widget) } }
}

@Composable
private fun AppWidgetCellContent(widget: PlacedAppWidget) {
    val hosted = LocalHostedWidgets.current
    val density = LocalDensity.current
    val inset = dimensionResource(R.dimen.aw_card_inset)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val radius = widgetRadius(maxWidth, maxHeight)
        val view = remember(hosted, widget.appWidgetId, widget.provider) { hosted?.obtain(widget) }
        val osView = view as? OsAppWidgetHostView
        var ownBackground by remember(osView) { mutableStateOf(osView?.hasOwnBackground == true) }
        DisposableEffect(osView) {
            val listener: (Boolean) -> Unit = { ownBackground = it }
            osView?.onOwnBackgroundChanged = listener
            onDispose { if (osView?.onOwnBackgroundChanged === listener) osView.onOwnBackgroundChanged = null }
        }
        // Widget trong suốt: nội dung nằm TRONG thẻ kính, kính cắt theo bán kính thật (đổi theo thanh "Bo góc"). Widget tự có nền: không kính, cắt theo
        // bán kính hệ thống mà nền widget dùng.
        val frame = if (ownBackground) {
            Modifier.fillMaxSize().clip(RoundedCornerShape(systemWidgetRadius()))
        } else {
            Modifier.fillMaxSize().dsGlass(DsSurface.CARD, DsCorner.Fixed(radius.value, glass = true))
        }
        Box(frame) {
            if (view == null) {
                BasicText(
                    stringResource(R.string.aw_unavailable),
                    style = TextStyle(fontFamily = LocalDsFontFamily.current, color = Color.White, fontSize = 13.sp, textAlign = TextAlign.Center),
                    modifier = Modifier.align(Alignment.Center).padding(inset)
                )
            } else {
                AndroidView(
                    factory = { ctx -> FrameLayout(ctx) },
                    update = { container ->
                        if (view.parent !== container) {
                            (view.parent as? ViewGroup)?.removeView(view) // một view mỗi id: gỡ khỏi ô cũ (trang dựng lại)
                            container.addView(view, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
                        }
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(inset)
                        .onSizeChanged { hosted?.onSized(widget.appWidgetId, view, it.width, it.height, density.density) }
                )
            }
        }
    }
}

/**
 * Bán kính góc cho widget tự mang nền: lấy bán kính hệ thống mà chính widget dùng cho nền (`system_app_widget_background_radius`, API 31+), không theo
 * bán kính thẻ kính (đổi theo cỡ ô): cắt theo bán kính kính thì góc nền widget bị gọt lệch. Dưới API 31: [FALLBACK_WIDGET_RADIUS_DP] (mặc định AOSP).
 */
@Composable
private fun systemWidgetRadius(): Dp =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        dimensionResource(android.R.dimen.system_app_widget_background_radius)
    } else {
        FALLBACK_WIDGET_RADIUS_DP.dp
    }

private const val FALLBACK_WIDGET_RADIUS_DP = 16

/**
 * Ảnh nổi lúc kéo của widget app (như `DragView` của Launcher3): thẻ kính + hình chụp `AppWidgetHostView` lúc nhấc lên. KHÔNG gắn chính view vào
 * đây: mỗi id chỉ có một view, gắn sang lớp kéo thì ô trên lưới (vẫn trong composition, chỉ ẩn alpha) mất view và không tự gắn lại sau khi thả.
 * Chụp bằng [Picture] (không `drawToBitmap`): widget có hardware bitmap thì canvas phần mềm ném lỗi. Không có view: chữ "không dùng được" như ô.
 */
@Composable
internal fun HomeAppWidgetDragPreview(widget: PlacedAppWidget) {
    val hosted = LocalHostedWidgets.current
    val inset = dimensionResource(R.dimen.aw_card_inset)
    val ownBackground = remember(hosted, widget.appWidgetId) {
        (hosted?.peek(widget.appWidgetId) as? OsAppWidgetHostView)?.hasOwnBackground == true
    }
    val picture = remember(hosted, widget.appWidgetId) {
        hosted?.peek(widget.appWidgetId)?.takeIf { it.width > 0 && it.height > 0 }?.let { v ->
            runCatching { Picture().apply { v.draw(beginRecording(v.width, v.height)); endRecording() } }.getOrNull()
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val radius = widgetRadius(maxWidth, maxHeight)
        val frame = if (ownBackground && picture != null) {
            Modifier.fillMaxSize().clip(RoundedCornerShape(systemWidgetRadius()))
        } else {
            Modifier.fillMaxSize().dsGlass(DsSurface.CARD, DsCorner.Fixed(radius.value, glass = true))
        }
        Box(frame) {
            if (picture != null) {
                Spacer(
                    Modifier
                        .fillMaxSize()
                        .padding(inset)
                        .drawBehind {
                            drawIntoCanvas { c ->
                                val nc = c.nativeCanvas
                                nc.save()
                                nc.scale(size.width / picture.width, size.height / picture.height)
                                nc.drawPicture(picture)
                                nc.restore()
                            }
                        }
                )
            } else {
                BasicText(
                    stringResource(R.string.aw_unavailable),
                    style = TextStyle(fontFamily = LocalDsFontFamily.current, color = Color.White, fontSize = 13.sp, textAlign = TextAlign.Center),
                    modifier = Modifier.align(Alignment.Center).padding(inset)
                )
            }
        }
    }
}
