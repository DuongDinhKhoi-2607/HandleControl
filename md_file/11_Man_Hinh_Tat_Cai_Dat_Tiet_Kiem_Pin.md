# Feature 11: Tạm dừng khi tắt màn hình · Lưu cài đặt cử chỉ · Tiết kiệm pin

**Ngày làm:** 2026-12-03
**Trạng thái:** Đã code xong, unit test pass (77/77). **Chưa test trên máy thật.**
**Chưa có giao diện** cho phần cài đặt (bước 2). Màn hình Cài đặt sẽ làm sau và gọi các hàm ở mục 2.3.

Thứ tự làm: (1) tắt màn hình → (2) lưu cài đặt → (3) tiết kiệm pin.

---

## 1. Tạm dừng khi tắt màn hình / khóa máy

### Vấn đề
Khi tắt màn hình, app đang mở cuối cùng (ví dụ TikTok) vẫn được tính là "đang ở trước", nên camera vẫn chạy và cử chỉ vẫn có thể thao tác trên màn hình khóa.

### Cách làm
- `AppGate` có thêm trạng thái **`SCREEN_OFF`**, ưu tiên cao nhất (cao hơn cả chế độ test và tắt lọc app).
- Service theo dõi 3 sự kiện hệ thống: `SCREEN_OFF`, `SCREEN_ON`, `USER_PRESENT` (đã mở khóa).
  - **Tắt màn hình** → **ngắt camera** (`unbind`), đèn báo camera tắt. Model AI vẫn giữ trong bộ nhớ để mở lại nhanh.
  - **Bật màn hình nhưng còn khóa** → vẫn dừng.
  - **Mở khóa** → bật lại camera, reset gesture engine (không có cử chỉ giữ dở), reset bộ đếm tự tắt.
  - Máy không đặt khóa màn hình có thể không gửi `USER_PRESENT`, nên sau `SCREEN_ON` service kiểm tra lại sau 1 giây.
- Thông báo hiện: *"Tạm dừng: màn hình tắt hoặc đang khóa (camera đã tắt)."*

### File
- [AppGate.kt](../app/src/main/java/com/khoi/handlecontrol/core/app/AppGate.kt): `Decision.SCREEN_OFF`, tham số `screenUsable`
- [HandControlForegroundService.kt](../app/src/main/java/com/khoi/handlecontrol/service/HandControlForegroundService.kt): `screenReceiver`, `updateScreenState()`, `bindCamera()` / `unbindCamera()`

---

## 2. Lưu cài đặt cử chỉ

### Vấn đề
Bảng cử chỉ → hành động, danh sách cử chỉ đang bật và độ nhạy đều viết cứng trong code. Muốn đổi thì phải build lại.

### Cách làm
**2.1. Dữ liệu** ([GestureSettings.kt](../app/src/main/java/com/khoi/handlecontrol/core/app/GestureSettings.kt))

| Trường | Ý nghĩa | Mặc định |
|---|---|---|
| `mapping` | Cử chỉ → hành động | `ActionMapper.DEFAULT_MAPPING` |
| `enabled` | Cử chỉ được nhận diện | Các tư thế giữ yên (vuốt tay đang tắt) |
| `sensitivity` | Thấp / Vừa / Cao | Vừa |

Lưu trong SharedPreferences bằng **tên enum** (`map_FIST = PLAY_PAUSE`). Nếu sau này đổi tên hoặc xóa một cử chỉ/hành động, giá trị cũ không đọc được sẽ tự về mặc định, app không bị crash.

**2.2. Độ nhạy** ([GestureTuning.kt](../app/src/main/java/com/khoi/handlecontrol/core/gesture/GestureTuning.kt))

| | Thấp | **Vừa** (đã tune) | Cao |
|---|---|---|---|
| Thời gian giữ tư thế | ×1.3 (650 ms) | 500 ms | ×0.75 (375 ms) |
| Giữ nắm tay (Play/Pause) | 1040 ms | 800 ms | 600 ms |
| Giữ ngón cái trái (Back) | 1300 ms | 1000 ms | 750 ms |
| Độ tin cậy tối thiểu | 0.80 | 0.70 | 0.60 |
| Quãng đường / tốc độ vuốt | ×1.15 | 1 | ×0.85 |

- **Không** đổi cooldown, vì cooldown dùng để chống một động tác bị tính 2 lần.
- Mức "Vừa" giữ **đúng y** các thông số hiện tại, nên hành vi đã test không đổi.
- Ở mọi mức, nắm tay vẫn phải giữ lâu hơn các tư thế khác (tay đi qua nắm tay trước khi thành Like / Back).

**2.3. Hàm cho màn hình Cài đặt sau này** ([ControlSettings.kt](../app/src/main/java/com/khoi/handlecontrol/core/app/ControlSettings.kt))

```kotlin
ControlSettings.gestureSettings          // StateFlow<GestureSettings>, dùng collectAsState()
ControlSettings.setAction(Gesture.FIST, ControlAction.MEDIA_PLAY_PAUSE)
ControlSettings.setGestureEnabled(Gesture.THUMB_LEFT, false)
ControlSettings.setSensitivity(Sensitivity.HIGH)
ControlSettings.resetGestureSettings()   // về mặc định
ControlSettings.autoStopMinutes          // StateFlow<Int>
ControlSettings.setAutoStopMinutes(15)   // 0 = không tự tắt
```

**2.4. Áp dụng ngay:** service theo dõi `gestureSettings` và đổi cấu hình engine + bảng hành động ngay khi người dùng chỉnh, **không cần tắt/bật lại**. Mỗi lần đổi đều reset engine.

