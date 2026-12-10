# Plan: Lưu Tiến Độ Xem Review YouTube & Danh Sách "Xem tiếp" trên Màn Hình Favorite

## 1. Goal & Scope

Xây dựng tính năng **lưu tiến độ xem video Review YouTube** (`Continue Watching`) trong `VideoPlayerScreen` bằng cơ sở dữ liệu **Room**, và hiển thị danh sách **tối đa 15 phim đang xem dở dạng cuộn ngang** trên màn hình Favorite (`ArchiveScreen`), thay thế vị trí của 2 mục **Tải xuống** và **Phim yêu thích** hiện tại:

1. **Cơ sở dữ liệu cục bộ (Room 2.6.1 + KSP):** Lưu model gọn nhẹ của phim (`WatchProgress`) định danh theo `movieId` (chỉ áp dụng cho video **Review**, bỏ qua Teaser/Trailer), sắp xếp giảm dần theo thời gian xem gần nhất (`lastWatchedAtMillis DESC`), tự động giữ tối đa 15 item.
2. **Theo dõi & lưu tiến độ trong `VideoPlayerScreen`:** Ghi nhận giây hiện tại, tổng thời lượng và trạng thái phát của `android-youtube-player`. Lưu/xóa tiến độ khi người dùng thoát màn hình, chuyển nền (`ON_STOP`), hoặc đóng app. Khi xem hết (`ENDED`) thì xóa item khỏi DB; nếu ngay trong phiên player đó người dùng **replay** hoặc **seek về trước** thì **không tính (không lưu mốc mới)**, item vẫn bị xóa.
3. **Cập nhật nút Play trên `MovieDetailScreen`:** Khi phim đang mở có mốc tiến độ đã lưu khớp với nguồn Review đang chọn, nút **Play** tự động đổi nhãn thành **"Continue watching"** (EN) / **"Xem tiếp"** (VI) và phát tiếp từ mốc đã lưu.
4. **UI danh sách ngang trên màn hình Favorite (`ArchiveScreen`):**
   - Thay thế 2 nút *Tải xuống* và *Phim yêu thích*; ẩn hoàn toàn section khi danh sách trống; giữ nguyên cấu trúc cuộn hiện tại của `ArchiveScreen`.
   - Mỗi item dạng card ngang **kích thước bằng 2/3** card *Top Rated* trên `HomeScreen` (`167.dp`, tỉ lệ backdrop `16:9`), **không có badge điểm số**, có **thanh seekbar/tiến độ màu `BrandGradient` nằm dưới backdrop**, tiêu đề **tên phim tối đa 2 dòng**.
   - Nhấn vào item mở thẳng `VideoPlayerScreen` và phát tiếp từ mốc giây đã lưu; xem lại mục B trong danh sách `A -> B -> C` sẽ đẩy B lên đầu thành `B -> A -> C`.

---

## 2. Requirements (`R1..R7`)

