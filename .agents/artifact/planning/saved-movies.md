# Plan: Tính Năng Lưu Phim (Saved Movies) & Chuyển Đổi Tab Đã Lưu

## 1. Goal & Scope

Xây dựng tính năng **Lưu phim (`Saved Movies`)** lưu trữ bền vững bằng **Room Database**, đồng bộ trạng thái nút **Lưu / Đã lưu** trong `MovieDetailScreen`, và chuyển đổi tab thứ 3 (từ *Favourites / Lịch sử xem* mock) thành tab **Đã lưu (`Saved`)**:

1. **Cơ sở dữ liệu cục bộ (Room Migration `1 -> 2`):** Tạo bảng `saved_movies` lưu các field tối thiểu cần cho UI lưới & bottom sheet xác nhận (`movieId`, `title`, `posterPath`, `backdropPath`, `voteAverage`, `releaseDate`, `savedAtMillis`), sắp xếp giảm dần theo thời gian lưu (`saved_at_millis DESC`), không giới hạn số lượng phim lưu, và có `MIGRATION_1_2` tường minh để giữ nguyên dữ liệu `watch_progress` hiện có.
2. **Đồng bộ nút Lưu trên `MovieDetailScreen`:** Quan sát trạng thái `isSaved` reactive từ Room theo `movieId`; bấm **Lưu / Đã lưu** ghi/xóa trực tiếp trong DB (hỗ trợ cả khi API detail đang tải hoặc lỗi bằng dữ liệu preview sẵn có).
3. **Tab Đã lưu (`MainScreen` + `ArchiveScreen`):**
   - Đổi icon bottom nav tab thứ 3 sang **Bookmark** (`ic_bookmark_filled`) và nhãn sang **"Đã lưu"** (VI) / **"Saved"** (EN).
   - Giữ nguyên section **"Xem tiếp / Continue Watching"** ở phía trên khi có dữ liệu.
   - Thay section *"Lịch sử xem"* (mock) thành section **"Đã lưu / Saved"** (chỉ có tiêu đề, bỏ phụ đề), giữ nguyên lưới 2 cột `MovieItem` (poster 3:4 + badge điểm số).
   - Bấm vào phim mở `MovieDetailScreen`; nhấn giữ (**long-press**) hiện `ModalBottomSheet` xác nhận bỏ lưu. Khi chưa có phim nào đã lưu, hiển thị empty state căn giữa (icon bookmark + tiêu đề + hướng dẫn).
   - Gộp layout cuộn của `ArchiveScreen` về một `LazyVerticalGrid` duy nhất (`GridItemSpan`) để toàn màn hình cuộn mượt (xử lý `TODO` nested scroll hiện tại).
4. **Dọn nút Play & Danh sách trên banner `HomeScreen`:** Gỡ `HomeHeroActions` (nút Play và nút Lưu/Danh sách) khỏi carousel banner trên `HomeScreen` để hành động phát và lưu chỉ nằm trong `MovieDetailScreen` (giữ nguyên tiêu đề và bấm banner mở `MovieDetail`).

---

## 2. Requirements (`R1..R6`)

