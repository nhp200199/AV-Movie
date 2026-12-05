# Plan: Listing Phim theo Category (Genre) từ HomeScreen có Paging

## 1. Goal & Approach
Khi người dùng nhấn vào bất kỳ thẻ thể loại nào trong mục **"Categories"** (`Genres` grid) trên `HomeScreen.kt`, ứng dụng sẽ điều hướng sang màn hình danh sách phim theo thể loại đó với **Paging 3** (tải dữ liệu phân trang từ TMDB `GET discover/movie?with_genres={genreId}&page={page}`), hiển thị lưới poster 2 cột, hỗ trợ đầy đủ trạng thái tải/lỗi/rỗng/tải thêm trang, đồng bộ Light/Dark theme, và nhấn vào phim để mở `MovieDetail`.

### Approach Summary
- **Tái sử dụng & mở rộng hạ tầng có sẵn (không tạo màn hình trùng lặp):** Codebase đã có sẵn `CategoryDetailScreen`, `CategoryDetailViewModel`, `MoviePagingSource` (dùng Paging 3 + `MovieItem` + `PrefetchLazyGridImages`) cho luồng `"See all"` (`Category.POPULAR`, `Category.TOP_RATED`). Ta mở rộng `MoviePagingSource` và `CategoryDetailViewModel` để hỗ trợ cả nguồn theo `Category` lẫn theo `Genre` (`genreId`), đồng thời tái sử dụng `CategoryDetailScreen` với tham số `title: String`.
- **Pagination chính xác đến trang cuối (`MoviePage`):** Thêm pure Kotlin domain model `MoviePage(movies: List<Movie>, page: Int, totalPages: Int)` cho `MovieRepository.getMoviesByGenre(genreId, page)` (map trực tiếp từ `PagingDTO`), giúp `MoviePagingSource` dừng sạch tại trang cuối (`nextKey = null` khi `page >= totalPages || movies.isEmpty()`) và thiết lập `prevKey` đúng chuẩn Paging 3. Các method hiện có (`getPopularMovies`, `getTopRatedMovies`, ...) giữ nguyên chữ ký để tránh breaking change, đồng thời fix `MoviePagingSource` dừng khi `data.isEmpty()`.
- **Navigation & Theme (Assumed Default):** Đặt `@Serializable data class GenreDetail(val genreId: Int, val genreName: String)` trong `NestedHome` của `MainScreen.kt` (nhất quán với `CategoryDetail` của `"See all"`). Cập nhật `CategoryDetailScreen` và `MainScreen` hỗ trợ **Light/Dark theme** theo `MaterialTheme.colorScheme` thay vì hardcode `Grey10` / `Color.White`, đồng thời bổ sung trạng thái **Retry** (cho cả initial error và append error) và **Empty state**.

---

## 2. Requirements (`R1..R6`)

| ID | Requirement | Source |
|---|---|---|
| **R1** | Nhấn vào mỗi thẻ thể loại trong mục `"Categories"` (`Genres`) ở `HomeScreen.kt` điều hướng sang trang listing phim theo thể loại đó, Top Bar hiển thị tên thể loại và có nút Back quay lại `HomeScreen`. | User request |
| **R2** | Gọi TMDB API `GET discover/movie` với `with_genres` và `page` qua `MovieApi` -> `MovieRepositoryImp` -> `MovieRepository` (giữ nguyên các API hiện có). | User request + `AGENTS.md` |
| **R3** | Hỗ trợ phân trang mượt bằng **Paging 3** (`pageSize = 20`, `enablePlaceholders = false`, `cachedIn(viewModelScope)`), tính `prevKey` đúng và dừng sạch khi hết trang (`page >= totalPages` hoặc danh sách rỗng). | User request + Existing `MoviePagingSource` |
| **R4** | Tái sử dụng `CategoryDetailScreen` (lưới 2 cột `MovieItem` + `PrefetchLazyGridImages`), hỗ trợ đầy đủ trạng thái: initial loading, initial error + Retry, empty state, append loading, append error + Retry, nhấn phim mở `MovieDetail`, và hỗ trợ Light/Dark theme theo `AVMovieTheme`. | User request + `planning/SKILL.md` |
| **R5** | Giữ nguyên hoạt động của luồng `"See all"` (`Category.POPULAR`, `Category.TOP_RATED`) không bị hồi quy. | Blast radius check |
| **R6** | Tuân thủ ranh giới Clean Architecture (`domain` thuần Kotlin), không sửa `gradle/libs.versions.toml` / `app/build.gradle`, bổ sung `TestTags`, và có unit tests cho Repository, `MoviePagingSource`, `CategoryDetailViewModel`, `TestTags`. | `AGENTS.md` + `planning/SKILL.md` |

