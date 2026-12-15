# Plan: Báo Lỗi Link Review Hỏng, Hạ Thứ Hạng & Gắn Cờ Hết Link Theo Ngôn Ngữ

## 1. Goal & Scope
Ngăn vòng lặp khó chịu khi người dùng mở một phim trên `MovieDetailScreen`, bấm xem review trong `VideoPlayerScreen`, gặp lỗi phát do chính link YouTube đó hỏng, rồi lần sau quay lại `MovieDetail` vẫn thấy link hỏng nằm trên cùng và tiếp tục bấm nhầm:
1. **Báo cáo link lỗi lên Supabase:** Khi phát video **review** (`trackProgress == true`) trong `VideoPlayerScreen` gặp lỗi cố hữu theo link (`VIDEO_NOT_PLAYABLE_IN_EMBEDDED_PLAYER`, `VIDEO_NOT_FOUND`, `INVALID_PARAMETER_IN_REQUEST`), client gọi fire-and-forget Supabase RPC `report_movie_recap_failure` (kèm `tmdb_id`, `youtube_video_id`, `language`, `error_code`) để server gắn cờ `is_playback_failed = true` ngay ở lần report đầu tiên. Bỏ qua lỗi mạng/tạm thời (`UNKNOWN`, `HTML_5_PLAYER`) và bỏ qua trailer TMDB.
2. **Hạ thứ hạng video bị gắn cờ xuống dưới cùng:** Khi nhận danh sách review từ server (hoặc sau khi vừa báo lỗi trong phiên hiện tại), mọi video có `isPlaybackFailed == true` luôn bị đẩy xuống **dưới cùng** trong nhóm ngôn ngữ của nó, bất kể BE `rank` hay `is_embeddable` là gì (thứ tự 3 tầng: `isEmbeddable && !isPlaybackFailed` → `!isEmbeddable && !isPlaybackFailed` → `isPlaybackFailed`, bảo toàn BE `rank` trong từng tầng).
3. **Đồng bộ tức thì trong phiên & Hành vi khi chọn link lỗi:** Lưu trạng thái link lỗi trong bộ nhớ của `ReviewRepositoryImp` để khi back về `MovieDetailScreen` (không cần refetch API), link lỗi lập tức bị hạ xuống cuối và loại khỏi `fallbackSources` của player. Nếu người dùng vẫn chủ động chọn link lỗi đó và bấm Xem, app vẫn cho phép mở player thử lại (nếu `isEmbeddable == true`) hoặc mở popup YouTube (nếu `isEmbeddable == false`).
4. **Cờ "phim không còn review xem được cho ngôn ngữ X":** Trong Supabase RPC `report_movie_recap_failure`, server tự kiểm tra nếu không còn video nào xem được trong app (`is_embeddable = true AND is_playback_failed = false`) cho `(tmdb_id, language)` thì bật cờ `is_unavailable = true` theo `(tmdb_id, language)` trên DB và trả về `language_unavailable = true`. Khi nhận `language_unavailable == true`, client log thêm sự kiện Firebase Analytics `review_language_unavailable`. UI `MovieDetailScreen` vẫn giữ nguyên danh sách link để người dùng có thể tự thử lại nếu muốn.

---

## 2. Requirements (`R1..R7`)

