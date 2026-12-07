# Plan: Hỗ trợ Đa Ngôn Ngữ (Localization EN / VI) cho AV-Movie

## 1. Goal & Scope
Xây dựng hệ thống đa ngôn ngữ (**Tiếng Việt `vi`** mặc định và **Tiếng Anh `en`**) cho toàn bộ ứng dụng **AV-Movie**, bao gồm:
1. **Hardcoded UI strings**: Chuyển toàn bộ chuỗi cứng trên tất cả các màn hình (cả màn chính lẫn các màn phụ) sang Android String Resources (`res/values/strings.xml` cho Tiếng Anh và `res/values-vi/strings.xml` cho Tiếng Việt) với bản dịch theo ngữ nghĩa tự nhiên (*semantic translation*), không dịch cứng 1-1.
2. **TMDB API localization**: Truyền query `language=vi` hoặc `language=en` cho toàn bộ API phim/thể loại/video của TMDB (truyền trực tiếp, không fallback), **ngoại trừ** các API lấy thông tin cast/diễn viên (`MovieApi.getCasts`, `ActorApi.getActorInfo`, `ActorApi.getCreditOfActor`). Supabase `MovieRecapApi` không bị ảnh hưởng.
3. **Màn hình Setting & đổi ngôn ngữ tức thì**: Thay thế tab thứ 4 (`Profile` đang trống) trên Bottom Navigation thành màn hình **Setting** đơn giản chứa **Spinner** chọn ngôn ngữ (mặc định **Tiếng Việt**). Khi đổi ngôn ngữ, cả UI Compose lẫn dữ liệu từ TMDB API đều cập nhật **ngay lập tức** không cần khởi động lại app/Activity.

---

## 2. Requirements (`R1..R7`)

| ID | Requirement | Source |
|---|---|---|
| **R1** | **Ngôn ngữ hỗ trợ & mặc định:** Hỗ trợ 2 ngôn ngữ: Tiếng Việt (`vi`) và Tiếng Anh (`en`). Mặc định khi cài mới là **Tiếng Việt (`vi`)** và lưu bền vững qua **1 file `SharedPreferences` dùng chung toàn app** (`av_movie_prefs`, dùng chung với `SearchHistoryRepositoryImp`, không thêm dependency mới vào `libs.versions.toml` / `build.gradle`). | User request + User feedback v2 + `AGENTS.md` |
| **R2** | **Dịch toàn bộ Hardcoded UI text theo ngữ nghĩa:** Extract toàn bộ chuỗi cứng trên mọi màn hình hiện có (`MainScreen`, `Home`, `CategoryDetail`, `Search`, `SearchFilterBottomSheet`, `MovieDetail`, `ReviewSourceSection`, `ReviewSourcePickerBottomSheet`, `VideoPlayer`, `Setting`, `Explore` + các màn filter cũ, `Archive`, `DownloadMovie`, và `presentation/components/*`) vào `values/strings.xml` (EN) và `values-vi/strings.xml` (VI). Giữ nguyên key ổn định cho `TestTags` để không phá vỡ Maestro/unit tests. | User request + User chốt A3 |
| **R3** | **TMDB API Localization (loại trừ Cast/Actor APIs):** Truyền `@Query("language") language: String` (`"vi"` hoặc `"en"`) cho tất cả endpoint trong `MovieApi` (kể cả `getVideosForMovie` — truyền trực tiếp không fallback), **trừ** `MovieApi.getCasts` và toàn bộ `ActorApi` (`getActorInfo`, `getCreditOfActor`). `MovieRecapApi` (Supabase) giữ nguyên. | User request + User chốt A2 |
| **R4** | **Màn hình Setting tại Tab 4 với Language Spinner:** Thay tab thứ 4 (`Profile` đang trống) trong `MainScreen` bằng tab **Setting** (`Icons.Filled.Settings`, route `Setting`). Giao diện `SettingScreen` giữ đơn giản, theo theme Light/Dark hiện tại của app, có 1 Spinner (`ExposedDropdownMenuBox`) chọn ngôn ngữ (`Tiếng Việt` / `English`). | User request + User chốt A1 |
| **R5** | **Hiệu lực tức thì cho UI (không recreate Activity):** Khi đổi ngôn ngữ trên `SettingScreen`, `LanguageRepository` phát `StateFlow<AppLanguage>` mới; root `ProvideAppLocale` cập nhật `LocalConfiguration` + `LocalContext` (qua `LocalizedContextWrapper` bọc `MainActivity` để giữ nguyên `findActivity()`, `startActivity()` và `YouTubePlayerView`), giúp mọi `stringResource(...)` recompose ngay lập tức không mất trạng thái điều hướng. `MainActivity.attachBaseContext` cũng đọc ngôn ngữ đã lưu khi cold start. | User request + Codebase audit (`VideoPlayerScreen.findActivity`, `ComponentActivity`) |
| **R6** | **Hiệu lực tức thì cho dữ liệu API ở `Home`:** Chỉ cần `HomeViewModel` lắng nghe `LanguageRepository.currentLanguage` để tự động tải lại dữ liệu trang chủ (`nowPlaying`, `popular`, `genres`, `topRated`) theo ngôn ngữ mới ngay khi người dùng đổi ngôn ngữ (vì trước khi vào tab `Setting`, màn hình đang giữ state là `Home`). Các màn hình khác mở sau đó sẽ tự gọi API với ngôn ngữ mới từ `MovieRepositoryImp` (và `SearchViewModel` truyền `Locale` hiện tại vào `FilterAndSortSearchMoviesUseCase`). | User request + User feedback v2 |
| **R7** | **Tuân thủ Clean Architecture & Unit Tests (`AGENTS.md`):** `domain/` giữ thuần Kotlin (không import `android.*`/`androidx.*`); `core/` chỉ chứa hạ tầng locale wrapper; không thêm dependency ngoài; viết unit tests fail trước (`app/src/test/`) cho `AppLanguage`, `LanguageRepositoryImp`, `MovieRepositoryImp` (xác minh truyền `language` cho API phim & không truyền cho Cast), `HomeViewModel` phản ứng khi đổi ngôn ngữ, và `FilterAndSortSearchMoviesUseCase` theo locale; pass `./gradlew testDebugUnitTest` và `./gradlew assembleDebug`. | `AGENTS.md` + `planning/SKILL.md` |