| ID | Requirement | Source |
|---|---|---|
| **R1** | **Room Database & Minimal `SavedMovie` Model (Clean Architecture):** Tạo domain model thuần Kotlin `SavedMovie` (`movieId`, `title`, `posterPath`, `backdropPath`, `voteAverage`, `releaseDate`, `savedAtMillis`) cùng hàm `toMovie()`, interface `SavedMovieRepository` (`domain/repository/`), `SavedMovieEntity` (`saved_movies`), `SavedMovieDao`, `SavedMovieMapper`, và `SavedMovieRepositoryImp` (`data/`). Nâng `AVMovieDatabase` từ version `1` lên `2` với `MIGRATION_1_2` tường minh để bảo toàn bảng `watch_progress`. Đăng ký `SavedMovieDao` trong `DatabaseModule` và bind `SavedMovieRepository` trong `RepositoryModule`. Không thêm dependency ngoài. | User request + Q5 + `AGENTS.md` |
| **R2** | **Đồng bộ nút Lưu / Đã lưu trong `MovieDetailScreen`:** `MovieDetailViewModel` inject trực tiếp `SavedMovieRepository` (Pragmatic UseCase Policy `AGENTS.md` §3.1) và expose `isSaved: StateFlow<Boolean>` reactive theo `movieId` từ DB (thay thế `savedOverride` tạm trong bộ nhớ). Khi mở `MovieDetailScreen`, nút Lưu hiển thị đúng trạng thái từ DB. Khi bấm toggle: nếu chưa lưu -> lưu với `savedAtMillis = now` (ưu tiên dữ liệu `MovieDetail` đã load, fallback sang `currentMovie` preview nếu đang loading/error); nếu đã lưu -> xóa theo `movieId`. Lưu lại một phim đã bỏ lưu cập nhật `savedAtMillis` mới nhất để đưa lên đầu danh sách. | User request |
| **R3** | **Tab Đã lưu & Giao diện lưới 2 cột (`MainScreen` + `ArchiveScreen`):** Đổi icon tab thứ 3 sang `R.drawable.ic_bookmark_filled` (giữ hiệu ứng gradient khi chọn) và label/contentDescription sang `"Saved"` (EN) / `"Đã lưu"` (VI). Giữ section `"Xem tiếp / Continue Watching"` phía trên khi có dữ liệu. Thay `WatchHistory` bằng section `"Đã lưu / Saved"` (chỉ tiêu đề, không phụ đề), giữ nguyên grid 2 cột dùng `MovieItem`, sắp xếp `saved_at_millis DESC`, hiển thị tất cả phim đã lưu. Khi danh sách trống, hiển thị empty state căn giữa gồm icon `ic_bookmark_outline` + tiêu đề + hướng dẫn. Dùng một `LazyVerticalGrid` duy nhất (`GridItemSpan`) để toàn màn hình cuộn liền mạch. | User request + Q1 + Q2 |
| **R4** | **Tương tác Tap & Long-Press bỏ lưu trên lưới Đã lưu:** Bấm vào item phim điều hướng tới `MovieDetailScreen` (nối `onNavigateMovieDetail` từ `MainScreen` vào `ArchiveScreenVM`). Giữ nguyên giao diện `MovieItem` (poster + badge điểm), bổ sung callback tùy chọn `onLongClick: ((Movie) -> Unit)? = null` sử dụng `combinedClickable`. Nhấn giữ một phim trong lưới Đã lưu mở `ModalBottomSheet` xác nhận bỏ lưu (hiển thị poster, tên phim, câu xác nhận, nút **Hủy / Cancel** và **Bỏ lưu / Remove**); xác nhận sẽ xóa phim khỏi Room DB và cập nhật lưới tức thì. | User request + Q3 |
| **R5** | **Bỏ nút Play & Lưu trên banner `HomeScreen`:** Gỡ `HomeHeroActions` (nút Play và nút `+ Danh sách / My List`) cùng biến `isInMyList` cục bộ trong `PopularMovie` của `HomeScreen.kt`. Giữ nguyên ảnh poster, gradient scrim, tiêu đề phim và thao tác bấm banner mở `MovieDetailScreen`. Dọn các string `home_hero_*` và test tag `HOME_HERO_*` không còn sử dụng. | Q4 |
| **R6** | **Localization, TestTags, Previews & Unit Tests:** Cập nhật strings EN/VI (`values/strings.xml`, `values-vi/strings.xml`), cập nhật `TestTags.kt`, cập nhật `@Preview` Light/Dark/Empty cho `ArchiveScreen` & `HomeScreen`, viết unit tests (`app/src/test/`) test-first cho các yêu cầu, pass `./gradlew testDebugUnitTest --no-daemon` và `./gradlew :app:assembleDebug --no-daemon`, tuân thủ đầy đủ `AGENTS.md`. | `AGENTS.md` + `planning/SKILL.md` |