| ID | Requirement | Source |
|---|---|---|
| **R1** | **Phạm vi lỗi được report:** Chỉ report các lỗi YouTube player đặc thù theo link: `VIDEO_NOT_PLAYABLE_IN_EMBEDDED_PLAYER`, `VIDEO_NOT_FOUND`, `INVALID_PARAMETER_IN_REQUEST`, và **chỉ áp dụng cho nguồn review** (`trackProgress == true`, `movieId > 0`, `videoId.isNotBlank()`). Không report cho lỗi tạm thời/mạng (`UNKNOWN`, `HTML_5_PLAYER`, v.v.) và không report cho TMDB trailers (`trackProgress == false`). Deduplicate trong phiên theo `(movieId, videoId)` để tránh spam khi player phát callback lỗi lặp lại. | User chốt Q1 |
| **R2** | **Contract Supabase RPC & Response Flag:** Thiết kế contract Android (`MovieRecapApi`, `MovieRecapDTO`) + đề xuất SQL/RPC Supabase: (a) `MovieRecapVideoDTO` đọc thêm field boolean `is_playback_failed` (default `false` để tương thích ngược khi BE chưa deploy); (b) thêm endpoint `POST rest/v1/rpc/report_movie_recap_failure` gửi `p_tmdb_id`, `p_youtube_video_id`, `p_language`, `p_error_code` và nhận về `ReportMovieRecapFailureResponseDTO` gồm `is_playback_failed`, `language`, `language_unavailable`. Trên BE, cờ `is_playback_failed` bật ngay ở lần report đầu tiên (ngưỡng có thể đổi về sau hoàn toàn phía BE mà không cần cập nhật app). | User chốt Q2 |
| **R3** | **Cờ "không có review nào xem được cho ngôn ngữ X" (BE + Analytics):** Điều kiện tính là không còn video nào xem được trong app cho `(tmdb_id, language)` (mọi video của ngôn ngữ đó đều có `is_playback_failed = true` hoặc `is_embeddable = false`). Supabase RPC tự tổng hợp điều kiện này và upsert trạng thái `is_unavailable = true` cho `(tmdb_id, language)` trên DB, trả về `language_unavailable: true`. Khi client nhận `language_unavailable == true`, `VideoPlayerViewModel` log Firebase Analytics event `review_language_unavailable` (dedup theo `(movieId, language)` trong phiên). | User chốt Q3 + Q5 |
| **R4** | **Quy tắc sắp xếp 3 tầng (hạ video lỗi xuống dưới cùng):** Bổ sung `isPlaybackFailed: Boolean = false` vào domain model `ReviewSource`. Cả `MovieRecapDTO2ReviewSources` và `List<ReviewSource>.prioritizePlayable()` sắp xếp ổn định theo 3 tầng: (0) `!isPlaybackFailed && isEmbeddable` → (1) `!isPlaybackFailed && !isEmbeddable` → (2) `isPlaybackFailed` (luôn ở dưới cùng bất kể `rank` BE), giữ nguyên thứ tự tương đối theo BE `rank` trong mỗi tầng. Quy tắc này áp dụng độc lập trong từng nhóm ngôn ngữ (`APP_LANGUAGE` và `OTHER_LANGUAGE`). | User request + Q4 |
| **R5** | **Hành vi khi bấm Xem, Fallback Queue & UI `MovieDetail`:** (a) Loại các video có `isPlaybackFailed == true` khỏi `fallbackSources` truyền sang `VideoPlayer` để nút "Thử link khác" không vòng lại link hỏng; (b) nếu người dùng chủ động chọn một link đã bị gắn cờ lỗi và bấm Xem, vẫn mở `VideoPlayer` thử lại nếu `isEmbeddable == true` (hoặc mở popup YouTube nếu `isEmbeddable == false`); (c) UI `MovieDetailScreen` vẫn hiển thị đầy đủ danh sách link ngay cả khi tất cả link của ngôn ngữ hiện tại đều đã bị gắn cờ lỗi (không ẩn danh sách, không ép đổi sang empty/other-language state); (d) `preferredVideoId` từ `WatchProgress` không tự động auto-select một link đã `isPlaybackFailed == true` khi còn link khác khỏe mạnh. | User chốt Q4 + Q5 |
| **R6** | **Đồng bộ tức thì trong phiên & Truyền `language` sang `VideoPlayer`:** `ReviewRepository` lưu in-memory tập `videoId` đã báo lỗi theo `movieId` và phát `Flow<Set<String>>` (`observeSessionFailedVideoIds(movieId)`). Khi `VideoPlayer` báo lỗi, repository lập tức cập nhật tập local này trước khi gọi RPC (trên `applicationScope` để không bị hủy khi user back sớm) và merge vào kết quả `getReviewSources`. `MovieDetailViewModel` lắng nghe flow này để lập tức hạ link lỗi xuống cuối và chuyển selection sang link khỏe mạnh đầu tiên nếu selection hiện tại vừa bị lỗi. Truyền thêm `language: String = ""` qua `Routes.VideoPlayer` và `VideoFallbackSource` để report chính xác ngôn ngữ kể cả sau khi chuyển link bằng `onTryAnotherLink()`. | Codebase audit (`MovieDetailViewModel`, `AVMovieNavGraph`, `VideoPlayerViewModel`) |
| **R7** | **Kiến trúc & Unit Tests (`AGENTS.md`):** `domain/` giữ thuần Kotlin (không import `android.*`/`androidx.*`), không thêm thư viện mới vào `libs.versions.toml`/`build.gradle`, mọi lời gọi async/network trả về `ResultData`, viết unit tests fail-first trong `app/src/test/` cho toàn bộ logic mới và đảm bảo `./gradlew testDebugUnitTest --no-daemon` + `./gradlew :app:assembleDebug --no-daemon` pass. | `AGENTS.md` + `planning/SKILL.md` |

---

## 3. Approach & Architecture

### 3.1. Đề xuất Schema & RPC phía Supabase Backend (`R2`, `R3`)
*(Tài liệu đặc tả để triển khai đồng bộ trên Supabase Dashboard / SQL migration — phía Android tương thích ngược kể cả trước khi BE deploy.)*

1. **Cập nhật bảng video recap (VD: `movie_recap_videos`):**
   ```sql
   ALTER TABLE movie_recap_videos
     ADD COLUMN IF NOT EXISTS is_playback_failed boolean NOT NULL DEFAULT false,
     ADD COLUMN IF NOT EXISTS playback_fail_count integer NOT NULL DEFAULT 0,
     ADD COLUMN IF NOT EXISTS last_playback_error text,
     ADD COLUMN IF NOT EXISTS last_playback_failed_at timestamptz;
   ```