| ID | Requirement | Source |
|---|---|---|
| **R1** | **Room Database & Lightweight Model (Clean Architecture):** Thêm Room `2.6.1` (`room-runtime`, `room-ktx`, `room-compiler`) cùng plugin KSP `2.0.21-1.0.27` (tránh lỗi tương thích KAPT + Kotlin 2.0.21, vẫn giữ nguyên `kapt` cho Hilt). Tạo model thuần Kotlin `WatchProgress` gọn hơn `Movie` (`movieId`, `videoId`, `movieTitle`, `backdropPath`, `positionSeconds`, `durationSeconds`, `lastWatchedAtMillis`), `WatchProgressEntity` (PK = `movieId`), `WatchProgressDao`, `AVMovieDatabase` (`core/database/`), `DatabaseModule` (`di/`), `WatchProgressRepository` (`domain/repository/`), và `WatchProgressRepositoryImp` (`data/repository/`). | User request + Q1 (Room 2.6.1) + `AGENTS.md` |
| **R2** | **Chỉ theo dõi video Review, Resume & Nhãn nút "Continue watching" trên `MovieDetailScreen`:** Định danh theo `movieId`. Chỉ bật theo dõi (`trackProgress = true`) khi mở từ nút **Play / Continue watching** (nguồn Review) ở `MovieDetailScreen` hoặc từ danh sách **Xem tiếp** ở `ArchiveScreen`. Bỏ qua hoàn toàn Teaser/Trailer (`trackProgress = false`, không lưu và không xóa tiến độ Review hiện có của phim). Nhấn item trong danh sách Xem tiếp mở thẳng `VideoPlayerScreen` và phát tiếp tại `positionSeconds` đã lưu. Trên `MovieDetailScreen`, observe `WatchProgress` theo `movieId`: nếu có mốc đã lưu (`positionSeconds > 0f`) khớp với `videoId` của nguồn Review đang chọn (và nhúng được), nút **Play** đổi thành **"Continue watching"** / **"Xem tiếp"** và phát tiếp từ mốc đó; nếu đổi sang nguồn Review khác thì nút về **"Play"** / **"Xem ngay"**, phát từ `0f` và ghi đè theo `movieId` khi lưu. | User request + Q2 + Q3 + Review v1 |
| **R3** | **Thời điểm lưu tiến độ (Thoát màn hình / Stop / Close App):** Theo dõi `onCurrentSecond`, `onVideoDuration`, `onStateChange` trong `VideoPlayerScreen`. Thực hiện lưu/xóa khi: (1) user thoát `VideoPlayerScreen` (`DisposableEffect.onDispose` & `ViewModel.onCleared`), (2) app dừng/chuyển nền/đóng (`Lifecycle.Event.ON_STOP`). Thao tác ghi/xóa DB chạy trên coroutine con trong `CoroutineScope` cấp ứng dụng (`@ApplicationScope`, `SupervisorJob() + Dispatchers.IO`) để không bị hủy giữa chừng khi thoát màn hình hoặc app đang đóng; coroutine con tự kết thúc và giải phóng ngay sau khi Room ghi/xóa xong. | User request + Review v1 |
| **R4** | **Xóa khi xem hết & Không lưu mốc mới nếu Replay / Seek lùi trong cùng phiên:** Khi player phát đến hết video (`PlayerState.ENDED`), đánh dấu `hasCompletedInSession = true` (sticky suốt phiên player đó) -> **xóa** item khỏi DB theo `movieId`. Nếu vẫn trong cùng phiên player đó mà người dùng **replay** hoặc **seek về trước**, `hasCompletedInSession` **giữ nguyên `true`** -> **không lưu mốc mới**, item vẫn bị xóa (chỉ theo dõi lại khi mở một phiên player mới). Không lưu nếu video chưa tải được thời lượng (`durationSeconds <= 0f`) hoặc chưa phát (`currentSecond <= 0f`). | User request + Review v1 |
| **R5** | **Sắp xếp giảm dần theo thời gian xem & Giới hạn tối đa 15 item:** Truy vấn `ORDER BY last_watched_at_millis DESC LIMIT 15`. Khi xem lại item B trong danh sách `A -> B -> C`, `lastWatchedAtMillis` của B được cập nhật mới nhất -> danh sách sắp xếp lại thành `B -> A -> C`. Khi ghi item thứ 16, tự động xóa bản ghi cũ nhất trong transaction `@Transaction` để DB chỉ giữ tối đa 15 item. | User request |
| **R6** | **UI danh sách ngang trên màn hình Favorite (`ArchiveScreen`):** Thay thế vị trí của 2 item *Tải xuống* và *Phim yêu thích* bằng section ngang **Xem tiếp** (`LazyRow`, tối đa 15 item). **Ẩn hoàn toàn section** khi danh sách trống. Mỗi item: kích thước ngang bằng **2/3** item *Top Rated* trên `HomeScreen` (`250.dp * 2/3 ≈ 167.dp`), ảnh **backdrop** của phim tỉ lệ `16:9` (fallback `posterPath`), **không có badge điểm số**, có **thanh seekbar tiến độ dùng `BrandGradient` (giống các component khác trong app) nằm dưới backdrop**, tiêu đề **tên phim tối đa 2 dòng** (`TextOverflow.Ellipsis`), hỗ trợ Light/Dark theme. Giữ nguyên phần `WatchHistory` và cấu trúc `Column` cuộn hiện tại của `ArchiveScreen` (không refactor cuộn). | User request + Q3 + Q4 + Review v1 |
| **R7** | **Localization, TestTags, Previews & Unit Tests:** Bổ sung string EN/VI (`archive_continue_watching`, `movie_action_continue_watching`), thêm `TestTags` cho section & item trên `ArchiveScreen`, tạo `@Preview` Light/Dark, viết unit tests (`app/src/test/`) theo hướng test-first cho toàn bộ logic mới, pass `./gradlew testDebugUnitTest --no-daemon` và `./gradlew :app:assembleDebug --no-daemon`, tuân thủ đầy đủ `AGENTS.md`. | `AGENTS.md` + `planning/SKILL.md` |

---

## 3. Approach & Architecture

### 3.1. Dependencies & Build Configuration (`R1`)
- **`gradle/libs.versions.toml`**:
  - Thêm `room = "2.6.1"` và `ksp = "2.0.21-1.0.27"` (khớp chính xác `kotlin = "2.0.21"` và `compileSdk = 34`).
  - Thêm libraries: `room-runtime`, `room-ktx`, `room-compiler`.
  - Thêm plugin: `google-devtools-ksp = { id = "com.google.devtools.ksp", version.ref = "ksp" }`.
- **`build.gradle` (root)**: khai báo `alias(libs.plugins.google.devtools.ksp) apply false`.
- **`app/build.gradle`**: apply `alias(libs.plugins.google.devtools.ksp)` (giữ nguyên `kapt` cho Dagger Hilt 2.48), thêm `implementation libs.room.runtime`, `implementation libs.room.ktx`, `ksp libs.room.compiler`.

### 3.2. Domain Layer — Pure Kotlin (`R1`, `R4`, `R5`)
Tuân thủ tuyệt đối `AGENTS.md` §2.1 (không import `android.*`, `androidx.*`):

- **`domain/model/WatchProgress.kt`**:
  ```kotlin
  data class WatchProgress(
      val movieId: Int,
      val videoId: String,
      val movieTitle: String,
      val backdropPath: String,
      val positionSeconds: Float,
      val durationSeconds: Float,
      val lastWatchedAtMillis: Long
  ) {
      val progressFraction: Float
          get() = if (durationSeconds > 0f) {
              (positionSeconds / durationSeconds).coerceIn(0f, 1f)
          } else {
              0f
          }
  }
  ```
