# Plan: Lọc Nguồn Review Theo Ngôn Ngữ, Fallback Ngôn Ngữ Khác & Cấu Hình Trong Cài Đặt

## 1. Goal & Approach

Cải thiện trải nghiệm chọn nguồn review trên `MovieDetailScreen` bằng cách lọc nguồn review mặc định theo **ngôn ngữ hiện tại của ứng dụng**, xử lý mượt trường hợp không có review đúng ngôn ngữ nhưng có review ở ngôn ngữ khác, cung cấp **popup gợi ý 1 lần duy nhất** để chuyển sang chế độ **Tất cả ngôn ngữ**, và bổ sung mục cài đặt **Ngôn ngữ review** trong `SettingScreen`.

### Giải đáp hiện trạng & Cập nhật ngôn ngữ mặc định
- **Ngôn ngữ mặc định của app:** Chuyển từ hardcode `AppLanguage.VIETNAMESE` sang **tự động lấy theo ngôn ngữ hệ thống** (`Resources.getSystem().configuration.locales[0].language`, fallback `Locale.getDefault().language`) ở lần cài đặt đầu tiên (khi `SharedPreferences` chưa có key `app_language`): mã bắt đầu bằng `"vi"` → `AppLanguage.VIETNAMESE`, các ngôn ngữ khác → `AppLanguage.ENGLISH`.
- **Dữ liệu ngôn ngữ nguồn review từ BE:** `MovieRecapVideoDTO` đã có sẵn trường `language: String` (và `MovieRecapResponseDTO` có `resolvedLanguage: String?`); map đầy đủ vào `ReviewSource.language` để lọc & phân nhóm 2 section theo ngôn ngữ.

### Approach Summary

1. **Domain Model & Preference Repository (thuần Kotlin — `domain/`):**
   - Mở rộng `domain/model/ReviewSource.kt`:
     - Thêm `val language: String = ""` (mặc định `""` để giữ tương thích ngược mọi test/preview cũ).
     - Thêm helper thuần Kotlin:
       - `normalizeLanguageCode(raw: String): String` (chuẩn hóa `"vi-VN"` / `"VI"` → `"vi"`, `"en-US"` → `"en"`).
       - `ReviewSource.matchesLanguage(appLanguage: AppLanguage): Boolean` — khớp mã ngôn ngữ chuẩn hóa (nếu `language.isBlank()` thì coi như tương thích để không vô tình ẩn video thiếu metadata).
   - Tạo `domain/model/ReviewSourceSectionGroup.kt` (hoặc đặt trong `ReviewSource.kt`):
     - `enum class ReviewLanguageSectionType { APP_LANGUAGE, OTHER_LANGUAGE }`
     - `data class ReviewSourceLanguageGroup(val sectionType: ReviewLanguageSectionType, val languageCode: String?, val sources: List<ReviewSource>)`
     - Khi ở chế độ `ALL_LANGUAGES` (hoặc đã mở ngôn ngữ khác cho phim hiện tại), chia thành **tối đa 2 section riêng biệt theo từng ngôn ngữ** (Section 1: ngôn ngữ hiện tại của app; Section 2: ngôn ngữ khác). **Mỗi section tự giữ nguyên độ ưu tiên hiện tại** (`prioritizePlayable()` — link `isEmbeddable == true` lên đầu, giữ thứ tự `rank` BE).
   - Cập nhật `domain/model/AppLanguage.kt`:
     - Thêm `fromSystemLanguage(systemLanguageCode: String?): AppLanguage` (`"vi"` / `"vi-*"` → `VIETNAMESE`, còn lại → `ENGLISH`).
     - Cập nhật `AppLocaleManager.readPersistedLanguage(context)` và `LanguageRepositoryImp` để lấy theo ngôn ngữ hệ thống khi chưa có giá trị lưu trong `SharedPreferences`.
   - Tạo `domain/model/ReviewLanguageMode.kt`:
     ```kotlin
     enum class ReviewLanguageMode(val code: String) {
         APP_LANGUAGE("app_language"),
         ALL_LANGUAGES("all_languages");

         companion object {
             val DEFAULT: ReviewLanguageMode = APP_LANGUAGE
             fun fromCode(code: String?): ReviewLanguageMode = ...
         }
     }
     ```
   - Tạo `domain/repository/ReviewLanguageRepository.kt`:
     - `val reviewLanguageMode: StateFlow<ReviewLanguageMode>`
     - `fun setReviewLanguageMode(mode: ReviewLanguageMode)`
     - `fun hasShownAllLanguagesPrompt(): Boolean`
     - `fun markAllLanguagesPromptShown()`