2. **Tạo bảng cờ trạng thái theo ngôn ngữ (`movie_recap_language_status`):**
   ```sql
   CREATE TABLE IF NOT EXISTS movie_recap_language_status (
     tmdb_id integer NOT NULL,
     language text NOT NULL,
     is_unavailable boolean NOT NULL DEFAULT false,
     marked_unavailable_at timestamptz,
     updated_at timestamptz NOT NULL DEFAULT now(),
     PRIMARY KEY (tmdb_id, language)
   );
   ```
3. **Cập nhật RPC `get_movie_recap(p_tmdb_id integer)`:**
   - Trả thêm `"is_playback_failed": v.is_playback_failed` trong từng phần tử JSON của mảng `videos`.
4. **Tạo RPC `report_movie_recap_failure`:**
   ```sql
   CREATE OR REPLACE FUNCTION report_movie_recap_failure(
     p_tmdb_id integer,
     p_youtube_video_id text,
     p_language text DEFAULT NULL,
     p_error_code text DEFAULT NULL
   )
   RETURNS jsonb
   LANGUAGE plpgsql
   SECURITY DEFINER
   AS $$
   DECLARE
     v_language text;
     v_fail_count integer;
     v_is_failed boolean;
     v_has_watchable boolean;
     v_language_unavailable boolean := false;
   BEGIN
     UPDATE movie_recap_videos
     SET
       playback_fail_count = playback_fail_count + 1,
       is_playback_failed = true,
       last_playback_error = COALESCE(NULLIF(trim(p_error_code), ''), last_playback_error),
       last_playback_failed_at = now()
     WHERE tmdb_id = p_tmdb_id
       AND youtube_video_id = p_youtube_video_id
     RETURNING
       COALESCE(NULLIF(lower(trim(language)), ''), NULLIF(lower(trim(p_language)), '')),
       playback_fail_count,
       is_playback_failed
     INTO v_language, v_fail_count, v_is_failed;

     IF NOT FOUND THEN
       RETURN jsonb_build_object(
         'tmdb_id', p_tmdb_id,
         'youtube_video_id', p_youtube_video_id,
         'language', COALESCE(NULLIF(lower(trim(p_language)), ''), ''),
         'is_playback_failed', false,
         'fail_count', 0,
         'language_unavailable', false
       );
     END IF;

     IF v_language IS NOT NULL AND v_language <> '' THEN
       SELECT EXISTS (
         SELECT 1
         FROM movie_recap_videos
         WHERE tmdb_id = p_tmdb_id
           AND lower(trim(language)) = v_language
           AND is_embeddable = true
           AND is_playback_failed = false
       )
       INTO v_has_watchable;

       v_language_unavailable := NOT v_has_watchable;

       INSERT INTO movie_recap_language_status (
         tmdb_id, language, is_unavailable, marked_unavailable_at, updated_at
       )
       VALUES (
         p_tmdb_id,
         v_language,
         v_language_unavailable,
         CASE WHEN v_language_unavailable THEN now() ELSE NULL END,
         now()
       )
       ON CONFLICT (tmdb_id, language) DO UPDATE
       SET
         is_unavailable = EXCLUDED.is_unavailable,
         marked_unavailable_at = CASE
           WHEN EXCLUDED.is_unavailable THEN COALESCE(movie_recap_language_status.marked_unavailable_at, now())
           ELSE NULL
         END,
         updated_at = now();
     END IF;

     RETURN jsonb_build_object(
       'tmdb_id', p_tmdb_id,
       'youtube_video_id', p_youtube_video_id,
       'language', COALESCE(v_language, ''),
       'is_playback_failed', v_is_failed,
       'fail_count', v_fail_count,
       'language_unavailable', v_language_unavailable
     );
   END;
   $$;
   ```
   - Ghi chú cho luồng `resolve-movie-recap` sau này trên BE: khi BE re-resolve lại phim và tìm được link mới cho `(tmdb_id, language)`, BE chỉ cần reset `is_unavailable = false` trên `movie_recap_language_status`.
   - Quyền thực thi: `GRANT EXECUTE ON FUNCTION report_movie_recap_failure(integer, text, text, text) TO anon, authenticated;`

---

### 3.2. Domain Layer — Pure Kotlin (`R1`, `R3`, `R4`, `R6`, `R7`)
1. **`domain/model/ReviewSource.kt`:**
   - Thêm `val isPlaybackFailed: Boolean = false` vào `ReviewSource` (giữ giá trị mặc định để không phá vỡ các caller/test hiện có).
   - Thêm helper thuần Kotlin:
     ```kotlin
     fun playbackPriorityTier(isEmbeddable: Boolean, isPlaybackFailed: Boolean): Int = when {
         isPlaybackFailed -> 2
         isEmbeddable -> 0
         else -> 1
     }

     fun ReviewSource.playbackPriorityTier(): Int =
         playbackPriorityTier(isEmbeddable = isEmbeddable, isPlaybackFailed = isPlaybackFailed)

     fun List<ReviewSource>.prioritizePlayable(): List<ReviewSource> =
         sortedBy { it.playbackPriorityTier() }
     ```
   - Thêm helper phân loại lỗi YouTube cần report (`R1`):
     ```kotlin
     private val REPORTABLE_REVIEW_PLAYBACK_ERRORS = setOf(
         "VIDEO_NOT_PLAYABLE_IN_EMBEDDED_PLAYER",
         "VIDEO_NOT_FOUND",
         "INVALID_PARAMETER_IN_REQUEST"
     )

     fun isReportableReviewPlaybackError(errorCode: String): Boolean =
         errorCode.trim().uppercase() in REPORTABLE_REVIEW_PLAYBACK_ERRORS
     ```
