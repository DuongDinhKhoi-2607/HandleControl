# Hand Control — Plan.md

## 1. Mục tiêu

Xây dựng ứng dụng Android **Hand Control** hoàn toàn bằng **Kotlin + Jetpack Compose (Material Design 3)**, cho phép người dùng điều khiển điện thoại bằng cử chỉ tay từ xa mà không cần chạm màn hình.

Bộ cử chỉ chính (cử chỉ giữ yên ~0.5s–1.0s để giảm nhận nhầm):
- ✌️ 2 ngón lên (`TWO_UP`) → Video tiếp theo
- 👇 2 ngón xuống (`TWO_DOWN`) → Video trước
- 👈 Ngón trỏ trái (`POINT_LEFT`) → Vuốt sang trái
- 👉 Ngón trỏ phải (`POINT_RIGHT`) → Vuốt sang phải
- 👍 Like (`THUMB_UP`) → Thả tim / Double Tap
- ↩️ Ngón cái sang trái (`THUMB_LEFT`) → Quay lại (Back)
- ✊ Nắm tay (`FIST`) → Play/Pause
- ☝️ Chỉ lên (`POINT_UP`) → Tăng âm lượng
- 👇 Chỉ xuống (`POINT_DOWN`) → Giảm âm lượng

Nguyên tắc:
- Không cần đăng nhập.
- Không cần backend / Firebase.
- **100% Offline** (tước hoàn toàn quyền `INTERNET` & `ACCESS_NETWORK_STATE` khỏi APK).
- AI xử lý trực tiếp trên thiết bị (MediaPipe on-device).
- Khi tắt Hand Control hoặc khóa màn hình thì camera/AI/điều khiển từ xa phải dừng ngay.

---

## 2. Công nghệ

### Kotlin + Jetpack Compose (Material Design 3) — *đã thay thế Flutter*
Dùng cho UI & App layer (thuần Android, không cần MethodChannel):
- Material Design 3 Dark Theme (Slate Navy + Luminous Cyan)
- Trang chủ (Bật/Tắt, Chế độ Test trực tiếp, Trạng thái quyền, Lọc ứng dụng)
- Cử chỉ (9 cử chỉ chia 3 nhóm, đổi mapping, bật/tắt từng cử chỉ)
- Cài đặt (Độ nhạy 3 mức, Tiết kiệm pin / Tự tắt, Quyền & Hướng dẫn OEM, Khôi phục mặc định)
- Hướng dẫn & Hiệu chuẩn + Popup Công bố quyền Trợ năng (Prominent Disclosure)
- Local configuration (`SharedPreferences` qua `ControlSettings`)

### Kotlin Android Core
Dùng cho Android System:
- CameraX (`ImageAnalysis` 640×480, không lưu hình)
- MediaPipe (`HandLandmarker` on-device)
- Gesture Engine (State machine + 9 cử chỉ giữ yên + vuốt thử nghiệm)
- AppGate (Chỉ hoạt động trong app đã chọn, Chế độ Test, Tự ngắt khi tắt màn hình)
- Foreground Service (adaptive FPS + Auto-Stop)
- AccessibilityService (`dispatchGesture` / `GLOBAL_ACTION_BACK`, không đọc nội dung màn hình)
- AudioManager
- Android permissions

### AI
Ưu tiên:
- MediaPipe / MediaPipe Tasks
- On-device processing

Không gửi hình ảnh camera lên server nếu không cần thiết.

---

## 3. Kiến trúc

```text
               Jetpack Compose (Material 3 UI)
                          │
                          │ StateFlow / Direct Kotlin API
                          ▼
                   Kotlin Android Core
                          │
          ┌───────────────┼───────────────┐
          ▼               ▼               ▼
       CameraX        MediaPipe     Gesture Engine
          │               │               │
          └───────────────┼───────────────┘
                          ▼
               AppGate + Action Mapper
                          │
               ┌──────────┴──────────┐
               ▼                     ▼
     AccessibilityService       AudioManager
               │                     │
               └──────────┬──────────┘
                          ▼
                     Android System
                          │
          ┌───────────────┼───────────────┐
          ▼               ▼               ▼
        TikTok         YouTube        Facebook
```

