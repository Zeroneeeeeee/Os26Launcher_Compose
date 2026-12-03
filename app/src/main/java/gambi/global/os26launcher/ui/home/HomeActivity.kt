package gambi.global.os26launcher.ui.home

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Build
import android.app.ActivityManager
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.util.Log
import android.view.ViewTreeObserver
import gambi.global.os26launcher.core.glass.GlassEnvironment
import gambi.global.os26launcher.core.perf.HomePerfLog
import gambi.global.os26launcher.core.perf.PerfSwitches
import gambi.global.os26launcher.core.glass.compose.LocalDsFrostedBackdrop
import gambi.global.os26launcher.core.glass.compose.rememberFrostedBackdrop
import gambi.global.os26launcher.domain.config.GeneralConfigRepository
import gambi.global.os26launcher.domain.model.IconStyle
import gambi.global.os26launcher.domain.model.IconStyleKey
import gambi.global.os26launcher.core.glass.compose.LocalIconGlassCorner
import gambi.global.os26launcher.ui.home.controller.RecreateGuard
import gambi.global.os26launcher.ui.onboarding.OnboardingActivity
import gambi.global.os26launcher.ui.onboarding.OnboardingRuntime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withTimeoutOrNull
import android.provider.Settings
import android.view.MotionEvent
import android.view.View
import android.widget.Toast
import android.net.Uri
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import gambi.global.os26launcher.domain.today.TodayWidget
import gambi.global.os26launcher.ui.home.compose.today.asPlacedStack
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.derivedStateOf
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.drawPlainBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import dagger.hilt.android.AndroidEntryPoint
import gambi.global.os26launcher.R
import gambi.global.os26launcher.core.ui.reassertEdgeToEdge
import gambi.global.os26launcher.data.search.WebSearchLauncher
import gambi.global.os26launcher.domain.config.HomeScreenConfig
import gambi.global.os26launcher.domain.config.HomeScreenConfigRepository
import gambi.global.os26launcher.domain.model.GridPosition
import gambi.global.os26launcher.domain.repository.DefaultLauncherRepository
import gambi.global.os26launcher.domain.repository.NotificationBadgeRepository
import gambi.global.os26launcher.domain.search.SearchMode
import gambi.global.os26launcher.ui.home.compose.HomePagerInfo
import gambi.global.os26launcher.ui.home.compose.LocalHostedWidgets
import gambi.global.os26launcher.ui.widget.host.HostedWidgetViews
import gambi.global.os26launcher.core.appwidget.OsAppWidgetHost
import gambi.global.os26launcher.core.appwidget.AppWidgetAssets
import gambi.global.os26launcher.domain.repository.AppWidgetRepository
import gambi.global.os26launcher.domain.model.WidgetKind
import gambi.global.os26launcher.ui.widget.host.AppWidgetFlowController
import gambi.global.os26launcher.ui.widget.host.AppWidgetFlowState
import gambi.global.os26launcher.ui.weather.WeatherSheetController
import gambi.global.os26launcher.ui.home.compose.HomeWidgetPicker
import gambi.global.os26launcher.ui.widget.WeatherWidgetHub
import gambi.global.os26launcher.data.photo.GalleryPhotos
import gambi.global.os26launcher.ui.widget.PhotoWidgetHub
import gambi.global.os26launcher.ui.widget.ScreenTimeWidgetHub
import kotlinx.coroutines.flow.MutableSharedFlow
import gambi.global.os26launcher.ui.home.compose.HomeDragActions
import gambi.global.os26launcher.ui.home.compose.HomeIcons
import gambi.global.os26launcher.ui.home.compose.HomeIconLoader
import gambi.global.os26launcher.ui.home.compose.HomeScreen
import gambi.global.os26launcher.ui.home.compose.showRemoveWidgetDialog
import gambi.global.os26launcher.ui.home.compose.dismissRemoveDialog
import gambi.global.os26launcher.ui.home.controller.DefaultLauncherPromptController
import gambi.global.os26launcher.ui.home.controller.confirmQuickRemove
import gambi.global.os26launcher.ui.home.controller.confirmMenuUninstall
import gambi.global.os26launcher.ui.home.controller.confirmFolderRemove
import gambi.global.os26launcher.ui.home.compose.HomeOverlayActions
import gambi.global.os26launcher.domain.model.ComponentKey
import gambi.global.os26launcher.domain.model.ScreenRect
import androidx.compose.ui.geometry.Rect
import kotlin.math.roundToInt
import gambi.global.os26launcher.ui.home.compose.NotificationBadges
import gambi.global.os26launcher.ui.home.compose.library.HomeLibrary
import gambi.global.os26launcher.ui.home.compose.library.HomeLibraryState
import gambi.global.os26launcher.ui.home.compose.library.LibraryDragGesture
import gambi.global.os26launcher.ui.home.compose.today.HomeToday
import gambi.global.os26launcher.ui.home.compose.today.HomeTodayState
import gambi.global.os26launcher.ui.home.compose.today.TodayActions
import gambi.global.os26launcher.core.designsystem.compose.dsDialogs
import gambi.global.os26launcher.ui.search.SearchEvent
import gambi.global.os26launcher.ui.search.compose.SearchActions
import gambi.global.os26launcher.ui.search.compose.SearchOverlay
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.graphicsLayer
import gambi.global.os26launcher.domain.usecase.GetHiddenOnlyPackagesUseCase
import gambi.global.os26launcher.ui.home.compose.HomeDragState
import gambi.global.os26launcher.ui.home.compose.today.TodayGridModel
import gambi.global.os26launcher.ui.search.SearchViewModel
import gambi.global.os26launcher.ui.settings.SettingsActivity
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.time.Duration.Companion.milliseconds
import androidx.core.graphics.drawable.toDrawable
import gambi.global.os26launcher.core.permission.PermissionKind
import gambi.global.os26launcher.core.permission.PermissionRequester
import gambi.global.os26launcher.domain.usecase.UpdateAutoPlaceUseCase
import gambi.global.os26launcher.domain.weather.WeatherPlacesRepository
import gambi.global.os26launcher.domain.model.weather.LocationMode
import gambi.global.os26launcher.domain.model.weather.WeatherPlaces
import gambi.global.os26launcher.domain.weather.WeatherRepository

/**
 * JH1 — CHỈ BẢN DEBUG. Home Compose chạy song song Home View (JH1 D1): cùng `HomeViewModel` thật, cùng ảnh nền, trang, dock. Không phải
 * launcher, không đổi gì của Home View. JH2: edit mode, kéo-thả. JH3a: huy hiệu thông báo, hỏi launcher mặc định / áp ảnh nền, Back và phím
 * Home theo thứ tự của Home View, lớp tìm kiếm (JS2: `SearchOverlay` Compose, trên cùng; trước đây `SearchOverlayView` thêm bằng `addContentView`, JH3a D1).
 *
 * Là `AppCompatActivity` (JH3a) vì `DefaultLauncherPromptController` cần nó.
 *
 * Mở: `adb shell am start -n gambi.global.os26launcher/gambi.global.os26launcher.debug.ComposeHomeActivity`.
 */
@AndroidEntryPoint
class HomeActivity : AppCompatActivity() {

    private val viewModel: HomeViewModel by viewModels()
    private val searchViewModel: SearchViewModel by viewModels()

    @Inject
    lateinit var homeScreenConfig: HomeScreenConfigRepository

    @Inject
    lateinit var notificationBadges: NotificationBadgeRepository

    @Inject
    lateinit var defaultLauncherRepository: DefaultLauncherRepository

    @Inject
    lateinit var appWidgetHost: OsAppWidgetHost

    @Inject
    lateinit var generalConfig: GeneralConfigRepository // PB Task 4: ẩn thanh điều hướng

    private lateinit var recreateGuard: RecreateGuard // JH4 D4: dựng lại khi kiểu icon / giao diện đổi ở Cài đặt
    private var navBarHidden by mutableStateOf(false) // PB Task 4: Compose State để HomeScreen tự dịch dock khi đổi (không chỉ đọc lúc chạm xuống)

    @Inject
    lateinit var appWidgetFlowState: AppWidgetFlowState

    @Inject
    lateinit var appWidgetRepository: AppWidgetRepository

    @Inject
    lateinit var clockCities: gambi.global.os26launcher.domain.clock.ClockCitiesRepository // CK

    @Inject
    lateinit var appWidgetAssets: AppWidgetAssets

    @Inject
    lateinit var getHiddenOnlyPackages: GetHiddenOnlyPackagesUseCase // P3-7

    @Inject
    lateinit var weatherPlaces: WeatherPlacesRepository // PM: widget thời tiết có cần quyền vị trí không

    @Inject
    lateinit var updateAutoPlace: UpdateAutoPlaceUseCase // PM: cấp quyền xong thì tự cập nhật vị trí

    @Inject
    lateinit var weatherRepository: WeatherRepository // WR: nút làm mới trên widget thời tiết
    private val onWeatherRefresh: (Long) -> Unit = { onWeatherRefreshTapped(it) } // WR: một tham chiếu cố định để gỡ đúng ở onDestroy

    // PM (2026-11-26): xin quyền theo luật chung (hộp hệ thống, hoặc hộp "Cấp quyền" khi bị chặn). Dựng lúc dựng Activity (trước STARTED).
    // B21: mở hộp quyền / trang ứng dụng là rời Home; lần resume ngay sau đó không hỏi "Đặt làm màn hình chính".
    private val locationPermission = PermissionRequester(this, PermissionKind.LOCATION) { defaultPrompt.skipNextResume() }
    private val contactsPermission = PermissionRequester(this, PermissionKind.CONTACTS) { defaultPrompt.skipNextResume() }
    private val photosPermission = PermissionRequester(this, PermissionKind.PHOTOS) { defaultPrompt.skipNextResume() } // widget Ảnh
    private val usagePermission = PermissionRequester(this, PermissionKind.USAGE_ACCESS) { defaultPrompt.skipNextResume() } // ST: widget Screen Time
    private val calendarPermission = PermissionRequester(this, PermissionKind.CALENDAR) { defaultPrompt.skipNextResume() } // CM: widget Lịch 4 × 2