2. **`domain/model/ReviewPlaybackFailureReport.kt`** (hoặc đặt cùng `ReviewSource.kt` — đề xuất đặt ngay trong `ReviewSource.kt` để tránh tạo file quá nhỏ không cần thiết):
   ```kotlin
   data class ReviewPlaybackFailureReport(
       val movieId: Int,
       val videoId: String,
       val language: String,
       val isPlaybackFailed: Boolean,
       val languageUnavailable: Boolean
   )
   ```
3. **`domain/repository/ReviewRepository.kt`:**
   - Giữ nguyên `getReviewSources(movieId, movieTitle)`.
   - Thêm 2 method (có default implementation an toàn để không làm vỡ các fake/mock test cũ chưa cần test report):
     ```kotlin
     fun observeSessionFailedVideoIds(movieId: Int): Flow<Set<String>> = flowOf(emptySet())

     suspend fun reportReviewPlaybackFailure(
         movieId: Int,
         videoId: String,
         language: String,
         errorCode: String
     ): ResultData<ReviewPlaybackFailureReport, String> = ResultData.Success(
         ReviewPlaybackFailureReport(
             movieId = movieId,
             videoId = videoId,
             language = language,
             isPlaybackFailed = true,
             languageUnavailable = false
         )
     )
     ```
   - Lưu ý: `ReviewRepository` hiện đã import `com.av.movie.data.model.ResultData` và `kotlinx.coroutines.flow.*` thuần Kotlin (không import `android.*`/`androidx.*`).
4. **`domain/analytics/AnalyticsEvent.kt`:**
   - Thêm event `ReviewLanguageUnavailable`:
     ```kotlin
     data class ReviewLanguageUnavailable(
         val movieId: Int,
         val language: String,
         val lastVideoId: String,
         val errorCode: String
     ) : AnalyticsEvent {
         override val name: String = "review_language_unavailable"
         override val params: Map<String, Any> = mapOf(
             "movie_id" to movieId.toLong(),
             "language" to language,
             "last_video_id" to lastVideoId,
             "error_code" to errorCode
         )
     }
     ```

---

### 3.3. Data Layer — API, DTO, Mapper & Repository (`R2`, `R4`, `R6`)
1. **`data/model/MovieRecapDTO.kt`:**
   - Trong `MovieRecapVideoDTO`, bổ sung:
     ```kotlin
     @SerializedName("is_playback_failed") val isPlaybackFailed: Boolean = false
     ```
   - Thêm request/response DTO cho RPC báo lỗi:
     ```kotlin
     data class ReportMovieRecapFailureRequestDTO(
         @SerializedName("p_tmdb_id") val tmdbId: Int,
         @SerializedName("p_youtube_video_id") val youtubeVideoId: String,
         @SerializedName("p_language") val language: String?,
         @SerializedName("p_error_code") val errorCode: String
     )

     data class ReportMovieRecapFailureResponseDTO(
         @SerializedName("tmdb_id") val tmdbId: Int = 0,
         @SerializedName("youtube_video_id") val youtubeVideoId: String = "",
         @SerializedName("language") val language: String = "",
         @SerializedName("is_playback_failed") val isPlaybackFailed: Boolean = false,
         @SerializedName("fail_count") val failCount: Int = 0,
         @SerializedName("language_unavailable") val languageUnavailable: Boolean = false
     )
     ```
2. **`data/api/MovieRecapApi.kt`:**
   - Thêm endpoint:
     ```kotlin
     @POST("rest/v1/rpc/report_movie_recap_failure")
     suspend fun reportMovieRecapFailure(
         @Body request: ReportMovieRecapFailureRequestDTO
     ): Response<ReportMovieRecapFailureResponseDTO>
     ```
3. **`data/mapper/MovieRecapDTO2ReviewSources.kt`:**
   - Cập nhật comparator sang 3 tầng dùng `playbackPriorityTier(it.isEmbeddable, it.isPlaybackFailed)` rồi `.thenBy { it.rank }`.
   - Map `isPlaybackFailed = item.isPlaybackFailed` sang `ReviewSource`.
