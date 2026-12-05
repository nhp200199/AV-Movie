# Plan: Tích hợp Supabase Movie Recap API (2-Bước) cho Nguồn Review Phim

## 1. Goal & Scope
Thay thế nguồn dữ liệu mock (`MockReviewRepositoryImp`) bằng API Supabase thực tế (host/path riêng biệt so với TMDB) để lấy danh sách video review/recap cho `MovieDetailScreen`:
1. Gọi **Bước 1** (`GET rest/v1/rpc/get_movie_recap?p_tmdb_id={id}`) đọc nhanh `< 100ms`.
2. Chỉ gọi **Bước 2** (`POST functions/v1/resolve-movie-recap`) khi Bước 1 trả về `"status": "unindexed"` hoặc đã quá hạn `next_retry_at`.
3. Xử lý kết quả rỗng khi API không lỗi bằng `ResultData.Success(emptyList())`, và fallback giữ danh sách từ Bước 1 nếu Bước 2 lỗi nhưng Bước 1 đã có video.
4. Giữ lại cả các video có `is_embeddable == false`; khi người dùng chọn video này, nút hành động trên `MovieDetailScreen` hiển thị **`"Open Youtube"`** và mở trực tiếp YouTube thay vì phát nhúng trong `VideoPlayerScreen`.

---

## 2. Requirements (`R1..R6`)

| ID | Requirement | Source |
|---|---|---|
| **R1** | **Cấu hình Supabase URL & Key an toàn:** Đọc `SUPABASE_URL` và `SUPABASE_ANON_KEY` từ `local.properties` (fallback `""` nếu chưa khai báo để không vỡ build sạch) vào `BuildConfig` (`com.av.avmovie.BuildConfig`). Không commit key lên git (`local.properties` đã được ignore trong `.gitignore`). | User request + User chốt #2 |
| **R2** | **Tách biệt Retrofit / OkHttpClient cho Supabase:** Không dùng chung `Retrofit` (`https://api.themoviedb.org/3/`) hay `HttpClientBuilder.default()` (đang chèn header `Authorization` của TMDB cho mọi request). Tạo `OkHttpClient` + `Retrofit` riêng (`@Named("supabase")`) gắn header `apikey` + `Authorization: Bearer <SUPABASE_ANON_KEY>`, dùng chung `NetworkMonitorInterceptor` + `HttpLoggingInterceptor`, và đặt `readTimeout`/`callTimeout = 30s` cho Edge Function Bước 2. | Codebase audit (`NetworkModule`, `HttpClientBuilder`) |
| **R3** | **API, DTO & Mapper cho Supabase:** Tạo `MovieRecapApi`, `MovieRecapDTO` (`MovieRecapResponseDTO`, `MovieRecapVideoDTO`, `ResolveMovieRecapRequestDTO`), và `MovieRecapDTO2ReviewSources` map đầy đủ field (`rank`, `youtube_video_id`, `youtube_url`, `title`, `channel_title`, `thumbnail_url`, `duration_seconds`, `is_embeddable`) sang `List<ReviewSource>` sắp xếp theo `rank`, **giữ nguyên cả video `is_embeddable == false`**. | User request + User chốt #1 |
| **R4** | **Luồng gọi 2 bước & Quy tắc Success/Error (`ReviewRepositoryImp`):** (a) Gọi Bước 1 `get_movie_recap`; (b) Gọi Bước 2 `resolve-movie-recap` chỉ khi `status == "unindexed"` hoặc đã quá hạn `next_retry_at`; (c) Nếu API thành công (2xx) nhưng `videos` rỗng -> trả `ResultData.Success(emptyList())` (không báo lỗi); (d) Nếu Bước 2 lỗi nhưng Bước 1 trước đó có `videos` không rỗng -> trả `ResultData.Success` từ Bước 1; (e) Chỉ trả `ResultData.ApiError` / `ResultData.OperationError` khi request lỗi thực sự và không có dữ liệu fallback từ Bước 1. Bind `ReviewRepositoryImp` -> `ReviewRepository` trong `RepositoryModule`. | User request + Quote clarification |
| **R5** | **UI `"Open Youtube"` cho `is_embeddable == false` & `thumbnail_url`:** Bổ sung `thumbnailUrl`, `durationSeconds`, `isEmbeddable` (có default tương thích ngược) trên `ReviewSource`. Ưu tiên `thumbnailUrl` từ API trong `resolveMovieHeroImageUrl` và `ReviewSourcePickerBottomSheet`. Khi `selectedReview.isEmbeddable == false`, nút `MovieAction` đổi nhãn thành `"Open Youtube"` và khi bấm sẽ mở thẳng YouTube qua Intent dùng chung helper với `VideoPlayerScreen`. | User chốt #1 + `R3` |
| **R6** | **Kiến trúc & Unit Tests (`AGENTS.md`):** `domain/` giữ thuần Kotlin (không import `android.*`/`androidx.*`), không trùng lặp helper mở YouTube Intent, viết unit tests (`app/src/test/`) fail trước cho `shouldResolveRecap`, `MovieRecapDTO2ReviewSources`, `ReviewRepositoryImp`, và `YouTubeUtilsTest` (kèm `thumbnailUrl` + `buildYouTubeWatchUrl`), pass `./gradlew testDebugUnitTest --no-daemon` và `./gradlew :app:assembleDebug --no-daemon`. | `AGENTS.md` + `planning/SKILL.md` |

