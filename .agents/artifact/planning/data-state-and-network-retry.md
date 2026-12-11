# Plan: Tinh chỉnh UI Empty / API Error / Network Error & Tự động Retry khi có mạng trở lại

## 1. Goal & Approach

Chuẩn hóa toàn bộ giao diện và hành vi xử lý khi dữ liệu trống (**Empty**), lỗi máy chủ (**API Error**) hoặc lỗi kết nối mạng (**Network Error**) trên các màn hình của **AV-Movie**, đồng thời bổ sung cơ chế **tự động retry khi kết nối mạng phục hồi** cho các request tải dữ liệu lần đầu bị lỗi mạng.

### Approach Summary

1. **Hạ tầng phát hiện & phân loại lỗi mạng (`core/network/` + `di/NetworkModule.kt`):**
   - Mở rộng `INetworkManager` (pure Kotlin interface trong `core/network`) thêm `fun observeIsNetworkConnected(): Flow<Boolean>`.
   - Cài đặt `NetworkManager.observeIsNetworkConnected()` dùng `ConnectivityManager.registerDefaultNetworkCallback` (`minSdk = 28` >= API 24), phát giá trị khởi tạo ngay lập tức, theo dõi tập `Network` có transport hợp lệ (`WIFI`/`CELLULAR`/`ETHERNET`) qua `onAvailable`/`onCapabilitiesChanged`/`onLost`/`onUnavailable`, huỷ đăng ký an toàn trong `awaitClose` và lọc trùng bằng `.distinctUntilChanged()`.
   - Provide `INetworkManager` dạng `@Singleton` trong `NetworkModule`, dùng chung cho cả `HttpClientBuilder` (`NetworkMonitorInterceptor`) và các ViewModel.
   - Tạo `DataErrorType.kt` (pure Kotlin trong `core/network`):
     - `enum class DataErrorType { NETWORK, API }`
     - `Throwable.toDataErrorType()` (`NoNetworkConnectionException` / `IOException` → `NETWORK`, còn lại → `API`)
     - `ResultData<*, *>.toDataErrorType()` (`Success` → `null`, `ApiError` → `API`, `OperationError` → `exception.toDataErrorType()`)
     - `Flow<Boolean>.networkReconnections(): Flow<Unit>` — chỉ phát sự kiện `Unit` khi có chuyển trạng thái **`false → true`** (đã đi qua `distinctUntilChanged()`), đảm bảo:
       - Vào màn hình khi đang mất mạng (`false`) → bật lại mạng (`true`) ⇒ tự động retry.
       - Đang có mạng nhưng chập chờn (`true → false → true`) ⇒ tự động retry.
       - OS luôn báo `true` nhưng DNS/server lỗi ⇒ không gây vòng lặp retry vô hạn; user vẫn bấm nút Retry thủ công được.

2. **Component UI dùng chung (`presentation/components/DataStateView.kt` + 4 outline vector drawables):**
   - Xây dựng `DataStateView` stateless đặt tại `com.av.movie.presentation.components/` (đúng chuẩn `AGENTS.md` mục 3.2):
     - **Căn giữa ngang & dọc** trong container của data (`Box(contentAlignment = Alignment.Center, modifier = modifier)` chứa `Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center)`).
     - **Cấu trúc cố định 4 phần theo thứ tự:**
       1. **Icon outline (`56.dp`), không có background**, màu xám dịu `LocalAVMovieColors.current.textMuted` (`#9E9E9E` ở cả Light & Dark, không dùng màu gradient hay màu primary nổi bật).
       2. **Title** (`MaterialTheme.typography.titleMedium`, `SemiBold`, `MaterialTheme.colorScheme.onBackground`, căn giữa).
       3. **Description** (`MaterialTheme.typography.bodyMedium`, `MaterialTheme.colorScheme.onSurfaceVariant`, căn giữa).
       4. **Retry button** (hiển thị khi `onRetry != null`: `Button` bo tròn `CircleShape`, nền `MaterialTheme.colorScheme.primary`, chữ `White`).
   - Thêm 4 icon vector outline đồng bộ nét `strokeWidth="1.5"` (`fillColor="#00000000"`, `strokeColor="#FFFFFF"`):
     - `ic_state_no_network.xml` (mất kết nối mạng)
     - `ic_state_api_error.xml` (lỗi API / máy chủ)
     - `ic_state_empty.xml` (dữ liệu trống chung)
     - `ic_state_search_empty.xml` (không tìm thấy kết quả tìm kiếm)
     - Tái sử dụng `ic_bookmark_outline.xml` sẵn có cho trạng thái rỗng ở `ArchiveScreen` (bỏ nền tròn primary và đổi tint sang `textMuted`).