2. **Data Layer (`data/` + `di/RepositoryModule.kt`):**
   - `MovieRecapDTO2ReviewSources.kt`: map `language = normalizeLanguageCode(item.language.ifBlank { input.resolvedLanguage.orEmpty() })` vào `ReviewSource`.
   - Tạo `data/repository/ReviewLanguageRepositoryImp.kt` (bind `@Singleton` tại `RepositoryModule.kt`), lưu vào `SharedPreferences` (`av_movie_prefs` có sẵn):
     - Key `"review_language_mode"` (`"app_language"` mặc định / `"all_languages"`).
     - Key `"review_all_languages_prompt_shown"` (`Boolean`, mặc định `false`) — đảm bảo popup gợi ý chỉ hiện **đúng 1 lần duy nhất** trên toàn vòng đời cài đặt app.

3. **Logic lọc & trạng thái fallback (`MovieDetailViewModel.kt`):**
   - Inject thêm `LanguageRepository` và `ReviewLanguageRepository` (có default Fake/fallback trong internal constructor để không phá test cũ).
   - Lưu danh sách nguồn thô `_rawReviewSources: MutableStateFlow<List<ReviewSource>>` và cờ cục bộ theo phim hiện tại `_allowOtherLanguagesForCurrentMovie: MutableStateFlow<Boolean>` (reset về `false` khi mở phim mới `movie.id` khác).
   - Dùng hàm thuần Kotlin `resolveReviewSourcesState(...)` (unit-test 100% không cần Android) kết hợp `rawSources`, `currentLanguage`, `reviewLanguageMode`, `allowOtherLanguagesForCurrentMovie`:
     - **Chế độ `ALL_LANGUAGES` hoặc `allowOtherLanguagesForCurrentMovie == true`:** chia thành 2 section riêng biệt: Section 1 = các nguồn khớp ngôn ngữ app (`prioritizePlayable()`), Section 2 = các nguồn ngôn ngữ khác (`prioritizePlayable()`), chỉ giữ các section không rỗng; `sources = Section 1 + Section 2`, `hasOtherLanguageSources = false`.
     - **Chế độ `APP_LANGUAGE` và chưa bật fallback cho phim này:**
       - Tách `matching = rawSources.filter { it.matchesLanguage(currentLanguage) }` và `others = rawSources.filterNot { it.matchesLanguage(currentLanguage) }`.
       - Nếu `matching.isNotEmpty()` → hiển thị `matching` (ưu tiên `isEmbeddable`), `hasOtherLanguageSources = false`.
       - Nếu `matching.isEmpty() && others.isNotEmpty()` → `sources = emptyList()`, `selectedSourceId = null`, **`hasOtherLanguageSources = true`**, `otherLanguageCount = others.size`!
       - Nếu cả 2 đều rỗng → `sources = emptyList()`, `hasOtherLanguageSources = false` (hiển thị "Chưa có nguồn review" như cũ).
   - Expose thêm sự kiện/state `showAllLanguagesSuggestionPopup: StateFlow<Boolean>`:
     - Khi user bấm **"Xem ngôn ngữ khác"** trên `ReviewSourceSection` (`viewModel.onShowOtherLanguageReviewsClick()`):
       1. Bật `_allowOtherLanguagesForCurrentMovie.value = true` → danh sách review ngôn ngữ khác hiển thị ngay lập tức (nút Play kích hoạt và tự chọn nguồn tốt nhất).
       2. Kiểm tra `!reviewLanguageRepository.hasShownAllLanguagesPrompt()`:
          - Nếu chưa từng hiện → gọi `reviewLanguageRepository.markAllLanguagesPromptShown()` và set `_showAllLanguagesSuggestionPopup.value = true`.
          - Nếu đã từng hiện trước đó → **không** hiện popup nữa.
     - Khi user chọn **"Luôn hiển thị tất cả"** trên popup (`viewModel.onAcceptAllLanguagesSuggestion()`): gọi `reviewLanguageRepository.setReviewLanguageMode(ReviewLanguageMode.ALL_LANGUAGES)` + đóng popup + track analytics.
     - Khi user chọn **"Để sau"** / dismiss popup (`viewModel.onDismissAllLanguagesSuggestion()`): chỉ đóng popup (phim hiện tại vẫn đang hiển thị nguồn ngôn ngữ khác, còn setting vẫn giữ `APP_LANGUAGE`).