---

## 3. Approach & Architecture

### 3.1. Domain Layer — Pure Kotlin (`R1`, `R2`)
Tuân thủ tuyệt đối `AGENTS.md` §2.1 (không import `android.*`, `androidx.*`):

- **`domain/model/SavedMovie.kt`**:
  ```kotlin
  data class SavedMovie(
      val movieId: Int,
      val title: String,
      val posterPath: String,
      val backdropPath: String,
      val voteAverage: Double,
      val releaseDate: String,
      val savedAtMillis: Long
  ) {
      fun toMovie(): Movie = Movie(
          adult = false,
          backdropPath = backdropPath,
          genreIds = emptyList(),
          id = movieId,
          originalLanguage = "",
          originalTitle = title,
          overview = "",
          popularity = 0.0,
          posterPath = posterPath,
          releaseDate = releaseDate,
          title = title,
          video = false,
          voteAverage = voteAverage,
          voteCount = 0,
          isFavorite = true
      )
  }
  ```
- **`domain/repository/SavedMovieRepository.kt`**:
  ```kotlin
  interface SavedMovieRepository {
      fun observeSavedMovies(): Flow<List<SavedMovie>>
      fun observeIsSaved(movieId: Int): Flow<Boolean>
      suspend fun saveMovie(movie: SavedMovie)
      suspend fun unsaveMovie(movieId: Int)
  }
  ```
- Không tạo UseCase pass-through (theo `AGENTS.md` §3.1 — Pragmatic UseCase Policy): `MovieDetailViewModel` và `ArchiveViewModel` inject trực tiếp `SavedMovieRepository`.

### 3.2. Data, Core & DI Layer (`R1`)
Tuân thủ `AGENTS.md` §2.2 & §2.3 (`core` chỉ chứa base Room DB setup; Entity/DAO/Mapper/RepositoryImp đặt trong `data`):

- **`data/local/entity/SavedMovieEntity.kt`**:
  - `@Entity(tableName = "saved_movies")`
  - Các cột: `movie_id` (`@PrimaryKey`), `title`, `poster_path`, `backdrop_path`, `vote_average`, `release_date`, `saved_at_millis`.
- **`data/local/dao/SavedMovieDao.kt`**:
  - `@Query("SELECT * FROM saved_movies ORDER BY saved_at_millis DESC") fun observeAll(): Flow<List<SavedMovieEntity>>`
  - `@Query("SELECT EXISTS(SELECT 1 FROM saved_movies WHERE movie_id = :movieId)") fun observeIsSaved(movieId: Int): Flow<Boolean>`
  - `@Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(entity: SavedMovieEntity)`
  - `@Query("DELETE FROM saved_movies WHERE movie_id = :movieId") suspend fun deleteByMovieId(movieId: Int)`
- **`data/mapper/SavedMovieMapper.kt`**:
  - Extension functions `SavedMovieEntity.toDomain(): SavedMovie` và `SavedMovie.toEntity(): SavedMovieEntity`.
- **`data/repository/SavedMovieRepositoryImp.kt`**:
  - Implement `SavedMovieRepository`, map `Flow<List<SavedMovieEntity>>` sang `Flow<List<SavedMovie>>`.
- **`core/database/AVMovieDatabase.kt`**:
  - `@Database(entities = [WatchProgressEntity::class, SavedMovieEntity::class], version = 2, exportSchema = false)`
  - Thêm `abstract fun savedMovieDao(): SavedMovieDao`.
  - Thêm `val MIGRATION_1_2 = object : Migration(1, 2)` chạy `CREATE TABLE IF NOT EXISTS saved_movies (...)` với đúng kiểu cột NOT NULL của Room (`INTEGER`, `TEXT`, `REAL`) để giữ nguyên toàn bộ dữ liệu `watch_progress`.