**Nguyên tắc:** UI Jetpack Compose thuần Kotlin giao tiếp trực tiếp với Foreground Service & Settings qua `StateFlow` (đã loại bỏ lớp Flutter/MethodChannel trung gian để tối ưu hiệu năng, kích thước APK và độ ổn định).

---

## 4. Cấu trúc project

```text
LuotTuXa/
└── app/src/main/
    ├── assets/hand_landmarker.task
    ├── res/xml/hand_control_accessibility_service.xml
    ├── AndroidManifest.xml
    └── java/com/khoi/handlecontrol/
        ├── MainActivity.kt
        ├── core/
        │   ├── vision/HandLandmarkerHelper.kt
        │   ├── gesture/
        │   │   ├── Gesture.kt
        │   │   ├── StaticGestureClassifier.kt
        │   │   ├── GestureEngine.kt
        │   │   └── GestureTuning.kt
        │   ├── action/
        │   │   ├── ActionMapper.kt
        │   │   ├── ActionExecutor.kt
        │   │   └── VolumeController.kt
        │   └── app/
        │       ├── AppGate.kt
        │       ├── ControlSettings.kt
        │       ├── GestureSettings.kt
        │       └── OwnAppVisibility.kt
        ├── service/
        │   ├── HandControlAccessibilityService.kt
        │   └── HandControlForegroundService.kt
        └── ui/
            ├── theme/ (Color.kt, Type.kt, Theme.kt)
            ├── components/HandControlComponents.kt
            ├── home/HomeScreen.kt
            ├── gestures/GesturesScreen.kt
            ├── settings/SettingsScreen.kt
            └── guide/GuideCalibrationScreen.kt
```

---

# 5. Phase 0 — Spike / Proof of Concept

**Chưa làm UI Flutter.**

Mục tiêu kiểm chứng 3 rủi ro lớn:

1. Camera + AI có thể hoạt động khi người dùng chuyển sang app khác không?
2. AccessibilityService có thể thực hiện swipe/tap trên app thật không?
3. AI có nhận diện bàn tay ổn ở khoảng cách thực tế không?

### 5.1 Tạo project test

Android Studio:

```text
Project: HandControlSpike
Language: Kotlin
Minimum SDK: Android 10 / API 29
```

Chạy trên **điện thoại Android thật**.

### 5.2 CameraX

```text
Camera
   ↓
Camera Preview
```

Checklist:

```text
[ ] Xin quyền camera
[ ] Camera trước hoạt động
[ ] Preview ổn định
[ ] Không crash
[ ] Test lifecycle
```

### 5.3 MediaPipe

```text
Camera
   ↓
MediaPipe
   ↓
21 Hand Landmarks
```

Debug:

```text
Hand detected: YES
Landmarks: 21
FPS: XX
```

Checklist:

```text
[ ] Nhận diện bàn tay
[ ] Vẽ landmarks
[ ] Test tay trái
[ ] Test tay phải
[ ] Test background
```

### 5.4 Test khoảng cách

```text
0.5m
1.0m
1.5m
```

Test ánh sáng tốt/yếu.

| Khoảng cách | Detect | FPS | Ổn định |
|---|---|---|---|
| 0.5m | ? | ? | ? |
| 1.0m | ? | ? | ? |
| 1.5m | ? | ? | ? |

---

# 6. AccessibilityService Spike

Chưa cần AI.

Tạo các nút:

```text
[ TEST SWIPE UP ]
[ TEST SWIPE DOWN ]
[ TEST SWIPE LEFT ]
[ TEST SWIPE RIGHT ]
[ TEST TAP ]
[ TEST BACK ]
```

Luồng:

```text
Button
   ↓
AccessibilityService
   ↓
dispatchGesture()
   ↓
Android
```

Test trực tiếp:
- TikTok
- YouTube Shorts
- Facebook Reels

Checklist:

```text
[ ] Swipe
[ ] Tap
[ ] Back
[ ] Không crash
```

---

# 7. Volume Spike

Dùng Android AudioManager.

```text
[ VOLUME + ]
[ VOLUME - ]
```