3. **Áp dụng đồng bộ UI & Business Logic Auto-Retry trên các màn hình:**
   - **`HomeScreen` & `HomeViewModel`:**
     - Loại bỏ fallback sang mock data `MODEL_POPULAR_MOVIES` / `ALL_GENRES` khi `Loading` hoặc `Error`.
     - Hiển thị `CircularProgressIndicator` căn giữa khi `Initial`/`Loading`, `DataStateView` căn giữa ngang/dọc khi `Error(NETWORK | API)` hoặc `Success` nhưng toàn bộ danh sách trống (`data.isEmpty`).
     - Phân loại `HomeUiState.Error(val errorType: DataErrorType)`: nếu bất kỳ request nào lỗi mạng → `NETWORK`, ngược lại → `API`.
     - Tự động gọi lại `getInitialData()` (xóa `Error` → chuyển ngay về `Loading`) khi nhận `networkReconnections()` nếu lần tải đầu (hoặc lần tải sau đổi ngôn ngữ) đang bị `Error(NETWORK)`.
   - **`CategoryDetailScreen` & `CategoryDetailViewModel`:**
     - `CategoryDetailViewModel` expose `networkReconnected: Flow<Unit>` từ `INetworkManager` và hàm thuần `shouldAutoRetryPagingOnReconnect(refreshState, appendState)`.
     - Khi load trang đầu (`refresh`) hoặc các trang sau (`append`) lỗi do network và có mạng trở lại → `CategoryDetailScreenVM` tự gọi `flowState.retry()` (Paging 3 tự động tải tiếp đúng page bị lỗi mà không reload lại từ đầu, đồng thời xóa ngay `LoadState.Error` chuyển sang `LoadState.Loading`).
     - Thay `InitialLoadErrorContainer` và `EmptyCategoryContainer` bằng `DataStateView` căn giữa ngang/dọc trong `PaginatedCategoryWrapper`, phân biệt rõ icon/title/description cho Network Error, API Error và Empty (có nút Retry).
     - Khi các page sau (`loadState.append`) bị lỗi: **không hiển thị UI lỗi hay nút Retry ở cuối lưới**; danh sách dừng lại gọn gàng ở page tải thành công gần nhất và tự động tải tiếp khi có mạng trở lại.
   - **`SearchScreen`, `SearchViewModel` & `SearchUiModels`:**
     - Cập nhật `SearchResultState.Error(val errorType: DataErrorType)`.
     - Khi lần đầu tìm kiếm một từ khóa bị lỗi `NETWORK` (`lastCompletedQuery == null`) và mạng có lại → tự động gọi `executeSearch(trimmed, forceRefresh = true)` (xóa `Error` → `Loading`); đồng thời âm thầm retry `loadGenres()` nếu ban đầu lỗi mạng.
     - Thay `SearchMessageState` (đang không có icon, tiêu đề màu primary, nút gradient) bằng `DataStateView` cho cả `Error(NETWORK | API)` và `NotFound`.
   - **`MovieDetailScreen`, `MovieDetailViewModel` & `ReviewSourceSection`:**
     - Cập nhật `MovieDetailUiState.Error(d, val errorType: DataErrorType)` và `ReviewSourcesUiState(..., val errorType: DataErrorType? = null)`.
     - Khi lần đầu tải chi tiết phim hoặc review sources bị lỗi `NETWORK` và có mạng trở lại → tự động retry, lập tức xóa trạng thái lỗi (`Loading` / `errorMessage = null, errorType = null`).
     - Thay `DetailErrorSection` (cả full-screen lẫn bên trong `HorizontalPager`) và `EmptyTabMessage` (tab `Trailers` và `More like this`) bằng `DataStateView` căn giữa ngang/dọc.
   - **`ArchiveScreen`:**
     - Thay `SavedMoviesEmptyState` (đang có nền tròn màu primary và đặt trong item `LazyVerticalGrid` với `vertical = 48.dp` nên lệch lên trên) bằng `DataStateView` với `ic_bookmark_outline` không nền, màu xám `textMuted`, nằm trong `Column` chiếm `weight(1f)` để căn giữa cả ngang lẫn dọc trong container của phần `Đã lưu`.

