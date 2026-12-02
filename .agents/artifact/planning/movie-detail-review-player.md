# Plan: Chọn Nguồn Review & Màn Hình YouTube Player Xoay Ngang cho `MovieDetailScreen`

## 1. Goal & Scope
Mở rộng màn hình chi tiết phim (`MovieDetailScreen.kt`, `MovieDetailViewModel.kt`) và luồng điều hướng (`AVMovieNavGraph.kt`) để người dùng có thể:
1. Xem thông tin **nguồn review phim** đang được chọn ngay trong section `"Nguồn review"` ở cuối phần Header (ngay sau `Overview`, phía trên thanh 3 Tab) và mở **Bottom Sheet chọn nguồn** thông qua nút icon đổi nguồn.
2. Hiển thị **ảnh thumbnail của link YouTube đang chọn** trên vùng Hero Image của `MovieDetailScreen` (tự động chọn nguồn đầu tiên làm mặc định, fallback về poster phim khi chưa tải xong/không có nguồn/lỗi ảnh) trong khi vẫn giữ nguyên khung `340.dp`, scrim và hành vi cuộn collapse hiện tại.
3. Khi bấm nút **`Play`** trên `MovieDetailScreen` (hoặc bấm vào một item YouTube trong tab **`Trailers`**), điều hướng sang **màn hình Player riêng (`VideoPlayerScreen`) mặc định xoay ngang toàn màn hình (landscape fullscreen)** sử dụng thư viện `android-youtube-player`.

---

## 2. Requirements (`R1..R7`)

| ID | Requirement | Source |
|---|---|---|
| **R1** | **Nguồn dữ liệu Review (Clean Architecture):** Tạo domain model `ReviewSource` thuần Kotlin, interface `ReviewRepository` (`domain/repository/`), và `MockReviewRepositoryImp` (`data/repository/`) chứa 3–5 link YouTube thật mẫu (đủ title, tên kênh, URL/videoId), bind qua Hilt trong `RepositoryModule` để dễ thay bằng API thật sau này. | User request + `/grill-me` Q1 + `AGENTS.md` |
| **R2** | **Section `"Nguồn review"` trong Header:** Đặt ở **cuối `MovieDetailHeaderContent`** (ngay sau `Overview`, phía trên thanh 3 Tab). Bố cục gồm tiêu đề section `"Nguồn review"`, phía dưới là 1 hàng gồm bên trái `Column` 2 dòng dọc (`title` và `channelName`, mỗi dòng **tối đa 1 dòng**, `TextOverflow.Ellipsis`) và bên phải là **1 icon button đổi nguồn**. Chỉ nhấn vào icon button mới mở popup chọn nguồn. Nếu không có nguồn review, hiện trạng thái rỗng gọn và ẩn/vô hiệu hóa icon đổi nguồn. | User request + `/grill-me` Q4 |
| **R3** | **Popup chọn nguồn (`ModalBottomSheet`):** Đồng bộ với `SearchFilterBottomSheet.kt` hiện có, hỗ trợ Light/Dark theme. Mỗi item hiển thị **thumbnail YouTube 16:9 nhỏ + title + tên kênh + trạng thái đang chọn** (highlight + checkmark). Khi chọn 1 item -> cập nhật nguồn đang chọn & Hero thumbnail ngay lập tức và đóng sheet (chưa tự chuyển sang màn Player; bấm `Play` mới phát). | User request + `/grill-me` Q5 |
| **R4** | **Hero Image trên `MovieDetailScreen`:** Tự động chọn nguồn review đầu tiên làm mặc định và đổi ngay Hero Image sang **ảnh thumbnail YouTube** của nguồn đó (`https://img.youtube.com/vi/{videoId}/hqdefault.jpg`). Fallback về poster/backdrop phim khi đang tải, không có nguồn review, hoặc ảnh YouTube lỗi. Giữ nguyên chiều cao Hero `340.dp`, gradient scrim, và cơ chế cuộn collapse + pinned toolbar hiện tại; không gắn click trực tiếp lên Hero. | User request + `/grill-me` Q3, Q7 |
| **R5** | **Màn hình Player riêng xoay ngang (`VideoPlayerScreen`):** Dùng thư viện `com.pierfrancescosoffritti.androidyoutubeplayer:core:12.1.2` (đã được người dùng xác nhận ở Q2; chọn `12.1.2` tương thích `compileSdk 34`). Màn hình mặc định khóa xoay ngang (`SCREEN_ORIENTATION_SENSOR_LANDSCAPE`), ẩn system bars (immersive fullscreen), có nút Back thoát về `MovieDetailScreen` và khôi phục lại orientation + system bars, đồng thời giải phóng player đúng lifecycle. Khai báo `android:configChanges` trên `MainActivity` để xoay ngang không recreate Activity. | User request + `/grill-me` Q2, Q3, Q6 |
| **R6** | **Nối nút `Play` & tab `Trailers` sang `VideoPlayerScreen`:** Nút `Play` trong `MovieAction` mở `VideoPlayerScreen` với nguồn review đang chọn (disable khi không có nguồn review). Bấm vào item trong tab `Trailers` có `site == "YouTube"` và `key` hợp lệ cũng mở cùng `VideoPlayerScreen`. | User request + `/grill-me` Q3, Q6 |
| **R7** | **Kiến trúc, TestTags & Unit Tests:** Tuân thủ `AGENTS.md` (`domain` thuần Kotlin, MVVM/UDF, `ResultData`, Compose hoisting + `Modifier`, Light/Dark + `@Preview`), bổ sung `TestTags`, viết unit tests (`app/src/test/`) kiểm tra trước cho mọi logic mới, và pass `./gradlew testDebugUnitTest --no-daemon` + `./gradlew :app:assembleDebug --no-daemon`. | `AGENTS.md` + `planning/SKILL.md` |