---

## 3. Approach & Architecture

### 3.1. Domain & Data Layer cho Language State (`R1`, `R7`)
- **`domain/model/AppLanguage.kt`** (thuần Kotlin):
  ```kotlin
  enum class AppLanguage(val code: String) {
      VIETNAMESE("vi"),
      ENGLISH("en");

      companion object {
          val DEFAULT = VIETNAMESE
          fun fromCode(code: String?): AppLanguage =
              entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: DEFAULT
      }
  }
  ```
- **`domain/repository/LanguageRepository.kt`** (thuần Kotlin):
  ```kotlin
  interface LanguageRepository {
      val currentLanguage: StateFlow<AppLanguage>
      fun setLanguage(language: AppLanguage)
  }
  ```
- **`data/repository/LanguageRepositoryImp.kt`** & **`data/repository/SearchHistoryRepositoryImp.kt`**:
  - Dùng chung **1 file `SharedPreferences` duy nhất cho toàn app** tên chung là `"av_movie_prefs"` (hằng số `APP_PREFS_NAME = "av_movie_prefs"` khai báo trong `AppLocaleManager.kt` và cung cấp `@Singleton SharedPreferences` qua `companion object` ngay trong `di/RepositoryModule.kt` để không tạo thêm file module thừa).
  - `LanguageRepositoryImp` inject `SharedPreferences`, dùng key `"app_language"`, khởi tạo `MutableStateFlow(AppLanguage.fromCode(prefs.getString(KEY_APP_LANGUAGE, null)))` -> mặc định `AppLanguage.VIETNAMESE` (`"vi"`).
  - `setLanguage(language)`: bỏ qua nếu trùng giá trị hiện tại; ngược lại ghi `prefs.edit().putString(...).apply()` và cập nhật `_currentLanguage.value = language`.
  - Cập nhật `SearchHistoryRepositoryImp` inject cùng `SharedPreferences` (`av_movie_prefs`) để toàn app chỉ có đúng 1 file SharedPreferences duy nhất; đồng thời giúp unit test thuần JVM inject fake `SharedPreferences` dễ dàng.
