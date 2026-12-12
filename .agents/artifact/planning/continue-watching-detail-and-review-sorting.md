# Plan: Back về Movie Detail từ Xem Tiếp & Sắp xếp Review Source ưu tiên phát in-app + Popup mở YouTube

## 1. Goal & Approach

Thực hiện 2 cải tiến trải nghiệm phát video review trong **AV-Movie**:

1. **Điều hướng Back từ `Xem tiếp` (`ArchiveScreen`) → `VideoPlayer` → `MovieDetail`:**
   - Khi người dùng bấm một video trong section **Xem tiếp** ở tab **Đã lưu (`ArchiveScreen`)**, thay vì chỉ push `[Main → VideoPlayer]` khiến bấm Back quay thẳng về tab Đã lưu, ta tạo back stack **`[Main → MovieDetail(movie) → VideoPlayer(...)]`** ngay tại [AVMovieNavGraph.kt](file:///Users/lap16827/PhucNguyen/AV-Movie/app/src/main/java/com/av/movie/presentation/navigation/AVMovieNavGraph.kt).
   - Khi bấm nút Back trên `VideoPlayer` **hoặc** dùng cử chỉ Back hệ thống Android, `VideoPlayer` pop ra và quay về đúng trang **Movie Detail** của bộ phim vừa xem (tự động tải đầy đủ chi tiết phim từ TMDB, danh sách nguồn review, và cập nhật thanh tiến độ `watchProgress` mới nhất từ Room). Khi bấm Back thêm lần nữa từ `MovieDetail` sẽ quay về tab **Đã lưu**.
   - Bổ sung hàm thuần Kotlin `WatchProgress.toMovie(language: AppLanguage = AppLanguage.DEFAULT)` trong [WatchProgress.kt](file:///Users/lap16827/PhucNguyen/AV-Movie/app/src/main/java/com/av/movie/domain/model/WatchProgress.kt) (đồng bộ với `SavedMovie.toMovie()`) để chuyển đổi dữ liệu sang `MovieNavPayload`.

2. **Sắp xếp nguồn Review ưu tiên link phát được trong app & Popup xác nhận xem qua YouTube:**
   - **Sắp xếp ổn định (`prioritizePlayable`):**
     - Đưa toàn bộ các `ReviewSource` có `isEmbeddable == true` lên đầu danh sách (giữ nguyên thứ tự `rank` từ BE giữa các link phát được).
     - Đặt các `ReviewSource` có `isEmbeddable == false` phía sau (giữ nguyên thứ tự `rank` từ BE).
     - Khi **không có link nào phát được** (tất cả `isEmbeddable == false`), danh sách giữ **100% đúng thứ tự ranking từ BE**.
     - Áp dụng đồng bộ tại 2 điểm:
       - `MovieRecapDTO2ReviewSources.map(...)`: `sortedWith(compareByDescending<MovieRecapVideoDTO> { it.isEmbeddable }.thenBy { it.rank })`.
       - Pure Kotlin helper `List<ReviewSource>.prioritizePlayable()` trong `domain/model/ReviewSource.kt`, gọi thêm trong `resolveReviewSourcesOnSuccess(...)` để đảm bảo nhất quán cho mọi nguồn repository.
     - Kết quả: nguồn mặc định được chọn (`sources.firstOrNull()`) luôn là link phát được có rank cao nhất từ BE (hoặc rank cao nhất từ BE nếu không có link nào phát được).
   - **Popup xác nhận mở YouTube khi nhấn vào nguồn không phát được (`!isEmbeddable`):**
     - Khi người dùng nhấn nút **Xem ngay** trên `MovieDetailScreen` với nguồn review đang chọn có `isEmbeddable == false`: **không mở `VideoPlayerScreen`** và **không nhảy thẳng ra ngoài app không báo trước**, mà hiển thị **popup (`AlertDialog`)** theo `AVMovieTheme` (Light/Dark):
       - Tiêu đề: *"Mở trên YouTube"* / *"Watch on YouTube"*
       - Nội dung: *"Video này không hỗ trợ phát trực tiếp trong ứng dụng. Bạn có muốn mở và xem trên YouTube không?"* / *"This video cannot be played directly in the app. Would you like to open and watch it on YouTube?"*
       - Nút phụ: *"Hủy"* / *"Cancel"* (đóng popup)
       - Nút chính: *"Mở YouTube"* / *"Open YouTube"* (đóng popup và gọi `openVideoOnYouTube(...)`)

### Giả định & Mặc định đề xuất
- **A1 (Nhãn nút Play & tương tác trong `ReviewSourcePickerBottomSheet`):**
  - **Đề xuất:** Khi bấm chọn một nguồn trong `ReviewSourcePickerBottomSheet` (kể cả link `!isEmbeddable`), sheet chỉ cập nhật nguồn đang chọn và đóng lại (đồng nhất hành vi với nguồn phát được, không tự chạy ngay). Khi bấm nút Play trên `MovieDetailScreen`: nếu `isEmbeddable == true` → mở `VideoPlayer`, nếu `isEmbeddable == false` → mở popup hỏi xem qua YouTube. Nút Play vẫn giữ chữ *"Xem ngay"* / *"Play"* (thay vì *"Mở trên YouTube"*) để thống nhất trải nghiệm và làm popup giải thích tự nhiên hơn.
- **A2 (Giữ nguyên nguồn đang xem khi quay về `MovieDetail` từ `Xem tiếp`):**
  - **Đề xuất:** Nếu `watchProgress` đã lưu có `videoId` trùng với một nguồn trong danh sách review (và chưa có lựa chọn thủ công trước đó), ưu tiên chọn sẵn nguồn đó; ngược lại chọn nguồn đầu tiên sau khi sắp xếp (ưu tiên link phát được rank cao nhất).

---

## 2. Requirements (`R1..R6`)

| ID | Requirement | Source |
|---|---|---|
| **R1** | Bấm video ở section **Xem tiếp** (tab Đã lưu) → mở `VideoPlayer` → bấm Back (nút Back trên player hoặc Back hệ thống) quay về màn hình **`MovieDetail`** của chính bộ phim vừa xem; bấm Back tiếp mới về tab Đã lưu. | User request #1 |
| **R2** | Danh sách link review được sắp xếp ưu tiên **link phát được trong app (`isEmbeddable == true`) lên đầu**, giữ nguyên thứ tự `rank` từ BE trong từng nhóm. | User request #2 |
| **R3** | Khi **không có link nào phát được** (tất cả `isEmbeddable == false`), giữ nguyên **100% thứ tự ranking từ BE**. | User request #2 |
| **R4** | Khi nhấn phát một link không phát được trong app (`isEmbeddable == false`), **không mở `VideoPlayer`**, mà hiển thị **popup** cho phép người dùng chọn **Mở trên YouTube** (hoặc **Hủy**). | User request #2 |
| **R5** | Hỗ trợ đầy đủ song ngữ **English** (`values/strings.xml`) và **Tiếng Việt** (`values-vi/strings.xml`) + Light/Dark theme cho popup xác nhận mở YouTube. | Existing localization & theme standards |
| **R6** | Tuân thủ `AGENTS.md` (`domain` thuần Kotlin, MVVM/UDF, không sửa `gradle/libs.versions.toml` / `app/build.gradle`), thêm `TestTags` cho popup và có unit tests fail-first trong `app/src/test/`. | `AGENTS.md` + `planning/SKILL.md` |

---

## 3. Existing Code & Blast Radius

### Files to Modify
- **Domain (Pure Kotlin):**
  - `app/src/main/java/com/av/movie/domain/model/WatchProgress.kt` — Thêm `fun toMovie(language: AppLanguage = AppLanguage.DEFAULT): Movie`.
  - `app/src/main/java/com/av/movie/domain/model/ReviewSource.kt` — Thêm `fun List<ReviewSource>.prioritizePlayable(): List<ReviewSource>`.
- **Data:**
  - `app/src/main/java/com/av/movie/data/mapper/MovieRecapDTO2ReviewSources.kt` — Sắp xếp `compareByDescending<MovieRecapVideoDTO> { it.isEmbeddable }.thenBy { it.rank }`.
- **Presentation & Navigation:**
  - `app/src/main/java/com/av/movie/presentation/navigation/AVMovieNavGraph.kt` — Trong `onNavigateToContinueWatching`, push `MovieDetail(progress.toMovie().toNavPayload())` (khi `progress.movieId > 0`) ngay trước `VideoPlayer(...)`.
  - `app/src/main/java/com/av/movie/presentation/screen/movieDetail/MovieDetailViewModel.kt` — Gọi `sources.prioritizePlayable()` trong `resolveReviewSourcesOnSuccess(...)`.
  - `app/src/main/java/com/av/movie/presentation/screen/movieDetail/MovieDetailScreen.kt` — Khi `onPlayClick` nhận nguồn có `!isEmbeddable`, mở `ExternalYouTubeConfirmDialog` (hiển thị popup xác nhận với nút Hủy / Mở YouTube) thay vì mở thẳng `openVideoOnYouTube` hay `VideoPlayer`; cập nhật nhãn nút Play giữ *"Xem ngay"* / *"Play"* theo A1.
  - `app/src/main/java/com/av/movie/presentation/testing/TestTags.kt` — Thêm `MOVIE_DETAIL_YOUTUBE_POPUP`, `MOVIE_DETAIL_YOUTUBE_POPUP_CONFIRM`, `MOVIE_DETAIL_YOUTUBE_POPUP_DISMISS`.
- **Resources:**
  - `app/src/main/res/values/strings.xml` & `app/src/main/res/values-vi/strings.xml` — Thêm chuỗi song ngữ cho popup mở YouTube.
- **Unit Tests to Update (`app/src/test/`):**
  - `app/src/test/java/com/av/movie/domain/model/WatchProgressTest.kt` — Test `WatchProgress.toMovie(...)` (EN/VI, fallback title, giữ đúng `movieId` & `backdropPath`).
  - `app/src/test/java/com/av/movie/data/mapper/MovieRecapDTO2ReviewSourcesTest.kt` — Test mixed embeddable/non-embeddable (embeddable lên đầu giữ rank BE, non-embeddable xuống sau giữ rank BE) và trường hợp toàn bộ non-embeddable (giữ nguyên rank BE).
  - `app/src/test/java/com/av/movie/presentation/screen/movieDetail/ReviewSourcesUiStateTest.kt` — Test `prioritizePlayable()` và `resolveReviewSourcesOnSuccess(...)` tự chọn nguồn phát được đầu tiên (hoặc rank 1 BE khi không có nguồn phát được).
  - `app/src/test/java/com/av/movie/presentation/testing/TestTagsTest.kt` — Assert các `TestTags` mới của popup YouTube.

### What Must Stay Untouched
- `gradle/libs.versions.toml` và `app/build.gradle` — Không thêm dependency mới.
- `VideoPlayerScreen.kt` / `VideoPlayerViewModel.kt` — Giữ nguyên cơ chế phát video & lưu tiến độ xem (vì back stack `[Main → MovieDetail → VideoPlayer]` tự xử lý Back mà không cần sửa player).
- `ArchiveScreen.kt` / `ArchiveViewModel.kt` — Giữ nguyên giao diện và sự kiện `onNavigateToContinueWatching(progress)`.

---

## 4. Behavior vs Current Branch

- **Added:**
  - `WatchProgress.toMovie(...)` để dựng `MovieDetail` từ item `Xem tiếp` `[R1]`.
  - `List<ReviewSource>.prioritizePlayable()` ưu tiên link phát được trong app lên đầu và giữ nguyên ranking BE `[R2, R3]`.
  - Popup xác nhận (`ExternalYouTubeConfirmDialog`) khi người dùng nhấn phát nguồn review không hỗ trợ phát nhúng (`!isEmbeddable`) `[R4, R5]`.
  - `TestTags` & unit tests fail-first cho toàn bộ logic mới `[R6]`.
- **Changed:**
  - `AVMovieNavGraph.onNavigateToContinueWatching`: dựng back stack `[Main → MovieDetail → VideoPlayer]` thay vì `[Main → VideoPlayer]` `[R1]`.
  - `MovieRecapDTO2ReviewSources` & `resolveReviewSourcesOnSuccess`: sắp xếp `isEmbeddable == true` trước rồi tới `rank` BE `[R2, R3]`.
  - `MovieDetailScreen.onPlayClick`: thay lời gọi trực tiếp `openVideoOnYouTube(...)` bằng mở popup xác nhận trước khi mở YouTube `[R4]`.
- **Must Stay:**
  - Hành vi phát in-app cho nguồn `isEmbeddable == true`, theo dõi `watchProgress` trong Room, và Back từ `MovieDetail` vẫn quay về tab Đã lưu `[R1, R6]`.

---

## 5. Execution Steps & Checks

1. **Step 1 — Viết unit tests fail-first (`WatchProgressTest`, `MovieRecapDTO2ReviewSourcesTest`, `ReviewSourcesUiStateTest`, `TestTagsTest`):**
   - Bổ sung test cho `WatchProgress.toMovie()`, sắp xếp ưu tiên playable vs toàn bộ non-playable giữ rank BE, và các `TestTags` mới.
   - **Check:** `./gradlew testDebugUnitTest --tests "*WatchProgressTest" --tests "*MovieRecapDTO2ReviewSourcesTest" --tests "*ReviewSourcesUiStateTest" --tests "*TestTagsTest"` fail như kỳ vọng.
2. **Step 2 — Cài đặt domain & data (`WatchProgress.toMovie`, `ReviewSource.prioritizePlayable`, `MovieRecapDTO2ReviewSources`, `MovieDetailViewModel`):**
   - **Check:** Các unit test ở Step 1 pass hoàn toàn.
3. **Step 3 — Cập nhật Navigation (`AVMovieNavGraph`) & UI (`MovieDetailScreen` popup YouTube, `strings.xml` EN/VI, `TestTags`):**
   - **Check:** `./gradlew testDebugUnitTest assembleDebug` PASS.
4. **Step 4 — Kiểm tra cuối cùng & chuẩn bị commit trên branch riêng:**
   - Rà soát `AGENTS.md` (pure Kotlin `domain`, không sửa dependency, không trailing newline ở EOF).

---

## 6. Planned Commits (theo `.agents/skills/commit/SKILL.md`)

1. `[feat] return to MovieDetail when backing out of Continue Watching player` — `WatchProgress.kt`, `AVMovieNavGraph.kt`, `WatchProgressTest.kt`.
2. `[feat] prioritize playable review sources and prompt before opening YouTube` — `ReviewSource.kt`, `MovieRecapDTO2ReviewSources.kt`, `MovieDetailViewModel.kt`, `MovieDetailScreen.kt`, `strings.xml` (EN/VI), `TestTags.kt`, và các unit tests liên quan.

---

## Version Changes

- **v1** (2026-12-11): Đề xuất ban đầu — dựng back stack `[Main → MovieDetail → VideoPlayer]` cho luồng `Xem tiếp`, sắp xếp ưu tiên link `isEmbeddable == true` lên đầu (giữ rank BE khi không có link nào phát được), và hiển thị popup xác nhận mở YouTube thay vì mở player/nhảy thẳng app khi nhấn nguồn không phát nhúng được.
- **v2** (2026-12-11): Bỏ badge `"YouTube"` trên `ReviewSourcePickerBottomSheet` theo yêu cầu user; giữ nguyên giao diện item picker và chốt phương án mở popup khi nhấn nút Play trên `MovieDetailScreen`.