---

## 3. Approach & Architecture

### 3.1. Domain & Data Layer (`R1`)
- **`domain/model/ReviewSource.kt`** (thuần Kotlin, không import `android.*` / `androidx.*`):
  ```kotlin
  data class ReviewSource(
      val id: String,
      val title: String,
      val channelName: String,
      val youtubeUrl: String,
      val videoId: String
  )
  ```
- **`domain/repository/ReviewRepository.kt`**:
  ```kotlin
  interface ReviewRepository {
      suspend fun getReviewSources(
          movieId: Int,
          movieTitle: String
      ): ResultData<List<ReviewSource>, String>
  }
  ```
- **`core/utils/YouTubeUtils.kt`**:
  - `extractYouTubeVideoId(urlOrId: String): String?` — hỗ trợ các định dạng phổ biến (`youtube.com/watch?v=...`, `youtu.be/...`, `youtube.com/embed/...`, `youtube.com/shorts/...`, hoặc raw 11-ký tự video ID).
  - `getYouTubeThumbnailUrl(videoId: String): String` — trả về `https://img.youtube.com/vi/$videoId/hqdefault.jpg` (hoặc `""` nếu `videoId.isBlank()`).
  - `resolveMovieHeroImageUrl(selectedReview: ReviewSource?, posterPath: String, backdropPath: String): String` — ưu tiên thumbnail YouTube của `selectedReview`, fallback về `getFullPosterPath(posterPath.ifBlank { backdropPath })`.
  - `isPlayableYouTubeVideo(site: String, key: String): Boolean` — kiểm tra `site.equals("YouTube", ignoreCase = true) && key.isNotBlank()` cho tab `Trailers`.
- **`data/repository/MockReviewRepositoryImp.kt`** + **`di/RepositoryModule.kt`**:
  - Cung cấp 4 nguồn review YouTube mẫu với link YouTube thật đang hoạt động (nhúng được qua IFrame), tùy biến tiêu đề kèm `movieTitle` cho tự nhiên khi duyệt nhiều phim khác nhau.
  - Bind `MockReviewRepositoryImp` -> `ReviewRepository` bằng `@Binds @Singleton` trong `RepositoryModule`.
  - Theo `AGENTS.md` §3.1 (Pragmatic UseCase Policy), không tạo UseCase trung gian thừa vì lấy danh sách review là thao tác đơn giản từ một repository; `MovieDetailViewModel` inject trực tiếp `ReviewRepository`.

