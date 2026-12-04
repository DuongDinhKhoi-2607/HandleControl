# Feature 13: Thiết kế & Triển khai Giao diện Jetpack Compose (Material Design 3)

**Ngày thực hiện:** 2026-12-03  
**Tham chiếu Plan:** `md_file/Plan.md` (đã cập nhật bỏ Flutter, dùng thuần Kotlin + Jetpack Compose Material Design 3)  
**Chuẩn áp dụng:** Material Design 3 (Android Jetpack Compose) + UI/UX Pro Max Guidelines (vector icons only, semantic color tokens, dark-mode contrast ≥ 4.5:1, touch target ≥ 48 dp, `LazyColumn` có `key`, `rememberSaveable`, `BackHandler`, safe-area edge-to-edge)

---

## 1. Cập nhật kiến trúc trong `Plan.md`

- Chuyển toàn bộ UI/App layer từ **Flutter/Dart + MethodChannel** sang **Kotlin + Jetpack Compose (Material Design 3)** giao tiếp trực tiếp với Android Core qua `StateFlow`.
- Cập nhật danh sách cử chỉ chính sang **9 cử chỉ giữ yên**, bổ sung `AppGate` (chỉ hoạt động trong app đã chọn, Chế độ Test, tự ngắt khi khóa màn hình), và nguyên tắc **100% Offline** (không có quyền `INTERNET` / `ACCESS_NETWORK_STATE`).

---

## 2. Design System — Material Design 3 Dark Theme

- **`gradle/libs.versions.toml` & `app/build.gradle.kts`**:
  - Thêm `androidx-compose-material-icons-extended` (từ Compose BOM) để dùng 100% vector icon chuẩn Material Rounded (không dùng emoji làm icon cấu trúc).
- **`app/src/main/java/com/khoi/handlecontrol/ui/theme/Color.kt`**:
  - Bảng màu Dark Slate Navy (`#0A1118`, `#101B26`, `#162433`, `#1C2E40`) kết hợp Luminous Cyan (`#38D4F5`, `onPrimary #042630`), Emerald Success (`#34D399`), Amber Warning (`#FBBF24`), Coral Error (`#F87171`).
- **`app/src/main/java/com/khoi/handlecontrol/ui/theme/Type.kt`**:
  - Scale Typography Material 3 rõ ràng (`headlineSmall` → `labelSmall`), giữ chữ nội dung/phụ đề dễ đọc ở khoảng cách 0.5–1.0 m.
- **`app/src/main/java/com/khoi/handlecontrol/ui/theme/Theme.kt`**:
  - Cấu hình đầy đủ `darkColorScheme` Material 3 + `LocalExtendedColors` (`success`, `warning`, `subtleBorder`) dùng tập trung qua `HandControlThemeTokens.extended`.

---

## 3. 4 Màn hình chính & Component tái sử dụng

### 3.1. Component dùng chung (`ui/components/HandControlComponents.kt`)
- `HandControlTopBar`: logo bàn tay + tiêu đề `Hand Control` + tên tab + nút icon `?` (48×48 dp) mở màn **Hướng dẫn & Hiệu chuẩn**.
- `GuideTopBar`, `SectionCard`, `StatusDotLabel`, `SectionGroupHeader`, `OfflinePrivacyBanner`.
- `AccessibilityDisclosureDialog`: **Popup Công bố quyền Trợ năng (Prominent Disclosure)** chuẩn Google Play — giải thích rõ mục đích dùng `AccessibilityService`, cam kết không đọc nội dung màn hình / không ghi phím bấm / 100% offline, trước khi mở Android Accessibility Settings.
- `OemBatteryGuideDialog`: hướng dẫn chống tắt nền cho Samsung, Xiaomi/POCO, OPPO, Vivo.
- `HandSkeletonIllustration`: hình vector Canvas bàn tay 21 khớp trong khung ngắm cyan (sáng lên khi phát hiện tay).

### 3.2. Tab 1 — Trang chủ (`ui/home/HomeScreen.kt`)
- **Hero Card:** Tiêu đề `Hand Control`, 1 dòng badge trạng thái rõ ràng (`Đang hoạt động` / `Chế độ Test trong app` / `Đã tắt` / `Tạm dừng`), 1 nút Bật/Tắt nổi bật (`Đang bật` / `Bật ngay`).
- **Thẻ Chế độ Test trực tiếp** (badge `Không lưu video`): hiển thị dáng tay đang nhận, thanh `LinearProgressIndicator` tiến độ giữ mượt (`animateFloatAsState`), FPS và 3 cử chỉ vừa nhận gần nhất (đọc từ `ControlStatus.testLog`).
- **3 thẻ trạng thái ngang:** `Camera`, `AI (Offline)`, `Trợ năng` (nhấn vào `Trợ năng` mở `AccessibilityDisclosureDialog`).
- **Thẻ Ứng dụng được phép:** Công tắc *"Chỉ hoạt động trong app đã chọn"*, danh sách chip app đã chọn (`FlowRow`), tên app mở gần nhất, và nút **"Chọn app"** mở `AllowedAppPickerDialog`.

