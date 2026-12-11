# Plan: Tính năng Đổi Theme trong App (Light / Dark / System) & Cập nhật Light Mode Palette

## 1. Goal & Approach
Xây dựng tính năng cho phép người dùng chuyển đổi giao diện **Sáng (`Light`) / Tối (`Dark`) / Theo hệ thống (`System`)** ngay trong màn hình Cài đặt (`SettingScreen`), áp dụng tức thì toàn ứng dụng và lưu bền vững qua `SharedPreferences`. Đồng thời định nghĩa lại bảng màu **Light Mode** theo 3 thiết kế Figma UI Kit **Movix** (`49_Light_profile & settings` `node-id=1-692`, `21_Light_home` `node-id=1-742`, `32_Light_movie details, trailers` `node-id=1-720`) với tông nhấn **Đỏ Movix (`#E21221`) + nền tint `#FFE5DE`**, trong khi **Dark Mode giữ nguyên hoàn toàn** bảng màu Xanh dương (`#0084F3` / gradient `#4AB9FF → #0084F3`) và nền tối hiện tại.

### Approach Summary
- **Clean Architecture theo đúng mẫu `LanguageRepository` sẵn có:**
  - `domain/model/AppThemeMode.kt` (pure Kotlin): enum `LIGHT("light")`, `DARK("dark")`, `SYSTEM("system")`, mặc định `DEFAULT = LIGHT`, hỗ trợ `fromCode(code)` và `resolveIsDarkTheme(isSystemInDarkTheme: Boolean)`.
  - `domain/repository/ThemeRepository.kt` (pure Kotlin): `val currentThemeMode: StateFlow<AppThemeMode>` và `fun setThemeMode(themeMode: AppThemeMode)`.
  - `data/repository/ThemeRepositoryImp.kt`: inject `SharedPreferences` (`av_movie_prefs` đã được `RepositoryModule` cung cấp sẵn), lưu dưới key `"app_theme_mode"`, cập nhật `MutableStateFlow` tức thì (bỏ qua nếu giá trị không đổi).
  - `di/RepositoryModule.kt`: thêm `@Binds @Singleton` cho `ThemeRepositoryImp -> ThemeRepository`.
- **Single Source of Truth cho Theme & Màu nhấn động (`Theme.kt` + `Color.kt`):**
  - Giữ nguyên toàn bộ hằng số & `DarkColorScheme` hiện tại (`#0084F3`, `#4AB9FF`, `#181A20`, `#1F222A`, `#35383F`, `#FFFFFF`, `#E0E0E0`).
  - Định nghĩa lại `LightColorScheme` theo 3 màn Figma Movix:
    - `primary`: `LightBrandPrimary` (`#E21221` — Đỏ Movix)
    - `secondary`: `LightBrandSecondary` (`#FF4D5A`)
    - `tertiary`: `LightBrandPrimary` (`#E21221`)
    - `primaryContainer`: `LightBrandTint` (`#FFE5DE`)
    - `onPrimaryContainer`: `LightBrandPrimary` (`#E21221`)
    - `background`: `LightBackground` (`#FFFFFF`)
    - `surface`: `LightSurface` (`#FFFFFF` — đồng bộ nền card, bottom bar, bottom sheet trắng sạch như Figma)
    - `surfaceVariant`: `LightSurfaceSecondary` (`#F5F5F5` — search bar, item chưa chọn)
    - `onPrimary` / `onSecondary`: `#FFFFFF`
    - `onBackground` / `onSurface`: `LightTextPrimary` (`#212121`)
    - `onSurfaceVariant`: `LightTextSecondary` (`#616161` — dịu hơn `#424242` hiện tại, khớp Figma)
    - `outline`: `LightDivider` (`#EEEEEE`)
  - Bổ sung `@Immutable data class AVMovieExtendedColors` cung cấp qua `LocalAVMovieColors` bên trong `AVMovieTheme`:
    - `isDark: Boolean`: nguồn sự thật duy nhất thay cho mọi lời gọi trực tiếp `isSystemInDarkTheme()` ở 6 màn hình (`MainScreen`, `HomeScreen`, `MovieDetailScreen`, `CategoryDetailScreen`, `SearchScreen`, `DownloadMovieScreen`) giúp status bar, navigation bar, hero scrim và genre chip đổi màu chuẩn khi user chọn Light/Dark trái ngược với OS.
    - `accentGradient: Brush`: Dark dùng `BrandGradient` (`#4AB9FF → #0084F3`); Light dùng `SolidColor(LightBrandPrimary)` (`#E21221`).
    - `accentVerticalGradient: Brush`: Dark dùng vertical gradient `Cyan90 → Blue90`; Light dùng `SolidColor(LightBrandPrimary)`.
    - `accentSoftTint: Color`: Dark dùng `LightGrey30` (`#303D4F`); Light dùng `LightBrandTint` (`#FFE5DE`).
    - `textMuted: Color`: Dark dùng `DarkTextMuted` (`#9E9E9E`); Light dùng `LightTextMuted` (`#9E9E9E`).
  - Giữ nguyên chữ ký `AVMovieTheme(darkTheme: Boolean = isSystemInDarkTheme(), dynamicColor: Boolean = false, content: ...)` để không phá vỡ bất kỳ `@Preview` hiện có nào.