- **`domain/repository/WatchProgressRepository.kt`**:
  ```kotlin
  interface WatchProgressRepository {
      fun observeContinueWatching(limit: Int = MAX_CONTINUE_WATCHING_ITEMS): Flow<List<WatchProgress>>
      fun observeProgressByMovieId(movieId: Int): Flow<WatchProgress?>
      suspend fun getProgressByMovieId(movieId: Int): WatchProgress?
      suspend fun saveProgress(progress: WatchProgress)
      suspend fun deleteProgress(movieId: Int)

      companion object {
          const val MAX_CONTINUE_WATCHING_ITEMS = 15
      }
  }
  ```
- **`domain/usecase/WatchProgressSessionTracker.kt`** (Non-trivial playback state machine — phù hợp `AGENTS.md` §3.1):
  - Pure Kotlin enum `PlaybackState`: `UNSTARTED`, `ENDED`, `PLAYING`, `PAUSED`, `BUFFERING`, `VIDEO_CUED`, `UNKNOWN`.
  - Sealed interface `WatchProgressAction`: `None`, `Save(val progress: WatchProgress)`, `Delete(val movieId: Int)`.
  - Quản lý trạng thái một phiên xem video:
    - `onVideoDuration(duration: Float)` -> cập nhật `durationSeconds` khi `duration > 0f`.
    - `onCurrentSecond(second: Float)` -> cập nhật `currentSecond`, đánh dấu `hasObservedPlayback = true` khi `second > 0f`. **Không** reset `hasCompletedInSession` nếu video đã từng `ENDED` trong phiên này.
    - `onPlaybackStateChanged(state: PlaybackState)`:
      - `ENDED` -> đặt `hasCompletedInSession = true` (**sticky** trong suốt phiên player) và `hasObservedPlayback = true`.
      - `PLAYING` -> đánh dấu `hasObservedPlayback = true` (nếu `hasCompletedInSession` đang là `true` do user bấm Replay sau khi xem hết, **giữ nguyên `true`** để không lưu mốc mới).
    - `resolvePersistAction(nowMillis: Long): WatchProgressAction`:
      1. Nếu `!trackProgress || movieId <= 0 || videoId.isBlank()` -> `None`.
      2. Nếu `hasCompletedInSession` -> `Delete(movieId)` (chỉ phát một lần cho đến khi đã xóa, không bao giờ chuyển sang `Save` trong cùng phiên).
      3. Nếu `!hasObservedPlayback || durationSeconds <= 0f || currentSecond <= 0f` -> `None`.
      4. Ngược lại -> `Save(WatchProgress(... positionSeconds = currentSecond.coerceIn(0f, durationSeconds), durationSeconds = durationSeconds, lastWatchedAtMillis = nowMillis))`.
    - Cơ chế fingerprint chống ghi/xóa trùng lặp khi `ON_STOP` và `onDispose` kích hoạt nối tiếp nhau mà không có sự kiện phát mới xen giữa (và không ghi lại nếu đã `Delete` sau `ENDED`).

### 3.3. Core, Data & DI Layer (`R1`, `R5`)
Tuân thủ `AGENTS.md` §2.2 & §2.3 (`core` chỉ chứa base DB setup; Entity/DAO/Mapper/RepositoryImp đặt trong `data`):

- **`data/local/entity/WatchProgressEntity.kt`**:
  - `@Entity(tableName = "watch_progress")`
  - `@PrimaryKey @ColumnInfo(name = "movie_id") val movieId: Int`
  - Các cột: `video_id`, `movie_title`, `backdrop_path`, `position_seconds`, `duration_seconds`, `last_watched_at_millis`.
- **`data/local/dao/WatchProgressDao.kt`**:
  - `observeRecent(limit: Int): Flow<List<WatchProgressEntity>>` (`ORDER BY last_watched_at_millis DESC LIMIT :limit`)
  - `observeByMovieId(movieId: Int): Flow<WatchProgressEntity?>` (`SELECT * FROM watch_progress WHERE movie_id = :movieId LIMIT 1`)
  - `getByMovieId(movieId: Int): WatchProgressEntity?`
  - `upsert(entity: WatchProgressEntity)` (`OnConflictStrategy.REPLACE`)
  - `trimToLimit(limit: Int)` (`DELETE FROM watch_progress WHERE movie_id NOT IN (SELECT movie_id FROM watch_progress ORDER BY last_watched_at_millis DESC LIMIT :limit)`)
  - `@Transaction suspend fun upsertAndTrim(entity: WatchProgressEntity, limit: Int)`
  - `deleteByMovieId(movieId: Int)`
- **`core/database/AVMovieDatabase.kt`**:
  - `@Database(entities = [WatchProgressEntity::class], version = 1, exportSchema = false)`
  - `abstract fun watchProgressDao(): WatchProgressDao`
  - `const val DATABASE_NAME = "av_movie_database"`
- **`data/mapper/WatchProgressMapper.kt`**:
  - Chuyển đổi hai chiều `WatchProgressEntity.toDomain()` và `WatchProgress.toEntity()`.
- **`data/repository/WatchProgressRepositoryImp.kt`**:
  - Implement `WatchProgressRepository`, gọi `watchProgressDao.upsertAndTrim(progress.toEntity(), WatchProgressRepository.MAX_CONTINUE_WATCHING_ITEMS)` để đảm bảo atomic upsert + cắt tối đa 15 item.