### Assumptions (với Recommended Defaults)
- **A1 (Navigation placement):** Đặt `GenreDetail` trong `NestedHome` (`MainScreen.kt`), giữ Bottom Navigation Bar giống luồng `"See all"` (`CategoryDetail`). *(Nếu muốn ẩn Bottom Bar giống `SearchScreen`, có thể chuyển lên `AVMovieNavGraph.kt`.)*
- **A2 (Sort mặc định):** Dùng thứ tự mặc định của TMDB `discover/movie` (`popularity.desc`), chưa thêm bộ lọc/sort phụ trong trang listing.

---

## 3. Existing Code & Blast Radius

### Files to Create
- `app/src/main/java/com/av/movie/domain/model/MoviePage.kt` — Pure Kotlin model `MoviePage(val movies: List<Movie>, val page: Int, val totalPages: Int)` và `MovieListingSource` (`ByCategory`, `ByGenre`).
- **Unit Tests (JVM, JUnit 4):**
  - `app/src/test/java/com/av/movie/data/paging/MoviePagingSourceTest.kt` — Test load trang 1, trang kế tiếp, dừng ở trang cuối (`page >= totalPages`), dừng khi rỗng, xử lý `ApiError`/`OperationError`, và các nhánh `Category.POPULAR` / `TOP_RATED` / `ByGenre`.
  - `app/src/test/java/com/av/movie/presentation/screen/categoryDetail/CategoryDetailViewModelTest.kt` — Test phân giải `MovieListingSource` từ `SavedStateHandle` cho cả `CategoryDetail` (`category`) và `GenreDetail` (`genreId`).

### Files to Modify
- `app/src/main/java/com/av/movie/data/api/MovieApi.kt` — Thêm `@GET("discover/movie") suspend fun getMoviesByGenre(@Query("with_genres") genreId: Int, @Query("page") page: Int): ResultData<PagingDTO<MoviePreviewDTO>, String>`.
- `app/src/main/java/com/av/movie/domain/repository/MovieRepository.kt` — Thêm `suspend fun getMoviesByGenre(genreId: Int, page: Int = 1): ResultData<MoviePage, String>`.
- `app/src/main/java/com/av/movie/data/repository/MovieRepositoryImp.kt` — Implement `getMoviesByGenre` map `PagingDTO<MoviePreviewDTO>` sang `MoviePage`.
- `app/src/main/java/com/av/movie/data/paging/MoviePagingSource.kt` — Nhận `MovieListingSource` (`ByCategory` / `ByGenre`), hỗ trợ `getMoviesByGenre`, tính `prevKey`/`nextKey` dừng sạch khi hết trang hoặc rỗng.
- `app/src/main/java/com/av/movie/presentation/navigation/Routes.kt` — Thêm `@Serializable data class GenreDetail(val genreId: Int, val genreName: String)`.
- `app/src/main/java/com/av/movie/presentation/screen/categoryDetail/CategoryDetailViewModel.kt` — Đọc `category` hoặc `genreId` từ `SavedStateHandle` -> ánh xạ sang `MovieListingSource`, dùng `PagingConfig(pageSize = 20, initialLoadSize = 20, prefetchDistance = 4, enablePlaceholders = false)`.
- `app/src/main/java/com/av/movie/presentation/screen/categoryDetail/CategoryDetailScreen.kt` — Tổng quát hóa nhận `title: String`, thêm `GenreDetailScreenVM` (hoặc truyền `title` cho cả 2 route), hỗ trợ Light/Dark theme, Retry cho initial & append error, empty state, và `TestTags`.
- `app/src/main/java/com/av/movie/presentation/screen/home/HomeScreen.kt` — Thêm callback `onNavigateToGenreDetail: (Genre) -> Unit` qua `HomeScreenVM` -> `HomeScreen` -> `Genres` -> `GenreItem(onGenreSelected = ...)`, gắn `TestTags.homeCategoryItem(genre.id)`.
- `app/src/main/java/com/av/movie/presentation/screen/main/MainScreen.kt` — Đăng ký `composable<GenreDetail>` trong `NestedHome`, truyền `onNavigateToGenreDetail` vào `HomeScreenVM`, và đồng bộ Light/Dark cho `CategoryDetail` & `GenreDetail`.
- `app/src/main/java/com/av/movie/presentation/testing/TestTags.kt` — Thêm `homeCategoryItem(genreId: Int)`, `CATEGORY_DETAIL_SCREEN`, `CATEGORY_DETAIL_TITLE`, `CATEGORY_DETAIL_BACK_BUTTON`, `CATEGORY_DETAIL_GRID`, `CATEGORY_DETAIL_RETRY_BUTTON`, `CATEGORY_DETAIL_EMPTY_STATE`.
- `app/src/test/java/com/av/movie/data/repository/MovieRepositoryImpTest.kt` — Cập nhật `fakeApi` + thêm test cho `getMoviesByGenre` (kiểm tra `genreId`, `page`, mapping `movies` + `totalPages`).
- `app/src/test/java/com/av/movie/presentation/testing/TestTagsTest.kt` — Bổ sung test cho `TestTags.homeCategoryItem`.

