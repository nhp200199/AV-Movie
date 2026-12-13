# Plan: Cơ chế Phân quyền VIP (`VipFeature` + `VipGate`) & Khóa Đổi Theme + Ẩn Góp Ý cho Bản Release Đầu

## 1. Goal & Approach

Xây dựng nền tảng phân quyền **VIP** gọn nhẹ, dễ mở rộng cho **AV-Movie** dựa trên 1 cờ bật/tắt compile-time (`VIP_ENABLED`, mặc định `false` cho bản Release 1), đồng thời áp dụng ngay cho tính năng **Đổi Theme** (`VipFeature.THEME_SWITCHING`) và thêm cờ độc lập `FEEDBACK_ENABLED` (mặc định `false`) để ẩn mục **Góp ý** ở `SettingScreen`.

Khi phát triển tính năng VIP thực tế (Google Play Billing / Backend) trong tương lai, chỉ cần thay thế `VipRepositoryImp` và thêm entry vào `VipFeature` — toàn bộ màn hình, `ThemeRepositoryImp`, và các component bọc bằng `VipGate` sẽ hoạt động ngay mà không cần sửa cấu trúc UI.

### Approach Summary

1. **Mô hình phân quyền VIP 2 lớp thuần Kotlin (`domain/`):**
   - `domain/model/VipFeature.kt`:
     ```kotlin
     enum class VipFeature {
         THEME_SWITCHING
     }
     ```
     *(Sau này bổ sung thêm các quyền như `VIP_UI_COMPONENTS`, `CUSTOM_PLAYER_UI`, ... chỉ cần thêm giá trị vào enum.)*
   - `domain/model/VipAccessState.kt`:
     ```kotlin
     data class VipAccessState(
         val isVip: Boolean = false,
         val grantedFeatures: Set<VipFeature> = emptySet()
     ) {
         fun hasAccess(feature: VipFeature): Boolean = feature in grantedFeatures
     }
     ```
   - `domain/repository/VipRepository.kt`:
     - `val isVip: StateFlow<Boolean>`
     - `val accessState: StateFlow<VipAccessState>`
     - `fun hasAccess(feature: VipFeature): Boolean`
     - `fun observeAccess(feature: VipFeature): Flow<Boolean>`

2. **Nguồn cấu hình compile-time đơn giản (`app/build.gradle` + `data/repository/VipRepositoryImp.kt` + `core/config/AppFeatureFlags.kt`):**
   - Trong `app/build.gradle` (`defaultConfig`), đọc từ `local.properties` theo đúng mẫu `readLocalProp` hiện có, mặc định **`false`**:
     - `buildConfigField("boolean", "VIP_ENABLED", ...)` (mặc định `false`; dev có thể bật tạm bằng `VIP_ENABLED=true` trong `local.properties` khi muốn test chế độ VIP).
     - `buildConfigField("boolean", "FEEDBACK_ENABLED", ...)` (mặc định `false`; cờ độc lập hoàn toàn với VIP cho mục Góp ý).
   - **Không thêm UI debug toggle** nào trong app.
   - `data/repository/VipRepositoryImp.kt` (`@Singleton` bind qua `RepositoryModule`):
     - Nhận `initialVipEnabled: Boolean` (DI cung cấp `BuildConfig.VIP_ENABLED`).
     - Khi `isVip == true` → `grantedFeatures = VipFeature.entries.toSet()`; khi `isVip == false` → `grantedFeatures = emptySet()`.
     - Cung cấp thêm `VipRepositoryImp(isVip = ...)` cho unit tests.
   - `domain/config/AppFeatureFlags.kt` (interface thuần Kotlin: `val isFeedbackEnabled: Boolean`) + `data/config/BuildConfigFeatureFlags.kt` (đọc `BuildConfig.FEEDBACK_ENABLED`, bind qua `RepositoryModule`) giúp `SettingViewModel` test được 100% bằng Fake mà không phụ thuộc `BuildConfig`.