- **`di/DatabaseModule.kt`**:
  - Gắn `.addMigrations(AVMovieDatabase.MIGRATION_1_2)` vào `Room.databaseBuilder(...)`.
  - Provide `@Singleton SavedMovieDao = database.savedMovieDao()`.
- **`di/RepositoryModule.kt`**:
  - `@Binds @Singleton bindSavedMovieRepository(SavedMovieRepositoryImp): SavedMovieRepository`.

### 3.3. Presentation Layer — Movie Detail (`R2`)
- **`presentation/screen/movieDetail/MovieDetailViewModel.kt`**:
  - Inject thêm `SavedMovieRepository` (và optional `clock: () -> Long = System::currentTimeMillis` + `coroutineScopeOverride: CoroutineScope? = null` qua internal constructor để unit test chuẩn xác theo pattern `ArchiveViewModel` / `HomeViewModel`).
  - Expose `isSaved: StateFlow<Boolean>` từ `selectedMovieId.flatMapLatest { id -> if (id == null || id <= 0) flowOf(false) else savedMovieRepository.observeIsSaved(id) }`.
  - Gỡ bỏ `savedOverride` và `applySavedOverride(...)`.
  - Cập nhật `toggleSave()`:
    - Lấy `movieId = currentDetail?.id ?: currentMovie?.id ?: return`.
    - Nếu `isSaved.value` đang là `true` -> `scope.launch { savedMovieRepository.unsaveMovie(movieId) }`.
    - Nếu `false` -> tạo `SavedMovie` từ `currentDetail` (fallback sang `currentMovie` nếu trống) với `savedAtMillis = clock()` và gọi `savedMovieRepository.saveMovie(...)`.
- **`presentation/screen/movieDetail/MovieDetailScreen.kt`**:
  - Collect `val isSaved by viewModel.isSaved.collectAsStateWithLifecycle()`.
  - Truyền `isSaved: Boolean` xuống `MovieDetailScreen(...)` -> `MovieDetailHeaderContent(...)` -> `MovieAction(isSaved = isSaved, ...)`.

### 3.4. Presentation Layer — Saved Tab (`MainScreen`, `MovieItem`, `ArchiveScreen`) (`R3`, `R4`)
- **`presentation/components/MovieItem.kt`**:
  - Thêm tham số tùy chọn `onLongClick: ((Movie) -> Unit)? = null` (mặc định `null` để không ảnh hưởng mọi màn hình khác).
  - Khi `onLongClick != null`, dùng `Modifier.combinedClickable(onClick = { onNavigateToMovieDetail(movie) }, onLongClick = { onLongClick(movie) })`; ngược lại giữ nguyên `Modifier.clickable(...)`.
- **`presentation/screen/main/MainScreen.kt`**:
  - Mở rộng `TopLevelRoute` hỗ trợ icon `ImageVector` hoặc `@DrawableRes Int` (sealed interface `TopLevelIcon`), giữ nguyên cơ chế `BlendMode.SrcAtop` + `Brush.verticalGradient(Cyan90, Blue90)`.
  - Đổi tab thứ 3 thành `TopLevelRoute("Saved", R.string.nav_saved, Favourites, TopLevelIcon.Drawable(R.drawable.ic_bookmark_filled))`.
  - Truyền `onNavigateToMovieDetail = onNavigateMovieDetail` vào `ArchiveScreenVM(...)`.
- **`presentation/screen/archive/ArchiveViewModel.kt`**:
  - Inject thêm `SavedMovieRepository`.
  - Expose `savedMovies: StateFlow<List<SavedMovie>> = savedMovieRepository.observeSavedMovies().stateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList())`.
  - Thêm `fun unsaveMovie(movieId: Int)` chạy `scope.launch { savedMovieRepository.unsaveMovie(movieId) }`.