- **Root Wiring (`MainActivity.kt`):**
  - Inject `ThemeRepository`, thu thập `currentThemeMode` qua `collectAsStateWithLifecycle()`, tính `isDarkTheme = currentThemeMode.resolveIsDarkTheme(isSystemInDarkTheme())` và truyền vào `AVMovieTheme(darkTheme = isDarkTheme)`.
- **UI Setting (`SettingScreen.kt` + `SettingViewModel.kt`):**
  - Đặt mục `Giao diện` / `Theme` nằm chung trong **Section 1** với mục `Ngôn ngữ` / `Language`, ngăn cách bằng `HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outline, modifier = Modifier.padding(horizontal = 16.dp))`.
  - Hiển thị icon outline `24.dp` (`ic_settings_theme.xml`, nét `1.5dp` đồng bộ `ic_settings_language.xml`), tiêu đề, giá trị đang chọn (`Sáng` / `Tối` / `Theo hệ thống`) và chevron `>`.
  - Nhấn vào mở `ThemePickerBottomSheet` (`ModalBottomSheet`) dùng chung layout card-option với `LanguagePickerBottomSheet` (3 tùy chọn: `Sáng`, `Tối`, `Theo hệ thống`; mục đang chọn có nền `primary.copy(alpha = 0.12f)`, viền `primary`, chữ `primary` + icon `CheckCircle`; nhấn chọn áp dụng ngay và đóng sheet).
- **Đồng bộ màu nhấn động trên toàn bộ màn hình & component đang dùng:**
  - Chuyển các vị trí đang hardcode `BrandPrimary` / `BrandGradient` / `BrandLightTint` / `Blue90` / `Cyan90` sang `MaterialTheme.colorScheme.primary` và `LocalAVMovieColors.current` để khi chuyển sang Light Mode toàn bộ nút Play, rating badge, bottom bar active icon, tab indicator, viền card Setting/ReviewSource, chip, search focus, loading spinner chuyển sang bảng màu Đỏ Movix (`#E21221`) nhất quán, còn Dark Mode giữ nguyên 100% Xanh dương (`#0084F3` / gradient).

---

## 2. Requirements (`R1..R8`)