3. **Ép & Reset Theme trong `SharedPreferences` khi không có quyền VIP (`ThemeRepositoryImp.kt`):**
   - `ThemeRepositoryImp` inject `SharedPreferences` + `VipRepository` (tuân thủ `AGENTS.md`: `data` phụ thuộc `domain`).
   - Lúc khởi tạo (`init`):
     - Kiểm tra `vipRepository.hasAccess(VipFeature.THEME_SWITCHING)`.
     - Nếu **không có quyền VIP**: **ghi đè/reset luôn `SharedPreferences` (`KEY_APP_THEME_MODE`) về `AppThemeMode.DEFAULT` (`"light"`)** nếu giá trị cũ khác `"light"` (hoặc chưa chuẩn), và giữ `_currentThemeMode.value = AppThemeMode.LIGHT`.
     - Nếu **có quyền VIP**: đọc giá trị đã lưu như hiện tại (`LIGHT` / `DARK` / `SYSTEM`).
   - Trong `setThemeMode(themeMode)`:
     - Nếu `!vipRepository.hasAccess(VipFeature.THEME_SWITCHING)` → bỏ qua (không cho đổi, đảm bảo luôn là `LIGHT`).
   - Bổ sung hàm `enforceEntitlement()` (gọi trong `init` và có thể gắn reactive khi `VipRepository` chuyển thành động sau này) để khi VIP hết hạn lập tức reset `SharedPreferences` và `_currentThemeMode` về `AppThemeMode.LIGHT`.
   - `MainActivity` đọc `themeRepository.currentThemeMode` → tự động hiển thị giao diện **Sáng** và gửi đúng `AnalyticsEvent.AppOpen(themeMode = "light")` + user property `theme_mode = "light"` khi không có VIP.

4. **Helper Compose dùng chung cho UI VIP tương lai (`presentation/components/VipGate.kt` + `MainActivity.kt`):**
   - `LocalVipAccess = staticCompositionLocalOf { VipAccessState() }` cung cấp tại `MainActivity` qua `CompositionLocalProvider(LocalAnalyticsTracker provides analyticsTracker, LocalVipAccess provides vipAccess)`.
   - Composable `VipGate`:
     ```kotlin
     @Composable
     fun VipGate(
         feature: VipFeature,
         freeContent: @Composable () -> Unit = {},
         vipContent: @Composable () -> Unit
     )
     ```
     - Tự đọc `LocalVipAccess.current.hasAccess(feature)` → render `vipContent()` nếu có quyền VIP, ngược lại render `freeContent()`.
     - Phục vụ trực tiếp cả 2 trường hợp sau này: ẩn/hiện tính năng VIP (`freeContent = {}`) và hiển thị UI component khác giữa user VIP vs user thường (`vipContent` vs `freeContent`).

5. **Cập nhật `SettingViewModel` & `SettingScreen`:**
   - `SettingViewModel`:
     - Inject thêm `VipRepository` và `AppFeatureFlags` (có default cho constructor nội bộ để dễ test).
     - Expose `canChangeTheme: StateFlow<Boolean>` (từ `vipRepository.observeAccess(VipFeature.THEME_SWITCHING)`) và `isFeedbackEnabled: Boolean` (từ `appFeatureFlags.isFeedbackEnabled`).
     - Trong `onThemeModeSelected(themeMode)`: guard `if (!vipRepository.hasAccess(VipFeature.THEME_SWITCHING)) return` để không ghi theme và không bắn analytics event giả khi không có VIP.
   - `SettingScreen`:
     - Nhận thêm `canChangeTheme: Boolean = false` và `showFeedback: Boolean = false`.
     - **Bố cục section linh hoạt theo yêu cầu:**
       - Khi **`showFeedback == false`** (mặc định Release 1): **gom tất cả các item đang hiển thị vào 1 `SettingsSectionCard` duy nhất** (ngăn cách bằng `HorizontalDivider`):
         - `canChangeTheme == false` (Release 1 mặc định): **2 item** (`Ngôn ngữ`, `Phiên bản ứng dụng`).
         - `canChangeTheme == true` (khi bật `VIP_ENABLED=true`): **3 item** (`Ngôn ngữ`, `Giao diện`, `Phiên bản ứng dụng`).
       - Khi **`showFeedback == true`**: giữ bố cục **2 `SettingsSectionCard`** như gốc (`[Ngôn ngữ (+ Giao diện nếu VIP)]` và `[Góp ý, Phiên bản ứng dụng]`), giữ nguyên mã item `Góp ý` trong code.
     - Không mở `ThemePickerBottomSheet` khi `!canChangeTheme`.
     - Cập nhật `@Preview` cho cả trạng thái Free (Release 1 — 1 section 2 item) và VIP (có mục Đổi Theme).