---

## 3. Tiết kiệm pin

| # | Việc | Chi tiết |
|---|---|---|
| 3.1 | Cố định độ phân giải phân tích **640×480** | MediaPipe tự thu nhỏ ảnh về ~224 px, ảnh to hơn chỉ tốn thời gian copy. Trước đây dựa vào mặc định của CameraX, giờ ghi rõ trong code. |
| 3.2 | **Chế độ tiết kiệm** khi không thấy tay | Không thấy tay **3 giây** → chỉ phân tích ~**5 frame/giây** (1 frame / 200 ms). Thấy tay lại → chạy hết tốc độ ngay. Tay xuất hiện vẫn bị bắt trong ≤ 200 ms. Màn hình Điều khiển hiện `FPS: 5 (tiết kiệm pin)`. |
| 3.3 | **Tự tắt** khi lâu không thấy tay | Mặc định **10 phút** không thấy tay → tắt hẳn điều khiển, app hiện *"Đã tự tắt vì không thấy tay 10 phút"*. Thời gian tắt màn hình **không tính** (lúc đó camera đã tắt). Mở khóa máy thì đếm lại từ đầu. |

Lưu ý về 3.3: khi đang ở app **không** được chọn (ví dụ Chrome), app không phân tích frame nên cũng không thấy tay. Ở đó quá 10 phút thì điều khiển tự tắt. Đây là chủ ý, vì camera vẫn đang mở mà không làm gì.

---

## 4. Checklist test trên máy thật

| # | Làm | Kết quả mong đợi | Kết quả |
|---|---|---|---|
| 11.1 | Đang điều khiển trong TikTok, bấm nút nguồn tắt màn hình | Đèn báo camera (chấm xanh) tắt | [ ] |
| 11.2 | Màn hình đang khóa, đưa tay làm cử chỉ trước camera | **Không** làm gì | [ ] |
| 11.3 | Bật màn hình, mở khóa, quay lại TikTok | Camera bật lại, cử chỉ hoạt động, không cần bấm TURN ON | [ ] |
| 11.4 | Như 11.3 nhưng trên máy **không** đặt khóa màn hình | Cử chỉ hoạt động lại sau ~1 giây | [ ] |
| 11.5 | Tắt màn hình 15 phút rồi mở lại | Điều khiển vẫn đang chạy (không bị tự tắt) | [ ] |
| 11.6 | Bỏ tay ra 3 giây, xem màn hình Điều khiển | `FPS: ~5 (tiết kiệm pin)` | [ ] |
| 11.7 | Đưa tay vào lại | FPS lên lại bình thường, cử chỉ nhạy như cũ | [ ] |
| 11.8 | Để máy trong TikTok, không đưa tay 10 phút | Điều khiển tự tắt, thông báo biến mất, app báo "Đã tự tắt…" | [ ] |
| 11.9 | So sánh pin 30 phút với bản trước (mục 6.4 file 07) | Ít tốn pin hơn | …… % |
| 11.10 | Tắt / bật màn hình liên tục 10 lần | Không crash, camera vẫn bật lại được | [ ] |

Phần cài đặt cử chỉ (mục 2) giờ đã có giao diện ở tab **Cài đặt** ([GestureSettingsScreen.kt](../app/src/main/java/com/khoi/handlecontrol/ui/settings/GestureSettingsScreen.kt)). Test thêm:

| # | Bước | Kết quả mong đợi | Đạt |
|---|------|------------------|-----|
| 11.11 | Tab Cài đặt → đổi Nắm tay thành "Âm lượng +", mở TikTok, nắm tay | Âm lượng tăng, không Play/Pause | [ ] |
| 11.12 | Tắt cử chỉ "Like" rồi làm Like trong TikTok | Không có gì xảy ra | [ ] |
| 11.13 | Độ nhạy Cao / Thấp, đang bật điều khiển | Thời gian giữ ngắn / dài hơn rõ, không cần tắt bật lại | [ ] |
| 11.14 | Tắt app hẳn rồi mở lại | Các cài đặt vẫn còn | [ ] |
| 11.15 | Khôi phục mặc định | Bảng hành động, cử chỉ bật, độ nhạy về như cũ; thời gian tự tắt giữ nguyên | [ ] |

---

## 5. Việc còn lại / ý tưởng sau

- [x] **Màn hình Cài đặt cử chỉ** (giao diện): bảng cử chỉ → hành động, bật/tắt từng cử chỉ, độ nhạy, thời gian tự tắt.
- [ ] Ngắt camera luôn khi ở app không được chọn (hiện chỉ bỏ frame, camera vẫn mở). Đổi lại khi quay về TikTok sẽ trễ ~0.3–0.5 giây để mở camera. Cần đo xem có đáng không.
- [ ] Giảm FPS ngay từ phần cứng camera (`Camera2Interop`, `CONTROL_AE_TARGET_FPS_RANGE`) khi ở chế độ tiết kiệm. Hiện chỉ bỏ bớt frame, cảm biến vẫn chạy 30 fps.
- [ ] Gửi một thông báo riêng khi tự tắt, để người dùng biết vì sao cử chỉ ngừng hoạt động.

## 6. Ghi chú build

Gradle cần **JDK 25** (`gradle/gradle-daemon-jvm.properties`). Nếu không tải tự động được thì dùng JDK có sẵn trong Android Studio:

```powershell
$env:JAVA_HOME = "E:\Android Studio\jbr"
.\gradlew.bat "-Dorg.gradle.java.installations.paths=E:\Android Studio\jbr" :app:testDebugUnitTest :app:assembleDebug
```