### Giả định & Mặc định đề xuất
- **A1 (Nút Retry trên trạng thái Empty):**
  - **Đề xuất:** Luôn hiển thị nút Retry cho **Network Error**, **API Error**, và các trạng thái **Empty từ API** (`Home` rỗng, `CategoryDetail` rỗng). **Ẩn** nút Retry trên các trạng thái Empty ngữ cảnh/cục bộ mà bấm thử lại không có ý nghĩa (`Search` không tìm thấy từ khóa, `Archive` chưa lưu phim nào, tab `Trailers` / `More like this` khi phim đã tải xong nhưng không có trailer/phim tương tự).
- **A2 (Phạm vi `ExploreScreen` và `VideoPlayerScreen`):**
  - **Đề xuất:** Giữ nguyên `ExploreScreen` (đọc lịch sử local từ Room và chủ đích ẩn section khi trống theo spec `explore-search-history.md`) và giữ nguyên `VideoPlayerScreen` (overlay toàn màn hình nền đen ngang đặc thù của YouTube player có thêm nút "Mở trên YouTube").

---

## 2. Requirements (`R1..R7`)

| ID | Requirement | Source |
|---|---|---|
| **R1** | Component trạng thái (Empty / API Error / Network Error) phải được **căn giữa theo cả chiều ngang và chiều dọc** bên trong container chứa dữ liệu. | User request |
| **R2** | Cấu trúc component gồm: **Icon outline không nền** (màu xám dịu không nổi bật, không dùng màu gradient/accent), **Title**, **Description**, và **Retry button** (hiển thị cho lỗi và empty tải từ API; ẩn cho empty cục bộ/ngữ cảnh theo A1). | User request + A1 |
| **R3** | Phân biệt rõ 3 trạng thái: **Empty**, **API Error**, **Network Error** với icon outline và thông điệp song ngữ EN/VI phù hợp, dùng chung 1 component `DataStateView` ở `presentation/components/`. | User request + `AGENTS.md` |
| **R4** | **HomeScreen** không còn hiển thị dữ liệu test hardcode (`MODEL_POPULAR_MOVIES` / `ALL_GENRES`) khi đang `Loading` hoặc `Error`; hiển thị `Loading` / `DataStateView` đúng trạng thái. | Codebase audit (`HomeScreen.kt`) |
| **R5** | Khi **lần đầu tải dữ liệu** (hoặc **page sau của Paging**) bị lỗi do network (`DataErrorType.NETWORK`), ngay khi người dùng kết nối mạng trở lại (`false → true`), ứng dụng **tự động retry** mà không cần bấm nút Thử lại và **xóa ngay các state error hiện có** (chuyển sang `Loading`). Riêng page sau của Paging khi lỗi **không hiển thị UI lỗi hay nút Retry**, dừng ở page tải thành công gần nhất. | User request + User clarification |
| **R6** | Cơ chế tự động retry **chỉ kích hoạt** cho lỗi mạng ở lần tải đầu tiên; **không** tự động retry nếu là lỗi API (`DataErrorType.API`), nếu dữ liệu đã tải thành công trước đó, hoặc nếu trạng thái mạng không đổi (tránh vòng lặp vô hạn). | User request + Reliability guard |
| **R7** | Tuân thủ `AGENTS.md` (`domain` thuần Kotlin, `core` chỉ chứa hạ tầng, MVVM/UDF, `ResultData`, không sửa `gradle/libs.versions.toml` / `app/build.gradle`), kèm unit tests fail-first trong `app/src/test/`. | `AGENTS.md` + `planning/SKILL.md` |

---

## 3. Existing Code & Blast Radius

### Files to Create
- **Core / Network:**
  - `app/src/main/java/com/av/movie/core/network/DataErrorType.kt` — `DataErrorType`, `Throwable.toDataErrorType()`, `ResultData.toDataErrorType()`, `Flow<Boolean>.networkReconnections()`.
