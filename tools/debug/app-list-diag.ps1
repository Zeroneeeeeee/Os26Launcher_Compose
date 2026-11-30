<#
.SYNOPSIS
  ST Task 7 (2026-11-30) - chạy một lượt các ca nghi gây "khởi động lại máy thì mất hết danh sách app", thu log AppListDiag + câu trả lời của
  người kiểm vào một thư mục, để Claude đối chiếu chẩn đoán A-D.

.DESCRIPTION
  Chẩn đoán (plan docs/plans/ST-screen-time-and-fixes.md, audit 2026-11-30):
    A  loadApps ném lỗi lạ -> luồng danh sách app chết, Home / Thư viện trống tới khi process chết      -> ca "throw" (lỗi giả lập)
    B  loadApps trả rỗng -> không thử lại, chờ sự kiện package                                         -> ca "empty" (lỗi giả lập)
    C  danh sách thiếu một phần (app tắt / tạm khóa / thẻ nhớ) -> icon ẩn, ô giữ chỗ                  -> ca "disable", "suspend"
    D  isPackageInstalled sai -> XÓA hàng thật (dòng "catchUp ... gone=" / "remove rows" trong log)     -> xem trong mọi ca
    +  "reboot": khởi động lại máy thật, mở khóa ngay, xem log từ lúc tiến trình bắt đầu.
  Ca "throw" / "empty" cần bản DEBUG (receiver AL_FAULT chỉ có ở bản debug). Launcher nên đang là màn hình chính mặc định.
  Mỗi bước: xóa logcat -> làm -> chờ -> lưu log (tag AppListDiag, AppScope, LayoutRepository, AndroidRuntime) -> hỏi người kiểm nhìn màn hình.
  Kết quả: tools/debug/out/app-list-diag-<thời gian>/ (một file .txt mỗi bước + summary.md). Gửi cả thư mục cho Claude.
  Bị ngắt giữa chừng (Ctrl+C): script vẫn tắt lỗi giả lập, bật lại / bỏ tạm khóa app thử.

.PARAMETER Scenario
  all (mặc định: baseline, disable, suspend, empty, throw, reboot) | baseline | disable | suspend | empty | throw | reboot
.PARAMETER Package
  App thử cho disable / suspend / bắn sự kiện package (nên là app vô hại đang có icon trên Home, vd máy tính). Bỏ trống thì script hỏi.
.PARAMETER RebootCount
  Số lần khởi động lại ở ca reboot (mặc định 1).

.EXAMPLE
  powershell -ExecutionPolicy Bypass -File .\tools\debug\app-list-diag.ps1
.EXAMPLE
  .\tools\debug\app-list-diag.ps1 -Package com.coloros.calculator -RebootCount 3
.EXAMPLE
  .\tools\debug\app-list-diag.ps1 -Scenario reboot -RebootCount 5
#>
param(
    [string]$Serial = '',
    [ValidateSet('all', 'baseline', 'disable', 'suspend', 'empty', 'throw', 'reboot')]
    [string]$Scenario = 'all',
    [string]$Package = '',
    [int]$RebootCount = 1,
    [int]$WaitSec = 15
)

$ErrorActionPreference = 'Stop'
$adbArgs = @()
if ($Serial) { $adbArgs = @('-s', $Serial) }
# Tên hàm KHÔNG được là "Adb" (PowerShell không phân biệt hoa thường, hàm sẽ che lệnh adb).
function Invoke-Adb { & adb.exe @adbArgs @args }

$app = 'gambi.global.os26launcher'
$homeActivity = "$app/gambi.global.os26launcher.ui.home.HomeActivity"
$stamp = Get-Date -Format 'yyyyMMdd-HHmmss'
$outDir = Join-Path $PSScriptRoot "out\app-list-diag-$stamp"
New-Item -ItemType Directory -Force -Path $outDir | Out-Null
$summary = Join-Path $outDir 'summary.md'
$state = @{ disabled = $false; suspended = $false; fault = $false }

function Write-Summary([string]$text) { Add-Content -Path $summary -Value $text -Encoding UTF8 }

$logTags = @('AppListDiag:I', 'AppScope:*', 'LayoutRepository:*', 'AndroidRuntime:E')

function Save-Log([string]$step) {
    $file = Join-Path $outDir "$step.txt"
    Invoke-Adb logcat -d -v threadtime -s @logTags | Out-File -FilePath $file -Encoding utf8
    Write-LogSummary $step $file
}

function Write-LogSummary([string]$step, [string]$file) {
    $hits = Select-String -Path $file -Pattern 'error|failed|count=0|missing=[1-9]|gone=[1-9]|seed: DB empty|apps flow end|remove rows|isPackageInstalled false|FATAL|uncaught' |
        ForEach-Object { $_.Line }
    Write-Summary "### $step"
    Write-Summary "Log: ``$step.txt`` ($((Get-Content $file).Count) dòng)"
    if ($hits) {
        Write-Summary '```'
        $hits | Select-Object -First 30 | ForEach-Object { Write-Summary $_ }
        Write-Summary '```'
    } else {
        Write-Summary '(không có dòng đáng chú ý)'
    }
    Write-Host "  -> lưu $file" -ForegroundColor DarkGray
}