- **`presentation/screen/archive/ArchiveScreen.kt`**:
  - `ArchiveScreenVM` thu thập thêm `savedMovies` và truyền `onNavigateToMovieDetail`, `onUnsaveMovie = viewModel::unsaveMovie`.
  - Thay `Column(verticalScroll)` + nested `LazyVerticalGrid` bằng một **`LazyVerticalGrid(columns = GridCells.Fixed(2))`** duy nhất (với `contentPadding = PaddingValues(bottom = 16.dp)`):
    1. Nếu `continueWatchingItems.isNotEmpty()`: `item(key = "continue_watching", span = { GridItemSpan(maxLineSpan) })` render `ContinueWatchingSection(...)`.
    2. Header section Đã lưu: `item(key = "saved_header", span = { GridItemSpan(maxLineSpan) })` render `Text(stringResource(R.string.archive_saved_title))` (chỉ tiêu đề, bỏ phụ đề, gắn `TestTags.ARCHIVE_SAVED_TITLE`).
    3. Nếu `savedMovies.isEmpty()`: `item(key = "saved_empty", span = { GridItemSpan(maxLineSpan) })` render `SavedMoviesEmptyState` căn giữa gồm icon `ic_bookmark_outline` + tiêu đề + hướng dẫn (gắn `TestTags.ARCHIVE_SAVED_EMPTY_STATE`).
    4. Nếu có phim đã lưu: `items(count = savedMovies.size, key = { savedMovies[it].movieId }, contentType = { "saved_movie_poster" })` render `MovieItem(movie = savedMovie.toMovie(), onNavigateToMovieDetail = onNavigateToMovieDetail, onLongClick = { pendingUnsaveMovie = savedMovie })` kèm prefetch ảnh bằng `PrefetchLazyGridImages`.
  - Khi `pendingUnsaveMovie != null`, hiển thị **`UnsaveMovieBottomSheet`** (`ModalBottomSheet` theo chuẩn toàn app):
    - Tiêu đề `"Bỏ lưu phim"` / `"Remove from Saved"`, preview nhỏ (poster + tên phim + năm phát hành nếu có), dòng xác nhận, 2 nút ngang **Hủy / Cancel** và **Bỏ lưu / Remove** (gắn `TestTags.ARCHIVE_UNSAVE_SHEET`, `TestTags.ARCHIVE_UNSAVE_CONFIRM_BUTTON`, `TestTags.ARCHIVE_UNSAVE_CANCEL_BUTTON`).
    - Xác nhận gọi `onUnsaveMovie(movie.movieId)` và đóng sheet.

### 3.5. Presentation Layer — Home Banner Cleanup (`R5`)
- **`presentation/screen/home/HomeScreen.kt`**:
  - Gỡ bỏ `HomeHeroActions(...)`, tham số `onMyListClick`, biến `isInMyList`, và imports không còn dùng (`Icons.Filled.Add`, `Icons.Filled.Check`, `Icons.Filled.PlayArrow`, `Blue90`, `border`, `CircleShape`, v.v. nếu không còn dùng nơi khác trong file).
  - Giữ nguyên ảnh poster, gradient scrim, tiêu đề phim và thao tác bấm banner mở `MovieDetail`.

---

## 4. Behavior vs `develop/phucnguyen/main`