- **`di/DatabaseModule.kt`**:
  - Qualifier `@ApplicationScope`.
  - Provide `@Singleton AVMovieDatabase` (`Room.databaseBuilder(..., AVMovieDatabase.DATABASE_NAME).build()`), `@Singleton WatchProgressDao`, và `@Singleton @ApplicationScope CoroutineScope(SupervisorJob() + Dispatchers.IO)`.
  - Mỗi lệnh `applicationScope.launch { ... }` chỉ tạo một coroutine con tồn tại vài mili-giây để hoàn tất lệnh Room rồi tự đóng và giải phóng ngay, không giữ tham chiếu tới Activity/View/ViewModel.
- **`di/RepositoryModule.kt`**:
  - `@Binds @Singleton bindWatchProgressRepository(WatchProgressRepositoryImp): WatchProgressRepository`.

### 3.4. Presentation Layer — VideoPlayer, MovieDetail & Navigation (`R2`, `R3`, `R4`)
- **`presentation/navigation/Routes.kt`**:
  - Mở rộng `VideoPlayer` (giữ giá trị mặc định để tương thích ngược):
    ```kotlin
    @Serializable
    data class VideoPlayer(
        val videoId: String,
        val title: String = "",
        val subtitle: String = "",
        val movieId: Int = -1,
        val movieTitle: String = "",
        val backdropPath: String = "",
        val startSeconds: Float = 0f,
        val trackProgress: Boolean = false
    )
    ```
- **`presentation/screen/videoPlayer/VideoPlayerViewModel.kt`**:
  - `@HiltViewModel` inject `WatchProgressRepository` và `@ApplicationScope CoroutineScope`.
  - Expose `uiState: StateFlow<VideoPlayerUiState>` (`isInitialPositionReady`, `initialStartSeconds`).
  - `initSession(...)`:
    - Nếu `trackProgress && movieId > 0`: đọc `watchProgressRepository.getProgressByMovieId(movieId)` trên `viewModelScope` -> nếu tìm thấy cùng `videoId` và `positionSeconds > 0f` thì lấy làm `initialStartSeconds`, ngược lại lấy `routeStartSeconds.coerceAtLeast(0f)`. Khởi tạo `WatchProgressSessionTracker` và đặt `isInitialPositionReady = true`.
    - Nếu `!trackProgress`: đặt ngay `isInitialPositionReady = true`, `initialStartSeconds = 0f`.
  - Chuyển tiếp `onVideoDuration`, `onCurrentSecond`, `onPlaybackStateChanged` vào tracker.
  - `persistProgress()`: gọi `tracker.resolvePersistAction(...)`; nếu có thay đổi chưa lưu -> chạy `applicationScope.launch` gọi `saveProgress` hoặc `deleteProgress` (không bị hủy khi thoát màn hình/đóng app; tự đóng ngay sau khi thao tác Room hoàn thành).
  - Gọi `persistProgress()` thêm lần nữa trong `onCleared()` làm lưới an toàn cuối.
- **`presentation/screen/videoPlayer/VideoPlayerScreen.kt`**:
  - Thêm `VideoPlayerScreenVM` kết nối `VideoPlayerViewModel` với `VideoPlayerScreen` (giữ `VideoPlayerScreen` stateless/hoisted, dễ preview).
  - Chờ `isInitialPositionReady` (mất < 2ms từ SQLite cục bộ) rồi gọi `youTubePlayer.loadVideo(videoId, initialStartSeconds)` (kể cả khi bấm Retry).
  - Trong `AbstractYouTubePlayerListener`, override thêm `onCurrentSecond`, `onVideoDuration`, `onStateChange`.
  - Gắn `LifecycleEventObserver` bắt `Lifecycle.Event.ON_STOP` và `DisposableEffect.onDispose` gọi `onPersistProgress()`.
- **`presentation/screen/movieDetail/MovieDetailViewModel.kt` & `MovieDetailScreen.kt`**:
  - Inject thêm `WatchProgressRepository` vào `MovieDetailViewModel`, expose `watchProgress: StateFlow<WatchProgress?>` quan sát `observeProgressByMovieId(movie.id)` (reactive: khi quay lại từ `VideoPlayerScreen`, nhãn nút tự động cập nhật ngay).
  - Hàm thuần `hasMatchingWatchProgress(selectedReview: ReviewSource?, watchProgress: WatchProgress?): Boolean`: trả về `true` khi `selectedReview != null && selectedReview.isEmbeddable`, `watchProgress != null && watchProgress.positionSeconds > 0f`, và `videoId` của `selectedReview` khớp `watchProgress.videoId`.
  - Trong `MovieDetailHeaderContent`:
    - `playLabel` chọn theo thứ tự: `!isEmbeddable` -> `R.string.movie_action_open_youtube`; `hasMatchingWatchProgress(...)` -> `R.string.movie_action_continue_watching` (`"Continue watching"` / `"Xem tiếp"`); mặc định -> `R.string.movie_action_play`.
  - Cập nhật `onNavigateToVideoPlayer`:
    - Nút **Play / Continue watching** (Review): truyền `movieId = detail.movieDetail.id`, `movieTitle = detail.movieDetail.title`, `backdropPath = detail.movieDetail.backdropPath.ifBlank { detail.movieDetail.posterPath }`, `startSeconds = if (hasMatching) watchProgress.positionSeconds else 0f`, `trackProgress = true`.
    - Click item trong tab **Trailers**: `trackProgress = false`.