| ID | Requirement | Source |
|---|---|---|
| **R1** | Hỗ trợ 3 chế độ theme: **Sáng (`Light`)**, **Tối (`Dark`)**, **Theo hệ thống (`System`)**; mặc định khi cài mới là **Sáng (`Light`)**; lưu persistent bằng `SharedPreferences` và áp dụng tức thì toàn app không cần khởi động lại Activity. | User request + Confirmed Q2 |
| **R2** | **Dark Mode giữ nguyên như hiện tại** (`#181A20` / `#1F222A` / `#35383F`, chữ trắng/xám sáng, nhấn Xanh dương `#0084F3` & gradient `#4AB9FF → #0084F3`). | User request |
| **R3** | **Light Mode định nghĩa lại bảng màu theo 3 màn Figma Movix** (`1-692`, `1-742`, `1-720`): màu nhấn chính Đỏ Movix `#E21221` + tint `#FFE5DE`, nền `#FFFFFF`, surface `#FFFFFF`, surface phụ `#F5F5F5`, divider `#EEEEEE`, chữ chính `#212121`, chữ phụ `#616161`, chữ/icon mờ `#9E9E9E`. | User request + Figma + Confirmed Q1 |
| **R4** | Mục đổi theme nằm trong `SettingScreen`, **chung Section 1 với mục đổi ngôn ngữ**, ngăn cách bằng `HorizontalDivider` mảnh, có icon outline bên trái + nhãn + giá trị đang chọn + chevron `>`. | User request + Existing `SettingScreen.kt` |
| **R5** | Nhấn vào mục đổi theme mở **Bottom Sheet (`ModalBottomSheet`)** hiển thị 3 tùy chọn (`Sáng`, `Tối`, `Theo hệ thống`), đánh dấu mục đang chọn và đổi theme ngay khi bấm. | User request |
| **R6** | Status bar, navigation bar, Hero scrim (`HomeScreen`), `GenreChip` (`MovieDetailScreen`), Bottom Bar (`MainScreen`) và toàn bộ thành phần nhấn trên các màn hình hoạt động đúng theo theme người dùng chọn (không bị lệ thuộc trực tiếp `isSystemInDarkTheme()` hay hardcode `BrandPrimary`/`BrandGradient`). | Codebase audit (`MainScreen`, `HomeScreen`, `MovieDetailScreen`, `SearchScreen`, `CategoryDetailScreen`, `DownloadMovieScreen`, shared components) |
| **R7** | Hỗ trợ đầy đủ song ngữ **English** (`values/strings.xml`) và **Tiếng Việt** (`values-vi/strings.xml`) cho nhãn mục Theme, tiêu đề bottom sheet, và 3 tên chế độ theme. | Existing localization architecture |
| **R8** | Tuân thủ `AGENTS.md` (Clean Architecture `domain` thuần Kotlin, MVVM/UDF, State Hoisting, không chỉnh `gradle/libs.versions.toml` / `build.gradle`), bổ sung `TestTags` cho Theme và có unit tests fail-first (`AppThemeModeTest`, `ThemeRepositoryImpTest`, cập nhật `SettingViewModelTest` & `TestTagsTest`). | `AGENTS.md` + `planning/SKILL.md` |

### Locked Decisions
- **D1 (Light Mode Accent):** Đổi màu nhấn (primary/accent) của Light Mode sang **Đỏ Movix (`#E21221`)** + nền tint **`#FFE5DE`** theo 3 hình Figma; Dark Mode giữ nguyên Xanh dương (`#0084F3` / gradient `#4AB9FF → #0084F3`).
- **D2 (Default Theme):** Mặc định lần đầu cài app (khi `SharedPreferences` chưa có key) là **Sáng (`AppThemeMode.LIGHT`)**.
- **D3 (Unused Legacy Filter Screens):** 4 file legacy không được gắn trong `AVMovieNavGraph` (`ExploreFilterScreen.kt`, `CountryFilterScreen.kt`, `GenreFilterScreen.kt`, `YearFilterScreen.kt`) nằm ngoài phạm vi, giữ nguyên không đụng tới.

---

## 3. Existing Code & Blast Radius

### Files to Create
- **Domain (Pure Kotlin):**
  - `app/src/main/java/com/av/movie/domain/model/AppThemeMode.kt`
  - `app/src/main/java/com/av/movie/domain/repository/ThemeRepository.kt`
- **Data:**
  - `app/src/main/java/com/av/movie/data/repository/ThemeRepositoryImp.kt`
- **Resources:**
  - `app/src/main/res/drawable/ic_settings_theme.xml` (vector outline `24dp`, `strokeWidth="1.5"`, đồng bộ style `ic_settings_language.xml`)
- **Unit Tests (JUnit 4, JVM):**
  - `app/src/test/java/com/av/movie/domain/model/AppThemeModeTest.kt` — Test `DEFAULT == LIGHT`, `fromCode` (hợp lệ, viết hoa/khoảng trắng, null/lạ rơi về `LIGHT`), `resolveIsDarkTheme` cho cả 3 chế độ với OS sáng & tối.
  - `app/src/test/java/com/av/movie/data/repository/ThemeRepositoryImpTest.kt` — Test mặc định `LIGHT` khi prefs rỗng, đọc giá trị đã lưu, `setThemeMode` lưu đúng key/value & cập nhật `StateFlow`, gọi lặp cùng giá trị là no-op.

