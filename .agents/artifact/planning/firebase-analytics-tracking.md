# Plan: Hệ thống Tracking hành vi người dùng với Firebase Analytics

## 1. Goal & Approach

Xây dựng hệ thống tracking gọn nhẹ, chuẩn **Clean Architecture** trên nền **Firebase Analytics (GA4)** cho **AV-Movie**, giúp đo lường đầy đủ hành vi khám phá phim, tìm kiếm, chọn nguồn review, và thói quen xem video (**số giây xem thực tế `watched_seconds`** + **tỷ lệ hoàn thành `is_completed`** dựa strictly theo `PlaybackState.ENDED`), cùng định danh ẩn danh theo thiết bị (`install_id` UUID lưu bền vững trong `SharedPreferences`).

### Approach Summary

1. **Lớp trừu tượng thuần Kotlin (`domain/analytics/`):**
   - `AnalyticsEvent.kt`: `sealed interface AnalyticsEvent` định nghĩa bộ **16 event cốt lõi** kiểu type-safe (`name: String`, `params: Map<String, Any>`), quy chuẩn `snake_case`, không bị gõ sai tên event/param.
   - `AnalyticsTracker.kt`: `interface AnalyticsTracker` (`track(event)`, `setUserProperty(name, value)`) và `NoOpAnalyticsTracker` để mọi ViewModel & unit test không phụ thuộc vào Android/Firebase SDK.

2. **Hạ tầng Firebase & Định danh ẩn danh (`core/analytics/` + `di/AnalyticsModule.kt`):**
   - `InstallIdProvider.kt`: sinh 1 `UUID` duy nhất ở lần mở app đầu tiên và lưu bền vững vào `SharedPreferences` (`av_movie_prefs`, key `"analytics_install_id"`), đảm bảo chuẩn chính sách Google Play và đo được chỉ số theo từng user (như trung bình số video/user).
   - `AnalyticsParamSanitizer.kt`: chuẩn hóa param theo giới hạn của Firebase Analytics (tên event & key `<= 40` ký tự, giá trị `String` tự cắt gọn `<= 100` ký tự, chuyển `Boolean` → `"true"`/`"false"` để lọc dễ dàng trên GA4).
   - `FirebaseAnalyticsTracker.kt`:
     - Kiểm tra an toàn `FirebaseApp.getApps(context).isNotEmpty()` trước khi khởi tạo `FirebaseAnalytics` (không crash nếu chưa đặt `app/google-services.json`).
     - Gắn `firebaseAnalytics.setUserId(installId)` để phân tích theo user ẩn danh.
     - Map `AnalyticsEvent.ScreenView` sang chuẩn `FirebaseAnalytics.Event.SCREEN_VIEW` + `FirebaseAnalytics.Param.SCREEN_NAME` để báo cáo **Pages and screens** của GA4 hoạt động sẵn.
     - Mọi thao tác bọc `runCatching` (fire-and-forget, không ảnh hưởng UI).
   - `LogcatAnalyticsTracker.kt` (chỉ bật khi `BuildConfig.DEBUG`) + `CompositeAnalyticsTracker.kt`: vừa xem event tức thì trên Logcat khi dev, vừa gửi lên Firebase Analytics.
   - `LocalAnalyticsTracker.kt` (`presentation/analytics/`): `CompositionLocal` cung cấp tại `MainActivity` cho các sự kiện thuần UI (chuyển tab, bấm card/thể loại, popup YouTube, `screen_view`).

3. **Đo thời gian xem video thực tế & trạng thái hoàn thành (`WatchProgressSessionTracker` + `VideoPlayerViewModel`):**
   - Mở rộng `WatchProgressSessionTracker` (pure Kotlin, inject `monotonicClockMillis: () -> Long`, production dùng `SystemClock::elapsedRealtime`):
     - Chỉ cộng dồn thời gian khi player đang ở trạng thái **`PlaybackState.PLAYING`**; tự tạm dừng bộ đếm khi `PAUSED`, `BUFFERING`, `ENDED` hoặc thoát màn hình (`ON_STOP`). Nhờ đó tua nhanh/lùi không làm sai lệch `watched_seconds`.
     - **`is_completed`** lấy **nguyên trạng từ `hasCompletedInSession`** (chỉ `true` khi player thực sự phát `PlaybackState.ENDED` — bao gồm cả trường hợp user seek tới cuối video và chạy hết; **không** dùng ngưỡng ước lượng 99%).
   - Theo dõi cả **review video** (`content_type = "review"`) và **trailer** (`content_type = "trailer"`), bắn `video_watch_session` 1 lần cho mỗi phiên xem khi kết thúc / rời màn hình.