---

## 3. Approach & Architecture

### 3.1. Cấu hình `BuildConfig` & `local.properties` (`R1`)
- Trong **`app/build.gradle`**:
  - Đọc `local.properties` (nếu tồn tại) để lấy `SUPABASE_URL` và `SUPABASE_ANON_KEY`, mặc định `""`.
  - Khai báo trong `defaultConfig`:
    ```groovy
    buildConfigField("String", "SUPABASE_URL", "\"${supabaseUrl}\"")
    buildConfigField("String", "SUPABASE_ANON_KEY", "\"${supabaseAnonKey}\"")
    ```
  - Ghi chú: `BuildConfig` sinh ra trong package `com.av.avmovie.BuildConfig` (khớp `namespace 'com.av.avmovie'`).
- Trong **`local.properties`** (máy local, không commit):
  - Thêm `SUPABASE_URL=https://<PROJECT_REF>.supabase.co` và `SUPABASE_ANON_KEY=<SUPABASE_ANON_KEY>` sau khi user cung cấp lúc triển khai.

### 3.2. Tách Network Client cho Supabase (`R2`)
- **`core/network/HttpClientBuilder.kt`**:
  - Tách helper dùng chung `private fun baseBuilder(context: Context): OkHttpClient.Builder` (gồm `HttpLoggingInterceptor` và `NetworkMonitorInterceptor`) để `default(context)` và `supabase(context, anonKey)` không lặp code.
  - Thêm `fun supabase(context: Context, anonKey: String): OkHttpClient.Builder`:
    - `connectTimeout(15, TimeUnit.SECONDS)`
    - `readTimeout(30, TimeUnit.SECONDS)`
    - `writeTimeout(30, TimeUnit.SECONDS)`
    - `callTimeout(35, TimeUnit.SECONDS)`
    - Interceptor gắn 2 header:
      - `apikey: $anonKey`
      - `Authorization: Bearer $anonKey`
- **`di/NetworkModule.kt`**:
  - Giữ nguyên `retrofit(...)`, `movieApi(...)`, `actorApi(...)` cho TMDB.
  - Bổ sung provider với `@Named("supabase")`:
    - `supabaseRetrofit(@ApplicationContext context: Context): Retrofit`: chuẩn hóa `BuildConfig.SUPABASE_URL` luôn kết thúc bằng `/` (nếu rỗng dùng placeholder `https://placeholder.supabase.co/` để Hilt không crash lúc khởi tạo; repository sẽ kiểm tra config trước khi gọi mạng). Dùng `GsonConverterFactory.create()` (không gắn `NetworkAdapterFactory` của TMDB vì Supabase API trả về `Response<MovieRecapResponseDTO>`, giúp đọc an toàn cả JSON error body của Supabase mà không lỗi parse `String`).
    - `movieRecapApi(@Named("supabase") retrofit: Retrofit): MovieRecapApi`.

### 3.3. Data Layer & Quy tắc 2 Bước (`R3`, `R4`)
- **`domain/model/ReviewSource.kt`** (thuần Kotlin):
  ```kotlin
  data class ReviewSource(
      val id: String,
      val title: String,
      val channelName: String,
      val youtubeUrl: String,
      val videoId: String,
      val thumbnailUrl: String = "",
      val durationSeconds: Int = 0,
      val isEmbeddable: Boolean = true
  )
  ```
