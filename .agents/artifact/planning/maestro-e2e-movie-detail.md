# Plan: Remove Login/Onboarding, Add Compose Test IDs & Maestro E2E Flows for MovieDetail

## 1. Goal & Scope
1. Xoá hoàn toàn màn hình `login` và `onboarding` (cùng route và tài nguyên chỉ dùng riêng cho chúng) vì app không còn sử dụng.
2. Bật `testTagsAsResourceId = true` ở gốc Compose UI và bổ sung `Modifier.testTag(...)` nhất quán để Maestro (và UIAutomator) truy vấn chính xác các component qua `id:`.
3. Tạo bộ test case Maestro (`.maestro/`) kiểm thử E2E cho màn hình **Movie Detail** (`MovieDetailScreen`) dựa trên cấu trúc và trạng thái thực tế của codebase.

---

## 2. Requirements (`R1..R4`)

### R1 — Xoá màn hình Login & Onboarding
- Xoá `AuthenticationScreen.kt` (`presentation/screen/login/`) và `OnBoardingScreen.kt` (`presentation/screen/onboarding/`).
- Xoá `Authentication` và `Onboarding` khỏi `Routes.kt`.
- Xoá 2 block `composable<Authentication>`, `composable<Onboarding>` và các import liên quan trong `AVMovieNavGraph.kt` (giữ `startDestination = Main`).
- Xoá 2 drawable chỉ dùng trong `AuthenticationScreen.kt`: `app/src/main/res/drawable/icons8_apple.xml` và `app/src/main/res/drawable/icons8_google.xml` (đã kiểm tra bằng `grep` không còn nơi nào khác sử dụng).

### R2 — Bật `testTagsAsResourceId` & Gắn `testTag` IDs cho UI Testing
- **Root semantics (`MainActivity.kt`):**
  - Bọc `AVMovieNavGraph()` trong `Box(modifier = Modifier.semantics { testTagsAsResourceId = true })` (kèm `@OptIn(ExperimentalComposeUiApi::class)` nếu Compose BOM `2025.01.00` yêu cầu).
- **Quy ước ID tập trung (`presentation/testing/TestTags.kt`):**
  - Tạo object `TestTags` chứa các hằng số/helper tag rõ ràng, tránh hardcode string rải rác:
    - **Main & Home (điểm vào `MovieDetail`):**
      - `MainScreen`: `main_bottom_bar`, `nav_tab_home`, `nav_tab_explore`, `nav_tab_favourites`, `nav_tab_profile`.
      - `HomeScreen`: `home_screen`, `home_carousel`, `home_hero_play_button`, `home_hero_my_list_button`, `home_section_popular`, `home_section_top_rated`, `home_see_all_<category>`.
      - `MovieItem`: `movie_item_<movieId>` (mặc định theo `movie.id`, đồng thời cho phép truyền `modifier` từ ngoài).
    - **MovieDetail & Components liên quan:**
      - `MovieDetailScreen`: `movie_detail_screen`, `movie_detail_poster`, `movie_detail_genres`, `movie_detail_genre_chip_<name>`, `movie_detail_overview`, `movie_detail_tab_row`, `movie_detail_tab_videos`, `movie_detail_tab_more_like_this`, `movie_detail_tab_about`, `movie_detail_pager`, `movie_detail_videos_list`, `movie_detail_video_item_<id>`, `movie_detail_more_like_this_grid`, `movie_detail_about_grid`, `movie_detail_about_item_<title>`, `movie_detail_casts_list`, `movie_detail_cast_item_<id>`.
      - `MovieInfo` & `RatingChip`: `movie_detail_rating_chip`, `movie_detail_title`.
      - `MovieAction`: `movie_action_watch_now_button`, `movie_action_favorite_button`.
- **Phạm vi hành vi giữ nguyên:** Không tự ý thay đổi logic `onClick = {}` của `MovieAction` hoặc `MoreLikeThisSection` hay thêm UI Error mới nếu không được yêu cầu — chỉ gắn ID lên cấu trúc hiện có.

### R3 — Bộ Test Case Maestro cho `MovieDetailScreen`
Tạo thư mục `.maestro/` ở root project:
- `.maestro/subflows/open_movie_detail_from_home.yaml`: Subflow mở `com.av.movie`, xác nhận `home_screen`, chạm `home_hero_play_button` (hoặc movie card đầu tiên) để điều hướng vào `movie_detail_screen`.
- `.maestro/movie_detail/movie_detail_headline_and_overview.yaml`:
  - Xác minh `movie_detail_screen`, `movie_detail_poster`, `movie_detail_rating_chip`, `movie_detail_title`, `movie_detail_genres`, `movie_action_watch_now_button`, `movie_action_favorite_button`, `movie_detail_overview`.
  - Kiểm tra thao tác nhấn `"Show more"` / `"Show less"` khi overview vượt quá ngưỡng 200 ký tự (conditional `runFlow` với `when: { visible: ".*Show more.*" }` vì độ dài overview phụ thuộc dữ liệu API).
- `.maestro/movie_detail/movie_detail_tabs_and_content.yaml`:
  - Xác minh tab mặc định `Videos` (`movie_detail_tab_videos`, `movie_detail_videos_list`).
  - Chuyển sang tab `More like this` (`movie_detail_tab_more_like_this`) và kiểm tra `movie_detail_more_like_this_grid`.
  - Chuyển sang tab `About` (`movie_detail_tab_about`) và kiểm tra các mục metadata (`Country`, `Year`, `Duration`, `Language`) cùng danh sách `Casts` (`movie_detail_casts_list`).
  - Quay lại tab `Videos`.