4. **Cấu hình Gradle & `google-services.json` an toàn:**
   - Bổ sung vào `gradle/libs.versions.toml`: `firebase-bom = "33.7.0"` (tương thích hoàn toàn `compileSdk = 34`, `agp = 8.4.1`, `kotlin = 2.0.21`), `firebase-analytics`, và plugin `google-services = "4.4.2"`.
   - Trong `app/build.gradle`: áp dụng plugin `com.google.gms.google-services` **có điều kiện** khi `app/google-services.json` tồn tại (`if (file("google-services.json").exists())`). Như vậy project vẫn build & chạy test xanh 100% trước khi bạn copy `app/google-services.json` vào, và tự động kích hoạt gửi dữ liệu Firebase ngay khi bạn thêm file này (cho `applicationId = "com.av.movie"`).

### Bộ 16 Event cốt lõi sẽ triển khai

| Nhóm | Event name | Params chính |
|---|---|---|
| **App & Màn hình** | `app_open` | `language`, `theme_mode` |
| | `screen_view` | `screen_name` (`home`, `explore`, `search`, `category_detail`, `movie_detail`, `video_player`, `archive`, `setting`) |
| **Khám phá** | `movie_card_click` | `movie_id`, `source` (`home_carousel`, `home_popular`, `home_top_rated`, `category_detail`, `search_result`, `more_like_this`, `archive_saved`, `explore_history`) |
| | `home_genre_click` | `genre_id`, `genre_name` |
| | `home_see_all_click` | `category` |
| **Tìm kiếm** | `search_submitted` | `query`, `result_count`, `from_recent` |
| | `search_filter_applied` | `has_genre`, `has_year`, `has_language`, `has_min_rating`, `sort_by` |
| **Chi tiết phim** | `movie_detail_tab_selected` | `movie_id`, `tab` (`trailers`, `more_like_this`, `about`) |
| | `movie_save_toggled` | `movie_id`, `is_saved`, `source` (`movie_detail`, `archive_sheet`) |
| | `review_source_switched` | `movie_id`, `channel_name`, `is_embeddable`, `position` |
| | `review_sources_empty` | `movie_id`, `movie_title` |
| | `youtube_popup_action` | `movie_id`, `video_id`, `action` (`open_youtube`, `cancel`) |
| **Xem video** | `video_play_started` | `movie_id`, `video_id`, `content_type` (`review`/`trailer`), `entry_source` (`movie_detail`/`continue_watching`/`trailer`), `is_resume` |
| | `video_watch_session` | `movie_id`, `video_id`, `content_type`, `watched_seconds`, `duration_seconds`, `is_completed` |
| | `video_play_error` | `movie_id`, `video_id`, `error_code` |
| **Cài đặt** | `setting_changed` | `setting_key` (`language`/`theme`), `new_value` |

> **User Properties tự động đồng bộ:** `app_language` (`vi`/`en`), `theme_mode` (`light`/`dark`/`system`), cùng `user_id = install_id` (UUID ẩn danh lưu trong `SharedPreferences`).

### Giả định & Điểm cần xác nhận
- **A1 (Thêm dependency Firebase):** Cần xác nhận thêm `firebase-bom` (`33.7.0`), `firebase-analytics` và plugin `com.google.gms.google-services` (`4.4.2`) vào `gradle/libs.versions.toml`, `build.gradle`, `app/build.gradle` (theo đúng quy tắc `AGENTS.md`).
- **A2 (File `app/google-services.json`):** Hiện chưa có `app/google-services.json` trong repo. Đề xuất thêm `app/google-services.json` vào `.gitignore` và cấu hình Gradle áp dụng plugin có điều kiện để build/test luôn chạy ổn; khi bạn tải `google-services.json` từ Firebase Console (ứng với package `com.av.movie`) bỏ vào `app/` là chạy live ngay.
- **A3 (Tách log Debug vs Release):** Đề xuất ở bản Debug vẫn log ra Logcat (`AVAnalytics`) và **vẫn gửi Firebase** (để bạn kiểm tra trực tiếp bằng **Firebase DebugView** khi cắm máy test).