    private lateinit var hostedWidgets: HostedWidgetViews
    private lateinit var appWidgetFlow: AppWidgetFlowController
    private lateinit var widgetPicker: HomeWidgetPicker // JS3: bảng chọn widget Compose
    private lateinit var clockCityPicker: gambi.global.os26launcher.ui.home.compose.ClockCityPicker // CK: chạm widget Thành phố / Giờ quốc tế
    private lateinit var weatherSheet: WeatherSheetController
    private val pageScrollRequests = MutableSharedFlow<Long>(extraBufferCapacity = 1)
    private lateinit var library: HomeLibraryState // JS4: App Library Compose
    private val libraryProgress = mutableFloatStateOf(0f)
    private lateinit var today: HomeTodayState // TV: màn widget bên trái trang 1
    private lateinit var libraryDrag: LibraryDragGesture // LD Task 3: nhấn giữ / kéo app trong Library

    /** LD Task 4: trạng thái kéo-thả của HomeScreen (HomeScreen báo lên khi dựng). */
    private var homeDrag by mutableStateOf<HomeDragState?>(null)

    /** LI: "Bo góc" của icon kiểu Kính để vẽ kính thật sau icon (LocalIconGlassCorner); null = kiểu khác / gói icon. Đặt ở setupRecreateGuard. */
    private var iconGlassCorner by mutableStateOf<Int?>(null)
    private val todayModel = TodayGridModel() // TV-3: thứ tự, kéo đổi chỗ, thêm/xóa của lưới Today

    // SS Task 6: trạng thái ngăn xếp (State của Compose, gán trong setContent) và hoạt ảnh menu / chế độ Sửa của ngăn xếp Today (vẽ trên Today).
    private var stackStatesRef: androidx.compose.runtime.State<Map<Long, gambi.global.os26launcher.domain.model.StackState>>? = null
    private val todayStackMenuProgress = androidx.compose.animation.core.Animatable(0f)
    private val todayStackEditorProgress = androidx.compose.animation.core.Animatable(0f)
    private val todayEditorStackId = androidx.compose.runtime.mutableStateOf<Long?>(null)

    /** Sửa lỗi: chế độ Sửa ngăn xếp của Today đang mở, dạng State (đọc được trong graphicsLayer); gán trong [TodayStackOverlays]. */
    private val todayEditorOpen = androidx.compose.runtime.mutableStateOf(false)

    /** SS R3: menu / chế độ Sửa ngăn xếp của Today đang hiện hoặc đang thu (đổi giá trị chỉ khi qua 0: không dựng lại gốc mỗi khung). */
    private val todayStackOverlayOn = androidx.compose.runtime.derivedStateOf {
        todayStackEditorProgress.value > 0f || todayStackMenuProgress.value > 0f
    }

    /** SS Task 7: Xoay vòng thông minh (ghi widget đang hiện qua ViewModel, không tính là tự vuốt). */
    private val stackRotator by lazy {
        StackSmartRotator(
            this,
            states = { viewModel.stackStates.value },
            apply = { stackId, childId -> viewModel.onStackPageChanged(stackId, childId, manual = false) }
        )
    }
    // JH1 D7: dùng chung cho Home, Today và bảng chọn widget. HW: tra cache RAM đồng bộ (khung đầu có ngay icon đã nạp), gộp lần nạp trùng.
    private val icons by lazy {
        HomeIcons(
            object : HomeIconLoader {
                override suspend fun load(key: ComponentKey, sizePx: Int) = viewModel.loadIcon(key, sizePx)
                override fun peek(key: ComponentKey, sizePx: Int) = viewModel.peekIcon(key, sizePx)
            },
            lifecycleScope
        )
    }

    @Inject
    lateinit var homeWarmup: HomeWarmup // HW: nhớ icon màn đầu để Cài đặt nạp sẵn

    // HH: màn "Xin chào" đang phủ (mở bằng HomeEntry: "Trải nghiệm" / "Khám phá ›"); Home đã hiện đủ lần nào chưa (HomeScreen.onHomeShown).
    private val helloVisible = mutableStateOf(false)
    private val homeShown = mutableStateOf(false)
    // HH: màn chào đang phủ KÍN (chưa bắt đầu mờ đi): lớp Home alpha 0, RenderThread bỏ qua không vẽ, dành cho nét viết của màn chào.
    private val helloCovering = mutableStateOf(false)
    // HH: Home dựng mới kèm màn chào: khung đầu CHỈ vẽ màn chào (nhẹ), để hệ thống chuyển từ Cài đặt sang ngay; Home (lưới, Today, Thư viện)
    // dựng từ khung sau, dưới màn chào. Mở lại Home đã có sẵn (onNewIntent) thì không cần.
    private val homeComposeAllowed = mutableStateOf(true)
    private val pagerInfo = HomePagerInfo()

