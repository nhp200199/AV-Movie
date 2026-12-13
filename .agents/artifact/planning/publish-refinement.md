# Plan: Publish Refinement (SDK 37, AGP Upgrade, Localization & Dead Code Cleanup)

## 1. Goal & Requirements (`R1..R6`)

| ID | Requirement | Source |
|---|---|---|
| **R1** | Bỏ hoàn toàn thư viện `accompanist-systemuicontroller`; thay bằng `WindowCompat.getInsetsController` kết hợp `enableEdgeToEdge` (tương thích `minSdk 28` -> `targetSdk 37`). | User request |
| **R2** | Sửa lỗi `ModalBottomSheet` / `AlertDialog` không đổi ngôn ngữ theo app khi chuyển ngôn ngữ runtime; bỏ `trailingValue` ở hàng Ngôn ngữ & Ngôn ngữ review trên `SettingScreen` để tránh cắt chữ. | User request + Maestro `TC-006` |
| **R3** | Tắt `HttpLoggingInterceptor` ở bản Release (`Level.BODY` chỉ bật khi `BuildConfig.DEBUG`, Release dùng `Level.NONE`). | User request |
| **R4** | Tắt language split cho Android App Bundle (`bundle { language { enableSplit = false } }`). | User request |
| **R5** | Nâng `compileSdk` và `targetSdk` lên `37`, nâng AGP lên `8.13.0` + Gradle wrapper `8.14.3` (tương thích Kapt/Hilt hiện tại và hỗ trợ 16 KB page alignment). | User request |
| **R6** | Dọn dead code (dead screens `DownloadMovieScreen`, `*FilterScreen`, luồng `Actor*`, `RatingChip` + `pngwing.png`, `GradientComponents`, `AppBars`, `Greeting`, `nullConditional`, `parseDateString`, `ListMapper*`, `MockReviewRepositoryImp`, `MOVIE_ID_ARGUMENT_KEY`, `BuildConfig.BASE_URL`, `UnusedResources`). Giữ `VipGate.kt`; kiểm tra và gỡ `ALL_GENRES` khỏi production logic nếu không cần thiết, giữ mẫu `@Preview` tối thiểu. | User request |

## 2. Approach & Files

- **Gradle / SDK (`R1`, `R4`, `R5`):**
  - `gradle/wrapper/gradle-wrapper.properties`: `gradle-8.14.3-all.zip`.
  - `gradle/libs.versions.toml`: `agp = "8.13.0"`, xóa `accompanist-systemuicontroller`.
  - `app/build.gradle`: `compileSdk 37`, `targetSdk 37`, thêm `bundle { language { enableSplit = false } }`, xóa `BASE_URL` và `accompanist.systemuicontroller`.
  - `gradle.properties`: thêm `android.suppressUnsupportedCompileSdk=37` nếu AGP `8.13.0` yêu cầu.
- **System Bars (`R1`):**
  - Thêm `ConfigureSystemBars(...)` trong `core/utils/ComposeUtils.kt` dùng `WindowCompat.getInsetsController`.
  - Thay thế `rememberSystemUiController()` ở `AVMovieNavGraph.kt`, `MainScreen.kt`, `MovieDetailScreen.kt`, `CategoryDetailScreen.kt`, `SearchScreen.kt`.
- **Localization & Setting UI (`R2`):**
  - `AppLocaleManager.kt`: thêm `LocalAppLanguage` và `ProvideCurrentAppLocale` (gồm `ProvideAppLocale` + `testTagsAsResourceId = true`) để bọc các `ModalBottomSheet` và `AlertDialog` tại `SettingScreen.kt`, `ArchiveScreen.kt`, `MovieDetailScreen.kt`, `ReviewSourcePickerBottomSheet.kt`, `SearchFilterBottomSheet.kt`.
  - `SettingScreen.kt`: truyền `trailingValue = null` cho `LANGUAGE` và `REVIEW_LANGUAGE`.
- **Security (`R3`):**
  - `HttpClientBuilder.kt`: chọn `Level.BODY` khi `BuildConfig.DEBUG` và `Level.NONE` khi Release.
- **Dead Code (`R6`):**
  - Gỡ `Actor*` (domain/data/DI), `DownloadMovieScreen` + `DownloadingMove.kt` + `GradientComponents` + `AppBars`, `*FilterScreen` + dead routes, `RatingChip` + `pngwing.png`, `MockReviewRepositoryImp` + `MockReviewRepositoryImpTest`, `Greeting*`, unused helpers/constants/resources.

## 3. Checks

1. `./gradlew testDebugUnitTest --no-daemon` (toàn bộ unit test pass, bao gồm test mới cho `HttpClientBuilder` logging level & `SearchViewModel` nếu điều chỉnh `ALL_GENRES`).
2. `./gradlew lintDebug bundleRelease --no-daemon` (build AAB SDK 37 thành công, 0 cảnh báo `AppBundleLocaleChanges` / `OldTargetApi`).
3. Chạy Maestro E2E trên Pixel 8 (`TC-006` + `TC-001`..`TC-005`) để xác nhận `ModalBottomSheet` đổi ngôn ngữ chuẩn và `SettingScreen` hết cắt chữ.

## Version Changes

- **v1 (2026-12-13):** Initial plan covering `R1..R6` approved by user (`sdk 37`, upgrade `AGP`, keep `VipGate`, remove `ALL_GENRES` if unused, hide language trailing values in Settings).