4. **`data/repository/ReviewRepositoryImp.kt`:**
   - Thêm `private val sessionFailedVideoIdsByMovie = MutableStateFlow<Map<Int, Set<String>>>(emptyMap())`.
   - `observeSessionFailedVideoIds(movieId: Int)`: trả về `sessionFailedVideoIdsByMovie.map { it[movieId].orEmpty() }.distinctUntilChanged()`.
   - Trong `getReviewSources(movieId, movieTitle)`: sau khi map DTO sang `List<ReviewSource>`, merge với `sessionFailedVideoIdsByMovie.value[movieId].orEmpty()` (nếu `source.videoId` nằm trong tập local thì set `isPlaybackFailed = true`) rồi gọi `.prioritizePlayable()`.
   - Trong `reportReviewPlaybackFailure(movieId, videoId, language, errorCode)`:
     1. Validate `movieId > 0`, `videoId.isNotBlank()`.
     2. Cập nhật tức thì `sessionFailedVideoIdsByMovie.update { ... }` thêm `videoId` vào tập của `movieId` (kể cả khi mạng lỗi hoặc chưa config Supabase, phiên hiện tại vẫn nhớ để demote ngay trên `MovieDetail`).
     3. Kiểm tra `supabaseConfig.url`/`anonKey` non-blank; nếu thiếu trả `ResultData.OperationError`.
     4. Gọi `movieRecapApi.reportMovieRecapFailure(ReportMovieRecapFailureRequestDTO(tmdbId = movieId, youtubeVideoId = videoId.trim(), language = normalizeLanguageCode(language).ifBlank { null }, errorCode = errorCode.trim()))`.
     5. Dùng chung helper generic `executeSupabaseCall<T>` (refactor từ `executeRecapCall`) xử lý `CancellationException`, `IOException`, HTTP error body, empty body an toàn; map `ReportMovieRecapFailureResponseDTO` → `ReviewPlaybackFailureReport`.

---

### 3.4. Presentation & Navigation Layer (`R1`, `R3`, `R5`, `R6`)
1. **`presentation/navigation/Routes.kt` & `AVMovieNavGraph.kt`:**
   - Thêm `val language: String = ""` (default `""`) vào `VideoFallbackSource` và `VideoPlayer`.
   - Trong `AVMovieNavGraph.kt`: truyền `language` từ `MovieDetailScreenVM` → `VideoPlayer` route → `VideoPlayerScreenVM`. (Luồng `Continue Watching` giữ mặc định `language = ""`, RPC Supabase sẽ tự fallback lấy `language` theo `(p_tmdb_id, p_youtube_video_id)`.)
2. **`presentation/screen/videoPlayer/VideoPlayerScreen.kt` & `VideoPlayerViewModel.kt`:**
   - Inject thêm `private val reviewRepository: ReviewRepository` vào `VideoPlayerViewModel` (giữ default `NoOpReviewRepository` trong `internal constructor` để không vỡ toàn bộ unit test hiện có của `VideoPlayerViewModelTest`).
   - Thêm tham số `language: String = ""` vào `VideoPlayerScreenVM` và `VideoPlayerViewModel.initSession(...)`; theo dõi `currentLanguage: String` và cập nhật `currentLanguage = nextSource.language` trong `onTryAnotherLink()`.
   - Duy trì 2 tập dedup trong phiên player:
     - `reportedFailedVideoIds: MutableSet<String>` (reset trong `initSession`, lưu `videoId` đã gửi report cho phim hiện tại).
     - `reportedUnavailableLanguages: MutableSet<String>` (reset trong `initSession`, tránh bắn lặp event `ReviewLanguageUnavailable` cho cùng một ngôn ngữ).
   - Trong `onPlayerError(errorCode: String)`:
     - Giữ nguyên `tracker?.onPauseOrStop()` và `analyticsTracker.track(AnalyticsEvent.VideoPlayError(...))`.
     - Nếu `currentTrackProgress && currentMovieId > 0 && currentVideoId.isNotBlank() && isReportableReviewPlaybackError(errorCode)` và `reportedFailedVideoIds.add(currentVideoId)`:
       - Capture snapshot `(movieId, videoId, language, errorCode)` rồi `applicationScope.launch`:
         - Gọi `reviewRepository.reportReviewPlaybackFailure(movieId, videoId, language, errorCode)`.
         - Nếu `result is ResultData.Success && result.data.languageUnavailable`:
           - `val resolvedLang = normalizeLanguageCode(result.data.language.ifBlank { language })`
           - Nếu `resolvedLang.isNotBlank() && reportedUnavailableLanguages.add(resolvedLang)` → gọi `analyticsTracker.track(AnalyticsEvent.ReviewLanguageUnavailable(movieId, resolvedLang, videoId, errorCode))`.