- **`data/api/MovieRecapApi.kt`**:
  ```kotlin
  interface MovieRecapApi {
      @GET("rest/v1/rpc/get_movie_recap")
      suspend fun getMovieRecap(
          @Query("p_tmdb_id") tmdbId: Int
      ): Response<MovieRecapResponseDTO>

      @POST("functions/v1/resolve-movie-recap")
      suspend fun resolveMovieRecap(
          @Body request: ResolveMovieRecapRequestDTO
      ): Response<MovieRecapResponseDTO>
  }
  ```
- **`data/model/MovieRecapDTO.kt`**:
  - `ResolveMovieRecapRequestDTO(@SerializedName("tmdb_id") val tmdbId: Int)`
  - `MovieRecapResponseDTO`: `tmdbId`, `status`, `resolvedLanguage`, `nextRetryAt`, `videos: List<MovieRecapVideoDTO>`
  - `MovieRecapVideoDTO`: `rank`, `youtubeVideoId`, `youtubeUrl`, `title`, `channelTitle`, `thumbnailUrl`, `durationSeconds`, `language`, `viewCount`, `commentCount`, `isEmbeddable`
- **`data/mapper/MovieRecapDTO2ReviewSources.kt`**:
  - Implements `Mapper<MovieRecapResponseDTO, List<ReviewSource>>` và bind trong `MapperModule` (giống các mapper hiện có).
  - Sắp xếp `videos` theo `rank` tăng dần (`sortedBy { it.rank }`).
  - Resolve `videoId = it.youtubeVideoId.trim().ifEmpty { extractYouTubeVideoId(it.youtubeUrl).orEmpty() }` và `youtubeUrl = it.youtubeUrl.trim().ifEmpty { buildYouTubeWatchUrl(videoId) }`.
  - Bỏ qua item nếu cả `videoId` lẫn `youtubeUrl` đều rỗng.
  - Tạo `id = "review_${dto.tmdbId}_${it.rank}_$videoId"`, giữ nguyên `isEmbeddable = it.isEmbeddable`, `thumbnailUrl = it.thumbnailUrl.trim()`, `durationSeconds = it.durationSeconds`.
- **`data/repository/ReviewRepositoryImp.kt`** + **`di/RepositoryModule.kt`**:
  - Helper thuần Kotlin (internal/top-level) `shouldResolveRecap(status: String?, nextRetryAt: String?, nowEpochMillis: Long = System.currentTimeMillis()): Boolean`:
    - `if (status.equals("unindexed", ignoreCase = true)) return true`
    - `if (nextRetryAt.isNullOrBlank()) return false`
    - Parse `nextRetryAt` qua `runCatching { Instant.parse(nextRetryAt.trim()).toEpochMilli() }.getOrNull()` -> trả `retryAtMillis != null && nowEpochMillis >= retryAtMillis`.
  - Luồng `getReviewSources(movieId, movieTitle)`:
    1. Kiểm tra `supabaseUrl` & `supabaseAnonKey` non-blank (inject qua constructor với default lấy từ `BuildConfig` để unit test inject tự do). Nếu thiếu config -> trả `ResultData.OperationError(IllegalStateException(...))`.
    2. Thực hiện **Bước 1** (`executeApiCall { api.getMovieRecap(movieId) }`).
       - Nếu Bước 1 lỗi (`ApiError` / `OperationError`) -> trả về lỗi đó ngay.
    3. Map Bước 1 -> `step1Sources = mapper.map(step1Dto)`.
    4. Kiểm tra `shouldResolveRecap(step1Dto.status, step1Dto.nextRetryAt)`:
       - Nếu `false` -> trả `ResultData.Success(step1Sources)` (kể cả khi `step1Sources` rỗng!).
       - Nếu `true` -> thực hiện **Bước 2** (`executeApiCall { api.resolveMovieRecap(ResolveMovieRecapRequestDTO(movieId)) }`):
         - Nếu Bước 2 `Success` -> map `step2Sources = mapper.map(step2Dto)` -> trả `ResultData.Success(step2Sources)` (kể cả khi `step2Sources` rỗng!).
         - Nếu Bước 2 lỗi (`ApiError` / `OperationError`):
           - Nếu `step1Sources.isNotEmpty()` -> fallback trả `ResultData.Success(step1Sources)`.
           - Nếu `step1Sources.isEmpty()` -> trả lỗi từ Bước 2.
  - Đổi `@Binds` trong `RepositoryModule` từ `MockReviewRepositoryImp` sang `ReviewRepositoryImp`.

