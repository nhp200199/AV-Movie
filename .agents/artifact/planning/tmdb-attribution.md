# Plan: TMDB Attribution in Settings

## 1. Goal & Requirements (`R1..R3`)

| ID | Requirement | Source |
|---|---|---|
| **R1** | Hiển thị logo chính thức của TMDB đúng quy định thương hiệu (giữ đúng tỉ lệ, màu chính thức `#90CEA1` → `#01B4E4`, kích thước nhỏ hơn nhận diện chính của app). | TMDB API Terms of Use / Logos & Attribution |
| **R2** | Hiển thị đầy đủ nội dung miễn trừ trách nhiệm theo quy định TMDB: *"This product uses the TMDB API but is not endorsed or certified by TMDB."* (hỗ trợ cả tiếng Anh và tiếng Việt trong `strings.xml` + `values-vi/strings.xml`). | User request + TMDB API Terms of Use |
| **R3** | Đặt khối attribution gọn gàng trong `SettingScreen` (bên dưới card Settings, hỗ trợ cả Light/Dark theme và `TestTags`), chạm vào mở trang `https://www.themoviedb.org/` qua `LocalUriHandler` (có fallback an toàn nếu không có trình duyệt). | Existing `SettingScreen` architecture + `AGENTS.md` |

## 2. Approach & Files

- **Vector Asset (`R1`):**
  - Thêm `app/src/main/res/drawable/ic_tmdb_logo.xml` chuyển đổi từ SVG chính thức `blue_short` của TMDB (`#90CEA1` → `#01B4E4`), giữ nguyên tỉ lệ gốc và không đổi màu theo theme.
- **String Resources (`R2`):**
  - `app/src/main/res/values/strings.xml`: thêm `setting_tmdb_attribution_notice` (`"This product uses the TMDB API but is not endorsed or certified by TMDB."`) và `setting_tmdb_logo_cd` (`"TMDB logo"`).
  - `app/src/main/res/values-vi/strings.xml`: thêm `setting_tmdb_attribution_notice` (`"Sản phẩm này sử dụng TMDB API nhưng không được TMDB xác nhận hay chứng thực."`) và `setting_tmdb_logo_cd` (`"Logo TMDB"`).
- **Presentation / TestTags (`R3`):**
  - `app/src/main/java/com/av/movie/presentation/testing/TestTags.kt`: thêm `SETTING_TMDB_ATTRIBUTION_CARD`.
  - `app/src/test/java/com/av/movie/presentation/testing/TestTagsTest.kt`: cập nhật unit test kiểm tra tag mới (TDD: test trước hoặc đồng bộ verify tag).
  - `app/src/main/java/com/av/movie/presentation/screen/setting/SettingScreen.kt`: thêm composable `TmdbAttributionCard` bên dưới các `SettingItemsSectionCard` (dùng lại `SettingsSectionCard` để đồng bộ border gradient + Light/Dark surface), hiển thị `ic_tmdb_logo` + `setting_tmdb_attribution_notice`, hỗ trợ click mở `https://www.themoviedb.org/` qua `LocalUriHandler`.

## 3. Checks & Commits

1. `./gradlew testDebugUnitTest --no-daemon` (đảm bảo toàn bộ unit tests pass, bao gồm `TestTagsTest`).
2. `./gradlew lintDebug compileDebugKotlin --no-daemon` (đảm bảo resource XML, string translations EN/VI và Compose code không có lỗi hay cảnh báo `MissingTranslation` / `UnusedResources`).
3. Tuân thủ `AGENTS.md`: chỉ chạm `presentation/` + `res/` + `test/`, không thêm dependency mới vào `libs.versions.toml` hay `build.gradle`.
4. Commit theo `.agents/skills/commit/SKILL.md`: 1 commit `[feat] add TMDB attribution section in Settings` (sau khi user duyệt và thực hiện xong).

## Version Changes

- **v1 (2026-12-13):** Initial proposal for adding official TMDB attribution logo and notice card in `SettingScreen`.
- **v2 (2026-12-13):** Switched logo asset to official `Alt short (blue)` (`blue_short`), removed card border, and pinned `TmdbAttributionFooter` (`SETTING_TMDB_ATTRIBUTION_FOOTER`) at the very bottom of `SettingScreen`.