Checklist:

```text
[ ] Volume +
[ ] Volume -
[ ] Không tăng/giảm liên tục ngoài ý muốn
```

---

# 8. Foreground Service Spike

```text
Hand Control
      ↓
Foreground Service
      ↓
Mở TikTok
      ↓
Camera / AI vẫn hoạt động
```

Checklist:

```text
[ ] Notification
[ ] Service không bị dừng ngay
[ ] Camera lifecycle ổn
[ ] Không crash
[ ] Có thể Stop Service
```

---

# 9. Definition of Done — Phase 0

Phase 0 PASS khi:

```text
[ ] Camera chạy ổn định
[ ] MediaPipe nhận diện tay
[ ] 21 landmarks hoạt động
[ ] Nhận diện ở khoảng cách thực tế
[ ] Accessibility swipe hoạt động
[ ] Accessibility tap hoạt động
[ ] Back hoạt động
[ ] Volume + hoạt động
[ ] Volume - hoạt động
[ ] Foreground Service hoạt động
[ ] Chuyển sang TikTok vẫn test được
[ ] Chuyển sang YouTube vẫn test được
[ ] Không crash nghiêm trọng
```

PASS → Phase 1.  
FAIL → xác định nguyên nhân → sửa → test lại.

---

# 10. Phase 1 — Gesture Engine

Gesture tĩnh:

```text
OPEN_PALM
POINT_UP
POINT_DOWN
```

Gesture động:

```text
SWIPE_LEFT
SWIPE_RIGHT
```

---

# 11. Gesture State Machine

```text
IDLE
 ↓
TRACKING
 ↓
ARMED
 ↓
CONFIRMING
 ↓
EXECUTE
 ↓
COOLDOWN
 ↓
IDLE
```

Mục tiêu:
- Giảm false trigger.
- Không thực hiện một gesture nhiều lần.
- Phân biệt gesture thật và chuyển động ngẫu nhiên.

---

# 12. Swipe Detection

```text
Start Position
      ↓
Tracking
      ↓
Distance
      ↓
Velocity
      ↓
Direction
      ↓
Swipe Confirmed
```

Thông số cần tune:

```text
minDistance
minVelocity
maxDuration
cooldown
```

---

# 13. Confidence

```text
confidence < 0.80
→ Ignore

confidence >= 0.80
→ Process
```

Cho phép chỉnh trong Settings sau này.

---

# 14. Phase 2 — Action Mapper

```text
Gesture
   ↓
Action Mapper
   ↓
Action
```

MVP:

```text
SWIPE_RIGHT → NEXT
SWIPE_LEFT  → PREVIOUS
OPEN_PALM   → PLAY_PAUSE
POINT_UP    → VOLUME_UP
POINT_DOWN  → VOLUME_DOWN
```

Không hard-code riêng cho TikTok.

---

# 15. Phase 3 — Android Control

## AccessibilityService

```text
NEXT
PREVIOUS
PLAY_PAUSE
SWIPE_UP
SWIPE_DOWN
SWIPE_LEFT
SWIPE_RIGHT
CLICK
BACK
SCROLL_UP
SCROLL_DOWN
```

## AudioManager

```text
VOLUME_UP
VOLUME_DOWN
```

---

# 16. Phase 4 — Jetpack Compose UI (Material Design 3) — *đã bỏ Flutter*

Quyết định kỹ thuật: giữ toàn bộ ứng dụng thuần **Kotlin + Jetpack Compose (Material Design 3)** thay vì tích hợp Flutter, giúp loại bỏ overhead MethodChannel, giảm dung lượng APK và tận dụng trực tiếp `StateFlow` từ `HandControlForegroundService`, `HandControlAccessibilityService` và `ControlSettings`.