### 3.4. YouTube Helpers, `"Open Youtube"` & UI Integration (`R5`)
- **`core/utils/YouTubeUtils.kt`** (thuần Kotlin):
  - Thêm `buildYouTubeWatchUrl(videoId: String, youtubeUrl: String = ""): String` (ưu tiên `youtubeUrl` hợp lệ nếu non-blank, ngược lại `https://www.youtube.com/watch?v=$videoId`).
  - Cập nhật `resolveMovieHeroImageUrl(selectedReview, posterPath, backdropPath)`:
    - Nếu `selectedReview?.thumbnailUrl?.isNotBlank() == true` -> dùng trực tiếp `selectedReview.thumbnailUrl.trim()` (chỉ lấy ảnh khi `selectedReview` có `videoId` hoặc `youtubeUrl` hợp lệ, hoặc luôn ưu tiên `thumbnailUrl` khi non-blank).
    - Ngược lại giữ logic cũ: `getYouTubeThumbnailUrl(videoId)`, fallback poster/backdrop.
- **`core/utils/YouTubeIntentUtils.kt`** (dùng chung cho `MovieDetailScreen` và `VideoPlayerScreen`):
  - `openVideoOnYouTube(context: Context, videoId: String, youtubeUrl: String = "")` dùng `buildYouTubeWatchUrl` + `Intent(Intent.ACTION_VIEW, Uri.parse(url))` trong `runCatching`.
  - Refactor `VideoPlayerScreen.kt` gọi helper này thay cho hàm private cũ để không trùng lặp logic.
- **`presentation/components/MovieAction.kt`**:
  - Thêm tham số `playLabel: String = "Play"` (mặc định `"Play"` giữ nguyên tương thích ngược cho preview/caller khác), đồng thời thêm `@Preview` cho trường hợp `"Open Youtube"`.
- **`presentation/screen/movieDetail/MovieDetailScreen.kt`** & **`ReviewSourcePickerBottomSheet.kt`**:
  - `MovieDetailHeaderContent` tính `playLabel = if (selectedReview?.isEmbeddable == false) "Open Youtube" else "Play"` truyền vào `MovieAction`.
  - Trong `MovieDetailScreenVM`: khi `onPlayClick(reviewSource)`:
    - Nếu `reviewSource.isEmbeddable` -> điều hướng `VideoPlayerScreen` như cũ.
    - Nếu `!reviewSource.isEmbeddable` -> gọi `openVideoOnYouTube(context, videoId, reviewSource.youtubeUrl)`.
  - Trong `ReviewSourcePickerBottomSheet`: thumbnail item ưu tiên `source.thumbnailUrl.ifBlank { getYouTubeThumbnailUrl(videoId) }`.

---

## 4. Behavior vs Current Branch (`develop/phucnguyen/movie-recap-player`)

| Hạng mục | Thay đổi | Liên kết Req |
|---|---|---|
| `BuildConfig` fields `SUPABASE_URL` & `SUPABASE_ANON_KEY` đọc từ `local.properties` | **Added** | `R1` |
| `HttpClientBuilder.supabase(...)` & `@Named("supabase")` Retrofit/API trong `NetworkModule` | **Added** | `R2` |
| `MovieRecapApi`, `MovieRecapDTO`, `MovieRecapDTO2ReviewSources`, `ReviewRepositoryImp` + helper `shouldResolveRecap` | **Added** | `R3`, `R4` |
| `YouTubeIntentUtils` dùng chung mở app/trình duyệt YouTube | **Added** | `R5` |
| `ReviewSource` thêm optional fields (`thumbnailUrl`, `durationSeconds`, `isEmbeddable`) | **Changed** | `R3`, `R5` |
| `RepositoryModule` chuyển binding `ReviewRepository` từ `MockReviewRepositoryImp` sang `ReviewRepositoryImp` | **Changed** | `R4` |
| `MovieAction`, `MovieDetailScreen`, `ReviewSourcePickerBottomSheet`, `YouTubeUtils`, `VideoPlayerScreen` hỗ trợ `thumbnailUrl` và `"Open Youtube"` khi `isEmbeddable == false` | **Changed** | `R5` |
| `MovieDetailViewModel`, `ReviewSourcesUiState`, `ReviewSourceSection`, luồng TMDB `MovieApi`/`ActorApi`, `VideoPlayerScreen` landscape playback, tab `Trailers` | **Must stay** | `R2`, `R5`, `R6` |

