# Plan: Redesign Explore Search Screen (`MainScreen`) & Searched Movie History

## 1. Goal & Approach
Thiết kế lại tab tìm kiếm ngoài `MainScreen` (`ExploreScreen`) theo Figma `Movix — 26_Dark_search type keyword` (`node-id=1:915`) kết hợp các điều chỉnh từ người dùng và hệ thống Light/Dark theme (`AVMovieTheme`):

- **UI tối giản, đồng bộ theme:** Chỉ giữ **thanh tìm kiếm** ở trên cùng (bỏ nút filter cạnh thanh tìm kiếm trong Figma và bỏ nút `Filter` nổi cũ ở đáy màn hình). Bấm vào thanh tìm kiếm sẽ điều hướng vào `SearchScreen` bên trong như hiện tại. Làm cho destination `Explore` trong `MainScreen` nhận Light/Dark theme (`MaterialTheme.colorScheme.background` / `surface`) thay vì nền cứng `Grey10` + status bar xanh.
- **Section `"Bạn đã tìm kiếm"` / `"You searched for"`:** Ngay khi người dùng bấm chọn một phim trong `SearchScreen`, ứng dụng lập tức lưu `movieId` + `selectedAtMillis` (không cần đợi `MovieDetail` tải thành công). Trên `ExploreScreen`, section chỉ hiển thị khi đã có phim được lưu **và** sau khi tải song song xong có ít nhất 1 phim hiển thị được (nếu chưa có dữ liệu lưu hoặc tất cả request đều lỗi thì ẩn section). Mỗi item dạng hàng ngang: bên trái là ảnh **backdrop** tỉ lệ `16:9` bo góc `12.dp` (**không có icon Play**), bên phải là tiêu đề phim tối đa **2 dòng** (`TextOverflow.Ellipsis`), bấm vào mở `MovieDetail`.
- **Lưu trữ & sắp xếp theo thời gian chọn:** Mở rộng `SearchHistoryRepository` / `SearchHistoryRepositoryImp` (`@Singleton`) để lưu danh sách `SearchedMovieHistoryEntry(movieId, selectedAtMillis)` xuống `SharedPreferences` (JSON qua `kotlinx.serialization`, không thêm dependency mới). Khi người dùng chọn một phim trong `SearchScreen`, cập nhật `selectedAtMillis` mới nhất (chống trùng `movieId`), sắp xếp **giảm dần theo thời gian chọn**, giới hạn tối đa **5 phim** gần nhất.
- **Tải song song, chịu lỗi từng phần & cập nhật khi quay lại `Explore`:**
  - `GetSearchedMoviesUseCase` gọi `movieRepository.getMovieDetail(movieId)` **song song** (`coroutineScope` + `async` + `awaitAll()`), đợi **tất cả** request hoàn thành rồi mới trả kết quả một lần; bỏ qua từng item lỗi (`ApiError`, `OperationError`, hoặc exception không phải `CancellationException`) mà không ảnh hưởng item khác, giữ đúng thứ tự giảm dần theo `selectedAtMillis`.
  - **Cơ chế cập nhật khi search tiếp và quay lại `Explore`:** `SearchHistoryRepositoryImp` là `@Singleton` giữ `MutableStateFlow`, còn `ExploreViewModel` quan sát `combine(observeSearchedMovies(), currentLanguage)` kèm một **in-memory cache theo ngôn ngữ** (`Map<Int, Movie>`):
    1. *Lần đầu mở `Explore` (cache trống):* Gọi song song toàn bộ tối đa 5 ID đã lưu, đợi tất cả xong rồi hiển thị một lần.
    2. *Vào `SearchScreen` chọn phim mới rồi quay lại `Explore`:* `SearchViewModel.onMovieClick(movie)` lưu ngay `(movie.id, now)` → `observeSearchedMovies()` phát danh sách mới. `ExploreViewModel` giữ lại các phim cũ đã có trong cache, chỉ gọi song song `getMovieDetail` cho các ID mới/chưa có trong cache (đợi xong hết rồi mới ghép lại theo thứ tự `selectedAtMillis` giảm dần và cập nhật UI — vì `ExploreViewModel` vẫn sống trên back stack của `MainScreen`, request chạy luôn trong lúc user đang ở `MovieDetail` nên lúc Back về `Explore` danh sách thường đã sẵn sàng ngay).
    3. *Chọn lại phim đã có sẵn trong danh sách:* Không gọi lại API thừa, sắp xếp lại theo `selectedAtMillis` giảm dần để đưa phim đó lên đầu ngay lập tức.
    4. *Đổi ngôn ngữ (`vi` ↔ `en`):* Xóa cache cũ và tải lại song song toàn bộ ID đang lưu theo ngôn ngữ mới.
    5. *Trước đó bị lỗi mạng (còn ID chưa có trong cache):* Khi quay lại `Explore` (`refreshIfNeeded`), chỉ thử tải lại các ID chưa có trong cache.