| Hạng mục | Trạng thái so với `develop/phucnguyen/main` | Liên kết Req |
|---|---|---|
| `SavedMovie`, `SavedMovieRepository`, `SavedMovieEntity`, `SavedMovieDao`, `SavedMovieMapper`, `SavedMovieRepositoryImp`, `AVMovieDatabase.MIGRATION_1_2` | **Added** | `R1` |
| Trạng thái nút Lưu/Đã lưu reactive từ Room DB trong `MovieDetailViewModel` & `MovieDetailScreen` | **Changed** | `R2` |
| Bottom nav tab 3 đổi icon sang Bookmark (`ic_bookmark_filled`) và label sang `"Đã lưu"` / `"Saved"` | **Changed** | `R3` |
| `ArchiveScreen` & `ArchiveViewModel`: thay section *"Lịch sử xem"* (mock `MODEL_POPULAR_MOVIES`) bằng danh sách phim **Đã lưu** thật từ Room DB (sắp xếp `saved_at_millis DESC`, bỏ phụ đề, thêm empty state, gộp scroll thành `LazyVerticalGrid`, bấm mở `MovieDetail`, nhấn giữ mở `ModalBottomSheet` xác nhận bỏ lưu) | **Changed / Added** | `R3`, `R4` |
| `MovieItem` bổ sung callback `onLongClick` tùy chọn (`combinedClickable`) mà không đổi giao diện | **Changed** | `R4` |
| `HomeScreen`: gỡ `HomeHeroActions` (nút Play & nút Danh sách/Lưu) trên banner carousel | **Removed** | `R5` |
| Section `"Xem tiếp / Continue Watching"` trên `ArchiveScreen` và bảng `watch_progress` trong DB, giao diện poster 2 cột của `MovieItem`, toàn bộ luồng Movie Detail / Video Player / Explore / Search / Setting và unit test hiện có | **Must stay** | `R1`, `R3`, `R4`, `R6` |

---

## 5. Files to Create, Modify, and Test

### Files to Create
- `app/src/main/java/com/av/movie/domain/model/SavedMovie.kt` — Pure Kotlin domain model `SavedMovie` + `toMovie()`.
- `app/src/main/java/com/av/movie/domain/repository/SavedMovieRepository.kt` — Pure Kotlin repository interface.
- `app/src/main/java/com/av/movie/data/local/entity/SavedMovieEntity.kt` — Room Entity `saved_movies`.
- `app/src/main/java/com/av/movie/data/local/dao/SavedMovieDao.kt` — Room DAO (`observeAll`, `observeIsSaved`, `upsert`, `deleteByMovieId`).
- `app/src/main/java/com/av/movie/data/mapper/SavedMovieMapper.kt` — Mapping `SavedMovieEntity <-> SavedMovie`.
- `app/src/main/java/com/av/movie/data/repository/SavedMovieRepositoryImp.kt` — Repository implementation.

### Files to Modify
- `app/src/main/java/com/av/movie/core/database/AVMovieDatabase.kt` — Thêm `SavedMovieEntity`, nâng `version = 2`, thêm `savedMovieDao()`, định nghĩa `MIGRATION_1_2`.
- `app/src/main/java/com/av/movie/di/DatabaseModule.kt` — Gắn `MIGRATION_1_2` và provide `SavedMovieDao`.
- `app/src/main/java/com/av/movie/di/RepositoryModule.kt` — Bind `SavedMovieRepositoryImp` -> `SavedMovieRepository`.
- `app/src/main/java/com/av/movie/presentation/screen/movieDetail/MovieDetailViewModel.kt` — Inject `SavedMovieRepository`, expose `isSaved: StateFlow<Boolean>`, lưu/xóa DB khi `toggleSave()`.
- `app/src/main/java/com/av/movie/presentation/screen/movieDetail/MovieDetailScreen.kt` — Truyền `isSaved` từ `MovieDetailViewModel` xuống `MovieAction`.
- `app/src/main/java/com/av/movie/presentation/components/MovieItem.kt` — Hỗ trợ thêm `onLongClick: ((Movie) -> Unit)? = null`.
- `app/src/main/java/com/av/movie/presentation/screen/main/MainScreen.kt` — Đổi tab 3 sang Bookmark + `"Saved"` / `"Đã lưu"`, truyền `onNavigateMovieDetail` vào `ArchiveScreenVM`.
- `app/src/main/java/com/av/movie/presentation/screen/archive/ArchiveViewModel.kt` — Inject `SavedMovieRepository`, expose `savedMovies`, thêm `unsaveMovie(movieId)`.
- `app/src/main/java/com/av/movie/presentation/screen/archive/ArchiveScreen.kt` — Thay `WatchHistory` bằng Saved grid 2 cột từ DB + empty state + `UnsaveMovieBottomSheet` + unified `LazyVerticalGrid` + Previews.
- `app/src/main/java/com/av/movie/presentation/screen/home/HomeScreen.kt` — Gỡ `HomeHeroActions` (Play & My List) trên carousel banner.
- `app/src/main/java/com/av/movie/presentation/testing/TestTags.kt` — Thêm tags cho Saved section / empty state / unsave sheet; dọn `HOME_HERO_*` không còn dùng.
- `app/src/main/res/values/strings.xml` — Thêm strings EN cho `nav_saved`, `archive_saved_*`, `archive_unsave_*`; dọn `home_hero_*` không còn dùng.
- `app/src/main/res/values-vi/strings.xml` — Thêm strings VI tương ứng; dọn `home_hero_*` không còn dùng.

