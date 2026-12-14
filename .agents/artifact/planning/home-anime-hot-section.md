# Plan: Thêm Các Section Discover Mới vào HomeScreen (Anime Hot, Phim Việt chiếu rạp, Phim Trung cổ trang, Phim Hàn drama)

## 1. Goal & Approach
Mở rộng `HomeScreen.kt` với 4 section phim mới nằm ngay **sau section `Top Rated`** theo đúng thứ tự:
1. **Anime Hot** *(đã hoàn tất ở v1, giữ và thống nhất vào kiến trúc data-driven ở v2)*
2. **Phim Việt chiếu rạp**
3. **Phim Trung cổ trang**
4. **Phim Hàn drama**

Mỗi section sử dụng TMDB `GET /3/discover/movie` với `MovieDiscoverFilter` riêng, hiển thị hàng ngang trên `HomeScreen`, bấm vào phim để mở `MovieDetail`, và bấm **"See all" / "Xem tất cả"** để mở màn `CategoryDetail` phân trang vô hạn bằng Paging 3 (`MoviePagingSource`).

### Approach Summary
- **Kiến trúc data-driven tránh lặp code:** Thay vì thêm từng field rời rạc cho mỗi section trong `HomeData`, `HomeViewModel`, `MoviePagingSource`, và `HomeScreen`, ta gắn trực tiếp `val discoverFilter: MovieDiscoverFilter? = null` vào `Category` enum (thuần Kotlin).
  - Các category discover (`ANIME_HOT`, `VIETNAMESE_CINEMA`, `CHINESE_HISTORICAL`, `KOREAN_DRAMA`) đều đi qua một luồng chung trong `HomeViewModel` (`discoverSections: Map<Category, List<Movie>>`), một vòng render chung trong `HomeScreen`, và một nhánh chung `category.discoverFilter?.let` trong `MoviePagingSource`.
  - Việc thêm thêm section sau này chỉ cần bổ sung 1 entry trong `Category` + filter + string resource.
- **Tái sử dụng `MovieApi.discoverMovies(...)`:** Mở rộng `MovieApi.discoverMovies` với thêm query `@Query("with_origin_country") withOriginCountry: String? = null` (bên cạnh `with_genres`, `with_original_language`, `with_keywords`, `sort_by`, `vote_count.gte`, `vote_average.gte`) để hỗ trợ chính xác filter theo quốc gia sản xuất (`VN`, v.v.).

---

## 2. Requirements (`R1..R7`)

| ID | Requirement | Source |
|---|---|---|
| **R1** | Section **Anime Hot** nằm sau `Top Rated`, tên `"Anime Hot"` (EN & VI), filter: `with_genres=16`, `with_original_language=ja`, `with_keywords=210024`, `sort_by=popularity.desc`, `vote_count.gte=100`, `vote_average.gte=6.5`. | User request (v1) |
| **R2** | Thêm 3 section mới ngay sau **Anime Hot** theo thứ tự: (1) **Phim Việt chiếu rạp**, (2) **Phim Trung cổ trang**, (3) **Phim Hàn drama**, có bản địa hoá EN/VI trong `values/strings.xml` và `values-vi/strings.xml`. | User request (v2) |
| **R3** | Cấu hình bộ lọc TMDB `/discover/movie` cho 3 section mới với `with_origin_country` / `with_original_language`, `with_genres`, `sort_by`, `vote_count.gte` phù hợp để trả về kết quả chất lượng và đủ số lượng phim. | User request + TMDB API |
| **R4** | Mỗi section mới hỗ trợ đầy đủ: click movie -> `MovieDetail` (kèm `AnalyticsMovieSources` riêng), click `"See all"` -> `CategoryDetail(category)` phân trang Paging 3 qua `MoviePagingSource`. | Existing `HomeScreen` + `CategoryDetail` |
| **R5** | Tái cấu trúc `HomeData`, `HomeViewModel`, `HomeScreen`, và `MoviePagingSource` theo hướng data-driven (không lặp code cho từng section). | `AGENTS.md` / Code quality |
| **R6** | Giữ nguyên hành vi của `Carousel`, `Popular`, `Categories`, `Top Rated`, `Anime Hot`, luồng `"See all"` cũ, `Explore`, `Search`, `MovieDetail`, `Archive`. | Blast radius check |
| **R7** | Tuân thủ `AGENTS.md`: `domain` thuần Kotlin, MVVM/UDF, `ResultData`, không sửa `gradle/libs.versions.toml` / `build.gradle`, có unit tests (`app/src/test/`) cho tất cả filter & luồng mới. | `AGENTS.md` + `planning/SKILL.md` |

### Assumptions & Recommended Defaults (cần xác nhận trước khi triển khai v2)