    private var rootWidth = 0
    private var rootHeight = 0
    private var sizeReported = false
    private lateinit var defaultPrompt: DefaultLauncherPromptController
    private val searchProgress = mutableFloatStateOf(0f) // JS2: tiến độ mở lớp tìm kiếm (nhoè Home phía sau)
    private val searchActions by lazy {
        SearchActions(
            onQueryChanged = searchViewModel::onQueryChanged,
            onDismiss = searchViewModel::close,
            onCapacityChanged = searchViewModel::updateCapacity,
            onTapped = searchViewModel::onResultTapped,
            onContactCall = searchViewModel::onContactCall,
            onContactMessage = searchViewModel::onContactMessage,
            onPromptDismiss = searchViewModel::dismissContactsPrompt,
            onHeaderToggle = { searchViewModel.toggleRecentCollapsed() },
            canCallAndMessage = searchViewModel.canCallAndMessage,
            loadIcon = searchViewModel::loadIcon
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(R.style.Theme_Os26Launcher)
        super.onCreate(savedInstanceState)
        // Kiểu "dark" = icon thanh hệ thống TRẮNG bất kể sáng/tối (Home luôn trên ảnh nền, như iOS); mặc định `auto` cho icon tối ở chế độ sáng.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        defaultPrompt = DefaultLauncherPromptController(
            this, defaultLauncherRepository,
            isOnboardingDone = viewModel::isOnboardingDone,
            onDefaultChanged = viewModel::refreshDefaultLauncher
        )
        hostedWidgets = HostedWidgetViews(this, appWidgetHost)
        weatherSheet = WeatherSheetController(this) // G3e: dựng ở onCreate (xin quyền vị trí đăng ký trước STARTED)
        WeatherWidgetHub.onRefreshTapped = onWeatherRefresh // WR R3
        // G3c Task 6: dựng ở onCreate (ActivityResultLauncher trước STARTED); ghi hàng do ViewModel lo.
        appWidgetFlow = AppWidgetFlowController(
            this, appWidgetHost, appWidgetFlowState, appWidgetRepository,
            onCommit = { request, id ->
                val toStack = request.toStackId
                if (toStack != null) {
                    viewModel.onAddAppWidgetToStack(request.provider, id, toStack) // SA Q6: "+" của Sửa ngăn xếp
                } else if (request.toToday) {
                    viewModel.onAddTodayAppWidget(request.provider, id, wide = request.spanX >= 4) // TA: viên "+" của Today
                } else {
                    viewModel.onAddAppWidget(request.provider, id, request.spanX, request.spanY, request.preferredPageIndex)
                }
            },
            onMessage = { Toast.makeText(this, it, Toast.LENGTH_SHORT).show() }
        )
        // JS3 + P2-9: bảng chọn widget Compose kiểu iOS (thay WidgetPickerController View, JH3d D1); kéo thẻ ra lưới chưa hỗ trợ (JH4 D5).
        clockCityPicker = gambi.global.os26launcher.ui.home.compose.ClockCityPicker(this, clockCities) // CK
        widgetPicker = HomeWidgetPicker(
            this, viewModel, pagerInfo, appWidgetRepository, appWidgetAssets, icons, appWidgetFlow::start,
            hiddenOnlyPackages = { getHiddenOnlyPackages() }, // P3-7: widget của app ẩn không lộ trong bảng chọn
            onPhotoWidgetAdded = { askPhotosForNewWidget(afterLanding = false) } // WC W3
        )
        library = HomeLibraryState(
            this, viewModel,
            homeState = { viewModel.uiState.value },
            isDragging = { viewModel.uiState.value.draggingItemId != null },
            isSearchOpen = { searchViewModel.uiState.value.isOpen },
            isPagerSettledOnLastPage = { pagerInfo.settledOnLastPage },
            onHomeProgress = { libraryProgress.floatValue = it },
            onSearchClick = { if (!searchViewModel.uiState.value.isOpen) searchViewModel.open(SearchMode.LIBRARY, showAll = true) },
            isTodayActive = { today.isActive },
            pillClaims = pagerInfo::pillClaims
        )
        today = HomeTodayState(
            this, viewModel,
            homeState = { viewModel.uiState.value },
            isSearchOpen = { searchViewModel.uiState.value.isOpen },
            isPagerSettledOnFirstPage = { pagerInfo.settledOnFirstPage },
            isLibraryActive = { library.isActive },
            pillClaims = pagerInfo::pillClaims // chạm trên pill dạng chấm không mở Today (như Library)
        )
        libraryDrag = createLibraryDrag() // LD Task 3
        // HW: ảnh nền đã giải mã sẵn (Cài đặt làm nóng / Home trước) gắn ngay để khung đầu có ảnh nền, không nền tối. Chia đôi màn: cỡ gốc khác
        // cỡ cửa sổ toàn màn, để onRootSize nạp như cũ.
        if (!isInMultiWindowMode) HomeWarmup.windowSize(this).let { (w, h) -> viewModel.primeBackdrop(w, h) }
        // HH: dựng lại (xoay, đổi giao diện) thì không chào lại.
        if (savedInstanceState == null && intent?.getBooleanExtra(HomeEntry.EXTRA_HELLO, false) == true) {
            showHello()
            homeComposeAllowed.value = false
        }
        setContent {
            // UF U1 (chủ dự án 2026-12-03): mọi chữ phía launcher (Home, Today, Thư viện, Spotlight, bảng chọn, sheet, hộp thoại) dùng SF Pro Display
            // như nhãn app; màn Cài đặt / Onboarding không cung cấp nên giữ Be Vietnam Pro.
            androidx.compose.runtime.CompositionLocalProvider(
                gambi.global.os26launcher.core.designsystem.compose.LocalDsFontFamily provides
                    gambi.global.os26launcher.core.designsystem.compose.DsTextStyles.SfProDisplayFamily
            ) {
                val state by viewModel.uiState.collectAsStateWithLifecycle()
                // SS Task 4: giữ dạng State (không `by`): ô ngăn xếp tự đọc `.value`, vuốt không dựng lại cả Home.
                val stackStates = viewModel.stackStates.collectAsStateWithLifecycle()
                stackStatesRef = stackStates // SS Task 6: Today đọc qua todayActions
                val search by searchViewModel.uiState.collectAsStateWithLifecycle()
                val toggles by homeScreenConfig.config.collectAsStateWithLifecycle(initialValue = HomeScreenConfig())
                // BG (như NotificationBadgesController): cài đặt huy hiệu + số đếm.
                val todayApps by viewModel.todayApps.collectAsStateWithLifecycle() // TV-2
                // P3-7: widget trên Home của app đã ẩn: ẩn tạm (giữ chỗ, giữ cấu hình), bỏ ẩn là hiện lại.
                val hiddenWidgetPackages by remember { getHiddenOnlyPackages.observe() }.collectAsStateWithLifecycle(initialValue = emptySet())
                val badges by remember {
                    combine(homeScreenConfig.config, notificationBadges.counts) { c, counts ->
                        NotificationBadges.State(c.badgesEnabled, c.badgeStyle, counts, c.badgeDisabledApps)
                    }
                }.collectAsStateWithLifecycle(initialValue = NotificationBadges.State())

                // JH3a D4 — Back theo thứ tự HomeBackController (LIFO): đăng ký sau thì được hỏi trước. Gốc: ở màn Home thì Back không làm gì (nuốt sự kiện).
                BackHandler(enabled = true) { /* no-op: tắt Back ở màn Home */ }
                BackHandler(enabled = state.libraryOpen) { library.closeIfOpen() }
                BackHandler(enabled = state.libraryOpen && library.editing) { library.exitEditing() } // LD Task 2: Back thoát chế độ sửa trước khi đóng Library
                BackHandler(enabled = state.todayOpen) { today.closeIfOpen() } // TV: cùng lớp "nền" với Library (không mở chồng nhau)
                BackHandler(enabled = state.todayEditMode) { viewModel.exitTodayEditMode() } // TV-3: Back thoát chế độ sửa của Today trước khi đóng Today
                BackHandler(enabled = state.openCategoryGroup != null) { viewModel.closeCategoryGroup() }
                BackHandler(enabled = state.editMode) { viewModel.exitEditMode() }
                BackHandler(enabled = state.openFolderId != null) { viewModel.closeFolder() }
                BackHandler(enabled = state.iconMenu != null) { viewModel.closeIconMenu() }
                BackHandler(enabled = state.stackMenu != null) { viewModel.closeStackMenu() } // SS Task 4
                BackHandler(enabled = state.stackEditor != null) { viewModel.closeStackEditor() } // SS Task 5
                BackHandler(enabled = search.isOpen) { searchViewModel.close() }

                // UF U2 (chủ dự án 2026-12-03): chế độ sửa của Today cũng ẩn thanh trạng thái (viên "+" / "Xong" nằm ở vùng đó, như Home).
                val hideStatusBar = state.editMode || state.todayEditMode
                LaunchedEffect(hideStatusBar) { setStatusBarHidden(hideStatusBar) }
                LaunchedEffect(state) { library.render(state) }
                LaunchedEffect(state) { today.render(state) }
                LaunchedEffect(state.editMode, state.todayEditMode, state.stackEditor != null) {
                    // SS Task 5: thoát chế độ Sửa ngăn xếp cũng đóng bảng chọn mở từ "+" của nó.
                    widgetPicker.onEditMode(state.editMode || state.todayEditMode || state.stackEditor != null) // G2c Task 9: thoát edit mode thì đóng bảng chọn (TV-3: cả chế độ sửa của Today)
                }
                LaunchedEffect(state.backdrop) {
                    GlassEnvironment.from(this@HomeActivity).notifyBackdropChanged() // AN H1: kính View (Thư viện, bảng chọn) vẽ lại theo ảnh nền mới
                }
                SideEffect { todaySwipeSearch = toggles.swipeDownSearch } // UF U2
                LaunchedEffect(toggles.todayEnabled) { // TV (Q6): tắt thì đóng màn đang mở (render đọc `enabled`)
                    today.enabled = toggles.todayEnabled
                    if (!toggles.todayEnabled) today.closeIfOpen()
                }
                LaunchedEffect(toggles.libraryEnabled) {
                    library.enabled = toggles.libraryEnabled
                    if (!toggles.libraryEnabled) library.closeIfOpen() // LO D2
                }

                // PG3: lớp nền mờ tĩnh của ảnh nền (HomeScreen ghi lớp, ảnh kéo ở tầng Activity cũng đọc).
                val frosted = rememberFrostedBackdrop(state.backdrop)
                // 2026-11-23: lớp Home + Today + Thư viện CHƯA nhoè, ghi khi lớp tìm kiếm đang hiện; ô nhập tìm kiếm là kính thật lấy mẫu lớp này.
                val searchBackdrop = rememberLayerBackdrop()
                val searchLayerOn by remember { derivedStateOf { searchProgress.floatValue > 0f } }
                // WF Task 1: nguồn của widget "App gần đây" trên lưới Home (cùng dữ liệu với thẻ của Today). WC W4: thẻ luôn không nhãn, không còn theo
                // state.showLabels.
                val homeRecents = remember(todayApps) {
                    gambi.global.os26launcher.ui.home.compose.HomeRecents(todayApps, icons, viewModel::onAppClicked)
                }
                if (!homeComposeAllowed.value) {
                    // HH: khung 1 chỉ có màn chào; khung 2 đồng bộ lệnh chạy nét viết (AVD) sang RenderThread; từ khung 3 mới dựng Home.
                    LaunchedEffect(Unit) {
                        withFrameNanos { }
                        withFrameNanos { }
                        homeComposeAllowed.value = true
                    }
                }
                if (homeComposeAllowed.value) Box(Modifier.fillMaxSize()) {
                // JS2: lớp tìm kiếm mở thì Home + Library phía sau nhoè (API 31+), như ảnh chụp mờ của SearchOverlayView.
                Box(
                    Modifier.fillMaxSize().graphicsLayer {
                        alpha = if (helloCovering.value) 0f else 1f // HH
                        val sp = searchProgress.floatValue
                        renderEffect = if (sp > 0f && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            val r = SEARCH_BLUR_DP * density * sp
                            BlurEffect(r, r)
                        } else {
                            null
                        }
                        // Đứng TRONG renderEffect: lớp ghi bản chưa nhoè, kính ô nhập tự làm mờ theo thông số kính.
                        // PD: thẻ xác nhận (RemoveAppOverlay, trên cùng) cũng lấy mẫu lớp này (Home / Today / Thư viện chưa nhoè).
                    }.then(
                        if (searchLayerOn || search.isOpen || gambi.global.os26launcher.ui.home.compose.isRemoveDialogShown) {
                            Modifier.layerBackdrop(searchBackdrop)
                        } else {
                            Modifier
                        }
                    )
                ) {
                    CompositionLocalProvider(
                        LocalHostedWidgets provides hostedWidgets,
                        gambi.global.os26launcher.ui.home.compose.LocalHomeRecents provides homeRecents,
                        LocalIconGlassCorner provides iconGlassCorner // LI: kính thật sau icon kiểu Kính (lưới, dock)
                    ) {
                    HomeScreen(
                        state = state,
                        frosted = frosted,
                        icons = icons,
                        showSearch = toggles.searchPill,
                        showDots = toggles.pageDots,
                        actions = dragActions,
                        onAppClick = viewModel::onAppClicked,
                        onSearchClick = {
                            // M8c D3: edit mode / kéo-thả không mở.
                            val s = viewModel.uiState.value
                            if (!search.isOpen && !s.editMode && s.draggingItemId == null) searchViewModel.open(SearchMode.SPOTLIGHT)
                        },
                        onRemoveApp = { viewModel.confirmQuickRemove(this@HomeActivity, it) },
                        onRemoveWidget = ::confirmRemoveWidget,
                        // P2-9e: mục "Hình nền" của menu "Sửa" mở màn hình nền trong Cài đặt.
                        onWallpapers = {
                            startActivity(
                                Intent(this@HomeActivity, SettingsActivity::class.java)
                                    .putExtra(SettingsActivity.EXTRA_SCREEN, gambi.global.os26launcher.ui.settings.SettingsScreenId.WALLPAPER.name)
                            )
                        },
                        badges = badges,
                        searchSwipeEnabled = toggles.swipeDownSearch && !search.isOpen && !state.todayOpen,
                        onSearchSwipe = { searchViewModel.open() },
                        overlays = overlays,
                        libraryProgress = { libraryProgress.floatValue },
                        todayProgress = { today.swipeProgress.floatValue },
                        pagerInfo = pagerInfo,
                        onAddWidget = { widgetPicker.show() },
                        onWidgetClick = ::onWidgetClick,
                        hiddenWidgetPackages = hiddenWidgetPackages,
                        pageScrollRequests = pageScrollRequests,
                        isNavBarHidden = { navBarHidden },
                        onDragState = { homeDrag = it }, // LD Task 4
                        onFirstScreenIcons = homeWarmup::rememberFirstScreenIcons, // HW
                        onHomeShown = { homeShown.value = true }, // HH
                        prebuildAllAtStart = helloVisible.value, // HH: dựng hết trang khi màn chào còn che
                        stackState = { stackStates.value[it] }, // SS Task 4
                        onStackPageChanged = viewModel::onStackPageChanged,
                        onStackArrive = { stackRotator.rotate(listOf(it)) }, // SS Task 7
                        modifier = Modifier.onSizeChanged { onRootSize(it.width, it.height) }
                    )
                    // TV Task 3: màn Today phía trên Home (trong LocalHostedWidgets để widget app vẽ được), trượt vào từ trái.
                    // SS R3: lớp Today ghi thành [todayLayer] khi menu / chế độ Sửa ngăn xếp của Today mở (kính của khung lấy mẫu, ảnh chụp mờ dưới
                    // API 31); từ API 31 làm mờ cả trang Today theo tiến độ chế độ Sửa (đọc trong graphicsLayer: không dựng lại mỗi khung).
                    val todayLayer = com.kyant.backdrop.backdrops.rememberLayerBackdrop()
                    val todayStackLayerOn = todayStackOverlayOn.value ||
                        (state.stackMenu ?: state.stackEditor)?.stackId?.let(TodayWidget::isTodayId) == true
                    HomeToday(
                        state = today,
                        model = todayModel,
                        apps = todayApps,
                        editing = state.todayEditMode,
                        backdrop = state.backdrop,
                        // MP (2026-11-25): luôn truyền cỡ ô (Today giữ sẵn trong composition, như ZeroPage của Launcher3); KHÔNG đọc
                        // today.swipeProgress ở đây — đọc ở scope gốc này làm cả HomeScreen recompose mỗi khung khi vuốt Today.
                        cells = todayCells(state),
                        icons = icons,
                        actions = todayActions,
                        modifier = if (!todayStackLayerOn) Modifier else Modifier
                            .graphicsLayer {
                                val r = TODAY_STACK_BLUR_DP * density * todayStackEditorProgress.value
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && r > 0f) {
                                    renderEffect = androidx.compose.ui.graphics.BlurEffect(r, r, androidx.compose.ui.graphics.TileMode.Clamp)
                                    clip = true
                                } else {
                                    renderEffect = null
                                }
                            }
                            .layerBackdrop(todayLayer)
                    )
                    TodayStackOverlays(state, todayCells(state)?.iconSize ?: 0, todayLayer, todayStackLayerOn) // SS Task 6
                    }
                    // JS4: App Library Compose phía trên Home (trước đây là View thêm bằng addContentView, JH3c).
                    HomeLibrary(library, icons, state.backdrop)
                    // LD Task 4: ảnh nổi kéo-thả trên cả Library (kéo app từ Library ra Home), toạ độ gốc = cửa sổ như HomeScreen.
                    homeDrag?.let {
                        // PG3: ô thư mục đang kéo vẫn có kính mờ tĩnh. LocalHostedWidgets: ảnh nổi của widget app chụp host view của nó.
                        CompositionLocalProvider(
                            LocalDsFrostedBackdrop provides if (PerfSwitches.noFrosted) null else frosted.backdropOrNull,
                            LocalHostedWidgets provides hostedWidgets,
                            gambi.global.os26launcher.ui.home.compose.LocalHomeRecents provides homeRecents, // WF: ảnh kéo của "App gần đây"
                            LocalIconGlassCorner provides iconGlassCorner // LI: icon kiểu Kính đang kéo giữ kính thật
                        ) {
                            gambi.global.os26launcher.ui.home.compose.HomeDragLayer(it, it.cells, icons)
                        }
                    }
                }
                    SearchOverlay(search, searchActions, state.backdrop, onProgress = { searchProgress.floatValue = it }, backdrop = searchBackdrop)
                    // PG2: bảng chọn widget là lớp phủ trong cửa sổ Home (không còn Dialog), trên Home / Today / Thư viện, để thẻ kéo được ra lưới.
                    widgetPicker.Render()
                    clockCityPicker.Render() // CK: bảng chọn thành phố của widget Đồng hồ
                    // PD (2026-11-25): thẻ xác nhận xóa (lưới chính, dock, thư mục, Thư viện, Today) là lớp TRÊN CÙNG: anh em phía dưới không nhận chạm
                    // (hit test dừng ở anh em trên cùng bị chạm), không còn nằm dưới `homeGestures` của HomeScreen.
                    gambi.global.os26launcher.ui.home.compose.RemoveAppOverlay(searchBackdrop)
                }
                dsDialogs.Render() // JS1: hộp thoại Compose (gợi ý launcher mặc định...)
                // HH: màn "Xin chào" trên cùng (cả trên hộp thoại), phủ Home đang dựng / nạp icon; Home hiện đủ thì mờ đi rồi tự gỡ.
                if (helloVisible.value) {
                    gambi.global.os26launcher.ui.home.compose.HomeHello(
                        backdrop = state.backdrop, // nền = ảnh nền Home làm mờ
                        homeReady = { homeShown.value },
                        onUncover = { helloCovering.value = false },
                        onFinished = {
                            helloCovering.value = false
                            helloVisible.value = false
                        }
                    )
                }
            }
        }
        reassertEdgeToEdge(window)
        if (savedInstanceState == null) startOnboardingIfNeeded() // OB (JH4 D4): không mở lại khi recreate()
        setupRecreateGuard()
        // PB Task 4: thu không gắn STARTED: đổi ở Cài đặt thì quay về Home đã đúng ngay khung đầu.
        lifecycleScope.launch {
            generalConfig.config.map { it.navBarHidden }.distinctUntilChanged().collect {
                navBarHidden = it
                applyNavBar()
            }
        }
        applyBarStyling()
        lifecycle.addObserver(LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) searchViewModel.refreshContacts()
            if (event == Lifecycle.Event.ON_STOP) searchViewModel.onHostStopped() // C6
        })
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.events.collect(::handleEvent) }
                launch { viewModel.categoryGroups.collect(library::onContent) }
                launch { viewModel.todayWidgets.collect(todayModel::setWidgets) } // TV-3
                launch { searchViewModel.events.collect(::handleSearchEvent) }
            }
        }
    }


    /** JH3b: menu nhấn giữ và bảng thư mục. Gỡ cài đặt (menu) và "−" trong thư mục hỏi trước như Home View (RemoveAppConfirm). */
    private val overlays by lazy {
        HomeOverlayActions(
            onIconMenuAction = { if (it == IconMenuAction.Uninstall) viewModel.confirmMenuUninstall(this) else viewModel.onIconMenuAction(it) },
            onIconMenuShortcut = viewModel::onIconMenuShortcut,
            closeIconMenu = viewModel::closeIconMenu,
            openFolder = viewModel::openFolder,
            closeFolder = viewModel::closeFolder,
            onRenameFolder = viewModel::renameFolder,
            onRemoveFolderApp = { viewModel.confirmFolderRemove(this, it) },
            onStackMenuAction = ::onStackMenuAction, // SS Task 4
            closeStackMenu = viewModel::closeStackMenu,
            // SS Task 5: chế độ Sửa ngăn xếp. "+" mở thẳng bảng chọn widget ở cỡ của ngăn xếp; "−" hỏi như xóa widget.
            onStackEditorAdd = { stack ->
                widgetPicker.show(forStack = HomeWidgetPicker.StackPickTarget(stack.itemId, stack.position.spanX, stack.position.spanY))
            },
            closeStackEditor = viewModel::closeStackEditor,
            onStackEditorRemoveChild = { id -> showRemoveWidgetDialog(this) { viewModel.removeStackChild(id) } },
            onReorderStack = viewModel::reorderStack,
            onStackSmartRotate = viewModel::setStackSmartRotate,
            stackEditorHoldEnter = { widgetPicker.isOpen } // vòng sửa 3
        )
    }

    /** SS Task 4: mục của menu nhấn giữ ngăn xếp. Mọi mục đóng menu trước. */
    private fun onStackMenuAction(action: StackMenuAction) {
        val menu = viewModel.uiState.value.stackMenu ?: return
        when (action) {
            StackMenuAction.EditStack -> viewModel.openStackEditor() // SS Task 5: lớp phủ "Sửa ngăn xếp"
            StackMenuAction.EditHome -> {
                viewModel.closeStackMenu()
                // SS Task 6: ngăn xếp Today → chế độ sửa của Today.
                if (TodayWidget.isTodayId(menu.stackId)) viewModel.enterTodayEditMode() else viewModel.enterEditMode()
            }
            StackMenuAction.Remove -> {
                viewModel.closeStackMenu()
                if (TodayWidget.isTodayId(menu.stackId)) todayActions.onRemove(menu.stackId) else confirmRemoveWidget(menu.stackId)
            }
        }
    }

    /** JH2 D4: việc ghi của kéo-thả đi thẳng vào HomeViewModel (cập nhật lạc quan đã nằm trong VM). */
    private val dragActions = object : HomeDragActions {
        override fun enterEditMode() = viewModel.enterEditMode()
        override fun exitEditMode() = viewModel.exitEditMode()
        override fun onDragStarted(itemId: Long) = viewModel.onDragStarted(itemId)
        override fun onDragCancelled() = viewModel.onDragCancelled()
        override fun onLibraryAppDropped(app: gambi.global.os26launcher.domain.model.AppItem, targetContainer: Long, targetPageId: Long?, cell: GridPosition) =
            viewModel.onLibraryAppDropped(app, targetContainer, targetPageId, cell) // LD Task 4
        override fun onItemDropped(itemId: Long, targetContainer: Long, targetPageId: Long?, cell: GridPosition) =
            viewModel.onItemDropped(itemId, targetContainer, targetPageId, cell)

        override fun onFolderIntent(draggedId: Long, targetId: Long) = viewModel.onFolderIntent(draggedId, targetId)
        override fun onAddToFolder(itemId: Long, folderId: Long) = viewModel.onAddToFolder(itemId, folderId)
        override fun onDragEdgeBeyondLastPage(): Boolean = viewModel.onDragEdgeBeyondLastPage()
        override fun onGhostPageLeft() = viewModel.onGhostPageLeft()
        override fun onIconLongPressed(itemId: Long, container: Long, key: ComponentKey, anchor: Rect) = viewModel.onIconLongPressed(
            itemId, container, key,
            ScreenRect(anchor.left.roundToInt(), anchor.top.roundToInt(), anchor.right.roundToInt(), anchor.bottom.roundToInt()),
            resources.getDimensionPixelSize(R.dimen.shortcut_menu_icon_size)
        )

        override fun onMenuEditHome() = viewModel.onIconMenuAction(IconMenuAction.EditHome)
        override fun closeFolder() = viewModel.closeFolder()
        override fun onReorderFolder(folderId: Long, orderedChildIds: List<Long>) = viewModel.reorderFolder(folderId, orderedChildIds)
        override fun onNewWidgetDropped(kindId: String, spanX: Int, spanY: Int, tempItemId: Long, targetPageId: Long, cell: GridPosition) {
            viewModel.onNewWidgetDropped(kindId, spanX, spanY, tempItemId, targetPageId, cell) // PG2
            if (kindId == WidgetKind.PHOTO.id) askPhotosForNewWidget(afterLanding = true) // WC W3
        }
        override fun onStackIntent(draggedId: Long, targetId: Long) = viewModel.onStackIntent(draggedId, targetId) // SS
        override fun onNewWidgetIntoStack(kindId: String, targetId: Long) {
            viewModel.onNewWidgetIntoStack(kindId, targetId) // SS
            if (kindId == WidgetKind.PHOTO.id) askPhotosForNewWidget(afterLanding = true) // WC W3
        }
        override fun onStackLongPressed(stackId: Long, anchor: Rect) = viewModel.onStackLongPressed(
            stackId, ScreenRect(anchor.left.roundToInt(), anchor.top.roundToInt(), anchor.right.roundToInt(), anchor.bottom.roundToInt())
        ) // SS Task 4
        override fun onStackEditTapped(stackId: Long, anchor: Rect) = viewModel.openStackEditorAt(
            stackId, ScreenRect(anchor.left.roundToInt(), anchor.top.roundToInt(), anchor.right.roundToInt(), anchor.bottom.roundToInt())
        ) // SA Q10
    }

    /** Như `HomeActivity.handleEvent`. */
    private fun handleEvent(event: HomeEvent) {
        val message = when (event) {
            is HomeEvent.AppLaunchFailed -> getString(R.string.app_launch_failed, event.label)
            HomeEvent.MenuActionFailed -> getString(R.string.menu_action_failed)
            HomeEvent.AppWidgetAddFailed -> getString(R.string.aw_add_failed)
            is HomeEvent.WidgetAdded -> {
                pageScrollRequests.tryEmit(event.pageId) // JH3d D3
                return
            }
        }
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }

    /** Như `SearchOverlayController.handleEvent`. */
    private fun handleSearchEvent(event: SearchEvent) {
        when (event) {
            is SearchEvent.LaunchFailed -> Toast.makeText(this, getString(R.string.app_launch_failed, event.label), Toast.LENGTH_LONG).show()
            SearchEvent.ContactActionFailed -> Toast.makeText(this, R.string.search_contacts_action_failed, Toast.LENGTH_LONG).show()
            is SearchEvent.RequestContactsPermission -> requestContacts()
            is SearchEvent.LaunchWebSearch -> WebSearchLauncher.launchWebSearch(this, event.query)
        }
    }

    /**
     * G3a → PM (2026-11-26): hàng mời "Hiện danh bạ" của Spotlight. Quyền bị chặn thì hộp "Cấp quyền" (không mở thẳng Cài đặt như trước);
     * hàng mời đổi sang chữ "mở Cài đặt" theo [PermissionRequester.isBlocked].
     */
    private fun requestContacts() {
        contactsPermission.request { granted ->
            searchViewModel.onContactsPermissionResult(granted, permanentlyDenied = contactsPermission.isBlocked())
        }
    }

    /**
     * PM (Y1, Y2, R2): widget thời tiết đang dùng "Vị trí hiện tại", chế độ Tự động, chưa có quyền vị trí: bấm thì xin quyền thay cho bảng chọn
     * địa điểm. Thành phố cố định hoặc chế độ Thủ công không cần quyền nên mở bảng như cũ.
     */
    private fun weatherNeedsLocationPermission(itemId: Long): Boolean =
        !locationPermission.isGranted() &&
            weatherPlaces.places.value.mode == LocationMode.AUTO &&
            weatherPlaces.widgetPlaceId(itemId) == WeatherPlaces.CURRENT

    /**
     * WR (QĐ 3): nút làm mới trên widget thời tiết [itemId]. Widget cần quyền vị trí mà chưa có (như khi bấm widget, PM R2) → luồng xin quyền, cấp
     * xong thì lấy vị trí; còn lại → `refreshNow` cho địa điểm của widget (repository tự chặn 1 phút và tự lấy lại vị trí hiện tại nếu cần).
     */
    private fun onWeatherRefreshTapped(itemId: Long) {
        if (weatherNeedsLocationPermission(itemId)) {
            locationPermission.request { granted -> if (granted) updateCurrentLocation() }
            return
        }
        weatherRepository.refreshNow(weatherPlaces.widgetPlaceId(itemId))
    }

    /** PM (Y2): vừa được cấp quyền từ widget thời tiết: lấy vị trí một lần và ghi làm vị trí tự động (không mở bảng). */
    private fun updateCurrentLocation() {
        lifecycleScope.launch {
            val ok = try {
                updateAutoPlace(getString(R.string.wx_places_current))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("HomeActivity", "update location failed: ${e.javaClass.simpleName}") // không log vị trí
                false
            }
            if (!ok) Toast.makeText(this@HomeActivity, R.string.wx_loc_unavailable, Toast.LENGTH_LONG).show()
        }
    }

    /** Dấu "−" trên widget: hỏi như `IconGridView.confirmRemoveWidget` rồi mới gỡ. */
    private fun confirmRemoveWidget(itemId: Long) {
        // SS Task 4: dấu "−" / "Xóa ngăn xếp" trên ngăn xếp xóa cả ngăn xếp cùng mọi widget con, nên hỏi bằng câu riêng.
        if (viewModel.isStack(itemId)) {
            showRemoveWidgetDialog(this, R.string.stack_remove_message, R.string.stack_remove_title) { viewModel.onRemoveWidget(itemId) }
        } else {
            confirmRemove { viewModel.onRemoveWidget(itemId) }
        }
    }

    /** Hộp xác nhận gỡ widget, dùng chung cho lưới Home và màn Today (TV Task 4). UI sync U3: cùng kiểu thẻ iOS với hộp xóa app. */
    private fun confirmRemove(onConfirm: () -> Unit) = showRemoveWidgetDialog(this, onRemove = onConfirm)

    /** UF U2: công tắc "Vuốt xuống để tìm kiếm" (`HomeScreenConfig.swipeDownSearch`), `setContent` cập nhật; Today đọc lúc vuốt. */
    private var todaySwipeSearch = true

    /** TV Task 4 — việc của màn Today. */
    private val todayActions by lazy {
        TodayActions(
            // UF U2 (chủ dự án 2026-12-03): Today bỏ thanh tìm kiếm; vuốt xuống ở đầu danh sách mở Spotlight (như thanh cũ), theo công tắc
            // "Vuốt xuống để tìm kiếm" của Home.
            onPullSearch = { if (!searchViewModel.uiState.value.isOpen) searchViewModel.open(SearchMode.SPOTLIGHT) },
            pullSearchEnabled = { todaySwipeSearch },
            onWidgetClick = ::onWidgetClick, // Thời tiết: bảng chọn địa điểm cho đúng widget (id trong dải Today); Ảnh: màn "Ảnh của tiện ích"
            onAppClick = viewModel::onAppClicked,
            onEnterEditMode = viewModel::enterTodayEditMode,
            onDone = viewModel::exitTodayEditMode,
            onAdd = { widgetPicker.show(forToday = true) },
            // Dấu "−": hỏi xác nhận (cùng thẻ iOS của widget trên Home, câu riêng của Today) rồi mới xóa.
            onRemove = { id ->
                // SS Task 6: dấu "−" trên ngăn xếp xóa cả ngăn xếp cùng mọi widget con.
                if (viewModel.isStack(id)) showRemoveWidgetDialog(this, R.string.stack_remove_message, R.string.stack_remove_title) { viewModel.removeTodayWidget(id) }
                else showRemoveWidgetDialog(this, R.string.today_widget_remove_message) { viewModel.removeTodayWidget(id) }
            },
            onReorder = viewModel::reorderTodayWidgets,
            onStackIntent = viewModel::stackTodayWidgets,
            onStackLongPress = viewModel::onStackLongPressed,
            onStackEditTap = viewModel::openStackEditorAt, // SA Q10
            stackState = { stackStatesRef?.value?.get(it) },
            onStackPageChanged = viewModel::onStackPageChanged,
            onStackArrive = { stackRotator.rotate(listOf(it)) }, // SS Task 7
            hiddenStackId = {
                // Đọc CẢ HAI State, không dừng sớm: lambda này tạo một lần (todayActions lazy) và chạy trong graphicsLayer, chỉ chạy lại khi State
                // đã đọc đổi. Trước đây đọc `uiState.value` (không theo dõi được) và `||` bỏ qua tiến độ → thoát xong ô ngăn xếp kẹt ở alpha 0.
                val progress = todayStackEditorProgress.value
                val open = todayEditorOpen.value
                if (open || progress > 0f) todayEditorStackId.value else null
            }
        )
    }

    /**
     * SS Task 6 — menu nhấn giữ và chế độ Sửa ngăn xếp cho ngăn xếp TODAY: cùng composable với Home ([HomeStackMenu], [HomeStackEditor]) nhưng
     * vẽ trên Today (HomeScreen nằm dưới Today). Nền chỉ tối (Today đã là nền mờ).
     */
    @androidx.compose.runtime.Composable
    private fun TodayStackOverlays(
        state: HomeUiState,
        iconSizePx: Int,
        todayLayer: com.kyant.backdrop.backdrops.LayerBackdrop,
        layerOn: Boolean
    ) {
        val menu = state.stackMenu?.takeIf { TodayWidget.isTodayId(it.stackId) }
        val editor = state.stackEditor?.takeIf { TodayWidget.isTodayId(it.stackId) }
        val shownId = (editor ?: menu)?.stackId
        val stack = shownId?.let { id -> todayModel.entries.firstOrNull { it.id == id }?.asPlacedStack() }
        val states = stackStatesRef?.value.orEmpty()
        androidx.compose.runtime.LaunchedEffect(editor) { editor?.let { todayEditorStackId.value = it.stackId } }
        androidx.compose.runtime.SideEffect { todayEditorOpen.value = editor != null }
        androidx.compose.runtime.LaunchedEffect(editor, stack?.children?.size) {
            if (editor != null && (stack == null || stack.children.size < 2)) viewModel.closeStackEditor() // còn 1 widget: ngăn xếp đã giải tán
        }
        // SS R3: dưới API 31 không có renderEffect: như thư mục, chụp lớp Today một lần lúc mở chế độ Sửa, làm mờ ngoài luồng chính, hiện dần đè lên.
        val legacy = Build.VERSION.SDK_INT < Build.VERSION_CODES.S
        val look by gambi.global.os26launcher.core.glass.compose.rememberGlassLook()
        val shot = gambi.global.os26launcher.core.glass.compose.rememberBlurredLayerSnapshot(
            todayLayer,
            capture = legacy && editor != null,
            keep = legacy && layerOn,
            radiusPx = maxOf(gambi.global.os26launcher.core.glass.GlassTuning.blurRadiusPx(look), TODAY_STACK_SNAPSHOT_MIN_BLUR_PX)
        )
        val shotFrosted = gambi.global.os26launcher.core.glass.compose.rememberFrostedBackdrop(shot)
        if (legacy) gambi.global.os26launcher.core.glass.compose.FrostedSnapshotLayer(shotFrosted, shot, Modifier.fillMaxSize())
        shotFrosted.backdropOrNull?.let { b ->
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = todayStackEditorProgress.value }
                    .drawPlainBackdrop(backdrop = b, shape = { androidx.compose.ui.graphics.RectangleShape }, effects = gambi.global.os26launcher.core.glass.compose.FrostedNoEffects)
            )
        }
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
            val a = maxOf(TODAY_STACK_MENU_DIM * todayStackMenuProgress.value, TODAY_STACK_EDITOR_DIM * todayStackEditorProgress.value)
            if (a > 0f) drawRect(androidx.compose.ui.graphics.Color.Black.copy(alpha = a.coerceIn(0f, 1f)))
        }
        gambi.global.os26launcher.ui.home.compose.HomeStackMenu(
            menu = menu,
            progress = todayStackMenuProgress,
            backdrop = null,
            onAction = ::onStackMenuAction,
            onDismiss = viewModel::closeStackMenu,
            hideFloating = editor != null || todayModel.dragId.value != null
        ) {
            stack?.let { s -> gambi.global.os26launcher.ui.home.compose.shownChildOf(s, states[s.itemId]) }?.let { child ->
                gambi.global.os26launcher.ui.home.compose.StackChildSnapshot(child) // SA: widget app = ảnh chụp
            }
        }
        gambi.global.os26launcher.ui.home.compose.HomeStackEditor(
            editor = editor,
            stack = stack,
            state = stack?.let { states[it.itemId] },
            progress = todayStackEditorProgress,
            iconSizePx = iconSizePx,
            backdrop = if (layerOn) todayLayer else null, // R4: kính thật lấy mẫu lớp Today (API 31+)
            onAdd = overlays.onStackEditorAdd,
            onExit = viewModel::closeStackEditor,
            onCenterChanged = { stackId, childId -> viewModel.onStackPageChanged(stackId, childId, true) },
            onRemoveChild = overlays.onStackEditorRemoveChild,
            onReorder = overlays.onReorderStack,
            onSmartRotate = overlays.onStackSmartRotate,
            frosted = shotFrosted.backdropOrNull, // R4: kính mờ tĩnh dưới API 31 lấy mẫu ảnh chụp mờ của Today
            holdEnter = { widgetPicker.isOpen } // vòng sửa 3
        )
    }

    /** Edit mode ẩn thanh trạng thái, vuốt thì hiện tạm (SystemBarsController 72-91). Inset "bỏ qua visibility" nên lưới không dịch. */
    private fun setStatusBarHidden(hidden: Boolean) {
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        if (hidden) {
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.statusBars())
        } else {
            controller.show(WindowInsetsCompat.Type.statusBars())
        }
    }

    /** JH3a D4 — phím Home khi đang ở Home (HomeActivity.onNewIntent): đóng tìm kiếm, thoát edit mode. */
    /** HH: phủ màn chào (HomeHello) và ẩn lớp Home phía dưới tới khi màn chào bắt đầu mờ đi. */
    private fun showHello() {
        helloVisible.value = true
        helloCovering.value = true
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // HH: Home đã có sẵn (singleTask) mà mở lại bằng "Trải nghiệm": vẫn chào; Home đã đủ nên chào xong là mờ đi ngay sau thời gian tối thiểu.
        if (intent.getBooleanExtra(HomeEntry.EXTRA_HELLO, false)) showHello()
        if (intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME)) {
            // HB (2026-11-10): nút Home đóng cả menu nhấn giữ và bảng thư mục, như Back (quy tắc HB: mọi lớp tạm đóng ở cả Back và Home).
            viewModel.closeIconMenu()
            viewModel.closeStackMenu() // SS
            viewModel.closeStackEditor() // SS Task 5
            if (viewModel.uiState.value.openFolderId != null) viewModel.closeFolder()
            if (searchViewModel.uiState.value.isOpen) searchViewModel.close()
            viewModel.exitEditMode()
            library.closeIfOpen()
            today.closeIfOpen() // TV
            appWidgetFlow.abort() // G3c L3
            widgetPicker.closeIfOpen()
            clockCityPicker.closeIfOpen() // CK
            weatherSheet.closeIfOpen()
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshDefaultLauncher()
        defaultPrompt.onResume() // PB Task 3: chưa là launcher mặc định → hỏi
        ScreenTimeWidgetHub.refresh(force = true) // ST: vừa cấp quyền về / qua ngày mới thì widget Screen Time đọc lại ngay
        gambi.global.os26launcher.ui.widget.CalendarEventsHub.refresh(force = true) // CM: cấp / thu quyền lịch ở Cài đặt rồi quay về
        appWidgetFlow.onResume() // G3c D9: mở activity cấu hình đang chờ từ RESUMED
        recreateGuard.onResume() // JH4 D4
        applyBarStyling() // icon thanh hệ thống trắng: áp lại khi quay về (hệ thống/Activity khác có thể đã đổi)
        if (navBarHidden) applyNavBar() // PB Task 4
        // Cài đặt có thể vừa đổi ảnh nền (M8a Task 5, như BackdropController.onResume).
        if (sizeReported) viewModel.reloadBackdropIfChanged(rootWidth, rootHeight)
        HomePerfLog.attach(this) // SW Task 1: log khung chậm (chỉ debug / perf)
        // SS Task 7: Home quay lại tiền cảnh: Xoay vòng thông minh xét mọi ngăn xếp (Home và Today) trước khi người dùng kịp nhìn.
        val homeStacks = viewModel.uiState.value.pages.flatMap { p -> p.items.filterIsInstance<gambi.global.os26launcher.domain.model.PlacedStack>() }
        stackRotator.rotate(homeStacks + todayModel.entries.mapNotNull { it.asPlacedStack() })
    }

    override fun onPause() {
        super.onPause()
        defaultPrompt.onPause()
        HomePerfLog.detach(this)
    }

    /** Home View thoát edit mode ở onStop, trừ khi đang đổi cấu hình (HomeActivity 354). */
    override fun onStart() {
        super.onStart()
        // G3c D6: AppWidgetHost.startListening từ onStart (tài liệu); máy không có tính năng widget thì bỏ qua.
        try {
            if (packageManager.hasSystemFeature(PackageManager.FEATURE_APP_WIDGETS)) appWidgetHost.startListening()
        } catch (e: RuntimeException) {
            Log.w("HomeActivity", "startListening failed ${e.javaClass.name}")
        }
    }

    override fun onStop() {
        uncoverAfterOnboarding() // OB: Onboarding đã che Home
        try {
            if (packageManager.hasSystemFeature(PackageManager.FEATURE_APP_WIDGETS)) appWidgetHost.stopListening()
        } catch (e: RuntimeException) {
            Log.w("HomeActivity", "stopListening failed ${e.javaClass.name}")
        }
        super.onStop()
        if (!isChangingConfigurations && !appWidgetFlow.isActive) viewModel.exitEditMode() // JH3d D5
    }

    override fun onDestroy() {
        hostedWidgets.clear()
        widgetPicker.closeIfOpen()
        weatherSheet.onDestroy()
        if (WeatherWidgetHub.onRefreshTapped == onWeatherRefresh) WeatherWidgetHub.onRefreshTapped = null // WR: Home mới có thể đã gán của nó
        locationPermission.dismissDialog() // PM
        contactsPermission.dismissDialog()
        photosPermission.dismissDialog()
        usagePermission.dismissDialog()
        calendarPermission.dismissDialog() // CM
        defaultPrompt.onDestroy()
        dismissRemoveDialog()
        super.onDestroy()
    }

    /**
     * JH3c D2 — cử chỉ App Library nhận chạm TRƯỚC cây view (như `HomeTouchRouter`): TAKEOVER thì gửi một `ACTION_CANCEL` giả xuống (Compose
     * dọn nhấn giữ / pager) rồi nuốt; CONSUME thì nuốt. Lớp tìm kiếm đang mở thì không xét.
     */
    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (!::library.isInitialized || !::today.isInitialized || !::libraryDrag.isInitialized || searchViewModel.uiState.value.isOpen) return super.dispatchTouchEvent(ev)
        // WF Task 1 Step 3: từ PG2 bảng chọn widget là lớp phủ trong cửa sổ này, chạm trong bảng (lướt pager trang chi tiết, kéo thẻ) không được lọt
        // vào bộ vuốt mở / đóng Thư viện, Today (trước: lướt pager ở bảng mở từ Today bị hiểu là vuốt đóng Today).
        if (::widgetPicker.isInitialized && widgetPicker.isOpen) return super.dispatchTouchEvent(ev)
        if (::clockCityPicker.isInitialized && clockCityPicker.isOpen) return super.dispatchTouchEvent(ev) // CK: cuộn danh sách thành phố không mở Thư viện / Today
        // PD: thẻ xác nhận đang hiện chặn MỌI tương tác phía dưới, kể cả vuốt Thư viện / Today và nhấn giữ app trong Thư viện (chạy trước Compose).
        if (gambi.global.os26launcher.ui.home.compose.isRemoveDialogShown) return super.dispatchTouchEvent(ev)
        // SS Task 6: menu / chế độ Sửa của ngăn xếp (Home hay Today) là lớp phủ: vuốt ngang trong đó không mở / đóng Thư viện, Today.
        viewModel.uiState.value.let { if (it.stackMenu != null || it.stackEditor != null) return super.dispatchTouchEvent(ev) }
        // TV: hai controller cùng xem mọi chạm (Home 1 trang thì cả hai là ứng viên lúc DOWN, chiều vuốt quyết bên nào). Library hỏi trước; bên nào
        // tiếp quản thì bên kia nhận một ACTION_CANCEL giả để bỏ ứng viên (canOpen của mỗi bên đã chặn mở chồng khi bên kia đang hiện).
        // LD Task 3: nhấn giữ app trong Library xét TRƯỚC (DOWN vẫn đi tiếp; đã giữ / đang kéo ra thì nuốt hết cử chỉ).
        if (libraryDrag.onTouch(ev) == LibraryDragGesture.Result.CONSUME) return true
        val libraryResult = library.onTouch(ev)
        if (libraryResult != LibraryOverlayController.Result.PASS) {
            if (libraryResult == LibraryOverlayController.Result.TAKEOVER) cancelInto(today::onTouch, ev)
            val handled = finishTakeover(libraryResult, ev)
            if (libraryResult == LibraryOverlayController.Result.TAKEOVER) settlePagerAfterTakeover(lastPage = true)
            return handled
        }
        val todayResult = today.onTouch(ev)
        if (todayResult == LibraryOverlayController.Result.TAKEOVER) cancelInto(library::onTouch, ev)
        val handled = finishTakeover(todayResult, ev)
        if (todayResult == LibraryOverlayController.Result.TAKEOVER) settlePagerAfterTakeover(lastPage = false)
        return handled
    }

    /**
     * PG1 G1 (FX7 D2/H1 + TV-1 của repo XML, `HomeTouchRouter` gọi `finishSettleOnLastPage/FirstPage`): Thư viện / Today vừa tiếp quản, có thể đúng
     * lúc pager còn trượt nốt. `ACTION_CANCEL` giả vừa gửi làm pager bám về trang GẦN NHẤT (có thể là trang áp chót): cho pager trượt nốt tới trang
     * thật cuối / đầu bên dưới lớp phủ, để đóng lớp phủ thì Home ở đúng trang. Đăng sau (post) để chạy sau khi Compose đã xử lý CANCEL; đã ở / đang về
     * đúng trang thì không làm gì (`HomePagerInfo.settleTo`).
     */
    private fun settlePagerAfterTakeover(lastPage: Boolean) {
        window.decorView.post {
            val count = pagerInfo.realPageCount
            if (count <= 0) return@post
            pagerInfo.settleTo?.invoke(if (lastPage) count - 1 else 0)
        }
    }

    /** PASS: cây view xử lý; TAKEOVER: gửi một `ACTION_CANCEL` giả xuống (Compose dọn nhấn giữ / pager) rồi nuốt; CONSUME: nuốt. */
    private fun finishTakeover(result: LibraryOverlayController.Result, ev: MotionEvent): Boolean = when (result) {
        LibraryOverlayController.Result.PASS -> super.dispatchTouchEvent(ev)
        LibraryOverlayController.Result.TAKEOVER -> {
            val cancel = MotionEvent.obtain(ev).apply { action = MotionEvent.ACTION_CANCEL }
            super.dispatchTouchEvent(cancel)
            cancel.recycle()
            true
        }
        LibraryOverlayController.Result.CONSUME -> true
    }

    /**
     * LD Task 3 — giữ yên trên app của Library: rung, vào chế độ sửa, rồi huỷ chạm đang dở ở cây view (cú bấm không thành, danh sách không cuộn) và ở
     * hai controller vuốt. Gọi từ Handler (ngoài `dispatchTouchEvent`) nên gửi thẳng `window.superDispatchTouchEvent`.
     */
    private fun createLibraryDrag() = LibraryDragGesture(
        library,
        object : LibraryDragGesture.Host {
            override fun onHold(app: gambi.global.os26launcher.domain.model.AppItem, down: MotionEvent) {
                window.decorView.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
                library.enterEditing()
                val cancel = MotionEvent.obtain(down).apply { action = MotionEvent.ACTION_CANCEL }
                window.superDispatchTouchEvent(cancel)
                library.onTouch(cancel)
                today.onTouch(cancel)
                cancel.recycle()
            }

            // LD Task 4: bàn giao phiên kéo sang Home. startExternal bật draggingItemId + edit mode → render đóng Library (và thoát chế độ sửa của
            // Library); từ đây mọi MOVE/UP của cử chỉ đi thẳng vào HomeDragState (toạ độ cửa sổ = toạ độ gốc HomeScreen, cả hai tràn viền).
            override fun onDragOut(app: gambi.global.os26launcher.domain.model.AppItem, icon: android.graphics.RectF, x: Float, y: Float) {
                val drag = homeDrag ?: return
                drag.startExternal(app, Offset(x, y),
                    Rect(icon.left, icon.top, icon.right, icon.bottom)
                )
            }

            override fun onDragMove(x: Float, y: Float) {
                homeDrag?.move(Offset(x, y))
            }

            override fun onDragEnd(x: Float, y: Float, cancelled: Boolean) {
                val drag = homeDrag ?: return
                if (cancelled) drag.cancel() else drag.drop()
            }
        },
        android.view.ViewConfiguration.get(this),
        resources.displayMetrics.density
    )

    /** Gửi bản `ACTION_CANCEL` của [ev] cho controller [target] (bỏ ứng viên của nó). */
    private fun cancelInto(target: (MotionEvent) -> LibraryOverlayController.Result, ev: MotionEvent) {
        val cancel = MotionEvent.obtain(ev).apply { action = MotionEvent.ACTION_CANCEL }
        target(cancel)
        cancel.recycle()
    }

    /** JH4 D4 — như HomeActivity (View): kiểu icon đổi hoặc giao diện đổi khi Home đang hiện → dựng lại một lần (RecreateGuard). */
    private fun setupRecreateGuard() {
        recreateGuard = RecreateGuard(lifecycleScope, ::recreate)
        var appliedIconStyle: IconStyleKey? = null
        lifecycleScope.launch {
            val key = viewModel.currentIconStyleKey()
            appliedIconStyle = key
            // LI: kiểu Kính (không gói icon: icon gói đục, kính phía sau không lộ) → kính thật sau icon, cắt theo cùng "Bo góc" với bitmap.
            iconGlassCorner = if (key.style == IconStyle.GLASS && key.pack.isEmpty() && !PerfSwitches.noIconGlass) key.corner else null
        }
        recreateGuard.add { appliedIconStyle?.let { viewModel.currentIconStyleKey() != it } ?: false }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                viewModel.appearanceChanges.collect { recreateGuard.onResume() }
            }
        }
    }

    /** PB Task 4: công tắc "Ẩn thanh điều hướng"; vuốt từ mép hiện tạm. Inset "bỏ qua visibility" nên dock không dịch. */
    private fun applyNavBar() {
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        if (navBarHidden) {
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.navigationBars())
        } else {
            controller.show(WindowInsetsCompat.Type.navigationBars())
        }
        controller.apply {
            isAppearanceLightNavigationBars = false
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && navBarHidden) applyNavBar() // PB Task 4: hộp thoại / bảng hệ thống đóng có thể đã hiện lại thanh
    }

    /** JH4 D4: gốc nội dung (ComposeView và các View thêm bằng addContentView), che lại trong lúc chờ Onboarding như `binding.root` của Home View. */
    private val contentRoot: View get() = findViewById(android.R.id.content)

    /**
     * OB: lần dựng đầu (không phải recreate) mà chưa xem Onboarding thì mở nó.
     *
     * Trong lúc đọc cờ, Home vẽ một khung TỐI TRỐNG (nội dung INVISIBLE, nền cửa sổ `ds_bg_base`) thay vì không vẽ gì: Home phải vẽ
     * khung đầu để hệ thống gỡ splash của chính nó. Nếu Home chưa vẽ mà đã mở Onboarding cùng task, hệ thống chuyển splash sang
     * Onboarding rồi không gỡ (đo Live 4 2026-11-17: `startingMoved=true`, `STARTING_WINDOW_SHOWN` dù đã vẽ) → splash đè vĩnh viễn.
     * Không cần Onboarding thì hiện nội dung ngay; cần thì hiện lại khi Home đã bị che (onStop). Quá [ONBOARDING_HOLD_MAX_MS] thì hiện.
     *
     * Đặt mặc định ở 0.4: PermissionController gửi HOME, hệ thống dựng Home MỚI trong task Home (kết quả không về Onboarding cũ).
     * Home mới thấy [OnboardingRuntime.consumePendingDefaultLauncher] thì mở Onboarding thẳng ở 0.5, và dọn task cũ (Home cũ +
     * Onboarding ở 0.4) để Đa nhiệm không còn bản Home cũ.
     */
    private fun startOnboardingIfNeeded() {
        val launchedAsHome = intent?.hasCategory(Intent.CATEGORY_HOME) == true
        if (launchedAsHome) removeStaleAppTasks()
        // HW: cờ đã đọc trong process (vd mở từ Cài đặt, Cài đặt vừa đọc) và đã xong thì không che: khung đầu là lưới + ảnh nền, không khung
        // tối. Chưa đọc / chưa xong thì che và đọc như cũ.
        if (viewModel.cachedOnboardingDone() == true) return
        coverForOnboarding()
        contentRoot.postDelayed({ uncoverAfterOnboarding() }, ONBOARDING_HOLD_MAX_MS)
        lifecycleScope.launch {
            val done = try {
                withTimeoutOrNull(ONBOARDING_HOLD_MAX_MS.milliseconds) { viewModel.isOnboardingDone() } ?: true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("HomeActivity", "read onboarding flag failed ${e.javaClass.name}")
                true
            }
            val atDone = !done && OnboardingRuntime.consumePendingDefaultLauncher()
            if (done) {
                uncoverAfterOnboarding()
            } else {
                // Đọc cờ thường xong TRƯỚC khung đầu (không phải chờ): mở Onboarding sau khi Home đã vẽ khung tối, xem KDoc.
                afterFirstFrame {
                    defaultPrompt.skipNextResume() // PB D1: Onboarding vừa hỏi ở 0.4, lần về Home đầu không hỏi lại
                    startActivity(OnboardingActivity.intent(this@HomeActivity, startAtDone = atDone))
                }
            }
        }
    }

    /**
     * OB: chạy [action] một lần, sau khi cửa sổ Home đã vẽ khung đầu (cộng [FIRST_FRAME_SETTLE_MS] để hệ thống kịp nhận "đã vẽ" và gỡ
     * splash). Activity đã hủy thì bỏ.
     */
    private fun afterFirstFrame(action: () -> Unit) {
        val decor = window.decorView
        var fired = false
        val listener = object : ViewTreeObserver.OnDrawListener {
            override fun onDraw() {
                if (fired) return
                fired = true
                val self = this
                decor.post {
                    decor.viewTreeObserver.removeOnDrawListener(self) // không gỡ được ngay trong onDraw
                    decor.postDelayed({ if (!isDestroyed) action() }, FIRST_FRAME_SETTLE_MS)
                }
            }
        }
        decor.viewTreeObserver.addOnDrawListener(listener)
        decor.invalidate()
    }

    private var onboardingCovered = false

    private fun coverForOnboarding() {
        onboardingCovered = true
        window.setBackgroundDrawable(getColor(R.color.ds_bg_base).toDrawable())
        contentRoot.visibility = View.INVISIBLE
    }

    private fun uncoverAfterOnboarding() {
        if (!onboardingCovered) return
        onboardingCovered = false
        contentRoot.visibility = View.VISIBLE
    }

    /**
     * OB: launcher chỉ nên có một task Home; task khác của app (Home cũ mở từ icon trước khi thành mặc định) thì dọn.
     * HC Task 2: chỉ dọn task có gốc là Home (bản Home cũ) hoặc đang có Onboarding trên cùng (Onboarding ở 0.4 mở từ Cài đặt); task Cài
     * đặt bình thường (mở từ icon app) giữ nguyên.
     */
    private fun removeStaleAppTasks() {
        val am = getSystemService(ActivityManager::class.java) ?: return
        val home = HomeActivity::class.java.name
        val onboarding = OnboardingActivity::class.java.name
        for (task in am.appTasks) {
            try {
                val info = task.taskInfo ?: continue
                val id = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) info.taskId else @Suppress("DEPRECATION") info.persistentId
                val stale = info.baseActivity?.className == home || info.topActivity?.className == onboarding
                if (id != taskId && stale) {
                    task.finishAndRemoveTask()
                }
            } catch (_: IllegalArgumentException) {
                // Task đã mất giữa lúc liệt kê: bỏ qua
            }
        }
    }

    /** Như `SystemBarsController.applySystemBarStyling`: thanh trong suốt (không lớp tương phản xám), màu icon theo sáng/tối. */
    private fun applyBarStyling() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