### Files to Modify
- **DI & Root:**
  - `app/src/main/java/com/av/movie/di/RepositoryModule.kt` — Bind `ThemeRepositoryImp -> ThemeRepository`.
  - `app/src/main/java/com/av/movie/MainActivity.kt` — Inject `ThemeRepository`, collect `currentThemeMode` và truyền `darkTheme = currentThemeMode.resolveIsDarkTheme(isSystemInDarkTheme())` vào `AVMovieTheme`.
- **Theme & Palette:**
  - `app/src/main/java/com/av/movie/ui/theme/Color.kt` — Thêm nhóm màu Light Movix (`LightBrandPrimary = #E21221`, `LightBrandSecondary = #FF4D5A`, `LightBrandTint = #FFE5DE`, `LightBrandShadow = #40E21221`), tinh chỉnh `LightSurface = #FFFFFF`, `LightTextSecondary = #616161`, `LightTextMuted = #9E9E9E`; giữ nguyên toàn bộ nhóm Dark.
  - `app/src/main/java/com/av/movie/ui/theme/Theme.kt` — Cập nhật `LightColorScheme`, thêm `AVMovieExtendedColors` & `LocalAVMovieColors`, cung cấp qua `CompositionLocalProvider` trong `AVMovieTheme`.
- **Setting Screen & ViewModel:**
  - `app/src/main/java/com/av/movie/presentation/screen/setting/SettingViewModel.kt` — Inject `ThemeRepository`, expose `currentThemeMode: StateFlow<AppThemeMode>` và `onThemeModeSelected(themeMode: AppThemeMode)`.
  - `app/src/main/java/com/av/movie/presentation/screen/setting/SettingScreen.kt` — Thêm hàng `Giao diện` / `Theme` trong Section 1 chung thẻ với `Ngôn ngữ` (ngăn cách bằng `HorizontalDivider`), thêm `ThemePickerBottomSheet` (3 option: Sáng / Tối / Theo hệ thống), chuyển accent sang `MaterialTheme.colorScheme.primary` & `LocalAVMovieColors.current.accentGradient`, cập nhật `@Preview` Light & Dark.
  - `app/src/main/res/values/strings.xml` & `app/src/main/res/values-vi/strings.xml` — Thêm chuỗi song ngữ EN/VI cho Theme.
  - `app/src/main/java/com/av/movie/presentation/testing/TestTags.kt` — Thêm `SETTING_THEME_ITEM`, `SETTING_THEME_SHEET`, `settingThemeOption(code)`.
- **Theme-Aware Migration (thay `isSystemInDarkTheme()` & màu nhấn hardcode sang `LocalAVMovieColors` / `MaterialTheme.colorScheme.primary`):**
  - `app/src/main/java/com/av/movie/presentation/screen/main/MainScreen.kt` — Dùng `LocalAVMovieColors.current.isDark`, `accentVerticalGradient`, `textMuted`, thêm top hairline divider `outline` cho bottom bar.
  - `app/src/main/java/com/av/movie/presentation/screen/home/HomeScreen.kt` — Dùng `LocalAVMovieColors.current.isDark` & `accentGradient`.
  - `app/src/main/java/com/av/movie/presentation/screen/movieDetail/MovieDetailScreen.kt` — Dùng `LocalAVMovieColors.current.isDark`, `accentGradient`, `accentSoftTint`, `MaterialTheme.colorScheme.primary`.
  - `app/src/main/java/com/av/movie/presentation/screen/movieDetail/ReviewSourceSection.kt` — Dùng `accentGradient` & `MaterialTheme.colorScheme.primary`.
  - `app/src/main/java/com/av/movie/presentation/screen/movieDetail/ReviewSourcePickerBottomSheet.kt` — Dùng `MaterialTheme.colorScheme.primary`.
  - `app/src/main/java/com/av/movie/presentation/screen/search/SearchScreen.kt` & `SearchFilterBottomSheet.kt` — Dùng `LocalAVMovieColors.current.isDark`, `accentGradient`, `MaterialTheme.colorScheme.primary`.
  - `app/src/main/java/com/av/movie/presentation/screen/explore/ExploreScreen.kt` — Dùng `MaterialTheme.colorScheme.primary`.
  - `app/src/main/java/com/av/movie/presentation/screen/archive/ArchiveScreen.kt` & `ContinueWatchingItem.kt` — Dùng `MaterialTheme.colorScheme.primary` & `accentGradient`.
  - `app/src/main/java/com/av/movie/presentation/screen/categoryDetail/CategoryDetailScreen.kt` — Dùng `LocalAVMovieColors.current.isDark` & `MaterialTheme.colorScheme.primary`.
  - `app/src/main/java/com/av/movie/presentation/screen/downloadMovie/DownloadMovieScreen.kt` — Dùng `LocalAVMovieColors.current.isDark` & `MaterialTheme.colorScheme.primary`.
  - `app/src/main/java/com/av/movie/presentation/screen/videoPlayer/VideoPlayerScreen.kt` — Dùng `MaterialTheme.colorScheme.primary` & `accentGradient` (giữ nguyên nền đen trình phát video).
  - `app/src/main/java/com/av/movie/presentation/components/GradientComponents.kt`, `MovieAction.kt`, `RatingChip.kt`, `MovieInfo.kt`, `GenreItem.kt` — Dùng `MaterialTheme.colorScheme.primary` & `LocalAVMovieColors.current.accentGradient`.