- **Presentation / Shared Component:**
  - `app/src/main/java/com/av/movie/presentation/components/DataStateView.kt` — Composable `DataStateView` dùng chung + helper map `DataErrorType` sang icon/title/description + Light/Dark `@Preview`.
- **Resources (Outline Vector Drawables, `strokeWidth="1.5"`, no background):**
  - `app/src/main/res/drawable/ic_state_no_network.xml`
  - `app/src/main/res/drawable/ic_state_api_error.xml`
  - `app/src/main/res/drawable/ic_state_empty.xml`
  - `app/src/main/res/drawable/ic_state_search_empty.xml`
- **Unit Tests (JUnit 4, JVM):**
  - `app/src/test/java/com/av/movie/core/network/DataErrorTypeTest.kt`
  - `app/src/test/java/com/av/movie/presentation/screen/search/SearchViewModelTest.kt`

### Files to Modify
- **Core / Network & DI:**
  - `app/src/main/java/com/av/movie/core/network/INetworkManager.kt` — Thêm `fun observeIsNetworkConnected(): Flow<Boolean>`.
  - `app/src/main/java/com/av/movie/core/network/NetworkManager.kt` — Cài đặt `observeIsNetworkConnected()` bằng `ConnectivityManager.registerDefaultNetworkCallback`.
  - `app/src/main/java/com/av/movie/core/network/HttpClientBuilder.kt` — Nhận `INetworkManager` thay vì tự khởi tạo `NetworkManager(context)`.
  - `app/src/main/java/com/av/movie/di/NetworkModule.kt` — Provide `@Singleton INetworkManager` và truyền vào `HttpClientBuilder`.
- **Screens & ViewModels:**
  - `app/src/main/java/com/av/movie/presentation/screen/home/HomeViewModel.kt` — Thêm `DataErrorType` vào `HomeUiState.Error`, `HomeData.isEmpty`, inject `INetworkManager` & auto-retry khi reconnect.
  - `app/src/main/java/com/av/movie/presentation/screen/home/HomeScreen.kt` — Bỏ fallback mock data, hiển thị `Loading` và `DataStateView` căn giữa cho `Error`/`Empty`, thêm `onRetry`.
  - `app/src/main/java/com/av/movie/presentation/screen/categoryDetail/CategoryDetailViewModel.kt` — Inject `INetworkManager`, expose `networkReconnected`, thêm `shouldAutoRetryPagingOnReconnect(...)`.
  - `app/src/main/java/com/av/movie/presentation/screen/categoryDetail/CategoryDetailScreen.kt` — Auto-retry Paging khi reconnect, thay `InitialLoadErrorContainer` & `EmptyCategoryContainer` bằng `DataStateView`.
  - `app/src/main/java/com/av/movie/presentation/screen/search/SearchUiModels.kt` — `SearchResultState.Error(val errorType: DataErrorType)`.
  - `app/src/main/java/com/av/movie/presentation/screen/search/SearchViewModel.kt` — Inject `INetworkManager`, thêm constructor nội bộ cho unit test, phân loại lỗi & auto-retry khi reconnect.
  - `app/src/main/java/com/av/movie/presentation/screen/search/SearchScreen.kt` — Thay `SearchMessageState` bằng `DataStateView` cho Network Error, API Error và Not Found.
  - `app/src/main/java/com/av/movie/presentation/screen/movieDetail/MovieDetailViewModel.kt` — Inject `INetworkManager`, thêm `errorType` cho `MovieDetailUiState.Error` và `ReviewSourcesUiState`, auto-retry khi reconnect.
  - `app/src/main/java/com/av/movie/presentation/screen/movieDetail/MovieDetailScreen.kt` — Thay `DetailErrorSection` và `EmptyTabMessage` bằng `DataStateView`.
  - `app/src/main/java/com/av/movie/presentation/screen/archive/ArchiveScreen.kt` — Thay `SavedMoviesEmptyState` bằng `DataStateView` (outline bookmark không nền, màu xám `textMuted`) và căn giữa dọc/ngang trong phần `weight(1f)`.