4. **UI trên `ReviewSourceSection`, `MovieDetailScreen` & `SettingScreen`:**
   - **`ReviewSourceSection.kt`:**
     - Khi `selectedSource == null && !state.isLoading && state.hasOtherLanguageSources`:
       - Hiển thị thông báo ngắn gọn: *"Chưa có review Tiếng Việt (có nguồn ngôn ngữ khác)"* / *"No English reviews yet (other languages available)"* kèm nút hành động gọn gàng **"Xem ngôn ngữ khác"** / **"Other languages"** (`TestTags.MOVIE_DETAIL_REVIEW_OTHER_LANGUAGES_BUTTON`).
     - Khi `selectedSource == null && !state.isLoading && !state.hasOtherLanguageSources`: giữ nguyên *"Chưa có nguồn review"*.
   - **`ReviewSourcePickerBottomSheet.kt`:**
     - Nhận thêm `languageGroups: List<ReviewSourceLanguageGroup>` (mặc định fallback từ `sources` để giữ tương thích preview/caller).
     - Khi có **2 section** (cả ngôn ngữ app lẫn ngôn ngữ khác đều có video): hiển thị **2 section tách biệt với tiêu đề từng ngôn ngữ** (vd: *"Tiếng Việt"* & *"English"* / *"Ngôn ngữ khác"*), mỗi section giữ nguyên độ ưu tiên `prioritizePlayable()` của riêng nó.
     - Khi chỉ có 1 section (vd chế độ `APP_LANGUAGE` hoặc phim chỉ có 1 ngôn ngữ): hiển thị danh sách gọn gàng.
   - **`MovieDetailScreen.kt`:**
     - Nối callback `onShowOtherLanguageReviews` vào `ReviewSourceSection`.
     - Hiển thị `AllLanguagesReviewSuggestionDialog` (`AlertDialog` đồng bộ Light/Dark theme, tag `TestTags.MOVIE_DETAIL_ALL_LANGUAGES_POPUP`) khi `showAllLanguagesSuggestionPopup == true`:
       - Title: *"Hiển thị review mọi ngôn ngữ?"* / *"Show reviews in all languages?"*
       - Message: *"Bạn có muốn tự động hiển thị nguồn review ở tất cả ngôn ngữ cho các phim sau này không? Bạn có thể thay đổi lại bất cứ lúc nào trong Cài đặt."*
       - Nút phụ: *"Để sau"* / *"Not now"*
       - Nút chính: *"Tất cả ngôn ngữ"* / *"All languages"*
   - **`SettingViewModel.kt` & `SettingScreen.kt`:**
     - `SettingViewModel` inject `ReviewLanguageRepository`, expose `currentReviewLanguageMode: StateFlow<ReviewLanguageMode>` và `onReviewLanguageModeSelected(mode)` (kèm track `AnalyticsEvent.SettingChanged("review_language", mode.code)`).
     - `SettingScreen`: thêm `SettingItemType.REVIEW_LANGUAGE` (đặt ngay dưới `Ngôn ngữ` trong section card), tái sử dụng nguyên component `SettingsPickerSheetContent` với 2 tùy chọn:
       - **Ngôn ngữ ứng dụng** / **App language** (`ReviewLanguageMode.APP_LANGUAGE`)
       - **Tất cả ngôn ngữ** / **All languages** (`ReviewLanguageMode.ALL_LANGUAGES`)
     - Thêm icon vector outline `ic_settings_review_language.xml` (`strokeWidth="1.5"`, đồng bộ `ic_settings_language.xml`).

### Decisions Locked (đã xác nhận)
- **D1 (Ngôn ngữ mặc định của app lần đầu cài):** Lấy mặc định theo **ngôn ngữ hệ thống Android** (`vi` → Tiếng Việt, còn lại → English) khi `SharedPreferences` chưa có giá trị lưu.
- **D2 (Hiển thị đa ngôn ngữ trong picker & thứ tự ưu tiên):** Tách thành **2 section riêng cho từng ngôn ngữ** (ngôn ngữ ứng dụng ở trên, ngôn ngữ khác ở dưới), **mỗi section tự giữ nguyên độ ưu tiên hiện tại** (`isEmbeddable == true` trước, giữ nguyên `rank` BE).