### Locked Decisions (từ phiên `/grill-me`)
- **D1 (Release 1 Behavior):** Ẩn mục Đổi Theme, ép giao diện Sáng (`LIGHT`), ẩn mục Góp ý, gom 2 item còn lại (`Ngôn ngữ`, `Phiên bản ứng dụng`) thành 1 section duy nhất.
- **D2 (Domain Model):** Mô hình 2 lớp `enum VipFeature` + `VipRepository` (`isVip`, `accessState`, `hasAccess`, `observeAccess`).
- **D3 (Toggle Mechanism):** Chỉ dùng cờ compile-time qua `BuildConfig` / `local.properties` (`VIP_ENABLED=false`, `FEEDBACK_ENABLED=false`), không thêm UI debug toggle.
- **D4 (Non-VIP Theme Handling):** Ghi đè/reset luôn `SharedPreferences` về Sáng (`AppThemeMode.LIGHT`) ngay khi user không có quyền `THEME_SWITCHING`.
- **D5 (Reusable Compose Gate):** Tạo sẵn `LocalVipAccess` + `VipGate(feature, freeContent, vipContent)` tại `presentation/components/VipGate.kt` và cung cấp ở `MainActivity`.
- **D6 (Feedback Item):** Giữ code mục Góp ý trong `SettingScreen` nhưng ẩn bằng cờ độc lập `FEEDBACK_ENABLED` (không liên quan VIP); khi ẩn thì gom các item còn lại thành 1 section.

---

## 2. Requirements (`R1..R7`)

| ID | Requirement | Source |
|---|---|---|
| **R1** | Xây dựng kiến trúc VIP 2 lớp thuần Kotlin ở `domain/`: `VipFeature` (`THEME_SWITCHING`) + `VipAccessState` + `VipRepository` để sau này mở rộng thêm nhiều tính năng VIP mà không sửa UI. | User request + D2 |
| **R2** | Cơ chế bật/tắt đơn giản bằng cờ compile-time `BuildConfig.VIP_ENABLED` (đọc từ `local.properties`, mặc định `false` cho bản Release 1), không thêm UI debug toggle. | User request + D3 |
| **R3** | Khi không có quyền `VipFeature.THEME_SWITCHING`: ẩn mục **Giao diện** trong `SettingScreen`, chặn `setThemeMode`, và **reset/ghi đè luôn `SharedPreferences`** về `AppThemeMode.LIGHT`. | User request + D1, D4 |
| **R4** | Khi bật `VIP_ENABLED=true`: mục **Giao diện** xuất hiện và cho phép đổi `Sáng / Tối / Theo hệ thống` bình thường như trước. | User request + D1 |
| **R5** | Giữ item **Góp ý** trong code nhưng ẩn bằng cờ độc lập `BuildConfig.FEEDBACK_ENABLED` (mặc định `false`); khi ẩn thì gom các item còn lại (`Ngôn ngữ`, `Phiên bản ứng dụng` — và `Giao diện` nếu VIP bật) vào **1 section card duy nhất**. | User request + D1, D6 |
| **R6** | Tạo sẵn `LocalVipAccess` + composable `VipGate(feature, freeContent, vipContent)` tại `presentation/components/` (nối từ `MainActivity`) để chuẩn bị cho các UI component VIP khác thường sau này. | User request + D5 |
| **R7** | Tuân thủ `AGENTS.md` (`domain` thuần Kotlin, không thêm dependency ngoài vào `libs.versions.toml`), kèm unit tests fail-first trong `app/src/test/` và kiểm tra `./gradlew testDebugUnitTest assembleDebug`. | `AGENTS.md` + `planning/SKILL.md` |

---

## 3. Existing Code & Blast Radius

### Files to Create
- **Domain (Pure Kotlin):**
  - `app/src/main/java/com/av/movie/domain/model/VipFeature.kt`
  - `app/src/main/java/com/av/movie/domain/model/VipAccessState.kt`
  - `app/src/main/java/com/av/movie/domain/repository/VipRepository.kt`
  - `app/src/main/java/com/av/movie/domain/config/AppFeatureFlags.kt`