### What Must Stay Untouched
- `gradle/libs.versions.toml` và `app/build.gradle`: Paging 3 (`paging3`, `paging-compose`) đã có sẵn, không thêm dependency mới.
- `GenreItem.kt`: Đã hỗ trợ sẵn `onGenreSelected: ((Genre) -> Unit)? = null`, tái sử dụng trực tiếp không cần sửa.
- `MovieItem.kt`: Tái sử dụng trực tiếp trong grid 2 cột.
- Các màn hình `Explore`, `Search`, `MovieDetail`, `Archive`: Không bị ảnh hưởng.

---

## 4. Behavior vs `develop/phucnguyen/main`
- **Added:**
  - Tap vào thẻ trong mục `"Categories"` trên `HomeScreen` điều hướng sang `GenreDetail(genreId, genreName)` `[R1]`.
  - API `GET discover/movie?with_genres={genreId}&page={page}` trong `MovieApi` + `MovieRepository.getMoviesByGenre` trả về `MoviePage` `[R2]`.
  - Phân trang Paging 3 theo `genreId` với `pageSize = 20`, dừng chính xác theo `totalPages` / kết quả rỗng `[R3]`.
  - Trạng thái Retry cho initial/append error, Empty state, và Light/Dark theme trên màn listing `[R4]`.
  - `TestTags` và unit tests cho `MovieRepositoryImp`, `MoviePagingSource`, `CategoryDetailViewModel` `[R6]`.
- **Changed:**
  - `CategoryDetailScreen` nhận `title: String` thay vì bó cứng `Category`, dùng màu động theo `MaterialTheme.colorScheme` `[R4, R5]`.
  - `MoviePagingSource` nhận `MovieListingSource` và dừng sạch khi `data.isEmpty()` ở cả `POPULAR` / `TOP_RATED` `[R3, R5]`.
- **Removed:** Không xóa tính năng hay màn hình nào; `CategoryDetail` của `"See all"` giữ nguyên hành vi `[R5]`.

---

## 5. Implementation Steps & Checks

1. **Step 1 — Viết Unit Tests trước (Fail-First) (`R2`, `R3`, `R5`, `R6`)**
   - Thêm test `getMoviesByGenre` vào `MovieRepositoryImpTest.kt`.
   - Tạo `MoviePagingSourceTest.kt` (test paging theo `ByGenre` với nhiều trang, trang cuối `page == totalPages`, trang rỗng, lỗi `ApiError`/`OperationError`, và `ByCategory`).
   - Tạo `CategoryDetailViewModelTest.kt` (test resolve `MovieListingSource` từ `SavedStateHandle` cho `Category` và `genreId`).
   - Cập nhật `TestTagsTest.kt`.
   - Check: `./gradlew testDebugUnitTest` (xác nhận fail trước khi triển khai).

2. **Step 2 — Domain & Data Layer (`R2`, `R3`, `R5`, `R6`)**
   - Tạo `MoviePage.kt` (chứa `MoviePage` và `MovieListingSource`, thuần Kotlin).
   - Cập nhật `MovieApi.kt`, `MovieRepository.kt`, `MovieRepositoryImp.kt`, và `MoviePagingSource.kt`.
   - Check: `./gradlew :app:compileDebugKotlin` và `./gradlew testDebugUnitTest` (pass `MovieRepositoryImpTest` và `MoviePagingSourceTest`).

3. **Step 3 — Presentation, Navigation & Theme (`R1`, `R4`, `R5`, `R6`)**
   - Cập nhật `Routes.kt` (thêm `GenreDetail`), `TestTags.kt`.
   - Cập nhật `CategoryDetailViewModel.kt` (hỗ trợ cả `category` và `genreId`).
   - Cập nhật `CategoryDetailScreen.kt` (nhận `title: String`, hỗ trợ Light/Dark theme, Retry cho initial/append error, Empty state, `TestTags`, `@Preview` Light/Dark).
   - Cập nhật `HomeScreen.kt` (wire `onNavigateToGenreDetail` vào `Genres` -> `GenreItem`, giữ default lambda cho Preview) và `MainScreen.kt` (đăng ký `composable<GenreDetail>`, truyền callback, đồng bộ Light/Dark).
   - Check: `./gradlew :app:compileDebugKotlin` và `./gradlew testDebugUnitTest`.

4. **Step 4 — Final Verification & Commit (`R6`)**
   - Chạy `./gradlew testDebugUnitTest` và `./gradlew assembleDebug` (trong worktree mới).
   - Kiểm tra tuân thủ `AGENTS.md` (layer boundaries, không sửa `libs.versions.toml` / `build.gradle`, không trailing newline ở cuối file).
   - Planned Commits (theo `.agents/skills/commit/SKILL.md`):
     1. `[docs] add plan for category movie listing with paging`
     2. `[feat] add paginated movie listing for home categories`
     3. `[test] add unit tests for genre movies paging and repository`

---

## Version Changes
- **v1 (2026-12-05):** Initial plan proposal for navigating from HomeScreen Categories (`Genres`) to a Paging 3 movie listing screen backed by TMDB `discover/movie`, reusing and enhancing `CategoryDetailScreen` and `MoviePagingSource`.