- **`di/RepositoryModule.kt`**:
  - Cung cấp `@Provides @Singleton fun provideAppSharedPreferences(@ApplicationContext context: Context): SharedPreferences` (tên `"av_movie_prefs"`).
  - Bind `@Singleton` `LanguageRepositoryImp` -> `LanguageRepository`.

### 3.2. Infrastructure: Instant Compose Locale Wrapper (`R5`)
- **`core/localization/AppLocaleManager.kt`**:
  - `readPersistedLanguage(context: Context): AppLanguage` dùng trong `MainActivity.attachBaseContext(newBase)` để cold start đã mang đúng locale ngay từ frame đầu tiên.
  - `createLocalizedConfigAndContext(base: Context, language: AppLanguage): Pair<Configuration, Context>`:
    - Tạo `val locale = Locale(language.code)`
    - Tạo `Configuration(base.resources.configuration)` và gọi `setLocales(LocaleList(locale))` (minSdk 28 nên luôn khả dụng; `LocaleList` 1 phần tử đảm bảo khi máy cài hệ điều hành Tiếng Việt mà app chọn `"en"` sẽ fallback chính xác về `res/values/strings.xml`, không bị rơi nhầm sang `values-vi`).
    - Tạo `val configContext = base.createConfigurationContext(localizedConfig)`.
    - Trả về `LocalizedContextWrapper(base, configContext.resources)` kế thừa `ContextWrapper(base)` và override `getResources()` + `getAssets()`.
    - **Lý do dùng `LocalizedContextWrapper` thay vì gán thẳng `configContext`:** `baseContext` vẫn là `MainActivity`, nhờ đó `context.findActivity()` trong `VideoPlayerScreen`, `openVideoOnYouTube(context, ...)` và `YouTubePlayerView(context)` hoạt động hoàn toàn bình thường.
  - `@Composable fun ProvideAppLocale(language: AppLanguage, content: @Composable () -> Unit)`:
    - Cập nhật `Locale.setDefault(Locale(language.code))`.
    - Cung cấp `LocalConfiguration provides localizedConfig` và `LocalContext provides localizedContext` qua `CompositionLocalProvider`.
- **`MainActivity.kt`**:
  - Inject `lateinit var languageRepository: LanguageRepository`.
  - Override `attachBaseContext(newBase: Context)` áp dụng ngôn ngữ đã lưu.
  - Trong `setContent`, collect `val currentLanguage by languageRepository.currentLanguage.collectAsStateWithLifecycle()` và bọc `AVMovieTheme { ... }` bằng `ProvideAppLocale(language = currentLanguage)`.

### 3.3. TMDB API Localization (`R3`)
- **`data/api/MovieApi.kt`**:
  - Thêm `@Query("language") language: String` vào 10 endpoint:
    - `getNowPlayingMovies(page, language)`
    - `getPopularMovies(page, language)`
    - `getTopRatedMovies(page, language)`
    - `getUpcomingMovies(page, language)`
    - `getMoviesByGenre(genreId, page, language)`
    - `searchMovie(query, language)`
    - `getRecommendations(id, language)`
    - `getDetail(id, language)`
    - `getVideosForMovie(id, language)` *(truyền trực tiếp, không fallback theo User chốt A2)*
    - `getAllGenres(language)`
  - **Không thêm `language`** vào:
    - `MovieApi.getCasts(@Path("movie_id") id: Int)`
    - `ActorApi.getActorInfo` và `ActorApi.getCreditOfActor`
    - `MovieRecapApi` (Supabase)
- **`data/repository/MovieRepositoryImp.kt`**:
  - Inject thêm `private val languageRepository: LanguageRepository`.
  - Đọc `private val currentLanguageCode: String get() = languageRepository.currentLanguage.value.code` và truyền vào 10 hàm `MovieApi` ở trên; giữ nguyên `movieApi.getCasts(id)`.
  - Giữ nguyên interface `domain/repository/MovieRepository.kt` -> không làm thay đổi chữ ký của `GetFullDetailMovieUseCase` hay `MoviePagingSource`.