- **`presentation/screen/main/MainScreen.kt` & `AVMovieNavGraph.kt`**:
  - Thêm callback `onNavigateToContinueWatching: (WatchProgress) -> Unit = {}` vào `MainScreen` -> nối từ `ArchiveScreenVM` lên `AVMovieNavGraph` để điều hướng thẳng sang `VideoPlayer(..., startSeconds = progress.positionSeconds, trackProgress = true)`.

### 3.5. Presentation Layer — Favorite (`ArchiveScreen`) (`R5`, `R6`, `R7`)
- **`presentation/screen/archive/ArchiveViewModel.kt`**:
  - `@HiltViewModel` inject trực tiếp `WatchProgressRepository` (Pragmatic UseCase Policy `AGENTS.md` §3.1).
  - Expose `continueWatching: StateFlow<List<WatchProgress>>` dùng `stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())`.
- **`presentation/screen/archive/ContinueWatchingItem.kt`** (screen-specific component trong `presentation/screen/archive/`):
  - Kích thước: `Modifier.width(167.dp)` (bằng 2/3 của `250.dp` trong `HomeScreen` Top Rated).
  - Ảnh backdrop `aspectRatio(16f / 9f)`, `RoundedCornerShape(10.dp)`, `ContentScale.Crop`, tải qua `rememberThumbnailImageRequest(getFullBackdropPath(item.backdropPath))`, placeholder `R.drawable.placeholder_movie_backdrop`. **Không có `RatingBadge`**.
  - **Seekbar tiến độ màu `BrandGradient` nằm dưới backdrop** (`Spacer(6.dp)` dưới ảnh): thanh ngang chiều cao `4.dp`, bo tròn `RoundedCornerShape(2.dp)`, nền track `MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)`, phần tiến độ fill `Modifier.fillMaxHeight().fillMaxWidth(item.progressFraction).background(brush = BrandGradient)` (dùng `BrandGradient` đồng nhất với nút Play, Tab indicator, Genre chip...; gắn `testTag = TestTags.archiveContinueWatchingProgress(item.movieId)`).
  - Tiêu đề phim `item.movieTitle`: `maxLines = 2`, `overflow = TextOverflow.Ellipsis`, `fontSize = 13.sp`, `lineHeight = 17.sp`, `fontWeight = FontWeight.SemiBold`, `color = MaterialTheme.colorScheme.onBackground`.
  - Hỗ trợ Light & Dark `@Preview`.
- **`presentation/screen/archive/ArchiveScreen.kt`**:
  - Tạo `ArchiveScreenVM` inject `ArchiveViewModel`, thu thập `continueWatching` bằng `collectAsStateWithLifecycle()`.
  - **Giữ nguyên cấu trúc `Column` cuộn hiện tại của `MainContent` và `WatchHistory`** (không refactor cuộn).
  - Thay thế `ArchiveCategory` (2 nút *Tải xuống* & *Phim yêu thích*) bằng `ContinueWatchingSection` đặt phía trên `WatchHistory`.
  - Khi `continueWatching.isEmpty()` -> **ẩn hoàn toàn** `ContinueWatchingSection` (không render tiêu đề, không render khoảng trống thừa).
  - Khi có dữ liệu -> hiển thị tiêu đề `stringResource(R.string.archive_continue_watching)` + `LazyRow` (`contentPadding = PaddingValues(horizontal = 8.dp)`, `horizontalArrangement = Arrangement.spacedBy(12.dp)`), prefetch ảnh qua `PrefetchLazyListImages`.

---

## 4. Behavior vs `develop/phucnguyen/main`

| Hạng mục | Trạng thái so với `develop/phucnguyen/main` | Liên kết Req |
|---|---|---|
| Room `2.6.1` + KSP `2.0.21-1.0.27`, `AVMovieDatabase`, `WatchProgressEntity`, `WatchProgressDao`, `DatabaseModule`, `WatchProgress`, `WatchProgressRepository`, `WatchProgressRepositoryImp`, `WatchProgressSessionTracker` | **Added** | `R1`, `R4`, `R5` |
| `VideoPlayerViewModel`, `VideoPlayerScreenVM`, logic track giây/thời lượng/trạng thái, resume từ mốc đã lưu, lưu khi thoát/`ON_STOP`, xóa khi xem hết (và không lưu mốc mới nếu replay/seek lùi trong cùng phiên) | **Added** | `R2`, `R3`, `R4` |
| `ArchiveViewModel`, `ArchiveScreenVM`, `ContinueWatchingSection`, `ContinueWatchingItem` (ngang 2/3 Top Rated, tối đa 15 item, không badge điểm, có seekbar `BrandGradient` dưới backdrop, text tối đa 2 dòng, ẩn khi trống) | **Added** | `R5`, `R6` |
| Strings EN/VI `archive_continue_watching`, `movie_action_continue_watching` và `TestTags` cho `ArchiveScreen` / Continue Watching | **Added** | `R2`, `R7` |
| `MovieDetailViewModel` & `MovieDetailScreen` observe tiến độ theo `movieId`, đổi nút `Play` thành `Continue watching` / `Xem tiếp` khi khớp nguồn Review đang chọn; `Routes.VideoPlayer`, `AVMovieNavGraph`, `MainScreen` truyền thêm `movieId`, `movieTitle`, `backdropPath`, `startSeconds`, `trackProgress` (chỉ bật cho Review, tắt cho Trailer) | **Changed** | `R2` |
| `ArchiveScreen` bỏ 2 nút *Tải xuống* và *Phim yêu thích* (`ArchiveCategory`, `ArchiveItem`) và thay bằng danh sách ngang *Xem tiếp* | **Removed / Replaced** | `R6` |
| Phần `WatchHistory` & cấu trúc cuộn hiện tại trên `ArchiveScreen`, route `Download`/`DownloadMovieScreen`, tab `Trailers` mở `VideoPlayerScreen`, nút *Mở trên YouTube* fallback, và toàn bộ luồng/unit test hiện có | **Must stay** | `R2`, `R6`, `R7` |