---

## 2. Requirements (`R1..R8`)

| ID | Requirement | Source |
|---|---|---|
| **R1** | Map trường `language` từ `MovieRecapVideoDTO` (fallback `resolvedLanguage`) vào domain model `ReviewSource`. | User request + Codebase audit |
| **R2** | Mặc định chế độ ngôn ngữ review là **Ngôn ngữ ứng dụng (`APP_LANGUAGE`)**: chỉ hiển thị các nguồn review khớp ngôn ngữ hiện tại của app. | User request |
| **R3** | Khi phim **không có review đúng ngôn ngữ app** nhưng **có review ở ngôn ngữ khác**, hiển thị UI trên `ReviewSourceSection` hỏi/cho phép người dùng bấm chuyển sang xem review ở ngôn ngữ khác; bấm vào lập tức hiển thị các nguồn ngôn ngữ khác cho phim đó. | User request |
| **R4** | **Lần đầu tiên** người dùng bấm chuyển sang xem review ngôn ngữ khác, hiển thị **popup gợi ý 1 lần duy nhất** hỏi có muốn bật chế độ hiển thị tất cả ngôn ngữ về sau hay không (và hướng dẫn có thể đổi lại trong Cài đặt). Nếu đồng ý → lưu `ALL_LANGUAGES`; nếu bỏ qua → giữ `APP_LANGUAGE`. Các lần sau không hiện popup nữa. | User request |
| **R5** | Thêm mục cấu hình **Ngôn ngữ review** trong `SettingScreen` (dùng bottom sheet đồng bộ với Ngôn ngữ / Giao diện) với 2 giá trị: **Ngôn ngữ ứng dụng** (`APP_LANGUAGE`) và **Tất cả ngôn ngữ** (`ALL_LANGUAGES`), lưu bền vững qua `SharedPreferences`. | User request |
| **R6** | Khi thay đổi ngôn ngữ app hoặc thay đổi chế độ **Ngôn ngữ review** trong `SettingScreen`, `MovieDetailScreen` phản ứng đồng bộ tức thì theo cấu hình mới. | Reactive MVVM/UDF |
| **R7** | Hỗ trợ đầy đủ song ngữ **English** (`values/strings.xml`) và **Tiếng Việt** (`values-vi/strings.xml`) + Light/Dark theme + `TestTags`. | Existing app standards |
| **R8** | Tuân thủ `AGENTS.md` (`domain` thuần Kotlin, không thêm dependency vào `libs.versions.toml` / `build.gradle`), kèm unit tests fail-first trong `app/src/test/` và kiểm chứng `./gradlew testDebugUnitTest assembleDebug`. | `AGENTS.md` + `planning/SKILL.md` |

---

## 3. Existing Code & Blast Radius

### Files to Create
- **Domain (Pure Kotlin):**
  - `app/src/main/java/com/av/movie/domain/model/ReviewLanguageMode.kt`
  - `app/src/main/java/com/av/movie/domain/repository/ReviewLanguageRepository.kt`
- **Data:**
  - `app/src/main/java/com/av/movie/data/repository/ReviewLanguageRepositoryImp.kt`
- **Resources:**
  - `app/src/main/res/drawable/ic_settings_review_language.xml` (outline `24dp`, `strokeWidth="1.5"`)
- **Unit Tests (JUnit 4, JVM):**
  - `app/src/test/java/com/av/movie/domain/model/ReviewLanguageModeTest.kt`
  - `app/src/test/java/com/av/movie/data/repository/ReviewLanguageRepositoryImpTest.kt`

### Files to Modify
- **Domain & Data:**
  - `app/src/main/java/com/av/movie/domain/model/ReviewSource.kt` — Thêm `language`, `normalizeLanguageCode`, `matchesLanguage`, `prioritizeForLanguage`.
  - `app/src/main/java/com/av/movie/data/mapper/MovieRecapDTO2ReviewSources.kt` — Map `language` từ `item.language` (fallback `input.resolvedLanguage`).
  - `app/src/main/java/com/av/movie/di/RepositoryModule.kt` — Bind `ReviewLanguageRepositoryImp -> ReviewLanguageRepository`.