### Giả định & Mặc định chốt lại
1. **Giới hạn lưu lịch sử phim:** Tối đa **5 phim** gần nhất (`MAX_SEARCHED_MOVIES = 5`).
2. **Ảnh item:** Chỉ hiển thị ảnh backdrop tỉ lệ `16:9` bo góc `12.dp`, **không có icon Play**.
3. **Trạng thái khi đang tải song song lần đầu:** Khi đã có `movieId` trong lịch sử và cache chưa có dữ liệu hiển thị, ẩn tiêu đề section (hiện `CircularProgressIndicator` căn giữa) để tránh nhấp nháy tiêu đề nếu tất cả request thất bại. Khi đã có danh sách đang hiển thị và cập nhật thêm phim mới, giữ nguyên danh sách hiện tại cho tới khi request mới xong rồi mới cập nhật mượt.
4. **Hành vi khi bấm item trên `ExploreScreen`:** Điều hướng sang `MovieDetail` (không tự đảo thứ tự danh sách đang xem; chỉ cập nhật thời gian chọn khi chọn item từ `SearchScreen` bên trong).

---

## 2. Requirements (`R1..R8`)

| ID | Requirement | Source |
|---|---|---|
| **R1** | Làm lại trang search ngoài `MainScreen` (`ExploreScreen`) theo Figma `1-915`; **chỉ có thanh search, không có nút filter** (không đặt nút filter cạnh thanh search và bỏ nút Filter nổi cũ). Bấm thanh search vẫn mở `SearchScreen`. Hỗ trợ Light/Dark theo `AVMovieTheme`. | User request + Figma `1-915` |
| **R2** | Section Title hiển thị song ngữ: **`Bạn đã tìm kiếm`** (Tiếng Việt) / **`You searched for`** (Tiếng Anh). | User request + Localization |
| **R3** | Ảnh trong mỗi item lấy từ `backdropPath` của phim (`getFullBackdropPath`, fallback `placeholder_movie_backdrop`), căn tỉ lệ **`16:9`** (`width(152.dp).aspectRatio(16f / 9f)`, bo góc `12.dp`, **không có icon Play**). Tiêu đề item hiển thị **tối đa 2 dòng** (`maxLines = 2`, `TextOverflow.Ellipsis`). Bấm vào item mở `MovieDetail`. | User request + Figma `1-915` + Review comment |
| **R4** | Ngay khi người dùng bấm chọn một phim trong `SearchScreen`, lập tức lưu `movieId` + `selectedAtMillis` bền vững vào `SharedPreferences` (không phụ thuộc `MovieDetail` có tải thành công hay không), giới hạn tối đa **5 phim** gần nhất. Section lịch sử trên `ExploreScreen` chỉ hiển thị khi có dữ liệu đã lưu và tải được ít nhất 1 phim. | User request + Review comment |
| **R5** | Khi tải danh sách các phim đã tìm kiếm: gọi `movieRepository.getMovieDetail(movieId)` **song song**, **đợi tất cả request hoàn thành** rồi mới hiển thị. Item nào lỗi thì bỏ qua, không ảnh hưởng kết quả chung. Chỉ hiển thị section nếu có **ít nhất 1 item** thành công; nếu không có item nào thì **ẩn section**. | User request |
| **R6** | Các item luôn được **sắp xếp giảm dần theo thời gian chọn** (`selectedAtMillis` mới nhất lên đầu), kể cả khi các request song song trả về lệch thứ tự hoặc người dùng chọn lại phim đã từng chọn. | User request |
| **R7** | Tự động cập nhật danh sách khi người dùng chọn thêm phim từ `SearchScreen` hoặc đổi ngôn ngữ (`vi` ↔ `en`) trong `SettingScreen`; hỗ trợ tải lại nếu trước đó mất mạng khiến toàn bộ request lỗi. | Existing app behavior (`HomeViewModel` / `SearchViewModel`) |
| **R8** | Tuân thủ `AGENTS.md`: `domain/` thuần Kotlin (không import Android), không sửa `gradle/libs.versions.toml` / `app/build.gradle`, có unit tests fail-first trong `app/src/test/` cho tất cả logic mới. | `AGENTS.md` + `planning/SKILL.md` |