- `.maestro/movie_detail/movie_detail_scroll_and_back.yaml`:
  - Cuộn danh sách trong tab `Videos`, chuyển sang `About` và cuộn ngang `movie_detail_casts_list`.
  - Nhấn `back` để kiểm tra quay lại `home_screen`.

### R4 — Unit Test & Kiểm chứng
- Bổ sung unit test `MovieDetailViewModelTest.kt` trong `app/src/test/java/com/av/movie/presentation/screen/movieDetail/` (kiểm tra `loadMovieDetail` phát `Loading(cacheMovie)` khi có preview cache, `Success`, `Error`) và kiểm tra quy ước `TestTags`.
- Chạy `./gradlew testDebugUnitTest` và `./gradlew :app:compileDebugKotlin` (không chỉnh sửa `gradle/libs.versions.toml` hay `app/build.gradle`).
- Nếu có Android Emulator đang chạy, có thể chạy xác minh thêm bằng Maestro CLI / Maestro MCP.

---

## 3. Existing Code & Blast Radius
- `app/src/main/java/com/av/movie/presentation/navigation/Routes.kt`: Chứa `Authentication`, `Onboarding`.
- `app/src/main/java/com/av/movie/presentation/navigation/AVMovieNavGraph.kt`: `startDestination` đã là `Main`, nhưng vẫn đăng ký `Authentication` và `Onboarding`.
- `app/src/main/java/com/av/movie/presentation/screen/login/AuthenticationScreen.kt` & `onboarding/OnBoardingScreen.kt`: Chỉ được tham chiếu bởi `AVMovieNavGraph.kt`.
- `app/src/main/res/drawable/icons8_apple.xml` & `icons8_google.xml`: Chỉ được dùng trong `AuthenticationScreen.kt`.
- `app/src/main/java/com/av/movie/MainActivity.kt`: Chưa bật `testTagsAsResourceId = true`.
- `app/src/main/java/com/av/movie/presentation/components/MovieItem.kt`: Dùng chung ở `HomeScreen`, `CategoryDetailScreen`, `ExploreScreen`, `ArchiveScreen`, `MovieDetailScreen` -> gắn `testTag` qua `modifier` không làm vỡ caller khác.

---

## 4. Behavior vs `develop/phucnguyen/main`
- **Removed:** `AuthenticationScreen.kt`, `OnBoardingScreen.kt`, route `Authentication` & `Onboarding`, `icons8_apple.xml`, `icons8_google.xml` `[R1]`.
- **Added:** `TestTags.kt`, `testTagsAsResourceId = true` tại root Compose, `Modifier.testTag(...)` trên các component ở `MainScreen`, `HomeScreen`, `MovieDetailScreen` và shared components liên quan `[R2]`; bộ flow Maestro trong `.maestro/` `[R3]`; `MovieDetailViewModelTest.kt` `[R4]`.
- **Preserved:** `startDestination = Main`, toàn bộ logic nghiệp vụ và giao diện các màn hình còn lại (`Home`, `Explore`, `Archive`, `MovieDetail`, `CategoryDetail`, `DownloadMovie`).

---

## 5. Implementation Steps & Checks
1. **Step 1 — Xoá Login & Onboarding (`R1`)**
   - Xoá `AuthenticationScreen.kt`, `OnBoardingScreen.kt`, `icons8_apple.xml`, `icons8_google.xml`.
   - Cập nhật `Routes.kt` và `AVMovieNavGraph.kt`.
   - Check: `./gradlew :app:compileDebugKotlin`.
2. **Step 2 — Bật `testTagsAsResourceId` & Gắn `TestTags` (`R2`)**
   - Tạo `TestTags.kt`.
   - Cập nhật `MainActivity.kt`, `MainScreen.kt`, `HomeScreen.kt`, `MovieItem.kt`, `MovieInfo.kt`, `RatingChip.kt`, `MovieAction.kt`, `MovieDetailScreen.kt`.
   - Check: `./gradlew :app:compileDebugKotlin`.
3. **Step 3 — Unit Test & Maestro Flows (`R3`, `R4`)**
   - Tạo `MovieDetailViewModelTest.kt` (fail trước nếu chưa khớp, rồi verify pass) và chạy `./gradlew testDebugUnitTest`.
   - Tạo `.maestro/subflows/open_movie_detail_from_home.yaml` và 3 flow test trong `.maestro/movie_detail/`.
   - Check: `./gradlew testDebugUnitTest` & `./gradlew :app:compileDebugKotlin` (và `maestro test` / Maestro MCP nếu có Emulator).
4. **Step 4 — Commit theo `commit` skill**
   - Đề xuất tách 2 commit sạch:
     1. `[refactor] remove unused login and onboarding screens`
     2. `[test] add Compose test tags and Maestro E2E flows for MovieDetail`

## Version Changes
- **v1 (2026-11-23):** Initial plan proposal for removing `login`/`onboarding`, enabling `testTagsAsResourceId = true` with centralized `TestTags`, and authoring Maestro E2E flows for `MovieDetailScreen`.