- **Movie Detail:**
  - `app/src/main/java/com/av/movie/presentation/screen/movieDetail/MovieDetailViewModel.kt` — Lọc nguồn theo `LanguageRepository` + `ReviewLanguageRepository`, trạng thái `hasOtherLanguageSources`, xử lý `onShowOtherLanguageReviewsClick` & popup gợi ý 1 lần (`showAllLanguagesSuggestionPopup`, `onAcceptAllLanguagesSuggestion`, `onDismissAllLanguagesSuggestion`).
  - `app/src/main/java/com/av/movie/presentation/screen/movieDetail/ReviewSourceSection.kt` — Bổ sung UI trạng thái không có review đúng ngôn ngữ nhưng có ngôn ngữ khác kèm nút *"Xem ngôn ngữ khác"*.
  - `app/src/main/java/com/av/movie/presentation/screen/movieDetail/MovieDetailScreen.kt` — Nối callback `onShowOtherLanguageReviews` và hiển thị `AllLanguagesReviewSuggestionDialog`.
- **Settings:**
  - `app/src/main/java/com/av/movie/presentation/screen/setting/SettingViewModel.kt` — Inject `ReviewLanguageRepository`, expose `currentReviewLanguageMode` & `onReviewLanguageModeSelected`.
  - `app/src/main/java/com/av/movie/presentation/screen/setting/SettingScreen.kt` — Thêm mục `SettingItemType.REVIEW_LANGUAGE` và `ReviewLanguagePickerBottomSheet` (2 tùy chọn: Ngôn ngữ ứng dụng / Tất cả ngôn ngữ).
- **Resources & Test Tags:**
  - `app/src/main/res/values/strings.xml` & `app/src/main/res/values-vi/strings.xml` — Thêm chuỗi song ngữ cho fallback review ngôn ngữ khác, popup gợi ý 1 lần và mục Cài đặt Ngôn ngữ review.
  - `app/src/main/java/com/av/movie/presentation/testing/TestTags.kt` — Thêm `MOVIE_DETAIL_REVIEW_OTHER_LANGUAGES_BUTTON`, `MOVIE_DETAIL_ALL_LANGUAGES_POPUP`, `MOVIE_DETAIL_ALL_LANGUAGES_POPUP_CONFIRM`, `MOVIE_DETAIL_ALL_LANGUAGES_POPUP_DISMISS`, `SETTING_REVIEW_LANGUAGE_ITEM`, `SETTING_REVIEW_LANGUAGE_SHEET`, `settingReviewLanguageOption(code)`.
- **Existing Unit Tests to Update:**
  - `app/src/test/java/com/av/movie/data/mapper/MovieRecapDTO2ReviewSourcesTest.kt`
  - `app/src/test/java/com/av/movie/presentation/screen/movieDetail/ReviewSourcesUiStateTest.kt`
  - `app/src/test/java/com/av/movie/presentation/screen/movieDetail/MovieDetailViewModelTest.kt`
  - `app/src/test/java/com/av/movie/presentation/screen/setting/SettingViewModelTest.kt`
  - `app/src/test/java/com/av/movie/presentation/testing/TestTagsTest.kt`

### What Must Stay Untouched
- `gradle/libs.versions.toml`, `build.gradle`, `app/build.gradle` — Không thêm dependency mới.
- `MovieRecapApi.kt`, `ReviewRepositoryImp.kt` — Giữ nguyên luồng gọi 2 bước Supabase.
- `VipRepository` / `VipGate` / `ThemeRepositoryImp` — Giữ nguyên cơ chế VIP vừa triển khai.

---

## 4. Behavior vs `main`

- **Added:**
  - Cấu hình `ReviewLanguageMode` (`APP_LANGUAGE` mặc định / `ALL_LANGUAGES`) lưu bền vững qua `ReviewLanguageRepository` và cờ một lần `review_all_languages_prompt_shown` `[R2, R4, R5]`.
  - UI fallback trên `ReviewSourceSection` khi thiếu review đúng ngôn ngữ app nhưng có ngôn ngữ khác, cùng `AllLanguagesReviewSuggestionDialog` chỉ hiện 1 lần duy nhất `[R3, R4]`.
  - Mục **Ngôn ngữ review** + bottom sheet chọn 2 chế độ trong `SettingScreen` `[R5]`.