---

## 3. Existing Code & Blast Radius

### Files to Create
- `app/src/main/java/com/av/movie/domain/model/SearchedMovieHistoryEntry.kt` — Pure Kotlin model `data class SearchedMovieHistoryEntry(val movieId: Int, val selectedAtMillis: Long)`.
- `app/src/main/java/com/av/movie/domain/usecase/ManageSearchedMoviesUseCase.kt` — Pure Kotlin UseCase xử lý thêm/cập nhật `selectedAtMillis`, chống trùng theo `movieId`, sắp xếp giảm dần theo `selectedAtMillis`, và giới hạn tối đa `MAX_SEARCHED_MOVIES = 5`.
- `app/src/main/java/com/av/movie/domain/usecase/GetSearchedMoviesUseCase.kt` — Pure Kotlin UseCase gọi song song `movieRepository.getMovieDetail(id)` bằng `coroutineScope` + `async` + `awaitAll()`, bỏ qua từng item lỗi (kể cả exception không phải `CancellationException`), giữ nguyên thứ tự giảm dần theo `selectedAtMillis`, map `MovieDetail` → `Movie`.
- **Unit Tests (`app/src/test/`):**
  - `app/src/test/java/com/av/movie/domain/usecase/ManageSearchedMoviesUseCaseTest.kt`
  - `app/src/test/java/com/av/movie/domain/usecase/GetSearchedMoviesUseCaseTest.kt`
  - `app/src/test/java/com/av/movie/presentation/screen/explore/ExploreViewModelTest.kt`

### Files to Modify
- `app/src/main/java/com/av/movie/domain/repository/SearchHistoryRepository.kt` — Thêm `observeSearchedMovies(): Flow<List<SearchedMovieHistoryEntry>>` và `saveSearchedMovie(movieId: Int, selectedAtMillis: Long = System.currentTimeMillis())`.
- `app/src/main/java/com/av/movie/data/repository/SearchHistoryRepositoryImp.kt` — Lưu/đọc JSON `recent_searched_movies` trong `SharedPreferences` (dùng private `@Serializable` DTO để giữ `domain` độc lập serialization) và phát qua `MutableStateFlow`.
- `app/src/main/java/com/av/movie/presentation/screen/search/SearchViewModel.kt` — Cập nhật `onMovieClick(movie: Movie)` để vừa lưu query từ khóa (nếu có) vừa gọi `searchHistoryRepository.saveSearchedMovie(movie.id)`.
- `app/src/main/java/com/av/movie/presentation/screen/search/SearchScreen.kt` — Truyền `movie` vào `viewModel.onMovieClick(movie)`.
- `app/src/main/java/com/av/movie/presentation/screen/explore/ExploreFilterScreen.kt` — Đưa `SortFilterData` về đây để các file legacy `*FilterScreen.kt` vẫn biên dịch độc lập không phụ thuộc `ExploreViewModel`.
- `app/src/main/java/com/av/movie/presentation/screen/explore/ExploreViewModel.kt` — Thiết kế lại theo MVVM/UDF quản lý `ExploreUiState` (`Hidden`, `Loading`, `Content(movies)`), quan sát `observeSearchedMovies()` + `languageRepository.currentLanguage`, giữ cache `Map<Int, Movie>` theo ngôn ngữ để chỉ gọi song song `GetSearchedMoviesUseCase` cho các ID mới/chưa có trong cache (và xóa cache reload toàn bộ khi đổi ngôn ngữ), đồng thời hỗ trợ `refreshIfNeeded()` khi quay lại tab mà còn ID trước đó lỗi.
- `app/src/main/java/com/av/movie/presentation/screen/explore/ExploreScreen.kt` — Thiết kế lại UI theo Figma `1-915` + điều chỉnh: thanh search đơn (không nút filter), section `"Bạn đã tìm kiếm"` / `"You searched for"` ẩn khi không có item, danh sách hàng ngang backdrop `16:9` + title max 2 dòng + `PrefetchLazyListImages` + Previews Light/Dark.
- `app/src/main/java/com/av/movie/presentation/screen/main/MainScreen.kt` — Cho `Explore` sử dụng theme-aware background/status bar/bottom bar, bỏ nối `onNavigateExploreFilterScreen` và các route `ExploreFilter` không còn lối vào từ `ExploreScreen`.
- `app/src/main/res/values/strings.xml` & `app/src/main/res/values-vi/strings.xml` — Thêm `explore_searched_movies_title` (`You searched for` / `Bạn đã tìm kiếm`).
- `app/src/main/java/com/av/movie/presentation/testing/TestTags.kt` & `app/src/test/java/com/av/movie/presentation/testing/TestTagsTest.kt` — Thêm test tags cho `ExploreScreen`, thanh search, section và từng item.

