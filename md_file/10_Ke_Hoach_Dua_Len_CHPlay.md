# Feature 10: Kế hoạch đưa app lên CH Play (làm sau khi xong hết tính năng)

**Ngày ghi chú:** 2026-12-02
**Trạng thái:** Chưa làm. Mở lại file này khi các tính năng đã ổn định.

---

## 1. Vấn đề

Muốn dùng app thì phải bật **Trợ năng (Accessibility)** cho `HandControlAccessibilityService`, vì đó là cách duy nhất để app vuốt, chạm và Back trong app khác (`dispatchGesture`, `performGlobalAction`).

Hệ quả khi cài bằng file APK:

| Vấn đề | Nguyên nhân |
|---|---|
| App ngân hàng báo lỗi / không cho mở | Từ 2023 các ngân hàng VN chặn khi có app trợ năng **cài ngoài CH Play** đang bật (mã độc lừa đảo hay dùng quyền này) |
| Không bật được trợ năng, báo "Cài đặt bị hạn chế" | Android 13+ khóa quyền trợ năng với app cài từ APK. Phải vào Thông tin ứng dụng → ⋮ → "Cho phép cài đặt bị hạn chế" |

Lọc "chỉ hoạt động trong app được cho phép" (file 09) **không** giúp được: ngân hàng chỉ kiểm tra dịch vụ có đang bật hay không.

**Không lách cơ chế kiểm tra của ngân hàng.** Đây là bảo mật cố ý của họ.

## 2. Giải pháp

| # | Cách | Khi nào |
|---|---|---|
| 1 | Tự tắt trợ năng khi bấm "Dừng điều khiển" (`disableSelf()`) + phím tắt trợ năng để bật lại nhanh (giữ 2 nút âm lượng ~3 s hoặc nút trợ năng trên thanh điều hướng) | Tạm thời, trong lúc chưa lên CH Play. Hợp lệ với chính sách Google nên giữ lại luôn |
| 2 | Phát hành trên CH Play | Giải pháp chính. Nhiều ngân hàng chấp nhận app trợ năng cài từ CH Play, và hết lỗi "Cài đặt bị hạn chế" |
| 3 | Chế độ không cần trợ năng: chỉ âm lượng + Play/Pause bằng phím media | Tùy chọn cho người không muốn bật trợ năng |

## 3. Checklist phần code (làm trước khi phát hành)

- [ ] **Màn hình công bố rõ ràng (Prominent disclosure):** trước khi mở Cài đặt trợ năng, hiện màn hình nói rõ app dùng quyền này để làm gì, **không** đọc / thu thập / gửi nội dung màn hình, rồi người dùng bấm "Đồng ý". Thiếu màn hình này gần như chắc chắn bị Google từ chối.
- [ ] Mô tả dịch vụ (`accessibility_service_description` trong `strings.xml`) viết rõ mục đích.
- [ ] Xem lại `hand_control_accessibility_service.xml`: chỉ xin đúng quyền cần dùng (`canPerformGestures`, `typeWindowStateChanged` cho lọc app). Không xin `canRetrieveWindowContent` nếu không cần.
- [ ] Cách 1 ở mục 2: `disableSelf()` khi dừng, thêm `flagRequestAccessibilityButton`, hướng dẫn bật bằng phím tắt trên màn hình chính.
- [ ] Camera chỉ xử lý trên máy, không lưu / gửi ảnh. Ghi rõ điều này trong app và trong chính sách quyền riêng tư.
- [ ] `targetSdk` đạt mức Google Play yêu cầu tại thời điểm phát hành.
- [ ] Tạo **keystore** và ký bản release. Sao lưu keystore + mật khẩu cẩn thận (mất là không cập nhật app được nữa). Nên bật Play App Signing.
- [ ] Build **AAB** (`bundleRelease`) thay cho APK. APK debug hiện ~93 MB; AAB tách theo ABI nên sẽ nhẹ hơn. Cân nhắc bật R8 / shrink resources.
- [ ] Đổi `applicationId` nếu cần (đang là `com.khoi.handlecontrol`), tên app, icon chính thức.
- [ ] Gỡ / ẩn các màn hình spike, chế độ test khỏi bản release.

## 4. Checklist trên Play Console

- [ ] Tài khoản nhà phát triển Google Play (phí 25 USD, một lần).
- [ ] **Chính sách quyền riêng tư** (privacy policy) ở một đường link công khai.
- [ ] Khai báo **Accessibility API** trong mục App content: giải thích lý do dùng, kèm **video demo** quay cảnh app điều khiển bằng cử chỉ.
- [ ] Khai báo quyền Camera, quyền Foreground service (loại camera) và lý do.
- [ ] Mục Data safety: không thu thập dữ liệu.
- [ ] Tài khoản cá nhân mới: phải **test kín với ít nhất 12 người trong 14 ngày** rồi mới được phát hành chính thức. Chuẩn bị trước danh sách người test.
- [ ] Ảnh chụp màn hình, mô tả ngắn / dài, ảnh feature graphic.

## 5. Sau khi lên CH Play

- [ ] Test lại với các app ngân hàng hay dùng: bật trợ năng (bản cài từ CH Play) rồi mở app ngân hàng xem còn báo lỗi không.
- [ ] Ngân hàng nào vẫn chặn thì hướng dẫn người dùng tắt điều khiển trước khi mở app đó (cách 1).