function Ask([string]$step, [string]$question) {
    $ans = Read-Host "[$step] $question"
    Write-Summary "- Người kiểm: $question -> **$ans**"
    Write-Summary ''
}

function Start-Home {
    Invoke-Adb shell am start -n $homeActivity -a android.intent.action.MAIN -c android.intent.category.HOME | Out-Null
}

function Restart-Launcher {
    Invoke-Adb shell am force-stop $app | Out-Null
    Start-Sleep -Seconds 1
    Start-Home
    Start-Sleep -Seconds $WaitSec
}

function Set-Fault([string]$mode) {
    Invoke-Adb logcat -c
    Invoke-Adb shell am broadcast -f 32 -a gambi.global.os26launcher.AL_FAULT -p $app --es mode $mode | Out-Null
    Start-Sleep -Milliseconds 800
    $ok = Invoke-Adb logcat -d -s 'AppListDiag:I' | Select-String "fault armed mode=$mode"
    if (-not $ok) { Write-Warning "Không thấy 'fault armed mode=$mode': bản release, hoặc receiver chưa nhận. Ca này có thể không có lỗi giả lập." }
    $state.fault = ($mode -ne 'off')
}

function Bump-Package {
    # Bắn sự kiện package (tắt rồi bật lại app thử) để xem danh sách app có tự nạp lại không.
    Invoke-Adb shell pm disable-user --user 0 $Package | Out-Null
    $state.disabled = $true
    Start-Sleep -Seconds 2
    Invoke-Adb shell pm enable $Package | Out-Null
    $state.disabled = $false
    Start-Sleep -Seconds $WaitSec
}

function Ensure-Package {
    if ($script:Package) { return }
    Write-Host 'App thử (nên là app vô hại có icon trên Home). Các app cài thêm:'
    $list = Invoke-Adb shell pm list packages -3 | ForEach-Object { $_ -replace '^package:', '' } | Where-Object { $_ -ne $app } | Sort-Object
    $list | Select-Object -First 25 | ForEach-Object { Write-Host "  $_" }
    $script:Package = (Read-Host 'Nhập tên package app thử').Trim()
    if (-not $script:Package) { throw 'Cần -Package cho ca disable / suspend / empty / throw.' }
}

# ---- Các ca ----

function Run-Baseline {
    Write-Host '== baseline: khởi động lạnh bình thường' -ForegroundColor Cyan
    Invoke-Adb logcat -c
    Restart-Launcher
    Save-Log 'baseline'
    Ask 'baseline' 'Home hiện đủ icon, Thư viện đủ app? (y/n + ghi chú)'
}

function Run-Disable {
    Write-Host "== disable (ca C): tắt $Package" -ForegroundColor Cyan
    Invoke-Adb logcat -c
    Invoke-Adb shell pm disable-user --user 0 $Package | Out-Null
    $state.disabled = $true
    Start-Sleep -Seconds $WaitSec
    Save-Log 'disable-off'
    Ask 'disable-off' "Icon $Package biến mất, ô của nó để trống (các icon khác KHÔNG dồn)?"
    Invoke-Adb logcat -c
    Invoke-Adb shell pm enable $Package | Out-Null
    $state.disabled = $false
    Start-Sleep -Seconds $WaitSec
    Save-Log 'disable-on'
    Ask 'disable-on' "Bật lại: icon $Package về đúng ô cũ?"
}

function Run-Suspend {
    Write-Host "== suspend (ca C): tạm khóa $Package" -ForegroundColor Cyan
    Invoke-Adb logcat -c
    Invoke-Adb shell pm suspend $Package | Out-Null
    $state.suspended = $true
    Start-Sleep -Seconds $WaitSec
    Save-Log 'suspend-on'
    Ask 'suspend-on' "Icon $Package còn (xám / mờ) hay mất? Ô có giữ chỗ?"
    Invoke-Adb logcat -c
    Invoke-Adb shell pm unsuspend $Package | Out-Null
    $state.suspended = $false
    Start-Sleep -Seconds $WaitSec
    Save-Log 'suspend-off'
    Ask 'suspend-off' "Bỏ tạm khóa: icon $Package bình thường, đúng ô?"
}

function Run-Empty {
    Write-Host '== empty (ca B): lần nạp đầu trả danh sách rỗng' -ForegroundColor Cyan
    Set-Fault 'empty'
    Invoke-Adb logcat -c
    Restart-Launcher
    Save-Log 'empty'
    Ask 'empty' 'Home / Thư viện có đủ (từ ST Task 6b: tự đọc lại sau ~0,5 giây)? Có thấy trống thoáng qua không?'
    Invoke-Adb logcat -c
    Bump-Package
    Save-Log 'empty-recover'
    Ask 'empty-recover' "Sau khi tắt/bật ${Package}: Home có tự hiện lại đủ icon không?"
    Set-Fault 'off'
}