### 3.4. Phản ứng tức thì tải lại dữ liệu `Home` khi đổi ngôn ngữ (`R6`)
- **`HomeViewModel`**:
  - Inject `LanguageRepository`. Lưu `private var loadedLanguage: AppLanguage? = null` và quản lý `loadJob: Job?` (hủy request cũ khi reload).
  - Trong `init`, collect `languageRepository.currentLanguage`: nếu `loadedLanguage != null && language != loadedLanguage` -> gọi `getInitialData()` ngay lập tức để tải lại `nowPlaying`, `popular`, `genres`, `topRated` theo ngôn ngữ mới.
  - Khi `getInitialData()` bắt đầu, lưu `loadedLanguage = languageRepository.currentLanguage.value`.
- **Các màn hình khác (`CategoryDetail`, `Search`, `MovieDetail`, `Explore`)**:
  - Không cần thêm cơ chế reactive reload vì nằm sau `Home` / được mở mới sau khi người dùng đổi ngôn ngữ (khi mở sẽ tự gọi TMDB API với ngôn ngữ mới thông qua `MovieRepositoryImp`).
  - Riêng **`FilterAndSortSearchMoviesUseCase`** thêm tham số `displayLocale: Locale = Locale.ENGLISH` để `SearchViewModel` truyền `Locale(languageRepository.currentLanguage.value.code)` khi extract tên ngôn ngữ gốc (vd: `"Tiếng Anh"` / `"English"`), và tách phần hiển thị label trong **`SearchUiModels.kt`** để UI resolve qua `stringResource(...)` thay vì nhúng cứng `"Sort: ..."` / `"Genre ..."`.

### 3.5. Màn hình Setting & Navigation Tab 4 (`R4`)
- **`presentation/navigation/Routes.kt`**:
  - Thay `Profile` bằng `@Serializable object Setting` (hoặc thêm `Setting` và gỡ `Profile` chưa dùng khỏi `MainScreen`).
- **`presentation/testing/TestTags.kt`**:
  - Thêm tags cho Setting:
    - `SETTING_SCREEN = "setting_screen"`
    - `SETTING_LANGUAGE_SPINNER = "setting_language_spinner"`
    - `fun settingLanguageOption(code: String) = "setting_language_option_${normalize(code)}"`
- **`presentation/screen/setting/SettingViewModel.kt`**:
  - `@HiltViewModel` inject `LanguageRepository`, expose `currentLanguage: StateFlow<AppLanguage>` và `onLanguageSelected(language: AppLanguage)`.
- **`presentation/screen/setting/SettingScreen.kt`**:
  - `SettingScreenVM` (kết nối ViewModel) + `SettingScreen` (stateless, hoisted state + `modifier: Modifier = Modifier`).
  - Layout đơn giản, hỗ trợ Light/Dark theme:
    - `CenterAlignedTopAppBar` với tiêu đề `stringResource(R.string.setting_title)` (`Cài đặt` / `Settings`).
    - Section chọn ngôn ngữ: nhãn `stringResource(R.string.setting_language_label)` (`Ngôn ngữ` / `Language`) + mô tả ngắn + Material 3 `ExposedDropdownMenuBox` (Spinner) hiển thị lựa chọn hiện tại và danh sách `AppLanguage.entries` (`Tiếng Việt`, `English`) với dấu check cho mục đang chọn.
    - Chọn item -> gọi `onLanguageSelected(language)` và đóng dropdown -> UI đổi ngôn ngữ ngay lập tức.
- **`presentation/screen/main/MainScreen.kt`**:
  - Cập nhật `TopLevelRoute` gồm `tagKey: String` (giữ ổn định cho `TestTags.navTab(tagKey)`) và `@StringRes val labelRes: Int` (dùng cho `contentDescription`).
  - Tab 4: `TopLevelRoute("Setting", R.string.nav_setting, Setting, Icons.Filled.Settings)` và `composable<Setting> { SettingScreenVM() }`.
  - Thêm `isSettingDestination` vào `isThemeAwareDestination` và cấu hình status bar `darkIcons = !isDarkTheme` giống `CategoryDetail`.
  - Tại `composable<CategoryDetail>`, dùng `stringResource(categoryDetail.category.titleRes())` thay cho `categoryDetail.category.categoryName` cứng.