- **Unit Tests to Update:**
  - `app/src/test/java/com/av/movie/presentation/screen/setting/SettingViewModelTest.kt` — Bổ sung `FakeThemeRepository` và test `currentThemeMode` + `onThemeModeSelected`.
  - `app/src/test/java/com/av/movie/presentation/testing/TestTagsTest.kt` — Bổ sung assertion cho `SETTING_THEME_ITEM`, `SETTING_THEME_SHEET`, `settingThemeOption("light" / "dark" / "system")`.

### What Must Stay Untouched
- Toàn bộ bảng màu **Dark Mode** (`DarkBackground`, `DarkSurface`, `DarkSurfaceSecondary`, `DarkDivider`, `DarkTextPrimary`, `DarkTextSecondary`, `DarkTextMuted`, `Cyan90`, `Blue90`, `BrandGradient`, `DarkColorScheme`).
- Hạ tầng đa ngôn ngữ (`AppLanguage`, `LanguageRepository`, `LanguageRepositoryImp`, `AppLocaleManager`, `ProvideAppLocale`).
- `gradle/libs.versions.toml` và `app/build.gradle` — Không thêm dependency mới.
- 4 file filter legacy chưa sử dụng (`ExploreFilterScreen.kt`, `CountryFilterScreen.kt`, `GenreFilterScreen.kt`, `YearFilterScreen.kt`).

---

## 4. Behavior vs `main`
- **Added:**
  - Hệ thống lưu & phát trạng thái theme (`AppThemeMode`, `ThemeRepository`, `ThemeRepositoryImp`, DI binding) với 3 lựa chọn `Sáng` / `Tối` / `Theo hệ thống` và mặc định `Sáng` `[R1]`.
  - `AVMovieExtendedColors` + `LocalAVMovieColors` cung cấp `isDark`, `accentGradient`, `accentVerticalGradient`, `accentSoftTint`, `textMuted` theo theme đang hoạt động `[R2, R3, R6]`.
  - Mục `Giao diện` / `Theme` nằm chung Section 1 với `Ngôn ngữ` trong `SettingScreen`, icon outline `ic_settings_theme.xml`, và `ThemePickerBottomSheet` 3 tùy chọn `[R4, R5]`.
  - Chuỗi song ngữ EN/VI, `TestTags` cho Theme, và bộ unit tests `AppThemeModeTest` / `ThemeRepositoryImpTest` / `SettingViewModelTest` `[R7, R8]`.
- **Changed:**
  - `MainActivity` áp dụng `AVMovieTheme(darkTheme = currentThemeMode.resolveIsDarkTheme(isSystemInDarkTheme()))` thay vì luôn theo hệ thống `[R1]`.
  - `LightColorScheme` đổi sang bảng màu Movix Light (nhấn Đỏ `#E21221`, tint `#FFE5DE`, nền & surface `#FFFFFF`, chữ phụ `#616161`, divider `#EEEEEE`) `[R3]`.
  - Toàn bộ màn hình & shared components đang hoạt động chuyển từ `isSystemInDarkTheme()` / `BrandPrimary` / `BrandGradient` sang `LocalAVMovieColors` / `MaterialTheme.colorScheme.primary` để Light Mode hiển thị chuẩn Đỏ Movix còn Dark Mode giữ nguyên Xanh dương `[R2, R3, R6]`.