function Run-Throw {
    Write-Host '== throw (ca A): lần nạp đầu ném lỗi lạ' -ForegroundColor Cyan
    Set-Fault 'throw'
    Invoke-Adb logcat -c
    Restart-Launcher
    Save-Log 'throw'
    Ask 'throw' 'Home / Thư viện có tự hiện đủ sau vài giây không (từ ST Task 6b: luồng tự chạy lại)? Có crash không?'
    Invoke-Adb logcat -c
    Bump-Package
    Save-Log 'throw-bump'
    Ask 'throw-bump' "Sau khi tắt/bật ${Package}: Home vẫn đủ?"
    Set-Fault 'off'
    Invoke-Adb logcat -c
    Restart-Launcher
    Save-Log 'throw-restart'
    Ask 'throw-restart' 'Sau force-stop + mở lại: Home đủ icon?'
}

function Run-Reboot {
    for ($i = 1; $i -le $RebootCount; $i++) {
        Write-Host "== reboot $i/$RebootCount" -ForegroundColor Cyan
        Invoke-Adb reboot
        Start-Sleep -Seconds 5
        Invoke-Adb wait-for-device
        # Bộ đệm logcat của máy yếu nhỏ: lúc khởi động hệ thống ghi rất nhiều, đọc một lần sau khi mở khóa thì dòng của app đã bị đẩy mất
        # (lượt chạy 2026-11-30 trên Live 4: reboot-*.txt rỗng). Gắn logcat ghi liên tục ra file ngay khi máy có adb.
        $file = Join-Path $outDir "reboot-$i.txt"
        $errFile = Join-Path $outDir "reboot-$i.err.txt"
        $logArgs = @($adbArgs) + @('logcat', '-v', 'threadtime', '-s') + $logTags
        $logProc = Start-Process -FilePath 'adb.exe' -ArgumentList $logArgs -RedirectStandardOutput $file -RedirectStandardError $errFile -NoNewWindow -PassThru
        $deadline = (Get-Date).AddSeconds(240)
        do {
            Start-Sleep -Seconds 2
            $booted = $(try { (Invoke-Adb shell getprop sys.boot_completed 2>$null | Out-String).Trim() } catch { '' })
        } while ($booted -ne '1' -and (Get-Date) -lt $deadline)
        Write-Host '  Máy đã khởi động. MỞ KHÓA NGAY, chờ Home hiện xong rồi bấm Enter.' -ForegroundColor Yellow
        Read-Host '  Enter khi Home đã hiện' | Out-Null
        Start-Sleep -Seconds 5
        $launcherPid = (Invoke-Adb shell pidof $app | Out-String).Trim()
        Stop-Process -Id $logProc.Id -ErrorAction SilentlyContinue
        Start-Sleep -Milliseconds 500
        Write-LogSummary "reboot-$i" $file
        Write-Summary "- pid launcher sau khi mở khóa: '$launcherPid' (trống = tiến trình launcher không chạy)"
        Ask "reboot-$i" 'Home đủ icon? Thư viện đủ app? (ghi rõ nếu trống / thiếu, có tự về sau vài giây không)'
    }
}

# ---- Chạy ----

$devices = Invoke-Adb devices | Select-String '\tdevice$'
if (-not $devices) { throw 'Không thấy máy adb.' }
$sdk = (Invoke-Adb shell getprop ro.build.version.sdk | Out-String).Trim()
$model = (Invoke-Adb shell getprop ro.product.model | Out-String).Trim()
# Màn hình chính mặc định: resolve-activity chạy được từ Android 7 (cmd role get-role-holders không có trên Android 11).
$homeRole = $(try { ((Invoke-Adb shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME 2>$null) | Select-Object -Last 1 | Out-String).Trim() } catch { '' })
Write-Summary "# app-list-diag $stamp"
Write-Summary "Máy: $model (API $sdk). HOME mặc định: $homeRole. Kịch bản: $Scenario."
Write-Summary ''
if ($homeRole -and $homeRole -notmatch $app) { Write-Warning "Launcher chưa là màn hình chính mặc định ($homeRole)." }

$steps = if ($Scenario -eq 'all') { @('baseline', 'disable', 'suspend', 'empty', 'throw', 'reboot') } else { @($Scenario) }
if ($steps | Where-Object { $_ -in @('disable', 'suspend', 'empty', 'throw') }) { Ensure-Package }
if ($Package) { Write-Summary "App thử: $Package"; Write-Summary '' }

try {
    foreach ($s in $steps) {
        switch ($s) {
            'baseline' { Run-Baseline }
            'disable' { Run-Disable }
            'suspend' { Run-Suspend }
            'empty' { Run-Empty }
            'throw' { Run-Throw }
            'reboot' { Run-Reboot }
        }
    }
} finally {
    # Trả máy về như cũ dù bị ngắt giữa chừng.
    if ($state.fault) { Invoke-Adb shell am broadcast -f 32 -a gambi.global.os26launcher.AL_FAULT -p $app --es mode off | Out-Null }
    if ($state.disabled) { Invoke-Adb shell pm enable $Package | Out-Null }
    if ($state.suspended) { Invoke-Adb shell pm unsuspend $Package | Out-Null }
}

Write-Host ''
Write-Host "Xong. Gửi thư mục cho Claude: $outDir" -ForegroundColor Green