### 3.6. Chiến lược Dịch Ngữ Nghĩa (`R2`)
Tổ chức rõ ràng theo section trong `app/src/main/res/values/strings.xml` (EN - default) và `app/src/main/res/values-vi/strings.xml` (VI):

| Khu vực | EN (`values/strings.xml`) | VI (`values-vi/strings.xml`) — Semantic |
|---|---|---|
| **Bottom Nav** | Home / Explore / Favourites / Settings | Trang chủ / Khám phá / Yêu thích / Cài đặt |
| **Setting** | Settings / Language / Display language / Tiếng Việt / English | Cài đặt / Ngôn ngữ / Ngôn ngữ hiển thị / Tiếng Việt / English |
| **Home** | Popular / Popular Movies / Top Rated / Categories / See all / Play / My List | Phổ biến / Phim phổ biến / Đánh giá cao / Thể loại / Xem tất cả / Xem ngay / Danh sách |
| **Category Detail** | Something went wrong / Unable to load movies right now. Please try again. / No movies found / There are no movies available in this category yet. / Failed to load more / Retry | Đã xảy ra lỗi / Không thể tải danh sách phim lúc này. Vui lòng thử lại. / Không có phim nào / Hiện chưa có phim nào trong mục này. / Không thể tải thêm / Thử lại |
| **Movie Detail** | Play / Open YouTube / Save / Saved / View More / Show less / Trailers / More like this / About / Country / Year / Duration / Language / Casts / `%1$dh %2$dm` | Xem ngay / Mở trên YouTube / Lưu / Đã lưu / Xem thêm / Thu gọn / Trailer / Phim tương tự / Thông tin / Quốc gia / Năm phát hành / Thời lượng / Ngôn ngữ gốc / Diễn viên / `%1$dg %2$dp` |
| **Movie Detail Empty & Error** | No trailers available / No similar movies found / Could not load movie details / Play trailer | Chưa có trailer / Chưa có phim tương tự / Không thể tải thông tin phim / Phát trailer |
| **Review Source** | Review Source / Loading review sources… / Switch review source / No review sources yet / Choose Review Source / Selected | Nguồn review / Đang tải nguồn review… / Đổi nguồn review / Chưa có nguồn review / Chọn nguồn review / Đang chọn |
| **Video Player** | Unable to play video / This video cannot be played in-app by its owner. You can watch it directly on YouTube. / Video not found or has been removed. / Invalid YouTube video link. / Unable to play video right now. Please check your connection and try again. / Retry / Open on YouTube | Không thể phát video / Chủ sở hữu video không cho phép phát nhúng. Bạn có thể mở trực tiếp trên YouTube. / Không tìm thấy video hoặc video đã bị xóa. / Liên kết video YouTube không hợp lệ. / Không thể phát video lúc này. Vui lòng kiểm tra kết nối mạng và thử lại. / Thử lại / Mở trên YouTube |
| **Search & Filter** | Search movies… / Recent Searches *(sửa lỗi chính tả)* / Search Failed / Not Found / Sort & Filter / Genre / Language / All Languages / Release Year / All Years / Minimum Rating / All Ratings / Sort By / Default / Popularity / Latest Release / Top Rated / Most Voted / `Sort: %1$s` / Reset / Apply | Tìm kiếm phim… / Tìm kiếm gần đây / Tìm kiếm thất bại / Không tìm thấy / Sắp xếp & Lọc / Thể loại / Ngôn ngữ / Tất cả ngôn ngữ / Năm phát hành / Tất cả các năm / Đánh giá tối thiểu / Mọi mức đánh giá / Sắp xếp theo / Mặc định / Phổ biến nhất / Mới phát hành / Đánh giá cao / Nhiều lượt bình chọn / `Sắp xếp: %1$s` / Đặt lại / Áp dụng |
| **Explore & Legacy Filters** | Search movies, TV shows… / Filter / Filters / Sort / Movies / TV Shows / Popular / New / IMDb Rating / Genre / Genres / Country / Year / All | Tìm phim, chương trình TV… / Bộ lọc / Bộ lọc / Sắp xếp / Phim lẻ / Phim bộ / Phổ biến / Mới nhất / Điểm IMDb / Thể loại / Thể loại / Quốc gia / Năm / Tất cả |
| **Archive & Download** | Downloads / Favorite Movies / History / Your last 10 watched movies will appear here / Delete / Are you sure you want to delete this download? / Cancel / Cancel download | Tải xuống / Phim yêu thích / Lịch sử xem / 10 phim bạn xem gần nhất sẽ hiển thị tại đây / Xóa / Bạn có chắc muốn xóa bản tải xuống này không? / Hủy / Hủy tải xuống |