3. **`presentation/screen/movieDetail/MovieDetailViewModel.kt`:**
   - Quan sát `selectedMovieId.flatMapLatest { movieId -> if (movieId == null || movieId <= 0) flowOf(emptySet()) else reviewRepository.observeSessionFailedVideoIds(movieId) }`.
   - Khi nhận `failedVideoIds` (không rỗng) và `hasLoadedReviewsForCurrentMovie == true`:
     - Cập nhật `rawReviewSources` gắn `isPlaybackFailed = true` cho các source có `videoId` thuộc `failedVideoIds`.
     - Gọi `recomputeReviewSources(preserveSelection = true)` với điều kiện đặc biệt: nếu `previousSelectedId` thuộc source **vừa chuyển sang `isPlaybackFailed == true`**, không giữ selection cũ trên link lỗi đó nữa mà chuyển sang `orderedSources.firstOrNull()?.id` (tức link khỏe mạnh đầu tiên nếu còn).
   - Trong `resolveReviewSourcesOnSuccess(...)`:
     - Không đổi logic hiển thị danh sách khi tất cả link ngôn ngữ app đều `isPlaybackFailed == true` (`matchingSources` vẫn không rỗng → UI giữ nguyên danh sách để user bấm thử lại được, đúng `R5`).
     - Trong nhánh chọn theo `preferredVideoId`: thêm điều kiện `!source.isPlaybackFailed` (cùng với `source.isEmbeddable`) để không auto-select link lỗi cũ từ `WatchProgress`.
     - Trong nhánh `preserveExistingSelection`: truyền cờ `preserveFailedSelection: Boolean = true` (mặc định `true` khi đổi setting ngôn ngữ hoặc user tự chọn; đặt `false` khi trigger từ sự kiện link vừa mới fail trong `VideoPlayer`) để khi back từ player về sau khi link đang chọn bị lỗi, selection tự chuyển sang link khỏe mạnh kế tiếp.
4. **`presentation/screen/movieDetail/MovieDetailScreen.kt`:**
   - Khi build `fallbackSources` trong `onPlayClick` (dòng ~253):
     - Đổi `.filter { it.isEmbeddable }` thành `.filter { it.isEmbeddable && !it.isPlaybackFailed }`.
     - Truyền `language = source.language` vào `VideoFallbackSource(...)`.
     - Truyền `reviewSource.language` vào `onNavigateToVideoPlayer(...)`.
   - Giữ nguyên `if (reviewSource.isEmbeddable)` ở `onPlayClick` để nếu user tự chọn link lỗi (nhưng vẫn `isEmbeddable`) thì vẫn mở `VideoPlayer` thử lại được (`R5`).

---

## 4. Behavior vs Current Branch (`fix/sync-switched-review-to-detail`)

| Hạng mục | Thay đổi | Liên kết Req |
|---|---|---|
| Helper `playbackPriorityTier`, `isReportableReviewPlaybackError`, model `ReviewPlaybackFailureReport` trong `ReviewSource.kt` | **Added** | `R1`, `R4`, `R7` |
| Endpoint `POST rest/v1/rpc/report_movie_recap_failure` + `ReportMovieRecapFailureRequestDTO` / `ResponseDTO` | **Added** | `R2` |
| Event `AnalyticsEvent.ReviewLanguageUnavailable` (`review_language_unavailable`) | **Added** | `R3` |
| Trạng thái in-memory `observeSessionFailedVideoIds` + `reportReviewPlaybackFailure` trong `ReviewRepository` / `ReviewRepositoryImp` | **Added** | `R2`, `R6` |
| Đề xuất SQL migration & RPC `report_movie_recap_failure` trên Supabase (bảng `movie_recap_language_status` + cột `is_playback_failed`) | **Added** *(BE spec)* | `R2`, `R3` |
| `ReviewSource` & `MovieRecapVideoDTO` thêm `isPlaybackFailed` / `is_playback_failed` (default `false`) | **Changed** | `R2`, `R4` |
| `MovieRecapDTO2ReviewSources` & `List<ReviewSource>.prioritizePlayable()` nâng từ sort 2 tầng lên sort 3 tầng (đẩy `isPlaybackFailed` xuống cuối) | **Changed** | `R4` |
| `Routes.VideoPlayer`, `VideoFallbackSource`, `AVMovieNavGraph`, `VideoPlayerScreen`, `VideoPlayerViewModel` mang thêm `language` và tự report khi gặp lỗi đặc thù link + log `ReviewLanguageUnavailable` | **Changed** | `R1`, `R3`, `R6` |
| `MovieDetailViewModel` tự động đồng bộ `observeSessionFailedVideoIds`, loại `isPlaybackFailed` khỏi auto-select `preferredVideoId` | **Changed** | `R5`, `R6` |
| `MovieDetailScreen` lọc bỏ `isPlaybackFailed` khỏi `fallbackSources` nhưng vẫn cho phép mở player khi user chủ động chọn link lỗi (`isEmbeddable == true`) | **Changed** | `R5` |
| Luồng `switchedReviewVideoId` khi chuyển link thành công trong player, luồng `ExternalYouTubeConfirmDialog` cho `!isEmbeddable`, phân nhóm 2 section ngôn ngữ & popup gợi ý All Languages, luồng TMDB trailers | **Must stay** | `R1`, `R5`, `R6` |