### Unit Tests to Create / Update (`app/src/test/`)
- `app/src/test/java/com/av/movie/domain/model/SavedMovieTest.kt` — Kiểm tra `R1` (`toMovie()` map đúng các field và đặt `isFavorite = true`).
- `app/src/test/java/com/av/movie/data/repository/SavedMovieRepositoryImpTest.kt` — Kiểm tra `R1` bằng fake in-memory `SavedMovieDao` (sắp xếp `savedAtMillis DESC`, không giới hạn số lượng, lưu lại đưa lên đầu, `observeIsSaved` phản ứng realtime, `unsaveMovie` xóa đúng phim).
- `app/src/test/java/com/av/movie/presentation/screen/movieDetail/MovieDetailViewModelTest.kt` — Kiểm tra `R2` (`isSaved` đọc từ DB khi mở detail, toggle Save lưu đầy đủ field từ detail hoặc preview fallback khi API đang load/lỗi, toggle lần 2 xóa khỏi DB, lưu lại cập nhật timestamp mới).
- `app/src/test/java/com/av/movie/presentation/screen/archive/ArchiveViewModelTest.kt` — Mở rộng kiểm tra `R3`, `R4` (`savedMovies` emit rỗng -> sắp xếp giảm dần -> `unsaveMovie` xóa item khỏi danh sách).
- `app/src/test/java/com/av/movie/presentation/testing/TestTagsTest.kt` — Cập nhật test cho các `TestTags` mới (`R6`).

---

## 6. Implementation Steps & Checks (Test-First per Requirement)

1. **Bước 1 — Domain Model & Repository Interface (`R1`)**
   - Viết trước `SavedMovieTest.kt` (chạy fail trước khi tạo code).
   - Tạo `SavedMovie.kt` và `SavedMovieRepository.kt`.
   - **Check:** `./gradlew testDebugUnitTest --tests "com.av.movie.domain.model.SavedMovieTest" --no-daemon` pass.

2. **Bước 2 — Room Entity, DAO, Mapper, Repository, Migration `1 -> 2` & Hilt DI (`R1`)**
   - Viết trước `SavedMovieRepositoryImpTest.kt` (fail trước).
   - Tạo `SavedMovieEntity.kt`, `SavedMovieDao.kt`, `SavedMovieMapper.kt`, `SavedMovieRepositoryImp.kt`; cập nhật `AVMovieDatabase.kt` (`version = 2` + `MIGRATION_1_2`), `DatabaseModule.kt`, `RepositoryModule.kt`.
   - **Check:** `./gradlew testDebugUnitTest --tests "com.av.movie.data.repository.SavedMovieRepositoryImpTest" --no-daemon` & `./gradlew :app:compileDebugKotlin --no-daemon` pass (xác nhận KSP sinh `AVMovieDatabase_Impl` & `SavedMovieDao_Impl` sạch).