### What Must Stay Untouched
- `gradle/libs.versions.toml` và `app/build.gradle`: Không thêm bất kỳ dependency nào.
- `MovieApi.kt`, `MovieRepository.kt`, `MovieRepositoryImp.kt`: Tái sử dụng trực tiếp `getMovieDetail(id)` hiện có (đã tự truyền `language = currentLanguageCode`).
- `SearchFilterBottomSheet.kt`, `FilterAndSortSearchMoviesUseCase.kt`, `ManageRecentSearchesUseCase.kt`: Giữ nguyên toàn bộ tính năng recent keyword search & filter của `SearchScreen` bên trong.
- `Routes.kt`: Giữ nguyên `ExploreNested` / `Explore` để không ảnh hưởng bottom navigation và route schema.

---

## 4. Behavior vs `develop/phucnguyen/main`

- **Added:**
  - Lưu lịch sử phim đã chọn từ `SearchScreen` (`movieId` + `selectedAtMillis`) trong `SharedPreferences` `[R4, R6]`.
  - Tải song song `getMovieDetail` cho danh sách phim đã chọn, đợi tất cả xong mới hiển thị, bỏ qua lỗi từng item, ẩn section nếu không có item hợp lệ `[R4, R5, R6]`.
  - Giao diện `ExploreScreen` mới theo Figma `1-915`: thanh search đơn, section `"Bạn đã tìm kiếm"` / `"You searched for"`, item hàng ngang ảnh backdrop `16:9` + tiêu đề tối đa 2 dòng, hỗ trợ Light/Dark theme và tự reload khi đổi ngôn ngữ `[R1, R2, R3, R7]`.
  - Unit tests cho `ManageSearchedMoviesUseCase`, `GetSearchedMoviesUseCase`, `ExploreViewModel`, `TestTags` `[R8]`.
- **Changed:**
  - `SearchScreen` / `SearchViewModel`: `onMovieClick(movie)` ghi nhận thêm `movie.id` vào lịch sử phim tìm kiếm `[R4]`.
  - `MainScreen`: Destination `Explore` chuyển sang theme-aware (Light/Dark) thay vì nền cứng `Grey10` `[R1]`.
- **Removed:**
  - Bỏ danh sách giả lập `MODEL_POPULAR_MOVIES` ("Movies" / "TV Shows") và nút `Filter` nổi cũ trên `ExploreScreen` `[R1]`.
  - Bỏ điều hướng tới các màn hình `ExploreFilter` / `YearFilter` / `GenreFilter` / `CountryFilter` không còn lối vào từ `ExploreScreen` trong `MainScreen.kt` `[R1]`.

