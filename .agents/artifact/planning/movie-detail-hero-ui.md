# Plan: Thay đổi logic UI Hero trong Movie Detail

## 1. Requirements (`R1..R4`)

| ID | Requirement | Source |
|---|---|---|
| **R1** | Khi chưa có hoặc chưa load xong thumbnail YouTube review: nếu poster đang ở trạng thái placeholder (chưa load xong / lỗi / trống) thì **không hiện scrim**; nếu poster đã load xong thì hiển thị poster **kèm scrim**. | User request |
| **R2** | Khi chuyển từ poster sang thumbnail YouTube review (lúc `selectedReview` load xong hoặc đổi review source), không bị nháy về placeholder trong lúc thumbnail YouTube đang tải. | User request + UX |
| **R3** | Khi thumbnail YouTube review load xong: fit theo chiều dài hoặc chiều rộng (`ContentScale.Fit`) tùy tỷ lệ thumbnail so với khung Hero để hiển thị trọn vẹn thumbnail, xử lý dải đen letterbox/pillarbox nếu ảnh là `hqdefault.jpg` 4:3. | User request |
| **R4** | Phía dưới thumbnail YouTube có một lớp blur phủ toàn bộ vùng dư của khung Hero, màu blur tính toán từ chính thumbnail đó, **không hiện scrim/fade mờ** khi đang hiển thị thumbnail YouTube, chạy đồng nhất từ `minSdk 28` đến `targetSdk 37` mà không thêm thư viện ngoài. | User request + `AGENTS.md` |

---

## 2. Phân tích các Case ảnh hưởng (Edge Cases)

1. **So sánh tỷ lệ khung Hero vs tỷ lệ Thumbnail (không chỉ là "ngang hay dọc"):**
   - Khung Hero có kích thước `fillMaxWidth().height(340.dp)` (~`412dp x 340dp`, tỷ lệ `~1.21` trên điện thoại portrait, nhưng rộng hơn trên tablet/xoay ngang).
   - Nếu chỉ check `imgWidth >= imgHeight` rồi ép fit width: một thumbnail tỷ lệ `4:3` (`1.33`) hoặc `1:1` trên màn hình rộng (tỷ lệ khung `> 1.33`) sẽ bị **tràn/cắt dọc**.
   - Dùng `ContentScale.Fit` tự động giải quyết toán học: `imgRatio > boxRatio` -> fit width (dư trên/dưới); `imgRatio < boxRatio` -> fit height (dư trái/phải); thumbnail luôn hiển thị đủ 100% không bị cắt.
2. **Viền đen letterbox/pillarbox có sẵn trong file `hqdefault.jpg` của YouTube:**
   - `getYouTubeThumbnailUrl` hiện trả về `hqdefault.jpg` (`480x360`, tỷ lệ `4:3`). Video `16:9` được YouTube nhúng sẵn 2 thanh đen dày trên/dưới (45px mỗi đầu), còn Shorts `9:16` có 2 thanh đen trái/phải.
   - Nếu không trim bỏ dải đen mép ảnh trước khi fit & tính màu: thumbnail sẽ bị kẹp giữa 2 dải đen và lớp blur, đồng thời màu tính ra bị tối sầm do pixel đen chiếm ~25% ảnh.
3. **`Modifier.blur()` chỉ chạy từ Android 12 (API 31+), còn app có `minSdk = 28`:**
   - Trên Android 9–11 (API 28–30), `Modifier.blur()` bị bỏ qua (vùng nền vẫn sắc nét).
   - Giải pháp: downsample bitmap thumbnail xuống kích thước nhỏ (~48px cạnh dài) + chạy Box/Stack Blur thuần Kotlin trên bitmap nhỏ (< 2ms, 0 dependency ngoài), phủ `ContentScale.Crop` dưới nền + lớp gradient màu trích xuất từ chính bitmap (trên/giữa/dưới), không thêm fade/scrim mờ che phủ.
4. **`allowRgb565(true)` & `Hardware Bitmap` của Coil 3:**
   - `ImageLoading.kt` và `MovieImageLoaderFactory.kt` bật `allowRgb565(true)` và mặc định `allowHardware(true)`. Đọc pixel trực tiếp từ `Hardware Bitmap` sẽ crash `IllegalStateException`.
   - Request cho Hero YouTube thumbnail cần `allowHardware(false)` (hoặc copy sang `ARGB_8888` software bitmap an toàn) trước khi trim/tính màu/tạo blur.
5. **Chuyển tiếp 2 pha Poster -> YouTube Thumbnail không bị nháy placeholder:**
   - Dùng 1 `AsyncImage` đổi URL sẽ reset state về `Loading` (hiện `placeholder_movie_poster`) trong lúc chờ tải thumbnail YouTube.
   - Tách riêng nguồn Poster và nguồn YouTube Thumbnail: giữ Poster (với scrim nếu đã `Success`) cho tới khi YouTube Thumbnail chuyển sang `Success`.
6. **Chuyển Review Source / Quay lại từ VideoPlayer:**
   - Gắn `remember` & `animateColorAsState` theo URL/bitmap đang active để tránh giữ nhầm màu blur của video trước hoặc nhấp nháy khi đổi nguồn review.