---

## 5. Files to Create, Modify, and Test

### Files to Modify
- `gradle/libs.versions.toml` — Thêm `room = "2.6.1"`, `ksp = "2.0.21-1.0.27"`, `room-runtime`, `room-ktx`, `room-compiler`, plugin `google-devtools-ksp`.
- `build.gradle` — Khai báo `alias(libs.plugins.google.devtools.ksp) apply false`.
- `app/build.gradle` — Apply plugin `google.devtools.ksp`, thêm `room.runtime`, `room.ktx`, `ksp libs.room.compiler`.
- `app/src/main/java/com/av/movie/di/RepositoryModule.kt` — Bind `WatchProgressRepositoryImp` -> `WatchProgressRepository`.
- `app/src/main/java/com/av/movie/presentation/navigation/Routes.kt` — Mở rộng `VideoPlayer` với `movieId`, `movieTitle`, `backdropPath`, `startSeconds`, `trackProgress`.
- `app/src/main/java/com/av/movie/presentation/navigation/AVMovieNavGraph.kt` — Truyền `onNavigateToContinueWatching` cho `MainScreen`, cập nhật callback `MovieDetailScreenVM`, dùng `VideoPlayerScreenVM` tại `composable<VideoPlayer>`.
- `app/src/main/java/com/av/movie/presentation/screen/main/MainScreen.kt` — Thêm `onNavigateToContinueWatching: (WatchProgress) -> Unit = {}`, gọi `ArchiveScreenVM`.
- `app/src/main/java/com/av/movie/presentation/screen/movieDetail/MovieDetailViewModel.kt` — Inject `WatchProgressRepository`, expose `watchProgress: StateFlow<WatchProgress?>`, thêm helper `hasMatchingWatchProgress(...)`.
- `app/src/main/java/com/av/movie/presentation/screen/movieDetail/MovieDetailScreen.kt` — Đổi nhãn nút Play thành `"Continue watching"` / `"Xem tiếp"` khi khớp tiến độ đã lưu, truyền metadata phim & `trackProgress = true` cho nút Play (Review), `trackProgress = false` cho `onTrailerClick`.
- `app/src/main/java/com/av/movie/presentation/screen/videoPlayer/VideoPlayerScreen.kt` — Thêm `VideoPlayerScreenVM`, kết nối `onCurrentSecond`/`onVideoDuration`/`onStateChange`, `ON_STOP` & `onDispose` persist trigger, và `loadVideo(videoId, initialStartSeconds)`.
- `app/src/main/java/com/av/movie/presentation/screen/archive/ArchiveScreen.kt` — Thêm `ArchiveScreenVM`, thay `ArchiveCategory` bằng `ContinueWatchingSection` (ẩn khi trống), giữ nguyên cấu trúc cuộn & `WatchHistory`, cập nhật Light/Dark Previews.
- `app/src/main/java/com/av/movie/presentation/testing/TestTags.kt` — Thêm tags cho `ArchiveScreen` & Continue Watching.
- `app/src/main/res/values/strings.xml` — Thêm `archive_continue_watching` (`Continue Watching`) và `movie_action_continue_watching` (`Continue watching`).
- `app/src/main/res/values-vi/strings.xml` — Thêm `archive_continue_watching` (`Xem tiếp`) và `movie_action_continue_watching` (`Xem tiếp`).

### Files to Create
- `app/src/main/java/com/av/movie/domain/model/WatchProgress.kt` — Pure Kotlin lightweight model & `progressFraction`.
- `app/src/main/java/com/av/movie/domain/repository/WatchProgressRepository.kt` — Pure Kotlin repository interface (`MAX_CONTINUE_WATCHING_ITEMS = 15`).
- `app/src/main/java/com/av/movie/domain/usecase/WatchProgressSessionTracker.kt` — Pure Kotlin playback state machine xử lý lưu/xóa/sticky-completed khi replay hoặc seek lùi/trailer ignore.
- `app/src/main/java/com/av/movie/data/local/entity/WatchProgressEntity.kt` — Room Entity (`@PrimaryKey movieId`).
- `app/src/main/java/com/av/movie/data/local/dao/WatchProgressDao.kt` — Room DAO (`observeRecent`, `observeByMovieId`, `getByMovieId`, `upsertAndTrim`, `deleteByMovieId`).
- `app/src/main/java/com/av/movie/data/mapper/WatchProgressMapper.kt` — Mapping `WatchProgressEntity <-> WatchProgress`.
- `app/src/main/java/com/av/movie/data/repository/WatchProgressRepositoryImp.kt` — Repository implementation.
- `app/src/main/java/com/av/movie/core/database/AVMovieDatabase.kt` — Base `RoomDatabase` setup.
- `app/src/main/java/com/av/movie/di/DatabaseModule.kt` — Hilt module cung cấp `AVMovieDatabase`, `WatchProgressDao`, và `@ApplicationScope CoroutineScope`.
- `app/src/main/java/com/av/movie/presentation/screen/videoPlayer/VideoPlayerViewModel.kt` — `@HiltViewModel` quản lý resume & persist.
- `app/src/main/java/com/av/movie/presentation/screen/archive/ArchiveViewModel.kt` — `@HiltViewModel` observe danh sách xem tiếp.
- `app/src/main/java/com/av/movie/presentation/screen/archive/ContinueWatchingItem.kt` — Composable card ngang 2/3 Top Rated + seekbar `BrandGradient` dưới backdrop + title tối đa 2 dòng + Light/Dark Previews.