- **Changed:**
  - `ReviewSource` & `MovieRecapDTO2ReviewSources`: giữ thêm mã ngôn ngữ `language` của từng video `[R1]`.
  - `MovieDetailViewModel`: lọc & sắp xếp nguồn review reactive theo `currentLanguage` + `reviewLanguageMode` + fallback theo phim `[R2, R3, R6]`.
- **Must Stay:**
  - Ưu tiên link phát được (`isEmbeddable == true`), popup mở YouTube cho link `!isEmbeddable`, luồng `Xem tiếp` và toàn bộ cơ chế VIP `[R8]`.

---

## 5. Execution Steps & Checks

1. **Step 1 — Viết unit tests fail-first (`ReviewLanguageModeTest`, `ReviewLanguageRepositoryImpTest`, cập nhật `MovieRecapDTO2ReviewSourcesTest`, `ReviewSourcesUiStateTest`, `MovieDetailViewModelTest`, `SettingViewModelTest`, `TestTagsTest`):**
   - **Check:** `./gradlew testDebugUnitTest` xác nhận fail-first.
2. **Step 2 — Triển khai `domain/` & `data/` (`ReviewLanguageMode`, `ReviewLanguageRepository`, `ReviewLanguageRepositoryImp`, `ReviewSource`, `MovieRecapDTO2ReviewSources`, `RepositoryModule`):**
   - **Check:** `ReviewLanguageModeTest`, `ReviewLanguageRepositoryImpTest`, `MovieRecapDTO2ReviewSourcesTest` PASS.
3. **Step 3 — Triển khai `MovieDetailViewModel`, `ReviewSourceSection`, `MovieDetailScreen` (fallback ngôn ngữ khác + popup gợi ý 1 lần):**
   - **Check:** `ReviewSourcesUiStateTest`, `MovieDetailViewModelTest` PASS.
4. **Step 4 — Triển khai `SettingViewModel`, `SettingScreen`, `ic_settings_review_language.xml`, `strings.xml` (EN/VI), `TestTags`:**
   - **Check:** `./gradlew testDebugUnitTest assembleDebug` PASS hoàn toàn.
5. **Step 5 — Final Verification:**
   - Kiểm tra `AGENTS.md` (pure Kotlin `domain`, không sửa `libs.versions.toml` / `build.gradle`, không trailing newline ở EOF).

---

## 6. Planned Commits (theo `.agents/skills/commit/SKILL.md`, trên branch `feat/review-language-preference`)

1. `[feat] add review language preference model, repository, and DTO language mapping` — `ReviewLanguageMode`, `ReviewLanguageRepository`, `ReviewLanguageRepositoryImp`, `ReviewSource`, `MovieRecapDTO2ReviewSources`, `RepositoryModule`, và unit tests tương ứng.
2. `[feat] filter MovieDetail reviews by language with other-language fallback and one-time prompt` — `MovieDetailViewModel`, `ReviewSourceSection`, `MovieDetailScreen`, `strings.xml` (EN/VI), `TestTags`, và unit tests tương ứng.
3. `[feat] add review language setting option in SettingScreen` — `SettingViewModel`, `SettingScreen`, `ic_settings_review_language.xml`, `SettingViewModelTest`, planning artifact.

---

## Version Changes

- **v1** (2026-12-13): Đề xuất ban đầu — lọc nguồn review theo ngôn ngữ app mặc định (`APP_LANGUAGE`), fallback cho phép xem ngôn ngữ khác khi thiếu review đúng ngôn ngữ, popup gợi ý chuyển sang `ALL_LANGUAGES` hiển thị đúng 1 lần, và mục cấu hình **Ngôn ngữ review** trong `SettingScreen`.
- **v2** (2026-12-13): Cập nhật theo xác nhận của user — đổi ngôn ngữ app mặc định lần đầu cài lấy theo ngôn ngữ hệ thống (`vi` → Tiếng Việt, còn lại → English), và tách `ReviewSourcePickerBottomSheet` thành 2 section riêng cho từng ngôn ngữ (mỗi section giữ nguyên độ ưu tiên `prioritizePlayable()` của riêng mình).