---

## 3. Proposed Approach & Files

### Architecture & Helper
- **`presentation/screen/movieDetail/MovieDetailHero.kt`** (hoặc tách helper thuần trong `presentation/screen/movieDetail/`):
  - Pure Kotlin/Android image analysis helper (testable trên JVM/Robolectric với pixel array thuần):
    - `detectLetterboxInsets(...)`: phát hiện dải đen đồng màu ở 4 cạnh (`top`, `bottom`, `left`, `right`) để crop bỏ trước khi tính tỷ lệ & render.
    - `extractDominantEdgeColors(...)`: lấy màu đại diện vùng trên / trung tâm / dưới từ lưới pixel đã downsample (bỏ qua pixel quá tối/bão hòa thấp nếu có vùng màu rõ hơn).
    - `createBlurredBackgroundBitmap(...)`: downsample + blur thuần Kotlin chạy trên `Dispatchers.Default` tương thích API 28–37.
    - `resolveHeroDisplayMode(...)`: state machine quyết định giữa `Placeholder` (không scrim), `Poster` (có scrim), và `YouTubeThumbnail` (fit + blur nền, không scrim).
- **`presentation/components/ImageLoading.kt`**:
  - Thêm `buildHeroImageRequest(context, url)` / `rememberHeroImageRequest(url)` dùng `allowHardware(false)` (vẫn giữ cache key giống `buildThumbnailImageRequest`).
- **`presentation/screen/movieDetail/MovieDetailScreen.kt`**:
  - Thay khối `Box` + `AsyncImage` trong `MovieDetailHeaderContent` bằng `MovieDetailHero`:
    - Lớp Poster (`rememberAsyncImagePainter` với `fallbackPosterUrl`): hiện placeholder không scrim khi chưa `Success`; hiện poster `ContentScale.Crop` + `topScrim`/`bottomScrim` khi `Success`.
    - Lớp YouTube (`rememberAsyncImagePainter` với `youtubeUrl`, khi `selectedReview != null`): tải nền trong khi Poster vẫn hiển thị; khi `Success` và xử lý xong bitmap (`trimmedBitmap`, `blurredBitmap`, `edgeColors`) thì hiển thị nền blur + gradient màu từ thumbnail + thumbnail với `ContentScale.Fit`, không vẽ fade/scrim mờ (giữ `TestTags.MOVIE_DETAIL_POSTER`).

### Files to Create / Modify
- **Create:**
  - `app/src/main/java/com/av/movie/presentation/screen/movieDetail/MovieDetailHero.kt`
  - `app/src/test/java/com/av/movie/presentation/screen/movieDetail/MovieDetailHeroHelpersTest.kt`
- **Modify:**
  - `app/src/main/java/com/av/movie/presentation/components/ImageLoading.kt`
  - `app/src/main/java/com/av/movie/presentation/screen/movieDetail/MovieDetailScreen.kt`
- **Must Stay Untouched:**
  - `gradle/libs.versions.toml`, `app/build.gradle` (không thêm thư viện ngoài).
  - `YouTubeUtils.resolveMovieHeroImageUrl` và `YouTubeUtilsTest` (hoặc giữ tương thích 100%).

---

## 4. Steps & Checks

1. **Step 1 — Viết unit test fail-first (`MovieDetailHeroHelpersTest`):**
   - Test state machine `resolveHeroDisplayMode` cho 4 case: placeholder (no scrim), poster loaded (scrim), YouTube loading while poster loaded (giữ poster + scrim), YouTube loaded (fit + blur).
   - Test `detectLetterboxInsets` (4:3 `hqdefault` có viền đen trên/dưới, Shorts có viền đen trái/phải, ảnh thường không viền đen).
   - Test `extractDominantEdgeColors` & thuật toán blur trên mảng pixel thuần.
2. **Step 2 — Triển khai `buildHeroImageRequest` trong `ImageLoading.kt` và `MovieDetailHero.kt`:**
   - **Check:** `./gradlew testDebugUnitTest --no-daemon` pass toàn bộ test mới & cũ.
3. **Step 3 — Tích hợp `MovieDetailHero` vào `MovieDetailScreen.kt`:**
   - **Check:** `./gradlew testDebugUnitTest lintDebug assembleDebug --no-daemon` pass hoàn toàn, kiểm tra `@Preview` và rule `AGENTS.md` (không trailing newline, `file://` links, `git add` file mới).

---

## Version Changes

- **v1 (2026-12-17):** Đề xuất ban đầu — tách 2 nguồn ảnh Poster/YouTube để tránh nháy placeholder, dùng `ContentScale.Fit` + tự crop letterbox cho `hqdefault.jpg`, tính màu & blur bitmap thuần Kotlin chạy đồng nhất từ `minSdk 28` đến `targetSdk 37` không thêm thư viện ngoài.
- **v2 (2026-12-17):** Bỏ lớp fade/scrim mờ khi đang hiển thị thumbnail YouTube + nền blur theo yêu cầu của user (scrim chỉ giữ cho trạng thái Poster đã load xong).