### 3.2. ViewModel & State Management (`R1`, `R2`, `R3`, `R4`)
- Trong **`MovieDetailViewModel.kt`**, giữ nguyên `detailMovieState: StateFlow<MovieDetailUiState>` và bổ sung thêm một state riêng biệt, bất biến:
  ```kotlin
  data class ReviewSourcesUiState(
      val isLoading: Boolean = false,
      val sources: List<ReviewSource> = emptyList(),
      val selectedSourceId: String? = null,
      val errorMessage: String? = null
  ) {
      val selectedSource: ReviewSource?
          get() = sources.firstOrNull { it.id == selectedSourceId } ?: sources.firstOrNull()
  }
  ```
- Luồng xử lý trong `MovieDetailViewModel`:
  1. Inject `ReviewRepository` bên cạnh `GetFullDetailMovieUseCase`.
  2. Trong `loadMovieDetail(movie, forceRefresh)`: song song với `getFullDetailMovieUseCase(movie.id)`, gọi `reviewRepository.getReviewSources(movie.id, movie.title)` trên coroutine riêng (`reviewLoadJob`) để không làm chậm hoặc kéo hỏng phần thông tin chi tiết phim nếu review lỗi.
  3. Khi `ResultData.Success`: cập nhật `sources` và tự động chọn nguồn đầu tiên (`selectedSourceId = sources.firstOrNull()?.id`) nếu chưa chọn hoặc vừa chuyển sang phim khác (`loadedMovieId != movie.id`).
  4. Bổ sung action `selectReviewSource(sourceId: String)` để cập nhật `selectedSourceId` khi người dùng chọn trong Bottom Sheet.
  5. Việc bấm `toggleSave()` không làm mất hay reset `selectedSourceId`.

### 3.3. UI trên `MovieDetailScreen` (`R2`, `R3`, `R4`, `R6`)
- **Hero Image (`MovieDetailHeaderContent`):**
  - Tính URL ảnh qua `resolveMovieHeroImageUrl(selectedReview, movie.posterPath, movie.backdropPath)`.
  - `AsyncImage` giữ nguyên `height(340.dp)`, `ContentScale.Crop`, top/bottom gradient scrim, `TestTags.MOVIE_DETAIL_POSTER`; khi thumbnail YouTube không tải được (`onError`), tự fallback sang URL poster/backdrop của phim trước khi rơi về `ic_launcher_background`.
- **Nút `Play` (`MovieAction.kt`):**
  - Thêm tham số `isPlayEnabled: Boolean = true` (mặc định `true` để không phá vỡ caller/preview cũ). Khi `selectedReview == null`, hiển thị trạng thái disabled (giảm alpha + không click được). Khi bấm `Play`, gọi `onPlayReviewClick(selectedReview)`.
- **Section `"Nguồn review"` (`ReviewSourceSection.kt` trong `presentation/screen/movieDetail/`):**
  - Đặt ngay sau `Overview` ở cuối `MovieDetailHeaderContent` (với khoảng cách `16.dp` phía trên & dưới).
  - Bố cục:
    - Tiêu đề `"Nguồn review"` (`titleSmall`/`titleMedium`, `FontWeight.SemiBold`, màu `onBackground`).
    - Container bo góc nhẹ (`RoundedCornerShape(12.dp)`, nền `MaterialTheme.colorScheme.surface`, viền `outline`) chứa `Row(verticalAlignment = Alignment.CenterVertically)`:
      - Bên trái (`Modifier.weight(1f)`): `Column` 2 dòng dọc:
        - Dòng 1: `selectedSource.title` (`maxLines = 1`, `overflow = TextOverflow.Ellipsis`, `FontWeight.SemiBold`, `onBackground`).
        - Dòng 2: `selectedSource.channelName` (`maxLines = 1`, `overflow = TextOverflow.Ellipsis`, `onSurfaceVariant`).
      - Bên phải: `IconButton` đổi nguồn (icon `Icons.Rounded.SwapHoriz` hoặc `Icons.Outlined.VideoLibrary` / `Icons.Rounded.ExpandMore`, `contentDescription = "Đổi nguồn review"`, `testTag = TestTags.MOVIE_DETAIL_CHANGE_REVIEW_SOURCE_BUTTON`) -> nhấn vào mở `ReviewSourcePickerBottomSheet`.
  - Hỗ trợ trạng thái `isLoading` (indicator gọn) và trạng thái rỗng (`"Chưa có nguồn review"`).