> **Lưu ý bảo toàn `TestTags`:**
> - `MovieDetailScreen` (`AboutSection`): tách cặp `(tagKey, labelRes)` với `tagKey` giữ nguyên `"Country"`, `"Year"`, `"Duration"`, `"Language"` cho `TestTags.movieDetailAboutItem(tagKey)` và `LazyVerticalGrid` key.
> - `MainScreen`: dùng `topLevelRoute.tagKey` cho `TestTags.navTab(...)`.
> - `MovieDetailScreen` (`OtherInformationScreen`): `TestTags.movieDetailTab(tab.name)` tiếp tục dùng enum `.name` ổn định.

---

## 4. Behavior vs `develop/phucnguyen/main`

| Thay đổi | Chi tiết | Requirement |
|---|---|---|
| **Added** | `AppLanguage`, `LanguageRepository`, `LanguageRepositoryImp` (mặc định `vi`), `AppLocaleManager` + `ProvideAppLocale` + `LocalizedContextWrapper`, `SettingScreen` + `SettingViewModel`, `res/values-vi/strings.xml`, unit tests cho localization. | `R1`, `R2`, `R4`, `R5`, `R7` |
| **Changed** | `MainActivity` áp dụng locale lưu trữ & bọc `ProvideAppLocale`; `MainScreen` thay tab 4 `Profile` rỗng -> `Setting`; hợp nhất `SharedPreferences` thành 1 file `av_movie_prefs` dùng chung với `SearchHistoryRepositoryImp`; `MovieApi` + `MovieRepositoryImp` truyền `language` cho 10 API phim/thể loại/video; toàn bộ hardcoded UI text chuyển sang `stringResource(...)`; `HomeViewModel` tự reload dữ liệu Home khi đổi ngôn ngữ; `FilterAndSortSearchMoviesUseCase` hỗ trợ `displayLocale`. | `R1`, `R2`, `R3`, `R4`, `R5`, `R6` |
| **Removed** | Route/tab rỗng `Profile` trong `MainScreen` (thay bằng `Setting`); các chuỗi hardcoded hiển thị cho người dùng trong các Composable. | `R2`, `R4` |
| **Must Stay** | `MovieApi.getCasts`, `ActorApi.getActorInfo`, `ActorApi.getCreditOfActor` **không** truyền `language`; Supabase `MovieRecapApi` không đổi; `VideoPlayerScreen.findActivity()` xoay ngang & ẩn system bars hoạt động bình thường; toàn bộ `TestTags` hiện có giữ nguyên format; không thay đổi `gradle/libs.versions.toml` hay `app/build.gradle`. | `R3`, `R5`, `R7` |

---

## 5. Files to Create, Modify & Test

### Tạo mới (Create)
1. `app/src/main/java/com/av/movie/domain/model/AppLanguage.kt`
2. `app/src/main/java/com/av/movie/domain/repository/LanguageRepository.kt`
3. `app/src/main/java/com/av/movie/data/repository/LanguageRepositoryImp.kt`
4. `app/src/main/java/com/av/movie/core/localization/AppLocaleManager.kt`
5. `app/src/main/java/com/av/movie/presentation/screen/setting/SettingViewModel.kt`
6. `app/src/main/java/com/av/movie/presentation/screen/setting/SettingScreen.kt`
7. `app/src/main/res/values-vi/strings.xml`