---

## 5. Files to Create, Modify, and Test

### Files to Modify
- `app/src/main/java/com/av/movie/domain/model/ReviewSource.kt` — Thêm `isPlaybackFailed`, `ReviewPlaybackFailureReport`, `playbackPriorityTier`, cập nhật `prioritizePlayable()`, thêm `isReportableReviewPlaybackError`.
- `app/src/main/java/com/av/movie/domain/repository/ReviewRepository.kt` — Thêm `observeSessionFailedVideoIds(movieId)` và `reportReviewPlaybackFailure(...)`.
- `app/src/main/java/com/av/movie/domain/analytics/AnalyticsEvent.kt` — Thêm `ReviewLanguageUnavailable`.
- `app/src/main/java/com/av/movie/data/model/MovieRecapDTO.kt` — Thêm `isPlaybackFailed` vào `MovieRecapVideoDTO` và thêm `ReportMovieRecapFailureRequestDTO` / `ReportMovieRecapFailureResponseDTO`.
- `app/src/main/java/com/av/movie/data/api/MovieRecapApi.kt` — Thêm `@POST("rest/v1/rpc/report_movie_recap_failure")`.
- `app/src/main/java/com/av/movie/data/mapper/MovieRecapDTO2ReviewSources.kt` — Sắp xếp 3 tầng (`playbackPriorityTier` → `rank`) và map `isPlaybackFailed`.
- `app/src/main/java/com/av/movie/data/repository/ReviewRepositoryImp.kt` — Cài đặt `sessionFailedVideoIdsByMovie`, merge vào `getReviewSources`, cài đặt `reportReviewPlaybackFailure`.
- `app/src/main/java/com/av/movie/presentation/navigation/Routes.kt` — Thêm `language: String = ""` vào `VideoFallbackSource` và `VideoPlayer`.
- `app/src/main/java/com/av/movie/presentation/navigation/AVMovieNavGraph.kt` — Truyền `language` giữa `MovieDetailScreenVM` và `VideoPlayerScreenVM`.
- `app/src/main/java/com/av/movie/presentation/screen/videoPlayer/VideoPlayerScreen.kt` — Nhận và chuyển tiếp `language` vào `viewModel.initSession(...)`.
- `app/src/main/java/com/av/movie/presentation/screen/videoPlayer/VideoPlayerViewModel.kt` — Inject `ReviewRepository`, theo dõi `currentLanguage`, report lỗi link review trên `applicationScope`, dedup & log `AnalyticsEvent.ReviewLanguageUnavailable`.
- `app/src/main/java/com/av/movie/presentation/screen/movieDetail/MovieDetailViewModel.kt` — Quan sát `observeSessionFailedVideoIds`, tự động hạ thứ hạng + cập nhật selection khi link đang chọn bị fail, bỏ qua link lỗi khi auto-pick `preferredVideoId`.
- `app/src/main/java/com/av/movie/presentation/screen/movieDetail/MovieDetailScreen.kt` — Truyền `language` vào `VideoFallbackSource` & `onNavigateToVideoPlayer`, lọc `!it.isPlaybackFailed` khi tạo `fallbackSources`.

### Files to Create
- Không cần tạo file production mới (mở rộng gọn trên đúng các abstraction đã có theo `AGENTS.md`).

### Unit Tests to Update (`app/src/test/`)
- `app/src/test/java/com/av/movie/data/mapper/MovieRecapDTO2ReviewSourcesTest.kt` — Test sort 3 tầng (`isPlaybackFailed == true` luôn xuống cuối kể cả khi `rank = 1` và `is_embeddable = true`, vượt sau cả `!is_embeddable && !is_playback_failed`), bảo toàn `rank` trong từng tầng, default `is_playback_failed = false`.
- `app/src/test/java/com/av/movie/data/repository/ReviewRepositoryImpTest.kt` — Test `reportReviewPlaybackFailure` gửi đúng payload + cập nhật `observeSessionFailedVideoIds` ngay lập tức + parse `language_unavailable`, test `getReviewSources` merge local session failed IDs và hạ xuống cuối, test xử lý HTTP/network error mà không crash và vẫn giữ local flag.
- `app/src/test/java/com/av/movie/presentation/screen/videoPlayer/VideoPlayerViewModelTest.kt` — Test:
  - Report chạy cho 3 mã lỗi link (`VIDEO_NOT_PLAYABLE_IN_EMBEDDED_PLAYER`, `VIDEO_NOT_FOUND`, `INVALID_PARAMETER_IN_REQUEST`) khi `trackProgress == true`.
  - KHÔNG report cho `UNKNOWN` / `HTML_5_PLAYER`.
  - KHÔNG report cho trailer (`trackProgress == false`).
  - Dedup lỗi lặp lại trên cùng `videoId`; report riêng khi đã `onTryAnotherLink()` sang video khác kèm đúng `language` của fallback source.
  - Khi RPC trả `languageUnavailable == true`, log `AnalyticsEvent.ReviewLanguageUnavailable` (và không log trùng cho cùng ngôn ngữ).
