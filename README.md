# Bookshelf

Personal library app for Android. All data stays on the phone.

## Features (v0.1)
- Books: title, author, publisher, year, ISBN, genre, format, pages, price, notes, cover.
- Scan the ISBN barcode → details and cover from Open Library, then Google Books.
- Quick add: scan a pile of books one after the other; each book found is saved at once.
- No barcode, or offline? Take a photo of the cover: the app reads the ISBN or guesses title and author (on-device OCR).
- Bookcase map: bookcases with shelves × places; tap a place to put, move or take off a book.
- Duplicate check: scanning a book you already have opens it.
- Backup / restore: one .zip (data + covers). Save it to kDrive, Drive or the NAS.

Internet is only used to look up a scanned ISBN.

## Build
GitHub Actions builds the APK on every push to `main`
and publishes it as a Release: https://github.com/jagica/book-shelf/releases/latest
Download the .apk on the phone, open it, and allow
"install unknown apps" for your browser or file manager.

Local build (Android Studio, or Gradle 8.11 + Android SDK 35):
`gradle :app:assembleRelease`

## Tech
Kotlin, Jetpack Compose, Room (SQLite), CameraX, ML Kit (barcode + text recognition).

## Author
Jacques Gilbert ([jagica](https://github.com/jagica))