- **Data:**
  - `app/src/main/java/com/av/movie/data/repository/VipRepositoryImp.kt`
  - `app/src/main/java/com/av/movie/data/config/BuildConfigFeatureFlags.kt`
- **Presentation (Shared Component):**
  - `app/src/main/java/com/av/movie/presentation/components/VipGate.kt` — `LocalVipAccess` + `VipGate`.
- **Unit Tests (JUnit 4, JVM):**
  - `app/src/test/java/com/av/movie/data/repository/VipRepositoryImpTest.kt`
  - `app/src/test/java/com/av/movie/domain/model/VipAccessStateTest.kt`

### Files to Modify
- **Build Config (không thêm dependency ngoài):**
  - `app/build.gradle` — Thêm `buildConfigField("boolean", "VIP_ENABLED", ...)` và `buildConfigField("boolean", "FEEDBACK_ENABLED", ...)` (đọc từ `local.properties`, mặc định `false`).
- **DI & Root:**
  - `app/src/main/java/com/av/movie/di/RepositoryModule.kt` — Bind `VipRepositoryImp -> VipRepository`, `BuildConfigFeatureFlags -> AppFeatureFlags`, cung cấp `isVipEnabled` từ `BuildConfig.VIP_ENABLED`.
  - `app/src/main/java/com/av/movie/MainActivity.kt` — Inject `VipRepository`, collect `accessState`, cung cấp `LocalVipAccess` trong `CompositionLocalProvider`.
- **Theme & Settings:**
  - `app/src/main/java/com/av/movie/data/repository/ThemeRepositoryImp.kt` — Inject `VipRepository`; khi không có `VipFeature.THEME_SWITCHING` thì reset `SharedPreferences` + `_currentThemeMode` về `AppThemeMode.LIGHT` và chặn `setThemeMode`.
  - `app/src/main/java/com/av/movie/presentation/screen/setting/SettingViewModel.kt` — Inject `VipRepository` và `AppFeatureFlags`; expose `canChangeTheme` & `isFeedbackEnabled`; guard `onThemeModeSelected`.
  - `app/src/main/java/com/av/movie/presentation/screen/setting/SettingScreen.kt` — Ẩn/hiện `Giao diện` theo `canChangeTheme`, ẩn/hiện `Góp ý` theo `showFeedback`, gom 1 section card khi ẩn `Góp ý`, giữ 2 section khi bật `Góp ý`, cập nhật Previews.
- **Existing Unit Tests to Update:**
  - `app/src/test/java/com/av/movie/data/repository/ThemeRepositoryImpTest.kt` — Bổ sung `FakeVipRepository`; test cả 2 chế độ VIP (`true`: giữ nguyên hành vi cũ) và Non-VIP (`false`: reset `SharedPreferences` đang lưu `DARK`/`SYSTEM` về `LIGHT`, chặn `setThemeMode`).
  - `app/src/test/java/com/av/movie/presentation/screen/setting/SettingViewModelTest.kt` — Test `canChangeTheme`, `isFeedbackEnabled`, và verify `onThemeModeSelected` bị chặn (không đổi repo, không bắn analytics) khi không có VIP.

### What Must Stay Untouched
- `gradle/libs.versions.toml` và root `build.gradle` — Không thêm bất kỳ dependency nào.
- Toàn bộ bảng màu Dark/Light (`Color.kt`, `Theme.kt`) và toàn bộ màn hình khác (`Home`, `Explore`, `Search`, `MovieDetail`, `Archive`, `CategoryDetail`, `VideoPlayer`) — Giữ sẵn hạ tầng Dark Mode nguyên vẹn để bật VIP lên là dùng ngay.
- `TestTags.kt` — Giữ nguyên các tag hiện có của `SettingScreen`.

---

## 4. Behavior vs `main`

- **Added:**
  - Hệ thống phân quyền VIP 2 lớp (`VipFeature`, `VipAccessState`, `VipRepository`, `VipRepositoryImp`) đọc cờ `BuildConfig.VIP_ENABLED` (mặc định `false`) `[R1, R2]`.
  - Cờ độc lập `AppFeatureFlags` / `BuildConfigFeatureFlags` đọc `BuildConfig.FEEDBACK_ENABLED` (mặc định `false`) `[R5]`.
  - Helper Compose `LocalVipAccess` + `VipGate(feature, freeContent, vipContent)` tại `presentation/components/VipGate.kt` `[R6]`.
  - Unit tests cho `VipAccessState`, `VipRepositoryImp`, và kịch bản Non-VIP trên `ThemeRepositoryImpTest` & `SettingViewModelTest` `[R7]`.