- **Popup chọn nguồn (`ReviewSourcePickerBottomSheet.kt` trong `presentation/screen/movieDetail/`):**
  - Dùng `ModalBottomSheet` (`skipPartiallyExpanded = true`, `containerColor = MaterialTheme.colorScheme.surface`, đồng bộ `SearchFilterBottomSheet.kt`).
  - Header `"Chọn nguồn review"` + `HorizontalDivider`.
  - `LazyColumn` hiển thị từng `ReviewSource`:
    - Thumbnail YouTube 16:9 (`width(112.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(8.dp))`) qua `AsyncImage`.
    - `Column(Modifier.weight(1f))`: `title` (`maxLines = 2, Ellipsis`, `SemiBold`) + `channelName` (`maxLines = 1, Ellipsis`, `onSurfaceVariant`).
    - Nếu đang được chọn: viền/nền tint `BrandPrimary` + icon `Icons.Filled.CheckCircle` màu `BrandPrimary`.
  - Bấm vào item -> gọi `onSelectSource(source)` và `onDismiss()`.
- **Tab `Trailers` (`VideoSection` / `TrailerItem`):**
  - Thêm callback `onTrailerClick: (Video) -> Unit = {}` cho `VideoSection` & `TrailerItem`.
  - Khi `isPlayableYouTubeVideo(data.site, data.key)` là `true`, gắn `Modifier.clickable { onTrailerClick(data) }` mở `VideoPlayerScreen`.

### 3.4. Màn hình `VideoPlayerScreen` xoay ngang (`R5`, `R6`)
- **Dependency (`gradle/libs.versions.toml` & `app/build.gradle`):**
  - Thêm `android-youtube-player = "12.1.2"` và alias `android-youtube-player = { group = "com.pierfrancescosoffritti.androidyoutubeplayer", name = "core", version.ref = "android-youtube-player" }`.
  - Lý do chọn `12.1.2`: tương thích hoàn toàn với `compileSdk 34` + `JavaVersion.VERSION_1_8` của dự án (nhánh `13.x` yêu cầu `compileSdk 36` + Java 17).
- **Manifest (`AndroidManifest.xml`):**
  - Thêm `android:configChanges="orientation|screenSize|screenLayout|smallestScreenSize|keyboardHidden"` vào thẻ `<activity android:name="com.av.movie.MainActivity" ...>` để xoay ngang / xoay dọc mượt mà không phá hủy Activity và không khởi tạo lại `YouTubePlayerView`.
- **Navigation (`Routes.kt` & `AVMovieNavGraph.kt`):**
  - Thêm route:
    ```kotlin
    @Serializable
    data class VideoPlayer(
        val videoId: String,
        val title: String = "",
        val subtitle: String = ""
    )
    ```
  - Đăng ký `composable<VideoPlayer>` trong `AVMovieNavGraph` và nối callback `onNavigateToVideoPlayer: (videoId: String, title: String, subtitle: String) -> Unit` từ `MovieDetailScreenVM`.
- **Màn hình `VideoPlayerScreen.kt` (`presentation/screen/videoPlayer/`):**
  - `DisposableEffect(Unit)`:
    - Khóa xoay ngang: `activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE`.
    - Ẩn status bar & navigation bar (immersive sticky) qua `WindowCompat.getInsetsController`.
    - Khi `onDispose`: trả về `ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED` và hiện lại system bars.
  - Nhúng `YouTubePlayerView` bằng `AndroidView`:
    - `enableAutomaticInitialization = false`
    - `lifecycleOwner.lifecycle.addObserver(playerView)`
    - Khởi tạo với `IFramePlayerOptions.Builder().controls(1).fullscreen(0).rel(0).origin("https://${context.packageName}").build()` (tránh YouTube embed Error 153 và tránh nút fullscreen thừa vì màn hình đã là landscape fullscreen).
    - `onReady`: gọi `youTubePlayer.loadVideo(videoId, 0f)`.
    - `onError`: hiển thị overlay lỗi gọn kèm nút **Thử lại** và nút **Mở trên YouTube** (Intent fallback phòng trường hợp video bị chủ kênh chặn nhúng).
    - `onDispose`: gỡ observer & gọi `playerView.release()` để không rò rỉ âm thanh/WebView.
  - Overlay trên góc trái: nút Back tròn bán trong suốt (`Icons.AutoMirrored.Filled.ArrowBack`, `testTag = TestTags.VIDEO_PLAYER_BACK_BUTTON`) + tiêu đề/tên kênh gọn nhẹ, tránh đè lên thanh điều khiển phía dưới của YouTube Player.