| Section | Tên VI (`values-vi`) | Tên EN (`values`) | TMDB `/discover/movie` Filter (Recommended Default) | Ghi chú |
|---|---|---|---|---|
| **Anime Hot** | `Anime Hot` | `Anime Hot` | `with_genres=16`, `with_original_language=ja`, `with_keywords=210024`, `sort_by=popularity.desc`, `vote_count.gte=100`, `vote_average.gte=6.5` | Giữ nguyên như v1 |
| **Phim Việt chiếu rạp** | `Phim Việt chiếu rạp` | `Vietnamese Cinema` | `with_origin_country=VN`, `sort_by=popularity.desc`, `vote_count.gte=5` | Không ép `with_release_type=3&region=VN` vì nhiều phim Việt trên TMDB thiếu metadata ngày chiếu rạp tại VN; đặt `vote_count.gte=5` vì lượng vote phim Việt trên TMDB còn ít. |
| **Phim Trung cổ trang** | `Phim Trung cổ trang` | `Chinese Historical` | `with_original_language=zh`, `with_genres=36`, `sort_by=popularity.desc`, `vote_count.gte=30` | `36` = History (lịch sử/cổ trang); lưu ý `/discover/movie` chỉ trả về **phim điện ảnh**, không gồm phim bộ TV (`/discover/tv`). |
| **Phim Hàn drama** | `Phim Hàn drama` | `Korean Drama` | `with_original_language=ko`, `with_genres=18`, `sort_by=popularity.desc`, `vote_count.gte=50` | `18` = Drama; trả về **phim điện ảnh Hàn**, không gồm K-Drama dài tập (`/discover/tv`). |

- **A1 (Kiểu card trên HomeScreen):** Cả 4 section discover dùng poster dọc (`isBackdrop = false`, `cardWidth = 148.dp`) giống `Popular` / `Anime Hot` để đồng nhất các hàng discover bên dưới `Top Rated` (`isBackdrop = true`).
- **A2 (Error handling trên `HomeViewModel`):** Tiếp tục giữ cơ chế đồng bộ `listOfResults` trong `getInitialData()` (lỗi mạng/API sẽ hiện `HomeUiState.Error` + auto-retry khi reconnect). Nếu một section trả về danh sách rỗng hợp lệ, `HomeScreen` tự ẩn section đó.

---

## 3. Existing Code & Blast Radius

### Files to Modify (Production)
- `app/src/main/java/com/av/movie/domain/model/MovieDiscoverFilter.kt` — Thêm `val withOriginCountry: String? = null` và bổ sung các preset `VIETNAMESE_CINEMA`, `CHINESE_HISTORICAL`, `KOREAN_DRAMA`.
- `app/src/main/java/com/av/movie/domain/model/Category.kt` — Thêm `val discoverFilter: MovieDiscoverFilter? = null` vào `Category` enum; thêm `VIETNAMESE_CINEMA`, `CHINESE_HISTORICAL`, `KOREAN_DRAMA` (giữ `POPULAR`, `TOP_RATED`, `ANIME_HOT`); thêm helper `companion object { val discoverCategories: List<Category> }` giữ đúng thứ tự hiển thị.
- `app/src/main/java/com/av/movie/data/api/MovieApi.kt` — Thêm `@Query("with_origin_country") withOriginCountry: String? = null` vào `discoverMovies(...)`.
- `app/src/main/java/com/av/movie/data/repository/MovieRepositoryImp.kt` — Truyền `withOriginCountry = filter.withOriginCountry` vào `movieApi.discoverMovies(...)`.
- `app/src/main/java/com/av/movie/data/paging/MoviePagingSource.kt` — Thay nhánh `Category.ANIME_HOT` bằng xử lý chung `source.category.discoverFilter?.let { filter -> movieRepository.discoverMovies(filter, currentPage)... }` để tự động hỗ trợ toàn bộ discover categories.
- `app/src/main/java/com/av/movie/domain/analytics/AnalyticsEvent.kt` — Thêm `HOME_VIETNAMESE_CINEMA`, `HOME_CHINESE_HISTORICAL`, `HOME_KOREAN_DRAMA` vào `AnalyticsMovieSources`.
- `app/src/main/java/com/av/movie/presentation/screen/home/HomeViewModel.kt` — Chuyển `animeHotMovies: List<Movie>` sang `discoverSections: Map<Category, List<Movie>> = emptyMap()` trong `HomeData` (cập nhật `isEmpty`), và loop qua `Category.discoverCategories` để gọi song song `movieRepository.discoverMovies(filter)` trong `getInitialData()`.
- `app/src/main/java/com/av/movie/presentation/screen/home/HomeScreen.kt` — Dùng vòng lặp render các `Category.discoverCategories` có dữ liệu ngay sau `top_rated` (dùng chung `MovieCategorySection` + mapping `Category.analyticsSource()`), cập nhật `Category.titleRes()` cho 3 category mới.
- `app/src/main/res/values/strings.xml` — Thêm `home_category_vietnamese_cinema_title`, `home_category_chinese_historical_title`, `home_category_korean_drama_title`.
- `app/src/main/res/values-vi/strings.xml` — Thêm bản tiếng Việt tương ứng (`Phim Việt chiếu rạp`, `Phim Trung cổ trang`, `Phim Hàn drama`).

