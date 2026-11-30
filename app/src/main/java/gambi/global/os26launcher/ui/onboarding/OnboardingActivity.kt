package gambi.global.os26launcher.ui.onboarding

import android.animation.ValueAnimator
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import dagger.hilt.android.AndroidEntryPoint
import gambi.global.os26launcher.core.ui.reassertEdgeToEdge
import gambi.global.os26launcher.domain.repository.DefaultLauncherRepository
import gambi.global.os26launcher.ui.home.HomeEntry
import gambi.global.os26launcher.ui.home.HomeWarmup
import gambi.global.os26launcher.ui.language.AppLanguages
import gambi.global.os26launcher.ui.onboarding.compose.OnboardingActions
import gambi.global.os26launcher.ui.onboarding.compose.OnboardingScreen
import gambi.global.os26launcher.ui.onboarding.compose.OnboardingUi
import gambi.global.os26launcher.ui.settings.DefaultLauncherAction
import gambi.global.os26launcher.ui.settings.SettingsActivity
import gambi.global.os26launcher.ui.settings.SettingsScreenId
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.math.roundToInt
import gambi.global.os26launcher.ui.onboarding.compose.ONB_STYLE_ICON_DP

/**
 * OB — luồng Onboarding 0.1–0.5 (plan `docs/plans/OB-onboarding.md`). Mở từ `HomeActivity.onCreate` khi chưa xem xong.
 *
 * JS5: giao diện Compose ([OnboardingScreen]). Phần CỐ ĐỊNH (không trượt): nền aurora, thanh trên, chỉ báo bước, hàng nút; chỉ phần giữa trượt
 * ngang. Bấm nút lúc đang trượt bị bỏ qua (khóa trong [SLIDE_MS] kể từ lần đổi bước).
 */
@AndroidEntryPoint
class OnboardingActivity : AppCompatActivity() {

    private val viewModel: OnboardingViewModel by viewModels()
    private val iconChoices: IconStyleChoicesViewModel by viewModels() // TR: icon mẫu của bước chọn kiểu icon

    @Inject
    lateinit var defaultLauncherRepository: DefaultLauncherRepository

    /** ST: làm nóng Home ở bước 0.5 (đường icon app không qua `onResume` của trang chủ Cài đặt, nơi Hero Card được làm nóng). */
    @Inject
    lateinit var homeWarmup: HomeWarmup

    private lateinit var defaultLauncher: DefaultLauncherAction
    private var stepChangedAt = 0L

    // Đọc lại ở onResume (về từ màn hệ thống): 0.5 hiện "Đã đặt" / "Chưa đặt".
    private var resumeTick by mutableIntStateOf(0)