---

## 4. Behavior vs `develop/phucnguyen/main`

| Hạng mục | Trạng thái so với `develop/phucnguyen/main` | Liên kết Req |
|---|---|---|
| Domain model `ReviewSource`, `ReviewRepository`, `MockReviewRepositoryImp`, binding trong `RepositoryModule`, và `YouTubeUtils` | **Added** | `R1` |
| Dependency `android-youtube-player:12.1.2` trong `libs.versions.toml` + `app/build.gradle`, và `configChanges` trong `AndroidManifest.xml` | **Added** | `R5` |
| Route `VideoPlayer` và màn hình `VideoPlayerScreen` (xoay ngang toàn màn hình) | **Added** | `R5`, `R6` |
| Section `"Nguồn review"` (sau `Overview`) và `ReviewSourcePickerBottomSheet` (`ModalBottomSheet`) | **Added** | `R2`, `R3` |
| Hero Image trên `MovieDetailScreen` ưu tiên hiển thị thumbnail YouTube của nguồn review đang chọn (fallback poster) | **Changed** | `R4` |
| Nút `Play` trên `MovieDetailScreen` (`MovieDetailScreenVM` + `MovieAction`) & click `TrailerItem` trong tab `Trailers` điều hướng sang `VideoPlayerScreen` | **Changed** | `R6` |
| `MovieDetailViewModel` tải thêm nguồn review song song và quản lý `reviewSourcesState` + `selectReviewSource()` | **Changed** | `R1`, `R2`, `R3`, `R4` |
| Không xóa tính năng hay dữ liệu hiện có nào | **Removed (None)** | — |
| Hành vi cuộn/collapse Header (`340.dp` + scrim + `MovieDetailPinnedTopBar`), nút `Save`, `GenreChip`, `Overview` ("View More"/"Show less"), 3 Tabs (`Trailers`, `More like this`, `About`), luồng truyền `Movie` qua Navigation, và toàn bộ unit tests hiện có | **Must stay** | `R4`, `R7` |

---

## 5. Files to Create, Modify, and Test

### Files to Modify
- `gradle/libs.versions.toml` — Thêm version & alias `android-youtube-player = "12.1.2"`.
- `app/build.gradle` — Thêm `implementation libs.android.youtube.player`.
- `app/src/main/AndroidManifest.xml` — Thêm `android:configChanges="orientation|screenSize|screenLayout|smallestScreenSize|keyboardHidden"` cho `MainActivity`.
- `app/src/main/java/com/av/movie/di/RepositoryModule.kt` — Bind `MockReviewRepositoryImp` -> `ReviewRepository`.
- `app/src/main/java/com/av/movie/presentation/navigation/Routes.kt` — Thêm `@Serializable data class VideoPlayer(val videoId: String, val title: String = "", val subtitle: String = "")`.
- `app/src/main/java/com/av/movie/presentation/navigation/AVMovieNavGraph.kt` — Đăng ký `composable<VideoPlayer>` và truyền callback điều hướng vào `MovieDetailScreenVM`.
- `app/src/main/java/com/av/movie/presentation/components/MovieAction.kt` — Thêm `isPlayEnabled: Boolean = true`.
- `app/src/main/java/com/av/movie/presentation/screen/movieDetail/MovieDetailViewModel.kt` — Inject `ReviewRepository`, thêm `ReviewSourcesUiState`, tải nguồn review song song, auto-select nguồn đầu tiên, thêm `selectReviewSource(sourceId: String)`.
- `app/src/main/java/com/av/movie/presentation/screen/movieDetail/MovieDetailScreen.kt` — Hero Image dùng thumbnail YouTube có fallback poster, đặt `ReviewSourceSection` cuối Header sau `Overview`, hiển thị `ReviewSourcePickerBottomSheet`, nối `onPlayClick` và `onTrailerClick` sang `VideoPlayerScreen`, cập nhật Light/Dark Previews.
- `app/src/main/java/com/av/movie/presentation/testing/TestTags.kt` — Thêm tag cho section nguồn review, nút đổi nguồn, bottom sheet, item nguồn review, và màn hình `VideoPlayerScreen`.