3. **Bước 3 — Đồng bộ Save/Unsave trong `MovieDetailViewModel` & `MovieDetailScreen` (`R2`)**
   - Viết trước `MovieDetailViewModelTest.kt` (fail trước).
   - Cập nhật `MovieDetailViewModel.kt` và `MovieDetailScreen.kt`.
   - **Check:** `./gradlew testDebugUnitTest --tests "com.av.movie.presentation.screen.movieDetail.MovieDetailViewModelTest" --no-daemon` pass.

4. **Bước 4 — Tab Đã lưu (`MainScreen`, `MovieItem`, `ArchiveViewModel`, `ArchiveScreen`) & Gỡ nút trên `HomeScreen` (`R3`, `R4`, `R5`, `R6`)**
   - Mở rộng `ArchiveViewModelTest.kt` và cập nhật `TestTagsTest.kt` (fail trước).
   - Cập nhật `strings.xml` (EN/VI), `TestTags.kt`, `MovieItem.kt`, `MainScreen.kt`, `ArchiveViewModel.kt`, `ArchiveScreen.kt`, `HomeScreen.kt`.
   - **Check:** `./gradlew testDebugUnitTest --tests "com.av.movie.presentation.screen.archive.ArchiveViewModelTest" --tests "com.av.movie.presentation.testing.TestTagsTest" --no-daemon` pass.

5. **Bước 5 — Final Verification (`R6`)**
   - Chạy toàn bộ unit tests: `./gradlew testDebugUnitTest --no-daemon`.
   - Chạy build APK debug: `./gradlew :app:assembleDebug --no-daemon`.
   - Rà soát tuân thủ `AGENTS.md`: `domain/` thuần Kotlin (không import `android.*`/`androidx.*`), `core/database/` chỉ chứa base Room setup, không có chỉnh sửa `gradle/libs.versions.toml` hay `app/build.gradle`, không thừa trailing newline ở cuối file.

---

## 7. Planned Commits (theo `.agents/skills/commit/SKILL.md`)

1. `[feat] add Room saved movies storage and migration`
   - `SavedMovie.kt`, `SavedMovieRepository.kt`, `SavedMovieEntity.kt`, `SavedMovieDao.kt`, `SavedMovieMapper.kt`, `SavedMovieRepositoryImp.kt`, `AVMovieDatabase.kt`, `DatabaseModule.kt`, `RepositoryModule.kt` và unit tests tương ứng.
2. `[feat] sync movie detail save button with local database`
   - `MovieDetailViewModel.kt`, `MovieDetailScreen.kt`, `MovieDetailViewModelTest.kt`.
3. `[feat] replace history with saved movies tab and unsave sheet`
   - `MovieItem.kt`, `MainScreen.kt`, `ArchiveViewModel.kt`, `ArchiveScreen.kt`, `HomeScreen.kt`, `TestTags.kt`, `strings.xml` (EN/VI), `ArchiveViewModelTest.kt`, `TestTagsTest.kt`.

---

## Version Changes
- **v1 (2026-12-10):** Initial plan proposal — lưu phim đã lưu bằng Room (`saved_movies`, migration `1 -> 2`, schema tối thiểu cho grid + bottom sheet, sắp xếp `saved_at_millis DESC`, không giới hạn số lượng), đồng bộ reactive nút Lưu/Đã lưu trong `MovieDetailScreen`, đổi tab thứ 3 sang icon Bookmark + nhãn **Đã lưu / Saved** (giữ section **Xem tiếp** phía trên, bỏ phụ đề section Đã lưu, thêm empty state, hỗ trợ long-press mở `ModalBottomSheet` xác nhận bỏ lưu), và gỡ 2 nút Play & Danh sách trên banner `HomeScreen`.