### 3.3. Tab 2 — Cử chỉ (`ui/gestures/GesturesScreen.kt`)
- Hiển thị đầy đủ **9 cử chỉ giữ yên** chia 3 nhóm bằng `LazyColumn` có `key`:
  - **Nhóm Điều hướng (5 cử chỉ):** `2 ngón lên`, `2 ngón xuống`, `Ngón trỏ trái`, `Ngón trỏ phải`, `Ngón cái sang trái`.
  - **Nhóm Tương tác (2 cử chỉ):** `Like`, `Nắm tay` (icon nắm đấm vector).
  - **Nhóm Âm lượng (2 cử chỉ):** `Chỉ lên (Point Up)`, `Chỉ xuống (Point Down)`.
- Mỗi dòng hỗ trợ bấm vào tên hành động (kèm icon bút chì) để mở `ActionPickerDialog` đổi hành động, và `Switch` Material 3 bật/tắt tức thời.
- Có mục thu gọn **"Cử chỉ vuốt động (Thử nghiệm)"** (mặc định đóng) và banner **"100% Offline — Không có quyền Internet"** ở cuối.

### 3.4. Tab 3 — Cài đặt (`ui/settings/SettingsScreen.kt`)
- **Độ nhạy:** `SingleChoiceSegmentedButtonRow` (`Thấp` | `Vừa` | `Cao`).
- **Tiết kiệm pin:** `SingleChoiceSegmentedButtonRow` (`5 phút` | `10 phút` | `15 phút` | `Không`).
- **Quyền & Chống tắt nền:** Trạng thái `Quyền Camera` & `Dịch vụ Trợ năng` (`X/2 Đã cấp`), khung *Lưu ý công bố quyền*, và thẻ vàng *Hướng dẫn chống tắt nền (OEM)* có nút mở `OemBatteryGuideDialog`.
- **Khôi phục cài đặt gốc:** Nút nổi bật màu `errorContainer` kèm `AlertDialog` xác nhận.

### 3.5. Màn hình 4 — Hướng dẫn & Hiệu chuẩn (`ui/guide/GuideCalibrationScreen.kt`)
- Khung **Chế độ Test trực tiếp** với hình bàn tay 21 khớp (`HandSkeletonIllustration`), thanh tiến độ giữ (Hold `0%..100%`), phản hồi cử chỉ vừa nhận (và nút `Bật thử` nếu dịch vụ đang tắt).
- **Hướng dẫn 3 bước ngắn gọn:** Góc đặt máy (`75°–90°`), Khoảng cách (`0.5m–1.0m`), Thử cử chỉ thực tế (`Chế độ Test`).
- 2 nút cuối: **`Hoàn tất & Bắt đầu`** và **`Bỏ qua`**.

### 3.6. Điều hướng chính (`MainActivity.kt`)
- `Scaffold` Material 3 với `NavigationBar` 3 tab (**Trang chủ**, **Cử chỉ**, **Cài đặt**), `rememberSaveable` giữ tab khi xoay màn hình, `BackHandler` khi đang ở màn Hướng dẫn, và `enableEdgeToEdge` dark system bars.

---

## 4. Kết quả kiểm tra (Verification)

- **Lệnh chạy:** `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug`
- **Kết quả:** **`BUILD SUCCESSFUL in 52s`** — toàn bộ **87/87 unit tests PASS** (bao gồm `SecurityInvariantsTest`), APK mới đã đóng gói xong tại `app/build/outputs/apk/debug/app-debug.apk`.
- *(Ghi chú nhỏ: còn 3 compiler warning gợi ý chuyển `HelpOutline`, `VolumeUp`, `VolumeDown` sang `Icons.AutoMirrored.Rounded.*` — không ảnh hưởng hoạt động.)*

---

## 5. Cập nhật 2026-12-04: Thiết kế & Gắn App Icon (Avatar ứng dụng) theo ảnh artwork chính thức

Đã xuất và tích hợp bộ **App Icon & Logo TopBar** từ ảnh artwork **HAND CONTROL** (đã bo cắt bỏ viền đen 4 góc và căn gọn trong safe zone 70% để không bị launcher Android cắt chữ hay 4 nút chức năng):
- **`app/src/main/res/drawable-nodpi/ic_launcher_art_foreground.png`** (`432×432` ARGB): layer foreground cho Adaptive Icon.
- **`app/src/main/res/drawable/ic_launcher_background.xml`**: nền gradient xanh navy sâu `#030D26 → #05173D → #020B21` tiệp màu với viền ảnh artwork.
- **`app/src/main/res/mipmap-anydpi/ic_launcher.xml` & `ic_launcher_round.xml`**: trỏ `<foreground>` sang `ic_launcher_art_foreground` và giữ `<monochrome>` cho **Android 13+ Material You Themed Icons**.
- **`app/src/main/res/mipmap-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}/ic_launcher.png` & `ic_launcher_round.png`**: thay toàn bộ `.webp` robot Android cũ bằng PNG sắc nét từ artwork mới.
- **`app/src/main/res/drawable-nodpi/ic_app_logo.png`** (`256×256` ARGB) + **`ui/components/HandControlComponents.kt`**: đồng bộ logo góc trên trái `HandControlTopBar` với avatar mới và dọn sạch 3 cảnh báo `Icons.AutoMirrored.Rounded.*`.
- **Kiểm tra:** `.\gradlew.bat :app:assembleDebug` -> **`BUILD SUCCESSFUL in 21s`**.