### Files to Modify (Unit Tests)
- `app/src/test/java/com/av/movie/data/repository/MovieRepositoryImpTest.kt` — Cập nhật `fakeApi` nhận thêm `withOriginCountry`, thêm test verify `withOriginCountry` + các filter của `VIETNAMESE_CINEMA`, `CHINESE_HISTORICAL`, `KOREAN_DRAMA`.
- `app/src/test/java/com/av/movie/data/paging/MoviePagingSourceTest.kt` — Bổ sung test `ByCategory` cho `VIETNAMESE_CINEMA`, `CHINESE_HISTORICAL`, `KOREAN_DRAMA` truyền đúng `discoverFilter` tương ứng.
- `app/src/test/java/com/av/movie/presentation/screen/home/HomeViewModelTest.kt` — Cập nhật assertion sang `discoverSections` cho cả 4 discover categories, kiểm tra reload khi đổi ngôn ngữ và `HomeData.isEmpty`.
- `app/src/test/java/com/av/movie/presentation/screen/categoryDetail/CategoryDetailViewModelTest.kt` — Thêm test `resolveMovieListingSource` cho 3 category mới.

### What Must Stay Untouched
- `gradle/libs.versions.toml` và `app/build.gradle`: Không thêm dependency mới.
- `Routes.kt`, `AVMovieNavGraph.kt`, `MainScreen.kt`, `CategoryDetailScreen.kt`, `TestTags.kt`: Đã hỗ trợ động mọi giá trị `Category`.

---

## 4. Behavior vs `main`
- **Added:**
  - Tham số `withOriginCountry` trong `MovieDiscoverFilter` / `MovieApi.discoverMovies` / `MovieRepositoryImp` `[R3]`.
  - 3 giá trị mới trong `Category`: `VIETNAMESE_CINEMA`, `CHINESE_HISTORICAL`, `KOREAN_DRAMA`, strings EN/VI và `AnalyticsMovieSources` tương ứng `[R2, R4]`.
  - 3 section mới hiển thị ngay sau `Anime Hot` trên `HomeScreen` kèm `"See all"` -> `CategoryDetail` phân trang `[R2, R4]`.
- **Changed:**
  - `HomeData`, `HomeViewModel`, `HomeScreen`, và `MoviePagingSource` chuyển từ xử lý riêng lẻ `ANIME_HOT` sang mô hình data-driven theo `Category.discoverCategories` `[R5]`.
- **Removed:** Không xóa tính năng nào; `Anime Hot` và toàn bộ section/màn hình hiện có hoạt động y nguyên `[R6]`.

---

## 5. Implementation Steps & Checks

1. **Step 1 — Domain Model & Unit Tests Fail-First (`R2`, `R3`, `R5`, `R7`)**
   - Cập nhật `MovieDiscoverFilter.kt` (thêm `withOriginCountry` + 3 preset mới) và `Category.kt` (thêm `discoverFilter`, 3 enum mới, `discoverCategories`).
   - Cập nhật unit tests fail-first trong `MovieRepositoryImpTest.kt`, `MoviePagingSourceTest.kt`, `HomeViewModelTest.kt`, `CategoryDetailViewModelTest.kt`.
   - Check: `./gradlew testDebugUnitTest` (xác nhận fail trước khi sửa tầng data/UI).

2. **Step 2 — Data & Paging Layer (`R3`, `R4`, `R5`, `R7`)**
   - Cập nhật `MovieApi.kt`, `MovieRepositoryImp.kt`, và `MoviePagingSource.kt`.
   - Check: `./gradlew testDebugUnitTest` (pass `MovieRepositoryImpTest`, `MoviePagingSourceTest`, `CategoryDetailViewModelTest`).

3. **Step 3 — Presentation, Resources & Analytics (`R2`, `R4`, `R5`, `R6`, `R7`)**
   - Cập nhật `AnalyticsEvent.kt`, `values/strings.xml`, `values-vi/strings.xml`, `HomeViewModel.kt`, `HomeScreen.kt`.
   - Check: `./gradlew testDebugUnitTest`.

4. **Step 4 — Final Verification & Commit (`R7`)**
   - Chạy `./gradlew testDebugUnitTest assembleDebug` và kiểm tra thuần Kotlin trong `domain/`.
   - Planned Commits (theo `.agents/skills/commit/SKILL.md`):
     1. `[docs] update home sections plan with vn, cn, and kr sections`
     2. `[feat] add vn cinema, cn historical, and kr drama home sections`
     3. `[test] update unit tests for data-driven home discover sections`

---

## Version Changes
- **v1 (2026-12-14):** Initial plan proposal for adding the "Anime Hot" Japanese anime movies section after Top Rated on `HomeScreen`, backed by a reusable TMDB `discover/movie` filter (`with_genres=16`, `with_original_language=ja`, `with_keywords=210024`, `sort_by=popularity.desc`, `vote_count.gte=100`, `vote_average.gte=6.5`).
- **v2 (2026-12-14):** Added 3 more `HomeScreen` sections ("Phim Việt chiếu rạp", "Phim Trung cổ trang", "Phim Hàn drama"), added `with_origin_country` support to `MovieDiscoverFilter` / `MovieApi`, and refactored the Home discover pipeline into a data-driven design via `Category.discoverFilter` and `HomeData.discoverSections`.