---

## 2. Requirements (`R1..R7`)

| ID | Requirement | Source |
|---|---|---|
| **R1** | Tích hợp **Firebase Analytics** thông qua lớp trừu tượng thuần Kotlin `AnalyticsTracker` / `AnalyticsEvent` (`domain/analytics/`), dễ test và không leak SDK Firebase vào `domain` hay ViewModel. | User request + `AGENTS.md` |
| **R2** | Định danh người dùng ẩn danh bằng `install_id` (`UUID` sinh 1 lần, lưu bền vững trong `SharedPreferences`) gắn vào `FirebaseAnalytics.setUserId(...)` để đo thói quen & trung bình số video mỗi user. | User request |
| **R3** | Ghi nhận phiên xem video (`video_watch_session`) với `watched_seconds` (thời gian `PLAYING` thực tế, không bị sai khi tua/pause/buffering) và `is_completed` dựa **strictly theo `PlaybackState.ENDED`** (tính cả trường hợp seek tới cuối video, không dùng ngưỡng 99%). | User request |
| **R4** | Ghi nhận đầy đủ bộ 16 event cốt lõi bao phủ hành trình: mở app, xem màn hình, khám phá, tìm kiếm/lọc, tương tác Movie Detail (tab, lưu phim, đổi nguồn review, nguồn rỗng, popup YouTube), phát/lỗi video và đổi cài đặt. | User request |
| **R5** | Tự động đồng bộ User Properties (`app_language`, `theme_mode`) khi khởi động và khi người dùng thay đổi trong `SettingScreen`. | Existing Settings architecture |
| **R6** | Build & unit tests chạy thành công ngay cả khi chưa đặt `app/google-services.json` (plugin áp dụng có điều kiện + `FirebaseAnalyticsTracker` kiểm tra `FirebaseApp.getApps(context)` an toàn). | Codebase audit (`app/build.gradle`) |
| **R7** | Tuân thủ `AGENTS.md` (`domain` thuần Kotlin, MVVM/UDF) và có bộ unit tests fail-first trong `app/src/test/` cho toàn bộ logic tracking & bộ đếm thời gian xem. | `AGENTS.md` + `planning/SKILL.md` |

---

## 3. Existing Code & Blast Radius

### Files to Create
- **Domain (Pure Kotlin):**
  - `app/src/main/java/com/av/movie/domain/analytics/AnalyticsEvent.kt`
  - `app/src/main/java/com/av/movie/domain/analytics/AnalyticsTracker.kt`
- **Core / Infrastructure:**
  - `app/src/main/java/com/av/movie/core/analytics/InstallIdProvider.kt`
  - `app/src/main/java/com/av/movie/core/analytics/AnalyticsParamSanitizer.kt`
  - `app/src/main/java/com/av/movie/core/analytics/FirebaseAnalyticsTracker.kt`
  - `app/src/main/java/com/av/movie/core/analytics/LogcatAnalyticsTracker.kt`
  - `app/src/main/java/com/av/movie/core/analytics/CompositeAnalyticsTracker.kt`
- **DI & Presentation Helper:**
  - `app/src/main/java/com/av/movie/di/AnalyticsModule.kt`
  - `app/src/main/java/com/av/movie/presentation/analytics/LocalAnalyticsTracker.kt`
- **Unit Tests (JUnit 4, JVM):**
  - `app/src/test/java/com/av/movie/core/analytics/AnalyticsParamSanitizerTest.kt`
  - `app/src/test/java/com/av/movie/core/analytics/InstallIdProviderTest.kt`

