![CardsAppIcon](androidApp/src/main/res/mipmap-xhdpi/ic_launcher.png)

# Cards

A Kotlin Multiplatform mobile app for card collections. It is designed to work with any trading card game (TCG) or physical card collection without assuming a particular game, rule system, or card database.

## Features

- Create, view, edit, and delete cards with an optional photo and notes.

- Build decks with a name and description, and add existing cards to them in an explicit order.

- Capture card images with the camera or choose existing images from the photo library.

- Back up the complete collection to a single `.cardsdata` file.

- Native interface on Android and iOS (Material 3 and SwiftUI).

- Works completely offline. No account or network requirements needed. Data are stored in app-private storage on the device.

## Architecture

- `sharedLogic`: Kotlin Multiplatform domain models, Room database, DAOs, repository, and the callback-based Swift interop store.

- `sharedUI`: Android Jetpack Compose screens, navigation, Material 3 theme, and view models.

- `androidApp`: Android entry point plus camera/gallery permission and internal image storage.

- `iosApp`: Native SwiftUI screens plus native camera/gallery handling.

Both platforms persist to `cards_database.db` using Room KMP and the bundled SQLite driver. Card photos are copied into app-private storage and only their paths are stored in Room.

## Build

### Prerequisites

- Android Studio with Kotlin Multiplatform plugin installed.

- (iOS build) Xcode (macOS only).

- JDK 17 or newer.

### Running on Android

1. Open the project's root directory in Android Studio.

2. Wait until Gradle sync finishes, then select Android run configuration and click Run.

### Running on iOS

1. Open the project in Android Studio and use its iOS run configuration (it builds the shared framework automatically), or:

2. Open `iosApp/*.xcodeproj` in Xcode.

3. Select an iOS device or simulator and click Run.

## Technical Details

**Frameworks:** [Kotlin Multiplatform](https://kotlinlang.org/docs/multiplatform.html), [Room (Multiplatform)](https://developer.android.com/kotlin/multiplatform/room), Kotlin Coroutines & Flow, Repository pattern

**OS requirement:** Android 7 / iOS 15 or newer

**License:** [GNU General Public License v3.0](LICENSE)