### Files to Create
- `app/src/main/java/com/av/movie/domain/model/ReviewSource.kt` — Pure Kotlin domain model.
- `app/src/main/java/com/av/movie/domain/repository/ReviewRepository.kt` — Pure Kotlin repository interface.
- `app/src/main/java/com/av/movie/data/repository/MockReviewRepositoryImp.kt` — Mock repository với danh sách link YouTube thật.
- `app/src/main/java/com/av/movie/core/utils/YouTubeUtils.kt` — Parse YouTube videoId, tạo thumbnail URL, resolve Hero URL (kèm fallback), kiểm tra trailer YouTube hợp lệ.
- `app/src/main/java/com/av/movie/presentation/screen/movieDetail/ReviewSourceSection.kt` — Section `"Nguồn review"` (title + channelName 1 dòng vertical + icon button đổi nguồn) kèm Light/Dark Previews.
- `app/src/main/java/com/av/movie/presentation/screen/movieDetail/ReviewSourcePickerBottomSheet.kt` — `ModalBottomSheet` chọn nguồn (thumbnail nhỏ + title + tên kênh + dấu chọn) kèm Light/Dark Previews.
- `app/src/main/java/com/av/movie/presentation/screen/videoPlayer/VideoPlayerScreen.kt` — Màn hình YouTube Player xoay ngang toàn màn hình (`android-youtube-player` + khóa landscape + immersive system bars + Back + error fallback).

### Unit Tests to Create / Update (`app/src/test/`)
- `app/src/test/java/com/av/movie/core/utils/YouTubeUtilsTest.kt` — Kiểm tra `R1`, `R4`, `R6` (extract videoId từ mọi định dạng URL YouTube, tạo thumbnail URL, resolve Hero URL ưu tiên YouTube & fallback poster/backdrop, kiểm tra `isPlayableYouTubeVideo`).
- `app/src/test/java/com/av/movie/data/repository/MockReviewRepositoryImpTest.kt` — Kiểm tra `R1` (trả về `ResultData.Success` không rỗng, mỗi item đủ `id`, `title`, `channelName`, `youtubeUrl`, `videoId` hợp lệ).
- `app/src/test/java/com/av/movie/presentation/screen/movieDetail/ReviewSourcesUiStateTest.kt` — Kiểm tra `R2`, `R3`, `R4` (auto-select phần tử đầu tiên, chọn nguồn khác cập nhật `selectedSource`, fallback khi `selectedSourceId` không tồn tại hoặc danh sách rỗng).
- `app/src/test/java/com/av/movie/presentation/testing/TestTagsTest.kt` — Cập nhật kiểm tra format các `TestTags` mới (`R7`).

---

## 6. Implementation Steps & Checks (Test-First per Requirement)

1. **Bước 1 — Cấu hình Dependency & Manifest (`R5`)**
   - Thêm `android-youtube-player = "12.1.2"` vào `gradle/libs.versions.toml` và `app/build.gradle`.
   - Thêm `android:configChanges` cho `MainActivity` trong `AndroidManifest.xml`.
   - **Check:** `./gradlew :app:compileDebugKotlin --no-daemon` sync & compile sạch.

2. **Bước 2 — Domain Model, Repository & YouTube Utilities (`R1`, `R4`, `R6`)**
   - Viết trước unit tests `YouTubeUtilsTest.kt` và `MockReviewRepositoryImpTest.kt` (chạy fail trước khi có implementation).
   - Tạo `ReviewSource.kt`, `ReviewRepository.kt`, `YouTubeUtils.kt`, `MockReviewRepositoryImp.kt`, và bind trong `RepositoryModule.kt`.
   - **Check:** `./gradlew testDebugUnitTest --tests "com.av.movie.core.utils.YouTubeUtilsTest" --tests "com.av.movie.data.repository.MockReviewRepositoryImpTest" --no-daemon` pass.

