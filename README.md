# Floaty PDF

A modern Android application that allows you to read PDF documents in a floating overlay window, enabling multitasking across other applications.

## Features

- **Floating Overlay Reader**: View PDF documents in a draggable and resizable overlay window that stays on top of other apps.
- **Multitasking Support**: Read documents while browsing the web, taking notes, or using other applications.
- **Recent Files**: Quickly access your recently opened PDF documents.
- **Bookmarks**: Save important positions in your PDFs for later reference.
- **Modern UI**: Built entirely with Jetpack Compose for a smooth and responsive user experience.
- **Foreground Service**: Ensures reliable background operation and provides quick controls via notifications.

## Tech Stack

- **UI**: [Jetpack Compose](https://developer.android.com/jetpack/compose)
- **Database**: [Room](https://developer.android.com/training/data-storage/room) for persistent storage of recent files and bookmarks.
- **Persistence**: [DataStore](https://developer.android.com/topic/libraries/architecture/datastore) for user preferences.
- **Architecture**: MVVM (Model-View-ViewModel) with Kotlin Coroutines and Flow.
- **Dependency Management**: Gradle Version Catalog.
- **PDF Rendering**: Android's native `PdfRenderer` (via `PdfViewModel`).

## Getting Started

### Prerequisites

- Android Studio Ladybug or newer.
- Android SDK 26 (Android 8.0) or higher.

### Installation

1. Clone the repository:
   ```bash
   git clone https://github.com/yourusername/pdf-reader.git
   ```
2. Open the project in Android Studio.
3. Build and run the app on an emulator or a physical device.

### Permissions

The app requires the following permissions:
- `SYSTEM_ALERT_WINDOW`: To display the floating overlay over other applications.
- `FOREGROUND_SERVICE`: To maintain the reader service in the background.

## Project Structure

- `:app`: Main application module.
  - `data/`: Room database, entities (RecentFile, Bookmark), and repositories.
  - `service/`: `FloatingReaderService` for managing the overlay lifecycle.
  - `ui/`: Compose UI components, themes, and ViewModels.
    - `overlay/`: Specific UI components for the floating reader window.

## License

This project is licensed under the MIT License - see the [LICENSE](LICENSE) file for details.