### Files to Modify
- **Build & Git Config:**
  - `gradle/libs.versions.toml` — Thêm `firebase-bom` (`33.7.0`), `firebase-analytics`, plugin `google-services` (`4.4.2`).
  - `build.gradle` — Khai báo `alias(libs.plugins.google.services) apply false`.
  - `app/build.gradle` — Thêm `firebase-bom` + `firebase-analytics` và áp dụng có điều kiện plugin `google-services` khi có `app/google-services.json`.
  - `.gitignore` — Thêm `app/google-services.json`.
- **Domain:**
  - `app/src/main/java/com/av/movie/domain/usecase/WatchProgressSessionTracker.kt` — Thêm đồng hồ monotonic đếm `watchedSeconds` thực tế khi `PLAYING` và `resolveWatchSessionSummary()` với `isCompleted = hasCompletedInSession`.
- **App Entry & Navigation:**
  - `app/src/main/java/com/av/movie/MainActivity.kt` — Inject `AnalyticsTracker`, cung cấp `LocalAnalyticsTracker`, bắn `AppOpen` (lần đầu) và đồng bộ user properties `app_language` / `theme_mode`.
  - `app/src/main/java/com/av/movie/presentation/navigation/Routes.kt` — Thêm `entrySource: String = "movie_detail"` vào `VideoPlayer`.
  - `app/src/main/java/com/av/movie/presentation/navigation/AVMovieNavGraph.kt` & `MainScreen.kt` — Tự động bắn `ScreenView` khi chuyển màn hình/tab; truyền `entrySource` (`"continue_watching"`, `"movie_detail"`, `"trailer"`).
- **ViewModels & Screens:**
  - `HomeScreen.kt` — Track `MovieCardClick`, `HomeGenreClick`, `HomeSeeAllClick`.
  - `ExploreScreen.kt` — Track `MovieCardClick(source = "explore_history")`.
  - `CategoryDetailScreen.kt` — Track `MovieCardClick(source = "category_detail")`.
  - `SearchViewModel.kt` & `SearchScreen.kt` — Track `SearchSubmitted`, `SearchFilterApplied`, `MovieCardClick(source = "search_result")`.
  - `MovieDetailViewModel.kt` & `MovieDetailScreen.kt` — Track `MovieSaveToggled`, `ReviewSourceSwitched`, `ReviewSourcesEmpty`, `MovieDetailTabSelected`, `MovieCardClick(source = "more_like_this")`, `YouTubePopupAction`.
  - `VideoPlayerViewModel.kt` & `VideoPlayerScreen.kt` — Track `VideoPlayStarted`, `VideoWatchSession` (`watched_seconds`, `duration_seconds`, `is_completed`), `VideoPlayError`.
  - `ArchiveViewModel.kt` & `ArchiveScreen.kt` — Track `MovieCardClick(source = "archive_saved")`, `MovieSaveToggled(isSaved = false, source = "archive_sheet")`.
  - `SettingViewModel.kt` — Track `SettingChanged` cho language/theme và cập nhật user properties.
- **Existing Unit Tests to Update:**
  - `WatchProgressSessionTrackerTest.kt`
  - `VideoPlayerViewModelTest.kt`
  - `SettingViewModelTest.kt`
  - `SearchViewModelTest.kt`
  - `MovieDetailViewModelTest.kt`
  - `ArchiveViewModelTest.kt`

### What Must Stay Untouched
- Toàn bộ logic lưu/xóa tiến độ Room hiện có của `WatchProgressSessionTracker` (`resolvePersistAction`).
- Các luồng API TMDB / Supabase và UI hiển thị người dùng hiện tại.

---

## 4. Behavior vs Current Branch

- **Added:**
  - Hệ thống `AnalyticsTracker` + 16 `AnalyticsEvent` type-safe trên nền **Firebase Analytics** kèm `LogcatAnalyticsTracker` ở bản debug `[R1, R4]`.
  - Định danh ẩn danh `InstallIdProvider` (UUID lưu trong `SharedPreferences`) gắn vào `FirebaseAnalytics.setUserId(...)` và đồng bộ User Properties `app_language`, `theme_mode` `[R2, R5]`.
  - Bộ đếm `watched_seconds` thực tế trong `WatchProgressSessionTracker` + `is_completed` theo đúng `PlaybackState.ENDED` (kể cả khi seek tới hết video) `[R3]`.
  - Cấu hình Gradle Firebase an toàn khi chưa có `app/google-services.json` và bộ unit tests fail-first `[R6, R7]`.