    // Tắt hoạt ảnh hệ thống (thang hoạt ảnh = 0) thì trang đổi tức thì: không khóa nút (như bản View chỉ khóa khi slide đang chạy).
    private val transitioning: Boolean
        get() = ValueAnimator.areAnimatorsEnabled() && SystemClock.uptimeMillis() - stepChangedAt < SLIDE_MS

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        // Đăng ký trong onCreate (trước STARTED): launcher kết quả của hộp thoại vai trò Home.
        defaultLauncher = DefaultLauncherAction(this, defaultLauncherRepository) { isDefault ->
            viewModel.onDefaultLauncherResult(isDefault)
        }
        val actions = OnboardingActions(
            onBack = { if (!transitioning) onBackStep() },
            onSkip = { if (!transitioning) viewModel.skip() },
            onPrimary = { if (!transitioning) viewModel.onPrimary() },
            onSecondary = { if (!transitioning) viewModel.onSecondary() },
            // LG: chip ngôn ngữ 0.1 mở Cài đặt → Ngôn ngữ (màn 1.3); chọn xong mọi Activity tạo lại, ViewModel giữ bước 0.1.
            onLanguage = {
                if (!transitioning) {
                    startActivity(Intent(this, SettingsActivity::class.java).putExtra(SettingsActivity.EXTRA_SCREEN, SettingsScreenId.LANGUAGE.name))
                }
            },
            onChooseIconStyle = viewModel::chooseIconStyle,
            onChooseSwatch = viewModel::chooseSwatch,
            onJump = { if (!transitioning) viewModel.jumpTo(it) }
        )
        val languageName = AppLanguages.effective().nativeName
        iconChoices.start((ONB_STYLE_ICON_DP * resources.displayMetrics.density).roundToInt())
        setContent {
            val step by viewModel.step.collectAsStateWithLifecycle()
            val iconStyle by viewModel.iconStyle.collectAsStateWithLifecycle()
            val iconPreviews by iconChoices.previews.collectAsStateWithLifecycle()
            val swatch by viewModel.swatch.collectAsStateWithLifecycle()
            @Suppress("UNUSED_VARIABLE") val tick = resumeTick // đọc để 0.5 dựng lại sau onResume
            OnboardingScreen(OnboardingUi(step, iconStyle, iconPreviews, swatch, viewModel.isDefaultLauncher(), languageName), actions)
        }
        reassertEdgeToEdge(window) // EF: Tecno Spark 40 (Android 15) mất tràn viền sau recreate()

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (!transitioning) onBackStep()
            }
        })

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    var first = true
                    viewModel.step.collect {
                        if (!first) stepChangedAt = SystemClock.uptimeMillis()
                        first = false
                        // ST (2026-11-30): "Về màn hình chính" mở Home dựng mới + màn "Xin chào". Mở app từ icon thì Cài đặt bị Onboarding che ngay,
                        // trang chủ Cài đặt không resume nên không làm nóng (HW): Home phải tự giải mã ảnh nền, màn chào và lưới nằm trên nền tối
                        // tới sau khi viết xong "hello". Tới 0.5 ảnh nền đã chọn xong (0.3): giải mã sẵn ảnh nền + bản mờ (kính, màn chào) + icon.
                        if (it == OnboardingStep.DONE) homeWarmup.warmAfterNextFrame(this@OnboardingActivity)
                    }
                }
                launch {
                    viewModel.events.collect { event ->
                        when (event) {
                            OnboardingEvent.Close -> {
                                // ST (chủ dự án 2026-11-30, quay lại thiết kế gốc OB; thay WI "vào Cài đặt"): xong Onboarding thì về lưới Home, CÓ
                                // màn "Xin chào" (lần đầu mở app) như Hero Card. Mở từ Home: đưa Home (singleTask) lên lại.
                                HomeEntry.open(this@OnboardingActivity)
                                finish()
                            }
                            OnboardingEvent.RequestDefaultLauncher -> {
                                OnboardingRuntime.markPendingDefaultLauncher() // Home mới (nếu có) mở thẳng 0.5
                                defaultLauncher.request()
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Quay lại Onboarding (hủy hộp thoại, về từ màn hệ thống): không còn chờ đặt mặc định nữa.
        OnboardingRuntime.clearPendingDefaultLauncher()
        // Về từ màn hệ thống dự phòng (không có kết quả trả về) hoặc từ Cài đặt hệ thống: đã là mặc định thì đi tiếp.
        if (viewModel.step.value == OnboardingStep.DEFAULT_LAUNCHER && viewModel.isDefaultLauncher()) {
            viewModel.onDefaultLauncherResult(true)
        }
        resumeTick++
    }

    private fun onBackStep() {
        if (!viewModel.back()) finish() // 0.1: đóng, chưa đánh dấu xong (plan OB Q6)
    }

    companion object {
        private const val SLIDE_MS = 280L

        /** Extra: mở thẳng ở 0.5 (Home mới sau khi đặt mặc định ở 0.4). ViewModel đọc qua `SavedStateHandle`. */
        const val EXTRA_START_AT_DONE = "start_at_done"

        fun intent(context: Context, startAtDone: Boolean = false): Intent =
            Intent(context, OnboardingActivity::class.java).putExtra(EXTRA_START_AT_DONE, startAtDone)
    }
}