- **Removed:**
  - Không xóa tính năng nào hiện có (chỉ loại bỏ sự phụ thuộc cứng vào `isSystemInDarkTheme()` ở các màn hình con và màu nhấn cố định ở Light Mode) `[R6]`.

---

## 5. Implementation Steps & Checks

1. **Step 1 — Viết Unit Tests trước (Fail-First) (`R1`, `R8`)**
   - Tạo `AppThemeModeTest.kt` và `ThemeRepositoryImpTest.kt`.
   - Cập nhật `SettingViewModelTest.kt` và `TestTagsTest.kt`.
   - Check: `./gradlew testDebugUnitTest` (xác nhận fail trước khi có implementation).

2. **Step 2 — Domain, Data & DI cho Theme (`R1`, `R8`)**
   - Tạo `AppThemeMode.kt`, `ThemeRepository.kt`, `ThemeRepositoryImp.kt`.
   - Đăng ký binding trong `RepositoryModule.kt`.
   - Check: `./gradlew testDebugUnitTest --tests "com.av.movie.domain.model.AppThemeModeTest" --tests "com.av.movie.data.repository.ThemeRepositoryImpTest"`.

3. **Step 3 — Cập nhật Light Mode Palette & `AVMovieExtendedColors` (`R2`, `R3`)**
   - Cập nhật `Color.kt` (thêm Light Movix Red tokens, giữ nguyên toàn bộ Dark tokens).
   - Cập nhật `Theme.kt` (`LightColorScheme`, `AVMovieExtendedColors`, `LocalAVMovieColors`, `AVMovieTheme`).
   - Nối `ThemeRepository` tại `MainActivity.kt`.
   - Check: `./gradlew :app:compileDebugKotlin`.

4. **Step 4 — Resources, `TestTags`, `SettingViewModel` & `SettingScreen` (`R4`, `R5`, `R7`, `R8`)**
   - Tạo `res/drawable/ic_settings_theme.xml`.
   - Bổ sung chuỗi song ngữ vào `res/values/strings.xml` và `res/values-vi/strings.xml`.
   - Cập nhật `TestTags.kt`.
   - Cập nhật `SettingViewModel.kt` và `SettingScreen.kt` (thêm hàng Theme chung Section 1 với Language + `ThemePickerBottomSheet` + cập nhật Preview Light/Dark).
   - Check: `./gradlew :app:compileDebugKotlin` và `./gradlew testDebugUnitTest`.

5. **Step 5 — Đồng bộ `LocalAVMovieColors` & `MaterialTheme.colorScheme.primary` trên toàn app (`R2`, `R3`, `R6`)**
   - Cập nhật các shared components (`GradientComponents`, `MovieAction`, `RatingChip`, `MovieInfo`, `GenreItem`).
   - Cập nhật các màn hình đang dùng (`MainScreen`, `HomeScreen`, `MovieDetailScreen`, `ReviewSourceSection`, `ReviewSourcePickerBottomSheet`, `SearchScreen`, `SearchFilterBottomSheet`, `ExploreScreen`, `ArchiveScreen`, `ContinueWatchingItem`, `CategoryDetailScreen`, `DownloadMovieScreen`, `VideoPlayerScreen`).
   - Check: `./gradlew :app:compileDebugKotlin`.

6. **Step 6 — Final Verification & Planned Commits (`R8`)**
   - Chạy đầy đủ `./gradlew testDebugUnitTest` và `./gradlew assembleDebug`.
   - Kiểm tra tuân thủ `AGENTS.md` (layer boundaries, không sửa `libs.versions.toml` / `build.gradle`, không trailing newline ở cuối file).
   - Planned Commits (theo `.agents/skills/commit/SKILL.md`):
     1. `[docs] add plan for app theme switching and light palette`
     2. `[feat] add theme mode persistence and repository`
     3. `[ui] define Movix light palette and theme-aware accent colors`
     4. `[feat] add theme switcher bottom sheet in SettingScreen`
     5. `[test] add unit tests for theme mode, repository, and settings`

---

## Version Changes
- **v1 (2026-12-11):** Initial plan proposal for in-app theme switching (`Light` / `Dark` / `System`, default `Light`), Movix Red (`#E21221` + `#FFE5DE`) Light Mode palette while keeping Dark Mode Blue unchanged, Settings section 1 integration with Bottom Sheet picker, and app-wide theme-aware color/system-bar migration.