---

## 5. Implementation Steps & Checks

1. **Step 1 — Viết Unit Tests trước (`R4`, `R5`, `R6`, `R7`, `R8`)**
   - Tạo `ManageSearchedMoviesUseCaseTest.kt`, `GetSearchedMoviesUseCaseTest.kt`, `ExploreViewModelTest.kt`, và bổ sung assertions trong `TestTagsTest.kt`.
   - Check: `./gradlew testDebugUnitTest` (xác nhận fail trước do thiếu symbol mới).

2. **Step 2 — Domain Models, UseCases & Repository Contract (`R4`, `R5`, `R6`, `R8`)**
   - Tạo `SearchedMovieHistoryEntry.kt`, `ManageSearchedMoviesUseCase.kt`, `GetSearchedMoviesUseCase.kt` (thuần Kotlin).
   - Mở rộng `SearchHistoryRepository.kt` với `observeSearchedMovies()` và `saveSearchedMovie(...)`.
   - Check: `./gradlew :app:compileDebugKotlin`.

3. **Step 3 — Data Layer & Wiring `SearchScreen` (`R4`, `R6`)**
   - Cập nhật `SearchHistoryRepositoryImp.kt` lưu/đọc JSON `recent_searched_movies` trong `SharedPreferences`.
   - Cập nhật `SearchViewModel.kt` và `SearchScreen.kt` để `onMovieClick(movie)` lưu `movie.id` kèm timestamp hiện tại.
   - Check: `./gradlew testDebugUnitTest --tests "com.av.movie.domain.usecase.*"` (verify domain tests pass).

4. **Step 4 — `ExploreViewModel` & `ExploreScreen` UI (`R1`, `R2`, `R3`, `R5`, `R7`)**
   - Thêm string resources `explore_searched_movies_title` (`You searched for` / `Bạn đã tìm kiếm`) và `TestTags` cho `ExploreScreen`.
   - Di chuyển `SortFilterData` sang `ExploreFilterScreen.kt`, viết lại `ExploreViewModel.kt` quan sát `observeSearchedMovies()` + `currentLanguage` và chạy `GetSearchedMoviesUseCase`.
   - Viết lại `ExploreScreen.kt` theo Figma `1-915` (chỉ thanh search, section ẩn khi rỗng/lỗi toàn bộ, item backdrop `16:9` + title max 2 dòng + `PrefetchLazyListImages` + Light/Dark previews).
   - Cập nhật `MainScreen.kt` (theme-aware cho `Explore`, truyền `ExploreScreenVM`).
   - Check: `./gradlew :app:compileDebugKotlin`.

5. **Step 5 — Verification & Commits (`R8`)**
   - Chạy `./gradlew testDebugUnitTest` và `./gradlew assembleDebug` (hoặc `./gradlew :app:compileDebugKotlin`).
   - Kiểm tra ranh giới Clean Architecture theo `AGENTS.md` (không import Android trong `domain/`, không thay đổi `libs.versions.toml` / `build.gradle`).
   - Kế hoạch commit theo `.agents/skills/commit/SKILL.md`:
     1. `[feat] persist and fetch searched movies in parallel`
     2. `[feat] redesign ExploreScreen with searched movie history`
     3. `[test] add unit tests for searched movies history and ExploreViewModel`

---

## Version Changes
- **v1 (2026-12-08):** Initial plan proposal for redesigning `ExploreScreen` on `MainScreen` based on Figma `1:915` with search-bar-only header (no filter button), localized `"Bạn đã tìm kiếm"` / `"You searched for"` section, `16:9` backdrop items with max-2-line titles, `SharedPreferences`-backed selected movie history sorted descending by selection timestamp, and parallel fault-tolerant `getMovieDetail` fetching.
- **v2 (2026-12-08):** Updated plan per user review: capped searched movie history at 5 items, removed the Play icon overlay on backdrop thumbnails, clarified that selecting a movie in `SearchScreen` immediately persists its ID regardless of detail load outcome, and detailed the reactive incremental cache + language-aware refresh flow in `ExploreViewModel` when returning from subsequent searches.