3. **Bước 3 — State & ViewModel cho Review Sources (`R1`, `R2`, `R3`, `R4`)**
   - Viết trước `ReviewSourcesUiStateTest.kt` (fail trước) kiểm tra chọn nguồn mặc định, đổi nguồn và fallback rỗng.
   - Cập nhật `MovieDetailViewModel.kt` để tải nguồn review song song, expose `reviewSourcesState`, và xử lý `selectReviewSource(sourceId)`.
   - **Check:** `./gradlew testDebugUnitTest --tests "com.av.movie.presentation.screen.movieDetail.*" --no-daemon` pass.

4. **Bước 4 — Màn hình `VideoPlayerScreen` & Navigation (`R5`, `R6`, `R7`)**
   - Cập nhật `TestTags.kt` & `TestTagsTest.kt`.
   - Thêm route `VideoPlayer` trong `Routes.kt`, tạo `VideoPlayerScreen.kt` (khóa landscape, immersive bars, `YouTubePlayerView` + lifecycle + `origin` + nút Back + error fallback), và nối route trong `AVMovieNavGraph.kt`.
   - **Check:** `./gradlew :app:compileDebugKotlin --no-daemon` & `./gradlew testDebugUnitTest --tests "com.av.movie.presentation.testing.TestTagsTest" --no-daemon` pass.

5. **Bước 5 — UI Section `"Nguồn review"`, Bottom Sheet chọn nguồn & Tích hợp `MovieDetailScreen` (`R2`, `R3`, `R4`, `R6`)**
   - Tạo `ReviewSourceSection.kt` và `ReviewSourcePickerBottomSheet.kt` (đầy đủ Light/Dark `@Preview`).
   - Cập nhật `MovieAction.kt` (`isPlayEnabled`) và `MovieDetailScreen.kt` (Hero thumbnail YouTube + fallback poster, đặt `ReviewSourceSection` sau `Overview`, mở sheet khi nhấn icon button đổi nguồn, nối nút `Play` và click `TrailerItem` sang `VideoPlayerScreen`).
   - **Check:** `./gradlew :app:compileDebugKotlin --no-daemon` pass.

6. **Bước 6 — Final Verification (`R7`)**
   - Chạy toàn bộ unit tests: `./gradlew testDebugUnitTest --no-daemon`.
   - Chạy build APK debug: `./gradlew :app:assembleDebug --no-daemon`.
   - Kiểm tra tuân thủ `AGENTS.md`: `domain/` không có import `android.*`/`androidx.*`, không thừa newline cuối file, file mới được `git add`.

---

## 7. Planned Commits (theo `.agents/skills/commit/SKILL.md`)

1. `[build] add android-youtube-player dependency and manifest config`
   - Riêng biệt cho `gradle/libs.versions.toml`, `app/build.gradle`, `app/src/main/AndroidManifest.xml` (theo quy tắc không gộp thay đổi dependency vào commit feature).
2. `[feat] add review source repository and YouTube utilities`
   - `ReviewSource.kt`, `ReviewRepository.kt`, `MockReviewRepositoryImp.kt`, `RepositoryModule.kt`, `YouTubeUtils.kt`, `YouTubeUtilsTest.kt`, `MockReviewRepositoryImpTest.kt`.
3. `[feat] add landscape YouTube video player screen`
   - `Routes.kt`, `AVMovieNavGraph.kt`, `VideoPlayerScreen.kt`, `TestTags.kt`, `TestTagsTest.kt`.
4. `[feat] add review source picker and hero thumbnail to movie detail`
   - `MovieAction.kt`, `MovieDetailViewModel.kt`, `ReviewSourceSection.kt`, `ReviewSourcePickerBottomSheet.kt`, `MovieDetailScreen.kt`, `ReviewSourcesUiStateTest.kt`.

---

## Version Changes
- **v1 (2026-12-02):** Initial plan proposal chốt đầy đủ từ `/grill-me`: `MockReviewRepositoryImp` sau `ReviewRepository`, `android-youtube-player:12.1.2` trên màn hình `VideoPlayerScreen` xoay ngang toàn màn hình (dùng chung cho nút `Play` nguồn review và tab `Trailers`), Hero Image tự động hiển thị thumbnail YouTube của nguồn review mặc định (fallback poster, giữ khung `340.dp` & collapse behavior), section `"Nguồn review"` đặt dưới cùng Header (sau `Overview`) với icon button mở `ModalBottomSheet` chọn nguồn.