4 màn hình chính:
- **Trang chủ (`HomeScreen`)**: Hero Bật/Tắt, Chế độ Test trực tiếp, 3 thẻ trạng thái (Camera, AI Offline, Trợ năng), Ứng dụng được phép.
- **Cử chỉ (`GesturesScreen`)**: 9 cử chỉ giữ yên chia 3 nhóm (Điều hướng, Tương tác, Âm lượng), đổi hành động, bật/tắt từng cử chỉ, banner 100% Offline.
- **Cài đặt (`SettingsScreen`)**: Độ nhạy 3 mức (`Thấp / Vừa / Cao`), Tiết kiệm pin (`5 / 10 / 15 phút / Không`), Quyền & Hướng dẫn chống tắt nền OEM, Khôi phục cài đặt gốc.
- **Hướng dẫn & Hiệu chuẩn (`GuideCalibrationScreen`)**: Chế độ Test trực tiếp + hình bàn tay 21 khớp + thanh giữ + hướng dẫn 3 bước ngắn gọn.

---

# 17. Giao tiếp UI ↔ Android Core (StateFlow thay cho MethodChannel)

Không còn cần `MethodChannel`. Compose UI đọc trạng thái trực tiếp qua `StateFlow`:
- `HandControlForegroundService.status` (`ControlStatus`)
- `HandControlAccessibilityService.isConnected` & `foregroundPackage`
- `ControlSettings.filterEnabled`, `allowedApps`, `gestureSettings`, `autoStopMinutes`

Điều khiển trực tiếp qua các hàm Kotlin:
- `HandControlForegroundService.start(context)` / `stop(context)`
- `ControlSettings.setAction(...)`, `setGestureEnabled(...)`, `setSensitivity(...)`, `setAutoStopMinutes(...)`, `setAppAllowed(...)`

---

# 18. Phase 5 — Foreground Service hoàn chỉnh

Bật:

```text
OFF
 ↓
START
 ↓
Permission Check
 ↓
Foreground Service
 ↓
AI ACTIVE
 ↓
Accessibility ACTIVE
```

Tắt:

```text
OFF
 ↓
Stop AI
 ↓
Stop Camera
 ↓
Stop Control
 ↓
Update Notification
```

Notification phải có trạng thái rõ ràng và cách tắt nhanh.

---

# 19. Phase 6 — Flutter UI

## Home

```text
HAND CONTROL

● ACTIVE

Camera
ON

AI
ON

Accessibility
ON

[ TURN OFF ]

Gesture Settings
```

## OFF

```text
HAND CONTROL

○ OFF

[ TURN ON ]
```

## Gesture Settings

```text
Swipe Right
→ Next Video

Swipe Left
→ Previous Video

Open Palm
→ Play / Pause

Point Up
→ Volume +

Point Down
→ Volume -
```

---

# 20. Phase 7 — Local Settings

Lưu local:

```text
Gesture Mapping
Confidence
Cooldown
Sensitivity
Selected Camera
Enable/Disable Gesture
```

Không cần tài khoản.

---

# 21. Phase 8 — Testing

## AI

```text
[ ] 0.5m
[ ] 1.0m
[ ] 1.5m
[ ] Ánh sáng mạnh
[ ] Ánh sáng yếu
[ ] Tay trái
[ ] Tay phải
[ ] Background phức tạp
```

## Gesture

Đo:

```text
Accuracy
False Positive
False Negative
Response Time
False Trigger / Hour
```

## Android

```text
[ ] TikTok
[ ] YouTube
[ ] Facebook
[ ] Instagram
[ ] Chrome
```

---

# 22. Battery / Performance

Theo dõi:

```text
CPU
RAM
FPS
Battery
Temperature
```

Tối ưu:

```text
Camera resolution
Inference FPS
Model size
Frame skipping
Lifecycle
```

---

# 23. Android OEM Testing

Ưu tiên:

```text
Samsung
Xiaomi
OPPO
Vivo
```

Kiểm tra:

```text
[ ] Battery optimization
[ ] Background service kill
[ ] Camera restrictions
[ ] Accessibility behavior
[ ] Notification behavior
```

---

# 24. Privacy

Ưu tiên:

```text
Camera
   ↓
On-device AI
   ↓
Gesture
```

Không:

```text
Camera
   ↓
Internet
   ↓
Server
```

Không lưu ảnh/video camera nếu không cần thiết.

Phải giải thích rõ việc sử dụng camera và quyền Accessibility.

---

# 25. MVP Scope