### Chỉnh sửa (Modify)
1. `app/src/main/res/values/strings.xml` — bổ sung đầy đủ chuỗi EN
2. `app/src/main/java/com/av/movie/di/RepositoryModule.kt` — cung cấp `@Singleton SharedPreferences` (`av_movie_prefs`) & bind `LanguageRepository`
3. `app/src/main/java/com/av/movie/data/repository/SearchHistoryRepositoryImp.kt` — dùng chung `SharedPreferences` (`av_movie_prefs`)
4. `app/src/main/java/com/av/movie/MainActivity.kt` — `attachBaseContext` + `ProvideAppLocale`
5. `app/src/main/java/com/av/movie/data/api/MovieApi.kt` — thêm `@Query("language")` cho 10 API (trừ `getCasts`)
6. `app/src/main/java/com/av/movie/data/repository/MovieRepositoryImp.kt` — inject `LanguageRepository`, truyền `language`
7. `app/src/main/java/com/av/movie/domain/usecase/FilterAndSortSearchMoviesUseCase.kt` — hỗ trợ `displayLocale`
8. `app/src/main/java/com/av/movie/presentation/navigation/Routes.kt` — thêm `Setting` (thay `Profile`)
9. `app/src/main/java/com/av/movie/presentation/testing/TestTags.kt` — thêm Setting tags
10. `app/src/main/java/com/av/movie/presentation/screen/main/MainScreen.kt` — tab 4 `Setting`, localized category titles & nav `contentDescription`
11. `app/src/main/java/com/av/movie/presentation/screen/home/HomeViewModel.kt` & `HomeScreen.kt`
12. `app/src/main/java/com/av/movie/presentation/screen/categoryDetail/CategoryDetailScreen.kt`
13. `app/src/main/java/com/av/movie/presentation/screen/movieDetail/MovieDetailScreen.kt`, `ReviewSourceSection.kt`, `ReviewSourcePickerBottomSheet.kt`
14. `app/src/main/java/com/av/movie/presentation/screen/videoPlayer/VideoPlayerScreen.kt`
15. `app/src/main/java/com/av/movie/presentation/screen/search/SearchViewModel.kt`, `SearchUiModels.kt`, `SearchScreen.kt`, `SearchFilterBottomSheet.kt`
16. `app/src/main/java/com/av/movie/presentation/screen/explore/ExploreScreen.kt`, `ExploreFilterScreen.kt`, `GenreFilterScreen.kt`, `YearFilterScreen.kt`, `CountryFilterScreen.kt`
17. `app/src/main/java/com/av/movie/presentation/screen/archive/ArchiveScreen.kt`
18. `app/src/main/java/com/av/movie/presentation/screen/downloadMovie/DownloadMovieScreen.kt`
19. `app/src/main/java/com/av/movie/presentation/components/AppBars.kt`, `MovieAction.kt`, `MovieInfo.kt`, `GenreItem.kt`

### Unit Tests (Create / Update)
1. **New:** `app/src/test/java/com/av/movie/domain/model/AppLanguageTest.kt` — kiểm tra default `VIETNAMESE`, code `"vi"`/`"en"`, `fromCode` fallback (`R1`).
2. **New:** `app/src/test/java/com/av/movie/data/repository/LanguageRepositoryImpTest.kt` — kiểm tra default `"vi"`, persist và emit `StateFlow` khi đổi ngôn ngữ (`R1`, `R5`).
3. **Update:** `app/src/test/java/com/av/movie/data/repository/MovieRepositoryImpTest.kt` — kiểm tra toàn bộ API phim/thể loại/video truyền đúng `language` (`"vi"` / `"en"`), và `getCastForMovie` không truyền `language` (`R3`).
4. **New:** `app/src/test/java/com/av/movie/presentation/screen/home/HomeViewModelTest.kt` — kiểm tra `HomeViewModel` tự reload dữ liệu khi `LanguageRepository.currentLanguage` thay đổi (`R6`).
5. **Update:** `app/src/test/java/com/av/movie/domain/usecase/FilterAndSortSearchMoviesUseCaseTest.kt` — kiểm tra hiển thị tên ngôn ngữ theo `Locale("vi")` và `Locale.ENGLISH` (`R2`, `R6`).
6. **Update:** `app/src/test/java/com/av/movie/presentation/screen/search/SearchFilterUiRuleTest.kt` & `TestTagsTest.kt` — cập nhật rule label chip và thêm assert cho Setting tags (`R2`, `R4`).

---

## 6. Execution Steps & Verification