- **Changed:**
  - `ThemeRepositoryImp`: khi không có quyền `THEME_SWITCHING`, tự động ghi đè/reset `SharedPreferences` về `AppThemeMode.LIGHT` và chặn `setThemeMode` `[R3, R4]`.
  - `SettingViewModel` & `SettingScreen`: mặc định Release 1 ẩn cả `Giao diện` và `Góp ý`, gom `Ngôn ngữ` + `Phiên bản ứng dụng` vào 1 section card duy nhất; khi bật `VIP_ENABLED=true` thì hiển thị lại `Giao diện` bình thường `[R3, R4, R5]`.
- **Must Stay:**
  - Toàn bộ Dark/Light palette & theme infrastructure (chỉ bị gate, không bị xóa) `[R4]`.
  - Không thay đổi `gradle/libs.versions.toml` `[R7]`.

---

## 5. Execution Steps & Checks

1. **Step 1 — Thêm `BuildConfig` flags trong `app/build.gradle` (`VIP_ENABLED`, `FEEDBACK_ENABLED`, mặc định `false`):**
   - **Check:** `./gradlew generateDebugBuildConfig` sinh đúng `BuildConfig.VIP_ENABLED == false` và `BuildConfig.FEEDBACK_ENABLED == false`.
2. **Step 2 — Viết unit tests fail-first (`VipAccessStateTest`, `VipRepositoryImpTest`, cập nhật `ThemeRepositoryImpTest` & `SettingViewModelTest`):**
   - **Check:** Chạy `./gradlew testDebugUnitTest` xác nhận fail-first như kỳ vọng.
3. **Step 3 — Triển khai `domain/` & `data/` (`VipFeature`, `VipAccessState`, `VipRepository`, `AppFeatureFlags`, `VipRepositoryImp`, `BuildConfigFeatureFlags`, `ThemeRepositoryImp`, `RepositoryModule`):**
   - **Check:** `VipAccessStateTest`, `VipRepositoryImpTest`, `ThemeRepositoryImpTest` PASS.
4. **Step 4 — Triển khai `VipGate` + `MainActivity` + `SettingViewModel` + `SettingScreen`:**
   - **Check:** `./gradlew testDebugUnitTest assembleDebug` PASS hoàn toàn.
5. **Step 5 — Final Verification:**
   - Kiểm tra `AGENTS.md` (không có `android.*` trong `domain/`, không chỉnh `libs.versions.toml`, không có trailing newline ở EOF).

---

## 6. Planned Commits (theo `.agents/skills/commit/SKILL.md`, trên branch `feat/vip-feature-gating`)

1. `[feat] add VIP entitlement domain model, BuildConfig flags, and VipGate` — `app/build.gradle`, `domain/model/VipFeature.kt`, `VipAccessState.kt`, `domain/repository/VipRepository.kt`, `domain/config/AppFeatureFlags.kt`, `data/repository/VipRepositoryImp.kt`, `data/config/BuildConfigFeatureFlags.kt`, `di/RepositoryModule.kt`, `presentation/components/VipGate.kt`, `MainActivity.kt`, và unit tests `VipAccessStateTest`, `VipRepositoryImpTest`.
2. `[feat] gate theme switching behind VIP and hide Feedback behind flag` — `ThemeRepositoryImp.kt`, `SettingViewModel.kt`, `SettingScreen.kt`, `ThemeRepositoryImpTest.kt`, `SettingViewModelTest.kt`, planning artifact.

---

## Version Changes

- **v1** (2026-12-13): Đề xuất ban đầu sau phiên `/grill-me` — mô hình VIP 2 lớp (`VipFeature` + `VipRepository`), cờ compile-time `VIP_ENABLED=false` và `FEEDBACK_ENABLED=false`, reset `SharedPreferences` theme về Sáng khi không có VIP, cung cấp sẵn `LocalVipAccess` + `VipGate`, và gom 1 section card trên `SettingScreen` cho bản Release 1.