- **Resources & Testing Tags:**
  - `app/src/main/res/values/strings.xml` & `app/src/main/res/values-vi/strings.xml` — Bổ sung chuỗi song ngữ EN/VI cho Network Error, API Error, Home Empty, Movie Detail Empty tabs.
  - `app/src/main/java/com/av/movie/presentation/testing/TestTags.kt` — Bổ sung `HOME_ERROR_STATE`, `HOME_EMPTY_STATE`, `HOME_RETRY_BUTTON`, `DATA_STATE_RETRY_BUTTON`.
- **Existing Unit Tests to Update:**
  - `app/src/test/java/com/av/movie/presentation/screen/home/HomeViewModelTest.kt`
  - `app/src/test/java/com/av/movie/presentation/screen/movieDetail/MovieDetailViewModelTest.kt`
  - `app/src/test/java/com/av/movie/presentation/screen/categoryDetail/CategoryDetailViewModelTest.kt`
  - `app/src/test/java/com/av/movie/presentation/testing/TestTagsTest.kt`

### What Must Stay Untouched
- `gradle/libs.versions.toml` và `app/build.gradle` — Không thêm dependency mới.
- `domain/` — Không thay đổi hoặc đưa phụ thuộc Android vào domain.
- `ExploreScreen.kt` / `ExploreViewModel.kt` — Giữ cơ chế ẩn section khi chưa có lịch sử tìm kiếm (A2).
- `VideoPlayerScreen.kt` — Giữ overlay lỗi toàn màn hình ngang đặc thù kèm nút "Mở trên YouTube" (A2).

---

## 4. Behavior vs `main`

- **Added:**
  - `INetworkManager.observeIsNetworkConnected()` + `DataErrorType` + `networkReconnections()` để theo dõi kết nối mạng realtime và phân biệt lỗi Network vs API `[R3, R5, R6]`.
  - Shared component `DataStateView` (căn giữa ngang/dọc, icon outline không nền màu xám `textMuted`, Title, Description, Retry button) cùng 4 outline vector icons `[R1, R2, R3]`.
  - Tự động retry và xóa ngay trạng thái lỗi khi mạng kết nối trở lại trên `Home`, `CategoryDetail`, `Search`, `MovieDetail` (bao gồm `ReviewSources`) `[R5, R6]`.
  - Unit tests cho `DataErrorType` / `networkReconnections` và auto-retry trên tất cả ViewModel liên quan `[R7]`.
- **Changed:**
  - `HomeScreen`: hiển thị đúng `Loading` / `Error` / `Empty` thay vì rơi về dữ liệu mock cứng `MODEL_POPULAR_MOVIES` / `ALL_GENRES` `[R1, R2, R4]`.
  - `CategoryDetailScreen`, `SearchScreen`, `MovieDetailScreen`, `ArchiveScreen`: chuẩn hóa toàn bộ giao diện Empty/Error sang `DataStateView`, bỏ nền tròn màu primary ở `ArchiveScreen` và bỏ tiêu đề/nút gradient lệch chuẩn ở `SearchScreen`/`MovieDetailScreen`, căn giữa chuẩn ngang + dọc `[R1, R2, R3]`.
- **Removed:**
  - Các composable lỗi/trống trùng lặp cục bộ: `InitialLoadErrorContainer`, `EmptyCategoryContainer`, `SearchMessageState`, `DetailErrorSection`, `EmptyTabMessage`, `SavedMoviesEmptyState`.
  - Footer lỗi load-more (`loadState.append is LoadState.Error`) và nút Retry ở cuối lưới `CategoryDetailScreen` (khi page sau lỗi sẽ dừng ở page tải thành công gần nhất và tự động retry khi có mạng lại) `[R5]`.
- **Must Stay:**
  - Dark/Light palette & `LocalAVMovieColors`, các `TestTags` hiện có, hành vi `ExploreScreen` & `VideoPlayerScreen`, không thay đổi dependency `[R7]`.

---

## 5. Execution Steps & Checks

1. **Step 1 — Viết unit tests fail-first cho `core/network` & cài đặt hạ tầng mạng (`INetworkManager`, `NetworkManager`, `DataErrorType`, `HttpClientBuilder`, `NetworkModule`):**
   - Tạo `DataErrorTypeTest.kt` (fail-first) → triển khai `DataErrorType.kt`, cập nhật `INetworkManager`, `NetworkManager`, `HttpClientBuilder`, `NetworkModule`.
   - **Check:** `./gradlew testDebugUnitTest --tests "com.av.movie.core.network.DataErrorTypeTest"` PASS.