---

## 5. Files to Create, Modify, and Test

### Files to Modify
- `app/build.gradle` — Đọc `SUPABASE_URL` & `SUPABASE_ANON_KEY` từ `local.properties` vào `buildConfigField`.
- `local.properties` — Thêm `SUPABASE_URL` & `SUPABASE_ANON_KEY` (local only, gitignored).
- `app/src/main/java/com/av/movie/core/network/HttpClientBuilder.kt` — Tách `baseBuilder` + thêm `supabase(context, anonKey)` với header `apikey`/`Authorization` và timeout 30s.
- `app/src/main/java/com/av/movie/core/utils/YouTubeUtils.kt` — Thêm `buildYouTubeWatchUrl` và ưu tiên `selectedReview.thumbnailUrl` trong `resolveMovieHeroImageUrl`.
- `app/src/main/java/com/av/movie/di/NetworkModule.kt` — Provide `@Named("supabase")` `Retrofit` và `MovieRecapApi`.
- `app/src/main/java/com/av/movie/di/MapperModule.kt` — Bind `MovieRecapDTO2ReviewSources`.
- `app/src/main/java/com/av/movie/di/RepositoryModule.kt` — Bind `ReviewRepositoryImp` -> `ReviewRepository`.
- `app/src/main/java/com/av/movie/domain/model/ReviewSource.kt` — Thêm `thumbnailUrl`, `durationSeconds`, `isEmbeddable` với giá trị mặc định.
- `app/src/main/java/com/av/movie/presentation/components/MovieAction.kt` — Thêm `playLabel: String = "Play"` + preview `"Open Youtube"`.
- `app/src/main/java/com/av/movie/presentation/screen/movieDetail/MovieDetailScreen.kt` — Hiển thị `"Open Youtube"` và mở Intent ngoài khi `isEmbeddable == false`.
- `app/src/main/java/com/av/movie/presentation/screen/movieDetail/ReviewSourcePickerBottomSheet.kt` — Ưu tiên `source.thumbnailUrl`.
- `app/src/main/java/com/av/movie/presentation/screen/videoPlayer/VideoPlayerScreen.kt` — Tái sử dụng `openVideoOnYouTube` từ `YouTubeIntentUtils`.

### Files to Create
- `app/src/main/java/com/av/movie/core/utils/YouTubeIntentUtils.kt` — Helper mở YouTube bên ngoài dùng chung.
- `app/src/main/java/com/av/movie/data/api/MovieRecapApi.kt` — Retrofit interface cho 2 endpoint Supabase.
- `app/src/main/java/com/av/movie/data/model/MovieRecapDTO.kt` — Request/Response DTO cho Supabase recap API.
- `app/src/main/java/com/av/movie/data/mapper/MovieRecapDTO2ReviewSources.kt` — Mapper từ `MovieRecapResponseDTO` sang `List<ReviewSource>`.
- `app/src/main/java/com/av/movie/data/repository/ReviewRepositoryImp.kt` — Implementation gọi 2 bước + `shouldResolveRecap` + quy tắc kết quả rỗng/fallback.

### Unit Tests to Create / Update (`app/src/test/`)
- `app/src/test/java/com/av/movie/data/mapper/MovieRecapDTO2ReviewSourcesTest.kt` — Kiểm tra `R3` (sort `rank`, giữ cả `is_embeddable == false`, fallback `videoId`/`youtubeUrl`, skip item rỗng).
- `app/src/test/java/com/av/movie/data/repository/ReviewRepositoryImpTest.kt` — Kiểm tra `R4` (`"ready"` không gọi Bước 2; `"ready"` với `videos: []` trả `Success(emptyList())`; `"unindexed"` gọi Bước 2; `next_retry_at` quá hạn vs chưa quá hạn; Bước 2 thành công với `videos: []` trả `Success(emptyList())`; Bước 2 lỗi khi Bước 1 có video -> trả Bước 1; lỗi khi không có fallback -> `ApiError`/`OperationError`; thiếu config -> `OperationError`).
- `app/src/test/java/com/av/movie/core/utils/YouTubeUtilsTest.kt` — Cập nhật kiểm tra `buildYouTubeWatchUrl` và `resolveMovieHeroImageUrl` ưu tiên `thumbnailUrl` (`R5`, `R6`).

