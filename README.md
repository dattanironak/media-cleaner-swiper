# Media Swipe Cleaner

A lean native Android MVP for swipe-style media cleanup.

## Stack
- Kotlin
- Jetpack Compose + Material 3
- Android ViewModel + StateFlow
- Activity Result API for permission requests
- MediaStore-backed repository for real on-device loading
- Fake repository retained as fallback/sample data source

## What changed in this pass
- Switched the default repository path from fake-only sample data to a real `MediaStoreRepository`.
- Kept `FakeMediaRepository` in the codebase as a fallback if MediaStore querying fails.
- Queried local photos/videos through `ContentResolver` + `MediaStore.Files`.
- Mapped MediaStore rows into `MediaItem` with:
  - real content `Uri`
  - title / display name
  - size in bytes
  - media type
  - album or bucket name when available
  - relative path when available
  - relative time from `DATE_ADDED`
- Updated the ViewModel to default to MediaStore-backed loading once permission is granted.
- Left deletion as a clean TODO instead of pretending it is finished.

## Current flow
1. **Home**
   - Pick **All / Photos / Videos**
   - Start cleanup
2. **Permission**
   - Requests the correct Android media permission(s) for the chosen filter
   - Can open app settings if access was denied
3. **Swipe deck**
   - Loads real local device media when permission is granted
   - Review one item at a time
   - Swipe or tap **Delete / Skip / Keep**
   - Undo the last action
   - Jump to review queue
4. **Review selected**
   - See the actual items queued for deletion
   - Size estimate + kept/skipped counts
   - Go back to the deck or trigger the current delete placeholder
5. **Done**
   - Ends the current in-app flow locally

## What is real vs mocked

### Real now
- Compose app structure and navigation state
- Filter-aware permission selection
  - Android 13+: `READ_MEDIA_IMAGES` / `READ_MEDIA_VIDEO`
  - Older Android: `READ_EXTERNAL_STORAGE`
- Permission request launcher via Activity Result API
- Undo + queue summary + review state
- Swipe gesture handling in Compose
- Manifest permission declarations
- Real MediaStore querying through `ContentResolver`
- Real `Uri` mapping for image/video items
- Real metadata mapping for title, size, album/bucket, relative path hint, and relative age

### Still mocked / incomplete
- No real thumbnail rendering yet; the deck still shows emoji placeholders
- Delete action is still a placeholder no-op from the repository layer
- Android 11+ delete confirmation flow is **not** wired yet
  - expected next step: `MediaStore.createDeleteRequest(...)` + `IntentSender` launcher
- Fallback behavior still uses `FakeMediaRepository` if MediaStore querying throws
- No persistence across process death
- No paging or lazy chunked loading for very large libraries

## MediaStore implementation notes
- Query source: `MediaStore.Files`
- Sort order: newest first via `DATE_ADDED DESC`
- Filtering:
  - photos = `MEDIA_TYPE_IMAGE`
  - videos = `MEDIA_TYPE_VIDEO`
  - all = both
- Content `Uri`s are mapped to either:
  - `MediaStore.Images.Media.EXTERNAL_CONTENT_URI`
  - `MediaStore.Video.Media.EXTERNAL_CONTENT_URI`
- Album/bucket comes from `bucket_display_name` when available
- Relative folder hint comes from `RELATIVE_PATH` on Android 10+

## Project structure
```text
media-swipe-cleaner/
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
├── README.md
└── app/
    ├── build.gradle.kts
    └── src/main/
        ├── AndroidManifest.xml
        ├── java/com/ronak/mediaswipecleaner/
        │   ├── MainActivity.kt
        │   ├── data/
        │   │   └── MediaRepository.kt
        │   ├── model/
        │   │   └── Models.kt
        │   └── ui/
        │       ├── App.kt
        │       ├── CleanupViewModel.kt
        │       ├── Permissions.kt
        │       ├── screens/Screens.kt
        │       └── theme/
        │           ├── Theme.kt
        │           └── Type.kt
        └── res/values/
            ├── strings.xml
            └── themes.xml
```

## Open and run in Android Studio
1. Open **Android Studio Hedgehog+** or a newer stable release with Compose support.
2. Choose **Open** and select the `media-swipe-cleaner` folder.
3. Let Gradle sync the project.
4. If Android Studio asks about SDKs, install the Android SDK for **API 34**.
5. Run the `app` configuration on:
   - an emulator running Android 13+ for the split media permissions, or
   - a physical Android device with local photos/videos available.
6. On first run:
   - choose a filter,
   - tap **Start Cleanup**,
   - grant media access,
   - verify the deck loads device media,
   - test the drag gestures and review queue.

> Note: this repo currently does **not** include a committed Gradle wrapper (`gradlew`). Android Studio should still import and sync it fine. If you want reliable CLI builds next, generate and commit the wrapper from Android Studio or a local Gradle install.

## Likely Android Studio / build caveats
- I did **not** device-test this pass, so MediaStore behavior is implemented to the reasonable compile-time level only.
- `bucket_display_name` and `RELATIVE_PATH` can vary a bit across device vendors / Android versions; the code already falls back to generic labels if metadata is missing.
- Because there is no committed Gradle wrapper, I could not validate with a local `./gradlew assembleDebug` run from this workspace.
- The current ViewModel now depends on `Application` because the repository needs a real `Context`; AndroidX default ViewModel creation should handle this in `ComponentActivity`.
- The deck still does not render thumbnails, so even with real data it looks like an MVP rather than a finished gallery app.

## Exact status after this pass
**Became real:**
- device media loading
- MediaStore filtering for photos/videos/all
- real content `Uri`s
- real title/size/album-ish/time metadata
- default architecture path now using real repository after permission grant

**Still mocked or deferred:**
- actual deletion
- deletion confirmation launcher plumbing
- thumbnail rendering
- large-library optimization / paging
- device-tested validation

## Suggested next step
The next practical step is to wire deletion properly:
1. Add an Activity Result launcher for `IntentSender`.
2. Build a delete request with `MediaStore.createDeleteRequest(...)` on Android 11+.
3. Pass queued item `Uri`s instead of only IDs into that delete flow.
4. Refresh the media list after confirmed deletion.
5. Then add thumbnail rendering with Coil Compose.