2. **Step 2 — Tạo 4 icon outline, chuỗi song ngữ EN/VI, `TestTags` và component dùng chung `DataStateView`:**
   - Tạo `ic_state_no_network.xml`, `ic_state_api_error.xml`, `ic_state_empty.xml`, `ic_state_search_empty.xml`.
   - Cập nhật `strings.xml`, `values-vi/strings.xml`, `TestTags.kt`, `TestTagsTest.kt`.
   - Tạo `presentation/components/DataStateView.kt` kèm Light/Dark `@Preview`.
   - **Check:** `./gradlew testDebugUnitTest --tests "com.av.movie.presentation.testing.TestTagsTest"` và `./gradlew compileDebugKotlin` PASS.
3. **Step 3 — Cập nhật ViewModels & Unit Tests cho auto-retry khi có mạng trở lại (`Home`, `CategoryDetail`, `Search`, `MovieDetail`):**
   - Viết/mở rộng unit tests fail-first cho `HomeViewModelTest`, `CategoryDetailViewModelTest`, `SearchViewModelTest`, `MovieDetailViewModelTest` (kiểm chứng đủ: lỗi Network tự retry & xóa lỗi khi reconnect, lỗi API không tự retry, đã Success không tự retry).
   - Triển khai logic trong `HomeViewModel`, `CategoryDetailViewModel`, `SearchUiModels`, `SearchViewModel`, `MovieDetailViewModel`.
   - **Check:** `./gradlew testDebugUnitTest` toàn bộ test ViewModel PASS.
4. **Step 4 — Tích hợp `DataStateView` & wiring auto-retry trên 5 màn hình (`HomeScreen`, `CategoryDetailScreen`, `SearchScreen`, `MovieDetailScreen`, `ArchiveScreen`):**
   - Thay thế toàn bộ UI Empty/Error cục bộ sang `DataStateView`, đảm bảo căn giữa ngang/dọc trong container data.
   - Bỏ fallback mock data trong `HomeScreen`.
   - Nối `networkReconnected` → `flowState.retry()` trong `CategoryDetailScreenVM`.
   - **Check:** `./gradlew compileDebugKotlin && ./gradlew assembleDebug` PASS.
5. **Step 5 — Final Verification:**
   - Chạy đầy đủ `./gradlew testDebugUnitTest` và `./gradlew assembleDebug`.
   - Kiểm tra tuân thủ `AGENTS.md` (không import `android.*` trong `domain/`, không chỉnh `libs.versions.toml` / `build.gradle`, không có trailing newline ở EOF).

---

## 6. Planned Commits (theo `.agents/skills/commit/SKILL.md`)

1. `[feat] observe network connectivity and classify data errors` — `INetworkManager`, `NetworkManager`, `DataErrorType`, `HttpClientBuilder`, `NetworkModule`, `DataErrorTypeTest`.
2. `[ui] add shared DataStateView component and outline state icons` — `DataStateView.kt`, 4 outline icons, `strings.xml` (EN/VI), `TestTags.kt`, `TestTagsTest.kt`.
3. `[feat] auto-retry initial network errors on reconnect and unify state UI` — `Home`, `CategoryDetail`, `Search`, `MovieDetail`, `Archive` screens/ViewModels + unit tests.

---

## Version Changes

- **v1** (2026-12-11): Đề xuất ban đầu — hạ tầng theo dõi kết nối mạng & phân loại lỗi (`NETWORK` vs `API`), component dùng chung `DataStateView` (căn giữa ngang/dọc, icon outline không nền màu xám `textMuted`, Title, Description, Retry button), áp dụng đồng bộ trên `Home`, `CategoryDetail`, `Search`, `MovieDetail`, `Archive` kèm tự động retry khi mạng phục hồi và bộ unit tests fail-first.
- **v2** (2026-12-11): Cập nhật hành vi page sau (`loadState.append`) trên `CategoryDetailScreen` theo xác nhận của user — bỏ UI lỗi & nút Retry ở cuối lưới (dừng ở page tải thành công gần nhất), đồng thời tự động gọi `flowState.retry()` để tải tiếp đúng page bị lỗi mạng khi kết nối mạng phục hồi.