- **Changed:**
  - Route `VideoPlayer` thêm tham số mặc định `entrySource` để phân biệt xem từ `movie_detail` / `continue_watching` / `trailer` `[R4]`.
  - Các ViewModel (`Search`, `MovieDetail`, `VideoPlayer`, `Archive`, `Setting`) inject `AnalyticsTracker` (có default `NoOpAnalyticsTracker` trong internal constructor test) `[R1, R4]`.

---

## 5. Execution Steps & Checks

1. **Step 1 — Cấu hình Firebase dependencies (`gradle/libs.versions.toml`, `build.gradle`, `app/build.gradle`, `.gitignore`):**
   - **Check:** `./gradlew compileDebugKotlin` PASS (không cần `app/google-services.json`).
2. **Step 2 — Viết unit tests fail-first cho `domain/analytics`, `core/analytics` & `WatchProgressSessionTracker` (`AnalyticsParamSanitizerTest`, `InstallIdProviderTest`, `WatchProgressSessionTrackerTest`):**
   - **Check:** Các test mới fail như kỳ vọng → triển khai `AnalyticsEvent`, `AnalyticsTracker`, `InstallIdProvider`, `AnalyticsParamSanitizer`, `FirebaseAnalyticsTracker`, `LogcatAnalyticsTracker`, `CompositeAnalyticsTracker`, `AnalyticsModule`, `LocalAnalyticsTracker` và mở rộng `WatchProgressSessionTracker` → tất cả PASS.
3. **Step 3 — Nối tracking vào ViewModels & cập nhật unit tests (`VideoPlayerViewModel`, `MovieDetailViewModel`, `SearchViewModel`, `ArchiveViewModel`, `SettingViewModel`):**
   - Viết test fail-first cho từng ViewModel với `FakeAnalyticsTracker` → triển khai wiring → **Check:** `./gradlew testDebugUnitTest` PASS.
4. **Step 4 — Nối tracking vào `MainActivity`, Navigation (`AVMovieNavGraph`, `MainScreen`) & các Screen UI (`Home`, `Explore`, `CategoryDetail`, `Search`, `MovieDetail`, `VideoPlayer`, `Archive`):**
   - **Check:** `./gradlew testDebugUnitTest assembleDebug` PASS.
5. **Step 5 — Final Verification:**
   - Kiểm tra tuân thủ `AGENTS.md` (không có `android.*` / `firebase.*` trong `domain/`, không có trailing newline ở EOF) và hướng dẫn ngắn 3 bước gắn `app/google-services.json` + bật Firebase DebugView để kiểm chứng trên máy thật.

---

## 6. Planned Commits (theo `.agents/skills/commit/SKILL.md`, trên branch `feat/firebase-analytics-tracking`)

1. `[build] add Firebase Analytics BOM and conditional google-services setup` — `gradle/libs.versions.toml`, `build.gradle`, `app/build.gradle`, `.gitignore`.
2. `[feat] add Firebase Analytics core infrastructure and video watch metrics` — `domain/analytics/*`, `core/analytics/*`, `di/AnalyticsModule.kt`, `presentation/analytics/*`, `WatchProgressSessionTracker.kt`, unit tests.
3. `[feat] track core user events across screens and ViewModels` — `MainActivity`, Navigation, ViewModels, Screens, ViewModel unit tests, planning artifact.

---

## Version Changes

- **v1** (2026-12-12): Đề xuất ban đầu — tích hợp Firebase Analytics qua lớp trừu tượng thuần Kotlin (`AnalyticsTracker` + 16 `AnalyticsEvent`), định danh ẩn danh `install_id` (`SharedPreferences`), đo `watched_seconds` thực tế khi `PLAYING` + `is_completed` strictly theo `PlaybackState.ENDED` (không dùng ngưỡng 99%), và cấu hình Gradle an toàn khi chưa có `app/google-services.json`.