### Unit Tests to Create / Update (`app/src/test/`)
- `app/src/test/java/com/av/movie/domain/model/WatchProgressTest.kt` — Kiểm tra `R1`, `R6` (`progressFraction` trong các biên `0`, âm, vượt quá duration, tỉ lệ bình thường).
- `app/src/test/java/com/av/movie/domain/usecase/WatchProgressSessionTrackerTest.kt` — Kiểm tra `R2`, `R3`, `R4` (Review lưu bình thường, Trailer trả về `None`, xem hết `ENDED` trả về `Delete`, **replay sau `ENDED` vẫn không lưu mốc mới**, **seek lùi sau `ENDED` vẫn không lưu mốc mới**, thoát khi chưa load duration trả về `None`, chống lưu/xóa trùng).
- `app/src/test/java/com/av/movie/data/repository/WatchProgressRepositoryImpTest.kt` — Kiểm tra `R1`, `R5` bằng fake in-memory `WatchProgressDao` (sắp xếp giảm dần, `A -> B -> C` xem lại B thành `B -> A -> C`, giới hạn tối đa 15 item đẩy item cũ nhất, ghi đè theo `movieId`, observe theo `movieId`, xóa theo `movieId`).
- `app/src/test/java/com/av/movie/presentation/screen/videoPlayer/VideoPlayerViewModelTest.kt` — Kiểm tra `R2`, `R3`, `R4` (resume đúng mốc khi khớp `movieId + videoId`, reset `0f` khi đổi video khác của cùng phim, bỏ qua khi `trackProgress = false`, persist gọi `saveProgress` / `deleteProgress` đúng trên `applicationScope`, không lưu lại sau `ENDED` + replay/seek lùi).
- `app/src/test/java/com/av/movie/presentation/screen/movieDetail/ReviewSourcesUiStateTest.kt` — Bổ sung test cho `hasMatchingWatchProgress(...)` (`R2`: khớp videoId + embeddable -> `true` đổi sang `"Continue watching"`, đổi nguồn khác / không embeddable / `positionSeconds == 0` / null -> `false`).
- `app/src/test/java/com/av/movie/presentation/screen/archive/ArchiveViewModelTest.kt` — Kiểm tra `R5`, `R6` (`continueWatching` emit danh sách rỗng -> có dữ liệu -> sắp xếp lại -> xóa).
- `app/src/test/java/com/av/movie/presentation/testing/TestTagsTest.kt` — Cập nhật kiểm tra các `TestTags` mới (`R7`).

---

## 6. Implementation Steps & Checks (Test-First per Requirement)

1. **Bước 1 — Cấu hình Room & KSP (`R1`)**
   - Cập nhật `gradle/libs.versions.toml`, `build.gradle`, `app/build.gradle`.
   - **Check:** `./gradlew :app:compileDebugKotlin --no-daemon` sync & compile sạch không xung đột KAPT/KSP.

2. **Bước 2 — Domain Model, Repository Interface & Session Tracker (`R1`, `R2`, `R4`)**
   - Viết trước `WatchProgressTest.kt` và `WatchProgressSessionTrackerTest.kt` (chạy fail trước khi tạo code).
   - Tạo `WatchProgress.kt`, `WatchProgressRepository.kt`, `WatchProgressSessionTracker.kt`.
   - **Check:** `./gradlew testDebugUnitTest --tests "com.av.movie.domain.model.WatchProgressTest" --tests "com.av.movie.domain.usecase.WatchProgressSessionTrackerTest" --no-daemon` pass.

3. **Bước 3 — Room Database, DAO, Mapper, Repository & Hilt DI (`R1`, `R5`)**
   - Viết trước `WatchProgressRepositoryImpTest.kt` (fail trước) kiểm tra sắp xếp `B -> A -> C`, cap 15 item, upsert/observe/delete theo `movieId`.
   - Tạo `WatchProgressEntity.kt`, `WatchProgressDao.kt`, `AVMovieDatabase.kt`, `WatchProgressMapper.kt`, `WatchProgressRepositoryImp.kt`, `DatabaseModule.kt` và bind trong `RepositoryModule.kt`.
   - **Check:** `./gradlew testDebugUnitTest --tests "com.av.movie.data.repository.WatchProgressRepositoryImpTest" --no-daemon` & `./gradlew :app:compileDebugKotlin --no-daemon` (xác nhận KSP sinh `AVMovieDatabase_Impl` & `WatchProgressDao_Impl` sạch).