---

## 6. Implementation Steps & Checks (Test-First per Requirement)

1. **Bước 1 — Cấu hình `BuildConfig` & Network Supabase (`R1`, `R2`)**
   - Cập nhật `local.properties` với key user cung cấp, `app/build.gradle`, `HttpClientBuilder.kt`, và `NetworkModule.kt`.
   - **Check:** `./gradlew :app:compileDebugKotlin --no-daemon` pass.

2. **Bước 2 — Domain Model Update, API, DTO & Mapper (`R3`, `R5`)**
   - Viết trước `MovieRecapDTO2ReviewSourcesTest.kt` và cập nhật `YouTubeUtilsTest.kt` (fail trước khi có implementation).
   - Cập nhật `ReviewSource.kt`, `YouTubeUtils.kt`, tạo `MovieRecapApi.kt`, `MovieRecapDTO.kt`, `MovieRecapDTO2ReviewSources.kt`, và bind trong `MapperModule.kt`.
   - **Check:** `./gradlew testDebugUnitTest --tests "com.av.movie.data.mapper.MovieRecapDTO2ReviewSourcesTest" --tests "com.av.movie.core.utils.YouTubeUtilsTest" --no-daemon` pass.

3. **Bước 3 — `ReviewRepositoryImp` 2-Bước & Binding (`R4`)**
   - Viết trước `ReviewRepositoryImpTest.kt` (fail trước) bao phủ mọi nhánh `status`, `next_retry_at`, danh sách rỗng `Success`, fallback Bước 1, và lỗi HTTP/mạng.
   - Tạo `ReviewRepositoryImp.kt` và cập nhật `RepositoryModule.kt`.
   - **Check:** `./gradlew testDebugUnitTest --tests "com.av.movie.data.repository.ReviewRepositoryImpTest" --no-daemon` pass.

4. **Bước 4 — UI `"Open Youtube"` & Shared Intent Helper (`R5`)**
   - Tạo `YouTubeIntentUtils.kt`, cập nhật `VideoPlayerScreen.kt`, `MovieAction.kt`, `ReviewSourcePickerBottomSheet.kt`, và `MovieDetailScreen.kt`.
   - **Check:** `./gradlew :app:compileDebugKotlin --no-daemon` pass.

5. **Bước 5 — Final Verification (`R6`)**
   - Chạy `./gradlew testDebugUnitTest --no-daemon` và `./gradlew :app:assembleDebug --no-daemon`.
   - Kiểm tra `domain/` không có import `android.*`/`androidx.*`, không lộ key Supabase trong file tracked bởi git.

---

## 7. Planned Commits (theo `.agents/skills/commit/SKILL.md`)

1. `[build] expose Supabase config via BuildConfig from local.properties`
   - `app/build.gradle`
2. `[feat] add Supabase movie recap API, repository, and unit tests`
   - `HttpClientBuilder.kt`, `NetworkModule.kt`, `MapperModule.kt`, `RepositoryModule.kt`, `ReviewSource.kt`, `MovieRecapApi.kt`, `MovieRecapDTO.kt`, `MovieRecapDTO2ReviewSources.kt`, `ReviewRepositoryImp.kt`, `MovieRecapDTO2ReviewSourcesTest.kt`, `ReviewRepositoryImpTest.kt`
3. `[feat] support Open Youtube for non-embeddable review videos`
   - `YouTubeUtils.kt`, `YouTubeIntentUtils.kt`, `VideoPlayerScreen.kt`, `MovieAction.kt`, `ReviewSourcePickerBottomSheet.kt`, `MovieDetailScreen.kt`, `YouTubeUtilsTest.kt`

---

## Version Changes
- **v1 (2026-12-02):** Initial proposal tích hợp API Supabase 2 bước (`get_movie_recap` -> `resolve-movie-recap`) qua client Retrofit/OkHttp tách biệt với TMDB; quy tắc trả `ResultData.Success(emptyList())` khi API thành công trả danh sách rỗng và fallback Bước 1 khi Bước 2 lỗi; giữ lại video `is_embeddable == false` với nút `"Open Youtube"`.
