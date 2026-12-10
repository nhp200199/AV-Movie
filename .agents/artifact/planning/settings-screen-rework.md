# Plan: Rework Trang Cài đặt (`SettingScreen`) theo Figma `49_Light_profile & settings`

## 1. Goal & Approach
Rework giao diện màn hình [SettingScreen.kt](file:///Users/lap16827/PhucNguyen/AV-Movie/app/src/main/java/com/av/movie/presentation/screen/setting/SettingScreen.kt) hiện có trên `main` (đang là 1 card chứa `ExposedDropdownMenuBox` Spinner chọn ngôn ngữ) sang bố cục danh sách tối giản theo thiết kế Figma `49_Light_profile & settings` (`node-id=1-692`, UI Kit **Movix**), giữ nguyên toàn bộ hạ tầng đa ngôn ngữ tức thì (`AppLanguage`, `LanguageRepository`, `ProvideAppLocale`, `MainScreen` tab 4) đã có sẵn, và tuân thủ đúng các yêu cầu đã chốt:
- **Title Top Bar vẫn căn giữa** (`CenterAlignedTopAppBar` với `R.string.setting_title`), không thêm logo "M", không hiển thị khu vực Profile/Avatar hay banner "Join Premium!".
- **Chỉ chứa 3 item list chia làm 2 section không có title (dùng 2 thẻ bo góc `16.dp`):**
  1. **Section 1 (riêng):** `Ngôn ngữ` / `Language` — icon outline bên trái, nhãn tiêu đề, tên ngôn ngữ hiện tại bên phải + chevron `>`. Nhấn vào mở `ModalBottomSheet` chọn ngôn ngữ (đồng bộ phong cách với `ReviewSourcePickerBottomSheet`), đổi ngôn ngữ ngay lập tức như hiện tại.
  2. **Section 2 (chung 1 section):** `Góp ý` / `Feedback` (icon outline + nhãn + chevron `>`, nhấn giữ callback placeholder `onFeedbackClick`) và `Phiên bản ứng dụng` / `App version` (icon outline + nhãn + `BuildConfig.VERSION_NAME`, chỉ hiển thị thông tin, không chevron), phân cách bằng `HorizontalDivider` mảnh.

### Approach Summary
- **Tái sử dụng tối đa hạ tầng đã có trên `main`:**
  - Giữ nguyên `AppLanguage`, `LanguageRepository`, `LanguageRepositoryImp`, `AppLocaleManager`, `RepositoryModule`, `Routes.Setting`, và `MainScreen` (đã có sẵn tab 4 `Icons.Filled.Settings` + Light/Dark background & status bar đồng bộ toàn app).
  - Tận dụng hệ thống song ngữ sẵn có (`values/strings.xml` + `values-vi/strings.xml` + `ProvideAppLocale`) để mọi nhãn mới (`Góp ý` / `Feedback`, `Phiên bản ứng dụng` / `App version`, tiêu đề sheet chọn ngôn ngữ) tự động chuyển ngôn ngữ tức thì khi đổi ngôn ngữ.
- **UI & Visual Style (Movix + `AVMovieTheme`):**
  - Giữ `CenterAlignedTopAppBar` căn giữa như hiện tại.
  - Gom mỗi section trong **thẻ bo góc `16.dp`** nền `MaterialTheme.colorScheme.surface` + viền mảnh `1.dp` `MaterialTheme.colorScheme.outline`, cách nhau `16.dp`, padding ngang màn hình `16.dp`.
  - Bên trong mỗi hàng giữ nhịp thoáng của Figma: `minHeight = 56.dp`, padding ngang `16.dp`, icon outline `24.dp` (3 XML vector drawables nét mảnh `1.5dp` đặt trong `res/drawable/`, không thêm dependency mới), typography `Urbanist` `16.sp` `SemiBold` cho nhãn và `15.sp` `Medium` `onSurfaceVariant` cho giá trị bên phải.
- **State & Testing:**
  - `SettingViewModel` giữ nguyên inject `LanguageRepository`, bổ sung thuộc tính `appVersion: String` (đọc từ `BuildConfig.VERSION_NAME`, cho phép truyền override khi test) và thêm `SettingViewModelTest.kt`.

---

## 2. Requirements (`R1..R7`)

| ID | Requirement | Source |
|---|---|---|
| **R1** | Rework `SettingScreen.kt` theo phong cách Figma `49_Light_profile & settings` (`node-id=1-692`): danh sách sạch thoáng, mỗi hàng có icon outline đầu dòng + tiêu đề + trailing value/chevron, hỗ trợ Light & Dark theme theo `AVMovieTheme`. | User request + Figma `1-692` |
| **R2** | Giữ nguyên Top Bar có **title căn giữa** (`CenterAlignedTopAppBar` với `R.string.setting_title`); không hiển thị logo Movix "M", không hiển thị khu vực Profile (avatar/tên/email) hay banner "Join Premium!". | User request + Existing `SettingScreen.kt` |
| **R3** | Chỉ hiển thị 3 item list chia làm **2 thẻ section bo góc `16.dp` không có title**: Section 1 chứa riêng `Ngôn ngữ`; Section 2 chứa chung `Góp ý` và `Phiên bản ứng dụng` (có `HorizontalDivider` mảnh ngăn cách giữa 2 item trong Section 2). | User request + User confirmed |
| **R4** | `Ngôn ngữ` hiển thị ngôn ngữ đang chọn (`Tiếng Việt` / `English`) ở bên phải kèm chevron `>`, nhấn vào mở `ModalBottomSheet` chọn ngôn ngữ và gọi `viewModel::onLanguageSelected` để cập nhật tức thì toàn app (tái sử dụng `LanguageRepository` + `ProvideAppLocale` sẵn có). | User request + Existing localization flow |
| **R5** | `Góp ý` có chevron `>` và là **callback placeholder** (`onFeedbackClick: () -> Unit = {}`, vẫn có hiệu ứng nhấn `clickable`); `Phiên bản ứng dụng` hiển thị động từ `BuildConfig.VERSION_NAME` ở bên phải và không có chevron (không bấm được). | User request + User confirmed |
| **R6** | Hỗ trợ đầy đủ cả **Tiếng Việt** (`values-vi/strings.xml`) và **English** (`values/strings.xml`) cho toàn bộ chuỗi mới thêm vào màn Setting. | Existing localization architecture |
| **R7** | Tuân thủ `AGENTS.md` (MVVM/UDF, State Hoisting, không thêm dependency vào `libs.versions.toml` / `app/build.gradle`), cập nhật `TestTags` nhất quán và có unit tests fail-first (`SettingViewModelTest.kt`, `TestTagsTest.kt`). | `AGENTS.md` + `planning/SKILL.md` |

### Locked Decisions
- **D1 (Kiểu tách 2 section):** Dùng **2 thẻ bo góc `16.dp`** (`surface` + viền mảnh `outline`, khoảng cách dọc giữa 2 thẻ `16.dp`), không có section title.
- **D2 (Hành vi mục `Góp ý` / `Feedback`):** Giữ làm **placeholder** (`onFeedbackClick: () -> Unit = {}`, bấm có ripple, chưa mở sheet/email).
- **D3 (Định dạng phiên bản app):** Hiển thị `BuildConfig.VERSION_NAME` (`"1.0"`).
- **D4 (`TestTags`):** Đổi `SETTING_LANGUAGE_SPINNER` thành `SETTING_LANGUAGE_ITEM` và bổ sung `SETTING_TITLE`, `SETTING_SECTION_LANGUAGE`, `SETTING_SECTION_GENERAL`, `SETTING_LANGUAGE_SHEET`, `SETTING_FEEDBACK_ITEM`, `SETTING_APP_VERSION_ITEM`; cập nhật `TestTagsTest.kt` tương ứng.

---

## 3. Existing Code & Blast Radius

### Files to Create
- Vector drawables (outline `24dp`, nét `1.5dp` bo tròn theo Movix):
  - `app/src/main/res/drawable/ic_settings_language.xml`
  - `app/src/main/res/drawable/ic_settings_feedback.xml`
  - `app/src/main/res/drawable/ic_settings_version.xml`
- **Unit Test (JVM, JUnit 4):**
  - `app/src/test/java/com/av/movie/presentation/screen/setting/SettingViewModelTest.kt` — Test `currentLanguage` đọc từ `LanguageRepository`, `onLanguageSelected` delegate đúng và cập nhật flow, và `appVersion` trả đúng version được cung cấp.

### Files to Modify
- `app/src/main/java/com/av/movie/presentation/screen/setting/SettingViewModel.kt` — Giữ nguyên `currentLanguage` & `onLanguageSelected`, bổ sung `appVersion: String` (mặc định `BuildConfig.VERSION_NAME`).
- `app/src/main/java/com/av/movie/presentation/screen/setting/SettingScreen.kt` — Rework UI thay `ExposedDropdownMenuBox` card bằng 2 thẻ section bo góc `16.dp` không title (`Ngôn ngữ` riêng; `Góp ý` placeholder + `Phiên bản ứng dụng` chung), giữ `CenterAlignedTopAppBar` căn giữa, thêm `LanguagePickerBottomSheet` (theo style `ReviewSourcePickerBottomSheet`), cập nhật `@Preview` Light & Dark.
- `app/src/main/res/values/strings.xml` — Thêm chuỗi tiếng Anh cho `Góp ý` (`Feedback`), `Phiên bản ứng dụng` (`App version`), và tiêu đề sheet chọn ngôn ngữ (`Choose language`).
- `app/src/main/res/values-vi/strings.xml` — Thêm bản dịch tiếng Việt tương ứng (`Góp ý`, `Phiên bản ứng dụng`, `Chọn ngôn ngữ`).
- `app/src/main/java/com/av/movie/presentation/testing/TestTags.kt` — Cập nhật/bổ sung các `SETTING_*` tags cho layout mới.
- `app/src/test/java/com/av/movie/presentation/testing/TestTagsTest.kt` — Cập nhật assertion cho các `SETTING_*` tags.

### What Must Stay Untouched (đã có sẵn trên `main`)
- `domain/model/AppLanguage.kt`, `domain/repository/LanguageRepository.kt`, `data/repository/LanguageRepositoryImp.kt`, `core/localization/AppLocaleManager.kt`, `di/RepositoryModule.kt` — Giữ nguyên, tái sử dụng trực tiếp.
- `presentation/navigation/Routes.kt` & `presentation/screen/main/MainScreen.kt` — Đã gắn sẵn tab 4 `Setting` (`Icons.Filled.Settings`), Light/Dark background & status bar đã đồng bộ.
- `gradle/libs.versions.toml` và `app/build.gradle` — Không thêm dependency mới.
- `AppLanguageTest.kt` và `LanguageRepositoryImpTest.kt` — Giữ nguyên và đảm bảo tiếp tục pass.

---

## 4. Behavior vs `main`
- **Added:**
  - Mục `Góp ý` / `Feedback` (callback placeholder) và `Phiên bản ứng dụng` / `App version` (đọc từ `BuildConfig.VERSION_NAME`) gom chung trong thẻ Section 2 bo góc `16.dp` không tiêu đề `[R3, R5]`.
  - 3 icon vector outline theo phong cách Movix (`ic_settings_language`, `ic_settings_feedback`, `ic_settings_version`) `[R1]`.
  - `LanguagePickerBottomSheet` thay thế dropdown spinner cho trải nghiệm chọn ngôn ngữ theo kiểu list-row của Figma `[R1, R4]`.
  - Chuỗi song ngữ EN/VI trong `values/strings.xml` và `values-vi/strings.xml`, `TestTags` mới, và `SettingViewModelTest.kt` `[R6, R7]`.
- **Changed:**
  - `SettingScreen.kt` đổi từ 1 card chứa `ExposedDropdownMenuBox` sang bố cục 2 thẻ section bo góc `16.dp` không tiêu đề (`Ngôn ngữ` riêng; `Góp ý` + `Phiên bản` chung), vẫn giữ `CenterAlignedTopAppBar` căn giữa và cơ chế đổi ngôn ngữ tức thì `[R1, R2, R3, R4]`.
  - `SettingViewModel.kt` bổ sung `appVersion` `[R5]`.
- **Removed:**
  - `ExposedDropdownMenuBox` / `OutlinedTextField` spinner khỏi `SettingScreen.kt` `[R1, R3]`.

---

## 5. Implementation Steps & Checks

1. **Step 1 — Viết Unit Tests trước (Fail-First) (`R4`, `R5`, `R7`)**
   - Tạo `SettingViewModelTest.kt` (test `currentLanguage`, `onLanguageSelected`, `appVersion`).
   - Cập nhật `TestTagsTest.kt` cho bộ tag Settings mới.
   - Check: `./gradlew testDebugUnitTest` (xác nhận fail trước khi triển khai).

2. **Step 2 — Resources, Icons & `TestTags` (`R1`, `R6`, `R7`)**
   - Tạo 3 vector icons outline trong `app/src/main/res/drawable/`.
   - Thêm string resources song ngữ vào `values/strings.xml` và `values-vi/strings.xml`.
   - Cập nhật `TestTags.kt`.
   - Check: `./gradlew :app:compileDebugKotlin`.

3. **Step 3 — Cập nhật `SettingViewModel.kt` & Rework `SettingScreen.kt` (`R1..R6`)**
   - Bổ sung `appVersion` trong `SettingViewModel.kt`.
   - Rework `SettingScreen.kt`: `CenterAlignedTopAppBar` căn giữa, 2 thẻ section bo góc `16.dp` không title (`Ngôn ngữ` riêng; `Góp ý` placeholder + `Phiên bản` chung), `LanguagePickerBottomSheet`, `@Preview` Light & Dark.
   - Check: `./gradlew :app:compileDebugKotlin` và `./gradlew testDebugUnitTest`.

4. **Step 4 — Final Verification & Commit (`R7`)**
   - Chạy `./gradlew testDebugUnitTest` và `./gradlew assembleDebug`.
   - Kiểm tra tuân thủ `AGENTS.md` (layer boundaries, không sửa `libs.versions.toml` / `build.gradle`, không trailing newline ở cuối file).
   - Planned Commits (theo `.agents/skills/commit/SKILL.md`):
     1. `[docs] add plan for settings screen rework`
     2. `[ui] rework SettingScreen layout per Figma design`
     3. `[test] add unit tests for SettingViewModel and setting test tags`

---

## Version Changes
- **v1 (2026-12-10):** Initial plan proposal for reworking the Settings screen based on Figma `49_Light_profile & settings` (`node-id=1-692`) with centered top bar title, two untitled sections (`Ngôn ngữ` standalone; `Góp ý` and `Phiên bản ứng dụng` grouped), Light/Dark theme support, and persisted language selection.
- **v2 (2026-12-10):** Reconciled plan with latest `develop/phucnguyen/main` after `git fetch` — removed redundant creation of `AppLanguage`, `SettingsRepository`, `Routes`, and `MainScreen` wiring (all already exist via `LanguageRepository`, `AppLocaleManager`, `Routes.Setting`, and `MainScreen`), focused scope strictly on reworking existing `SettingScreen.kt` + `SettingViewModel.kt` + bilingual `strings.xml` (`values` & `values-vi`) + outline icons + `SettingViewModelTest.kt`.
- **v3 (2026-12-10):** Locked user decisions — 2 rounded `16.dp` section cards without titles, Feedback row as clickable callback placeholder (`onFeedbackClick`), targeting `main` branch as baseline.