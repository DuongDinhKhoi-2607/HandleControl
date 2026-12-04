# Feature 14: Dọn dẹp Code, Resource & Dependency thừa

**Ngày thực hiện:** 2026-12-04  
**Mục tiêu:** Loại bỏ toàn bộ màn hình tạm/spike cũ, tài nguyên không còn sử dụng và các cảnh báo lint thừa trước khi tối ưu phát hành.

---

## 1. Các file & thư viện đã gỡ bỏ

### 1.1. Màn hình giao diện cũ & Spike (đã được thay thế hoàn toàn bởi UI Material 3 mới)
- `app/src/main/java/com/khoi/handlecontrol/ui/control/ControlScreen.kt`
- `app/src/main/java/com/khoi/handlecontrol/ui/control/AppFilterSection.kt` (và thư mục `ui/control/`)
- `app/src/main/java/com/khoi/handlecontrol/ui/settings/GestureSettingsScreen.kt`
- `app/src/main/java/com/khoi/handlecontrol/spike/AccessibilitySpikeScreen.kt`
- `app/src/main/java/com/khoi/handlecontrol/spike/CameraPreviewScreen.kt`
- `app/src/main/java/com/khoi/handlecontrol/spike/HandLandmarkOverlay.kt` (và thư mục `spike/`)

### 1.2. Resource thừa
- `app/src/main/res/drawable/ic_launcher_foreground.xml` (vector cũ đã thay bằng `drawable-nodpi/ic_launcher_art_foreground.png`).
- `app/src/main/res/values/colors.xml` (7 màu template mặc định `purple_200`..`white` không được dùng).
- Các thư mục legacy `mipmap-mdpi`, `mipmap-hdpi`, `mipmap-xhdpi`, `mipmap-xxhdpi`, `mipmap-xxxhdpi` (vì `minSdk = 29` — Android 10+ chỉ dùng adaptive icon trong `mipmap-anydpi/`, giúp xóa sạch cảnh báo `IconXmlAndPng`).

### 1.3. Dependency không còn dùng
- Gỡ `androidx-camera-view` (`PreviewView`) khỏi `gradle/libs.versions.toml` và `app/build.gradle.kts` (chỉ từng dùng ở `CameraPreviewScreen.kt`).

### 1.4. Sửa cảnh báo Lint nhỏ
- `app/src/main/AndroidManifest.xml`: bỏ thuộc tính thừa `android:label="@string/app_name"` trên `<activity android:name=".MainActivity">` (`RedundantLabel`).
- `app/src/main/java/com/khoi/handlecontrol/ui/components/HandControlComponents.kt`: đưa `modifier: Modifier = Modifier` lên làm tham số tùy chọn đầu tiên của `StatusDotLabel` (`ModifierParameter`).

---

## 2. Kết quả kiểm tra (Verification)

- **Lệnh chạy:** `.\gradlew.bat :app:testDebugUnitTest --rerun-tasks :app:lintDebug :app:assembleDebug`
- **Build:** **`BUILD SUCCESSFUL in 2m 34s`** (52 tasks executed).
- **Unit Tests:** **87/87 PASS** (`0` failures, `0` errors, `0` skipped).
- **Lint (`lintDebug`):** **0 errors**, giảm từ **32 → 19 warnings**:
  - `UnusedResources`: `8 → 0`
  - `IconXmlAndPng`: `2 → 0`
  - `RedundantLabel`: `1 → 0`
  - `ModifierParameter`: `1 → 0`
  - `GradleDependency`: `6 → 5`
  - *(Còn lại: 9 `UseKtx`, 5 `GradleDependency`, 3 `Aligned16KB`, 1 `AndroidGradlePluginVersion`, 1 `NewerVersionAvailable`.)*

