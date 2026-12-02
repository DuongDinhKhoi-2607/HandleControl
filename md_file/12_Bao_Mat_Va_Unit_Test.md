# Feature 12: Kiểm tra & Gia cố Bảo mật + Unit Test Bảo mật

**Ngày thực hiện:** 2026-12-03  
**Tham chiếu Plan:** `md_file/Plan.md` — Mục `24. Privacy` & `md_file/10_Ke_Hoach_Dua_Len_CHPlay.md`

---

## 1. Kết quả rà soát bảo mật & quyền riêng tư

### Những cơ chế bảo mật đã làm tốt sẵn
- **Không đọc nội dung màn hình:** `hand_control_accessibility_service.xml` không bật `canRetrieveWindowContent`, chỉ nghe `typeWindowStateChanged` (không nghe `typeViewTextChanged` hay `typeNotificationStateChanged`).
- **Component được khóa nội bộ:** Cả `HandControlForegroundService` và `HandControlAccessibilityService` đều `android:exported="false"`; `BroadcastReceiver` theo dõi màn hình đăng ký với `RECEIVER_NOT_EXPORTED`; toàn bộ `PendingIntent` trong thông báo đều dùng `FLAG_IMMUTABLE`.
- **Fail-closed khi màn hình khóa / ngoài app đã chọn:** Khi màn hình tắt/khóa (`SCREEN_OFF`), camera được `unbindCamera()` ngay lập tức và `AppGate` luôn chặn mọi nhận diện bất kể các cài đặt khác; khi ở chính app (`TEST`) không thực thi hành động; có tự động tắt (`autoStopMinutes`).
- **Xử lý hoàn toàn trên thiết bị:** Không có code gọi HTTP/Socket, không lưu ảnh/video camera ra bộ nhớ.

### Các lỗ hổng / điểm yếu phát hiện được & đã xử lý

| # | Phát hiện | Rủi ro | Cách đã xử lý |
|---|---|---|---|
| 1 | Thư viện `mediapipe:tasks-vision` âm thầm kéo theo `com.google.android.datatransport`, tự chèn `INTERNET`, `ACCESS_NETWORK_STATE` và scheduler gửi telemetry vào **merged `AndroidManifest.xml`** | APK bị gắn quyền mạng trái với cam kết "100% offline", gây lo ngại khi app có quyền Camera + Accessibility | Thêm `tools:node="remove"` trong `app/src/main/AndroidManifest.xml` cho `INTERNET`, `ACCESS_NETWORK_STATE`, `JobInfoSchedulerService`, `AlarmManagerSchedulerBroadcastReceiver` |
| 2 | `android:allowBackup="true"` với `backup_rules.xml` & `data_extraction_rules.xml` rỗng | `SharedPreferences` (`control_settings`) có thể bị sao lưu/trích xuất ngoài ý muốn | Đổi `android:allowBackup="false"` trong `AndroidManifest.xml` |
| 3 | `HandControlForegroundService.startCamera()` chỉ kiểm tra `if (stopping)` trong callback `ProcessCameraProvider` | Nếu tắt rồi bật lại nhanh trước khi callback cũ chạy, callback cũ có thể bind chồng lên session mới | Siết thành `if (stopping || landmarker !== helper) return@addListener`; bọc an toàn `stop()` khi service chưa chạy hoặc bị `IllegalStateException` |
| 4 | `StaticGestureClassifier.isWholeHandInFrame()` chưa kiểm tra tường minh `isFinite()` cho tọa độ landmark | Tọa độ `NaN`/`Infinity` vượt qua phép so sánh `< -margin` và `> 1 + margin` | Thêm kiểm tra `p.x.isFinite() && p.y.isFinite()` và `size.isFinite()` |

---

## 2. Bộ Unit Test Bảo mật mới (`SecurityInvariantsTest.kt`)

Tạo mới `app/src/test/java/com/khoi/handlecontrol/security/SecurityInvariantsTest.kt` gồm **10 unit tests** để khóa chặt các nguyên tắc bảo mật (ngăn vô tình phá vỡ ở các lần sửa sau):

1. `manifest_strips_network_permissions_and_disables_backup` (kiểm tra cả nguồn `AndroidManifest.xml` lẫn **merged manifest** trong `build/intermediates/merged_manifests/...`).
2. `manifest_requests_only_minimal_permissions` (khóa chặt chỉ 4 quyền: `CAMERA`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_CAMERA`, `POST_NOTIFICATIONS`).
3. `manifest_keeps_services_non_exported_and_protected`.
4. `accessibility_config_cannot_read_window_content_or_keystrokes`.
5. `app_gate_always_blocks_when_screen_off_or_locked` (kiểm tra toàn bộ 16 tổ hợp đầu vào khi `screenUsable = false`).
6. `app_gate_never_executes_on_own_app_even_if_allowlisted`.
7. `default_allowed_apps_exclude_sensitive_and_system_apps` (ngân hàng, ví điện tử, Settings, SystemUI, chính app).
8. `gesture_settings_decode_survives_malformed_and_hostile_input`.
9. `gesture_engine_survives_nan_infinity_and_corrupted_frames_without_firing`.
10. `gesture_engine_handles_non_monotonic_timestamps_safely`.

---

## 3. Kết quả kiểm tra (Verification)

- **Lệnh chạy:** `.\gradlew.bat :app:processDebugManifest :app:testDebugUnitTest --rerun-tasks :app:assembleDebug`
- **Kết quả build:** **`BUILD SUCCESSFUL in 45s`**
- **Merged `AndroidManifest.xml`:** Đã xác nhận **không còn** `android.permission.INTERNET`, `android.permission.ACCESS_NETWORK_STATE`, `JobInfoSchedulerService`, `AlarmManagerSchedulerBroadcastReceiver`, và `android:allowBackup="false"`.
- **Tổng kết Unit Tests: 87/87 PASS** (`0` failures, `0` errors, `0` skipped):
  - `GestureEngineTest`: 51/51
  - `AppGateTest`: 11/11
  - `SecurityInvariantsTest`: 10/10
  - `GestureSettingsTest`: 5/5
  - `GestureTuningTest`: 5/5
  - `ActionMapperTest`: 4/4
  - `ExampleUnitTest`: 1/1

---

## 4. Lưu ý test thực tế sau bản vá này

Cần cài lại bản APK mới lên điện thoại thật và chạy thử **TURN ON** để xác nhận MediaPipe vẫn khởi tạo & chạy mượt khi đã tước quyền `INTERNET` + tắt `datatransport` scheduler (không phát sinh ngoại lệ nào trong `logcat`).