- `app/src/test/java/com/av/movie/presentation/screen/movieDetail/ReviewSourcesUiStateTest.kt` & `MovieDetailViewModelTest.kt` — Test:
  - Sort 3 tầng trong từng language section (`APP_LANGUAGE` và `OTHER_LANGUAGE`).
  - `preferredVideoId` bỏ qua source có `isPlaybackFailed == true`.
  - Khi `observeSessionFailedVideoIds` phát thêm video đang chọn, `MovieDetailViewModel` lập tức đẩy video đó xuống cuối và chuyển selection sang link khỏe mạnh đầu tiên.
  - Khi tất cả link ngôn ngữ app đều `isPlaybackFailed == true`, danh sách vẫn hiển thị đầy đủ trên `ReviewSourcesUiState` (không ẩn sang empty/other-language CTA).

---

## 6. Implementation Steps & Checks (Test-First per Requirement)

1. **Bước 1 — Domain Models, Sort 3 Tầng, Error Classifier & Analytics Event (`R1`, `R3`, `R4`)**
   - Cập nhật test trong `MovieRecapDTO2ReviewSourcesTest.kt` và `ReviewSourcesUiStateTest.kt` (fail trước) cho sort 3 tầng + `isPlaybackFailed`.
   - Cập nhật `ReviewSource.kt`, `ReviewRepository.kt`, `AnalyticsEvent.kt`.
   - **Check:** `./gradlew testDebugUnitTest --tests "com.av.movie.presentation.screen.movieDetail.ReviewSourcesUiStateTest" --no-daemon` pass.

2. **Bước 2 — Data Layer: Supabase DTO, API, Mapper & `ReviewRepositoryImp` (`R2`, `R4`, `R6`)**
   - Viết test fail-first trong `MovieRecapDTO2ReviewSourcesTest.kt` và `ReviewRepositoryImpTest.kt`.
   - Cập nhật `MovieRecapDTO.kt`, `MovieRecapApi.kt`, `MovieRecapDTO2ReviewSources.kt`, `ReviewRepositoryImp.kt`.
   - **Check:** `./gradlew testDebugUnitTest --tests "com.av.movie.data.mapper.MovieRecapDTO2ReviewSourcesTest" --tests "com.av.movie.data.repository.ReviewRepositoryImpTest" --no-daemon` pass.

3. **Bước 3 — `VideoPlayerViewModel` & Navigation Language Propagation (`R1`, `R3`, `R6`)**
   - Viết test fail-first trong `VideoPlayerViewModelTest.kt` cho toàn bộ nhánh filter mã lỗi, review-only, dedup, fallback language, và `ReviewLanguageUnavailable`.
   - Cập nhật `Routes.kt`, `AVMovieNavGraph.kt`, `VideoPlayerScreen.kt`, `VideoPlayerViewModel.kt`.
   - **Check:** `./gradlew testDebugUnitTest --tests "com.av.movie.presentation.screen.videoPlayer.VideoPlayerViewModelTest" --no-daemon` pass.

4. **Bước 4 — `MovieDetailViewModel` Instant Sync & `MovieDetailScreen` Fallback Filter (`R5`, `R6`)**
   - Viết test fail-first trong `MovieDetailViewModelTest.kt` cho live demotion khi nhận `observeSessionFailedVideoIds` và selection fallback.
   - Cập nhật `MovieDetailViewModel.kt` và `MovieDetailScreen.kt`.
   - **Check:** `./gradlew testDebugUnitTest --tests "com.av.movie.presentation.screen.movieDetail.MovieDetailViewModelTest" --no-daemon` pass.

5. **Bước 5 — Full Regression & Architecture Audit (`R7`)**
   - Chạy `./gradlew testDebugUnitTest --no-daemon` và `./gradlew :app:assembleDebug --no-daemon`.
   - Kiểm tra `domain/` không có import `android.*`/`androidx.*`, mọi file tạo/sửa không có trailing newline ở EOF.

---

## 7. Planned Commits

1. `feat(review): add broken review failure reporting and 3-tier demotion` — Domain models, Supabase RPC contract/DTO/mapper/repository, `VideoPlayer` reporting + analytics, `MovieDetail` live sync & fallback filtering, kèm full unit tests.

*(Lưu ý nhánh git: tạo nhánh mới từ `main` hoặc nhánh đích trước khi bắt đầu code theo quy ước repo.)*

---

## Version Changes

- **v1** (2026-12-14): Khởi tạo plan chi tiết sau phiên phỏng vấn `/grill-me` (Q1–Q5) chốt phạm vi lỗi báo cáo, contract Supabase RPC + cờ `is_playback_failed`, cơ chế BE tự tổng hợp cờ `language_unavailable` kết hợp Firebase Analytics, quy tắc hạ bậc 3 tầng, hành vi cho phép user tự thử lại link lỗi, và đồng bộ tức thì trong phiên về `MovieDetail`.