4. **Bước 4 — `VideoPlayerViewModel`, `VideoPlayerScreen`, `MovieDetailScreen` ("Continue watching") & Navigation (`R2`, `R3`, `R4`)**
   - Viết trước `VideoPlayerViewModelTest.kt` và bổ sung test `hasMatchingWatchProgress` trong `ReviewSourcesUiStateTest.kt` (fail trước).
   - Cập nhật `values/strings.xml`, `values-vi/strings.xml` thêm `movie_action_continue_watching`.
   - Tạo `VideoPlayerViewModel.kt`; cập nhật `Routes.kt`, `VideoPlayerScreen.kt` (thêm `VideoPlayerScreenVM`, listener tiến độ/trạng thái, `ON_STOP`/`onDispose`, `loadVideo` với `initialStartSeconds`), `MovieDetailViewModel.kt`, `MovieDetailScreen.kt` (nút `"Continue watching"` / `"Xem tiếp"`, `trackProgress = true` cho Review, `false` cho Trailer), `AVMovieNavGraph.kt`.
   - **Check:** `./gradlew testDebugUnitTest --tests "com.av.movie.presentation.screen.videoPlayer.VideoPlayerViewModelTest" --tests "com.av.movie.presentation.screen.movieDetail.ReviewSourcesUiStateTest" --no-daemon` pass.

5. **Bước 5 — Favorite (`ArchiveScreen`) Continue Watching UI & ViewModel (`R5`, `R6`, `R7`)**
   - Viết trước `ArchiveViewModelTest.kt` và cập nhật `TestTagsTest.kt` (fail trước).
   - Cập nhật `values/strings.xml`, `values-vi/strings.xml` (`archive_continue_watching`), `TestTags.kt`.
   - Tạo `ArchiveViewModel.kt`, `ContinueWatchingItem.kt` (seekbar `BrandGradient` dưới backdrop); cập nhật `ArchiveScreen.kt` (giữ nguyên cấu trúc cuộn `Column` hiện tại), `MainScreen.kt`, `AVMovieNavGraph.kt`.
   - **Check:** `./gradlew testDebugUnitTest --tests "com.av.movie.presentation.screen.archive.ArchiveViewModelTest" --tests "com.av.movie.presentation.testing.TestTagsTest" --no-daemon` pass.

6. **Bước 6 — Final Verification (`R7`)**
   - Chạy toàn bộ unit tests: `./gradlew testDebugUnitTest --no-daemon`.
   - Chạy build APK debug: `./gradlew :app:assembleDebug --no-daemon`.
   - Rà soát tuân thủ `AGENTS.md`: `domain/` thuần Kotlin (không import `android.*`/`androidx.*`), `core/database/` chỉ chứa base Room setup, không có thay đổi thừa ngoài scope.

---

## 7. Planned Commits (theo `.agents/skills/commit/SKILL.md`)

1. `[build] add Room and KSP dependencies for local database`
   - Riêng biệt cho `gradle/libs.versions.toml`, `build.gradle`, `app/build.gradle`.
2. `[feat] add Room watch progress database and session tracker`
   - `WatchProgress.kt`, `WatchProgressRepository.kt`, `WatchProgressSessionTracker.kt`, `WatchProgressEntity.kt`, `WatchProgressDao.kt`, `WatchProgressMapper.kt`, `WatchProgressRepositoryImp.kt`, `AVMovieDatabase.kt`, `DatabaseModule.kt`, `RepositoryModule.kt` cùng unit tests tương ứng.
3. `[feat] persist and resume review watch progress in video player`
   - `Routes.kt`, `VideoPlayerViewModel.kt`, `VideoPlayerScreen.kt`, `MovieDetailViewModel.kt`, `MovieDetailScreen.kt`, `AVMovieNavGraph.kt`, `strings.xml` (EN/VI), `VideoPlayerViewModelTest.kt`, `ReviewSourcesUiStateTest.kt`.
4. `[feat] show continue watching row on favorite screen`
   - `ArchiveViewModel.kt`, `ContinueWatchingItem.kt`, `ArchiveScreen.kt`, `MainScreen.kt`, `AVMovieNavGraph.kt`, `TestTags.kt`, `strings.xml` (EN/VI), `ArchiveViewModelTest.kt`, `TestTagsTest.kt`.

---

## Version Changes
- **v1 (2026-12-09):** Initial plan proposal — thêm Room `2.6.1` + KSP `2.0.21-1.0.27` lưu `WatchProgress` định danh theo `movieId` (chỉ lưu video Review, bỏ qua Teaser/Trailer, tối đa 15 item theo thời gian xem giảm dần), track và lưu/xóa khi thoát/`ON_STOP`/đóng app, thay 2 mục *Tải xuống* & *Phim yêu thích* trên `ArchiveScreen` bằng danh sách ngang card 2/3 Top Rated (`167.dp`, không badge điểm, có seekbar dưới backdrop, tên phim tối đa 2 dòng, ẩn khi trống, nhấn vào mở thẳng `VideoPlayerScreen` phát tiếp).
- **v2 (2026-12-09):** Cập nhật theo phản hồi review: (1) nút Play trên `MovieDetailScreen` tự đổi thành **"Continue watching"** / **"Xem tiếp"** khi có tiến độ đã lưu khớp nguồn Review đang chọn; (2) sửa logic `R4` sang sticky completion — một khi đã xem hết (`ENDED`) trong phiên thì xóa item và **không lưu mốc mới** dù replay hay seek lùi trong cùng phiên; (3) chốt thanh seekbar dùng `BrandGradient` đồng nhất toàn app; (4) giữ nguyên cấu trúc cuộn hiện tại của `ArchiveScreen` (bỏ refactor `LazyVerticalGrid`).