//            window.isStatusBarContrastEnforced = false
        }
        // Như iOS: Home luôn nằm trên ảnh nền (nhãn icon trắng) nên icon thanh trạng thái/điều hướng luôn TRẮNG, không theo sáng/tối.
        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
    }

    @Deprecated("AppWidgetFlowController dùng startActivityForResult (như HomeActivity).")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
        appWidgetFlow.onActivityResult(requestCode, resultCode, data)
    }

    /** TV-1: cỡ ô của lưới Home ép 4 cột (bố cục Today là 4 cột cố định), đo trên kích thước pager như dock (TodayController.updateCells). */
    private fun todayCells(state: HomeUiState): gambi.global.os26launcher.core.ui.GridMetrics.Cells? =
        gambi.global.os26launcher.core.ui.GridMetrics.from(state.grid, state.showLabels).copy(columns = TODAY_COLUMNS)
            .measure(pagerInfo.pagerWidth, pagerInfo.pagerHeight, resources.displayMetrics.density)

    /** JH3d D4 — bấm widget tự vẽ ngoài edit mode, như `HomePagerController.onWidgetClick`. */
    private fun onWidgetClick(kind: WidgetKind, itemId: Long) {
        when (kind) {
            WidgetKind.WEATHER -> {
                WeatherWidgetHub.tappedWidgetId = itemId
                if (weatherNeedsLocationPermission(itemId)) {
                    locationPermission.request { granted -> if (granted) updateCurrentLocation() }
                } else {
                    weatherSheet.show()
                }
            }
            WidgetKind.PHOTO -> onPhotoWidgetClick(itemId)
            WidgetKind.BATTERY -> if (!openBatteryUsage()) Toast.makeText(this, R.string.menu_action_failed, Toast.LENGTH_SHORT).show()
            WidgetKind.SCREEN_TIME -> onScreenTimeWidgetClick()
            // CM: widget Lịch 4 × 2 (vẽ sự kiện) chưa có quyền lịch, chạm nửa trái (dòng "Chạm để xem sự kiện"): xin (hộp của app trước, luật PA);
            // nửa phải / có quyền rồi / bản 2 × 2: mở app Lịch.
            WidgetKind.CALENDAR -> if (gambi.global.os26launcher.ui.widget.CalendarEventsHub.showsEvents(itemId) &&
                gambi.global.os26launcher.ui.widget.CalendarEventsHub.lastTapLeftHalf && !calendarPermission.isGranted()
            ) {
                calendarPermission.request { granted -> if (granted) gambi.global.os26launcher.ui.widget.CalendarEventsHub.refresh() }
            } else {
                viewModel.onWidgetTapped(kind)
            }
            WidgetKind.CLOCK_CITY, WidgetKind.CLOCK_WORLD -> clockCityPicker.show(itemId, kind) // CK: chạm widget đổi thành phố
            else -> viewModel.onWidgetTapped(kind)
        }
    }

    /**
     * ST (R8): widget Screen Time: chưa có quyền "Truy cập dữ liệu sử dụng" thì xin (hộp của app → màn Cài đặt của quyền; về Home thì `onResume`
     * đọc lại); có rồi thì mở Digital Wellbeing của Google nếu máy có, không thì không làm gì (gói tương ứng của ColorOS chưa rõ, không đoán).
     */
    private fun onScreenTimeWidgetClick() {
        if (!usagePermission.isGranted()) {
            usagePermission.request()
            return
        }
        val intent = packageManager.getLaunchIntentForPackage(DIGITAL_WELLBEING_PACKAGE) ?: return
        try {
            startActivity(intent)
        } catch (e: android.content.ActivityNotFoundException) {
            // gói có mà không mở được: bỏ qua
        }
    }

    /**
     * Widget Ảnh: chưa có quyền đọc ảnh thì xin (được cấp thì đọc lại thư viện ngay); có rồi thì mở ảnh đang hiện trong app Thư viện. Widget còn trống
     * (thư viện không có ảnh, ảnh chưa giải mã xong) thì không làm gì.
     */
    /**
     * WC W3 (chủ dự án 2026-12-02 16:56): widget Ảnh mới thêm (thả từ bảng chọn, nút "Thêm" ở Home / Today / ngăn xếp) mà chưa có quyền đọc ảnh thì hỏi
     * ngay bằng hộp xin quyền của app (như chạm widget), vì bản xem trước giờ là ảnh mặc định, không còn dòng hướng dẫn. [afterLanding]: thả bằng kéo thì
     * đợi ảnh kéo bay xong mới hiện hộp.
     */
    private fun askPhotosForNewWidget(afterLanding: Boolean) {
        if (PhotoWidgetHub.hasAccess()) return
        lifecycleScope.launch {
            if (afterLanding) kotlinx.coroutines.delay(PHOTO_ASK_AFTER_DROP_MS)
            if (!PhotoWidgetHub.hasAccess()) photosPermission.request { granted -> if (granted) PhotoWidgetHub.refresh() }
        }
    }

    private fun onPhotoWidgetClick(itemId: Long) {
        if (!PhotoWidgetHub.hasAccess()) {
            photosPermission.request { granted -> if (granted) PhotoWidgetHub.refresh() }
            return
        }
        val mediaId = PhotoWidgetHub.shownPhoto(itemId) ?: return
        if (!openInGallery(GalleryPhotos.uriOf(mediaId))) Toast.makeText(this, R.string.menu_action_failed, Toast.LENGTH_SHORT).show()
    }

    /** Mở [uri] bằng `ACTION_VIEW`; ưu tiên app Thư viện mặc định (`CATEGORY_APP_GALLERY`) nếu nó mở được ảnh, không thì để hệ thống chọn. */
    private fun openInGallery(uri: Uri): Boolean {
        val view = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "image/*")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val gallery = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_GALLERY)
            .resolveActivity(packageManager)?.packageName
        val preferred = gallery?.let { pkg -> Intent(view).setPackage(pkg).takeIf { it.resolveActivity(packageManager) != null } }
        return listOfNotNull(preferred, view).any { intent ->
            try {
                startActivity(intent)
                true
            } catch (e: ActivityNotFoundException) {
                false
            } catch (e: SecurityException) {
                false
            }
        }
    }

    /** BW (Q4): bấm widget Pin mở màn dùng pin của hệ thống; ROM thiếu thì màn tiết kiệm pin (như ô Tiết kiệm pin của Trung tâm điều khiển). */
    private fun openBatteryUsage(): Boolean =
        listOf(Intent(Intent.ACTION_POWER_USAGE_SUMMARY), Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)).any { intent ->
            try {
                startActivity(intent)
                true
            } catch (e: ActivityNotFoundException) {
                false
            } catch (e: SecurityException) {
                false
            }
        }

    /** Như `HomeActivity`: lần có cỡ đầu → `onScreenSize` (giải mã ảnh nền theo cỡ này); các lần sau → `onWindowSizeSettled`. */
    private fun onRootSize(width: Int, height: Int) {
        if (width <= 0 || height <= 0) return
        rootWidth = width
        rootHeight = height
        if (!sizeReported) {
            sizeReported = true
            viewModel.onScreenSize(width, height)
        } else {
            if (viewModel.uiState.value.iconMenu != null) viewModel.closeIconMenu() // RR: vị trí menu tính lúc mở
            viewModel.onWindowSizeSettled(width, height, isInMultiWindowMode)
        }
    }

    companion object {
        /** ST (R8): Digital Wellbeing của Google (Pixel, nhiều máy Android One). */
        private const val DIGITAL_WELLBEING_PACKAGE = "com.google.android.apps.wellbeing"

        private const val SEARCH_BLUR_DP = 24f // JS2: bán kính nhoè Home khi lớp tìm kiếm mở hẳn
        private const val TODAY_COLUMNS = 4 // TV-1: lưới Today luôn 4 cột

        /** WC W3: CHỈNH TAY — chờ ảnh kéo hạ cánh (lò xo SETTLE của HomeDragState ~300 ms) rồi mới hiện hộp xin quyền ảnh. */
        private const val PHOTO_ASK_AFTER_DROP_MS = 350L
        private const val TODAY_STACK_MENU_DIM = 0.5f // SS Task 6: nền tối dưới menu / chế độ Sửa ngăn xếp của Today
        private const val TODAY_STACK_EDITOR_DIM = 0.3f // R3: nền đã mờ (như thư mục), tối nhẹ hơn
        private const val TODAY_STACK_BLUR_DP = 18f // R3: như FOLDER_BLUR_DP của HomeScreen
        private const val TODAY_STACK_SNAPSHOT_MIN_BLUR_PX = 4 // R3: như FOLDER_SNAPSHOT_MIN_BLUR_PX

        /** OB: che nội dung Home (khung tối) tối đa chừng này (ms) khi chờ đọc cờ / mở Onboarding. */
        private const val ONBOARDING_HOLD_MAX_MS = 1500L

        /** OB: chờ thêm sau khung đầu của Home trước khi mở Onboarding (để splash được gỡ, không bị chuyển sang Onboarding). */
        private const val FIRST_FRAME_SETTLE_MS = 50L
    }
}