```text
Kotlin + Jetpack Compose (Material Design 3)
+
CameraX
+
MediaPipe (100% On-device, Offline)
+
9 Cử chỉ giữ yên (có thể đổi mapping)
+
AppGate (Lọc ứng dụng + Chế độ Test + Tắt khi khóa máy)
+
AccessibilityService
+
AudioManager
+
Foreground Service (Adaptive FPS + Auto-Stop)
+
Local Settings (SharedPreferences)
```

Không cần:

```text
Login
Backend
Firebase
Cloud AI
Account
Social
```

---

# 26. MVP Definition of Done

```text
[ ] Cài app Android
[ ] Mở app
[ ] Bật Hand Control
[ ] Camera hoạt động
[ ] AI nhận diện tay
[ ] Swipe Right → Next
[ ] Swipe Left → Previous
[ ] Open Palm → Play/Pause
[ ] Point Up → Volume+
[ ] Point Down → Volume-
[ ] Chuyển sang TikTok
[ ] Gesture vẫn hoạt động
[ ] Chuyển sang YouTube
[ ] Gesture vẫn hoạt động
[ ] Tắt Hand Control
[ ] Camera/AI/control dừng
```

---

# 27. Roadmap thực tế

```text
PHASE 0
Android Kotlin Spike
        ↓
CameraX
        ↓
MediaPipe
        ↓
Accessibility
        ↓
AudioManager
        ↓
Foreground Service
        ↓
PASS / FAIL
```

```text
PHASE 1
Gesture Engine
        ↓
5 Gestures
        ↓
State Machine
        ↓
Cooldown
        ↓
Confidence
```

```text
PHASE 2
Action Mapper
        ↓
Gesture → Action
```

```text
PHASE 3
Android Control hoàn chỉnh
        ↓
Accessibility + Audio
```

```text
PHASE 4
Jetpack Compose UI (Material Design 3)
        ↓
Home + Gestures + Settings + Guide + Prominent Disclosure
```

```text
PHASE 5
Optimization
        ↓
Battery + FPS + OEM
```

```text
PHASE 6
Release
        ↓
Testing
        ↓
Privacy
        ↓
Store
```

---

# 28. Việc cần làm NGAY BÂY GIỜ

**Không làm toàn bộ project cùng lúc.**

### STEP 1
Tạo:

```text
HandControlSpike
```

bằng:

```text
Kotlin
Android Studio
```

### STEP 2
Chạy trên điện thoại Android thật.

### STEP 3
Làm CameraX.

Kết quả:

```text
Camera Preview
```

### STEP 4
Sau khi camera OK:

```text
MediaPipe
→ 21 landmarks
```

### STEP 5
Sau đó:

```text
AccessibilityService
```

### STEP 6
Cuối cùng:

```text
Flutter UI
```

**Không làm UI Flutter trước khi Phase 0 chứng minh được core Android hoạt động.**

---

# 29. Nguyên tắc

1. Kiểm chứng rủi ro trước khi làm UI.
2. Jetpack Compose (Material Design 3) là UI layer.
3. Kotlin Core là Android system/AI layer (không dùng Flutter).
4. AI ưu tiên chạy local.
5. Không cần tài khoản.
6. Không cần backend.
7. Không gửi camera lên server.
8. Gesture phải có state machine.
9. Gesture phải có cooldown.
10. Phải đo false trigger.
11. Phải test trên điện thoại thật.
12. Phải test nhiều Android OEM.
13. Accessibility phải được dùng đúng mục đích và tuân thủ chính sách nền tảng.
14. Mỗi layer độc lập để dễ thay AI model về sau.

---

# 30. Mục tiêu cuối cùng

```text
Người dùng
    │
    │ 🖐️
    ▼
Camera
    │
    ▼
On-device AI
    │
    ▼
Gesture Engine
    │
    ▼
Action Mapper
    │
    ▼
Android System
    │
    ├── TikTok
    ├── YouTube
    ├── Facebook
    ├── Instagram
    └── App khác
```

> **Hand Control** là ứng dụng giúp người dùng tương tác với điện thoại bằng cử chỉ tay trong những tình huống không thể hoặc không tiện chạm vào màn hình.