1. **Bước 1 — Foundation Localization (Domain + Data + Core Locale + DI) (`R1`, `R5`)**
   - Viết trước unit tests `AppLanguageTest` & `LanguageRepositoryImpTest` (fail trước).
   - Tạo `AppLanguage`, `LanguageRepository`, `LanguageRepositoryImp`, `AppLocaleManager` (`ProvideAppLocale`, `LocalizedContextWrapper`), wire `RepositoryModule` và `MainActivity`.
   - *Check:* `./gradlew testDebugUnitTest --tests "*AppLanguageTest" --tests "*LanguageRepositoryImpTest"` pass.
2. **Bước 2 — TMDB API Localization (`R3`)**
   - Cập nhật trước `MovieRepositoryImpTest` (fail trước) xác minh truyền `language` theo `LanguageRepository` cho các API phim/video/genre và bỏ qua cast.
   - Cập nhật `MovieApi.kt` & `MovieRepositoryImp.kt`.
   - *Check:* `./gradlew testDebugUnitTest --tests "*MovieRepositoryImpTest"` pass.
3. **Bước 3 — String Resources EN & VI + Migrate toàn bộ UI Strings (`R2`)**
   - Xây dựng đầy đủ `res/values/strings.xml` (EN) và `res/values-vi/strings.xml` (VI) theo bảng ngữ nghĩa.
   - Migrate tất cả màn hình và components sang `stringResource(...)`, giữ nguyên `TestTags` keys; cập nhật `FilterAndSortSearchMoviesUseCase` + `SearchUiModels`.
   - *Check:* `./gradlew compileDebugKotlin` & `./gradlew testDebugUnitTest --tests "*FilterAndSortSearchMoviesUseCaseTest" --tests "*SearchFilterUiRuleTest" --tests "*TestTagsTest"` pass.
4. **Bước 4 — Setting Screen + Tab 4 Navigation + Home Reactive Reload (`R4`, `R6`)**
   - Viết trước `HomeViewModelTest` (fail trước) cho reload dữ liệu Home khi đổi ngôn ngữ.
   - Tạo `SettingViewModel`, `SettingScreen`, cập nhật `Routes`, `TestTags`, `MainScreen` (tab 4 -> `Setting`).
   - Cập nhật `HomeViewModel` để tự reload dữ liệu Home ngay khi đổi ngôn ngữ.
   - *Check:* `./gradlew testDebugUnitTest --tests "*HomeViewModelTest"` pass.
5. **Bước 5 — Final Verification (`R7`)**
   - Kiểm tra toàn bộ `domain/` không có import `android.*`/`androidx.*`.
   - Kiểm tra `git diff gradle/libs.versions.toml app/build.gradle` rỗng (không thêm dependency).
   - Chạy full `./gradlew testDebugUnitTest` và `./gradlew assembleDebug`.

---

## 7. Planned Commits (theo `.agents/skills/commit/SKILL.md`)

1. `[feat] add app language state and runtime locale switching`
2. `[feat] pass language query to localized TMDB movie APIs`
3. `[feat] localize all UI strings to English and Vietnamese`
4. `[feat] add setting screen with language spinner and reactive reload`

---

## Version Changes

- **v1 (2026-12-07):** Bản plan ban đầu cho tính năng đa ngôn ngữ EN/VI (mặc định VI), đã chốt 3 quyết định với user: (A1) thay tab 4 `Profile` thành `Setting`, (A2) truyền `language` trực tiếp cho `/movie/{id}/videos` không fallback, (A3) dịch toàn bộ hardcoded text trên tất cả màn hình.
- **v2 (2026-12-07):** Cập nhật theo review của user: (1) hợp nhất thành 1 file `SharedPreferences` dùng chung toàn app tên `"av_movie_prefs"` (dùng chung cho cả `LanguageRepositoryImp` và `SearchHistoryRepositoryImp`, cung cấp qua `RepositoryModule` để không tạo thêm file thừa); (2) thu gọn reactive reload khi đổi ngôn ngữ chỉ áp dụng cho `HomeViewModel`, bỏ sửa không cần thiết trên `CategoryDetailViewModel`, `MovieDetailViewModel`, `ExploreViewModel`.
