# STUDYFLOW – Android AI Study Assistant

A local-first Android study workspace built with Kotlin and Jetpack Compose.

## Features in this project
- Import and extract text from PDF and Microsoft Word DOCX documents using Android's document picker.
- Local document library, search, rename, delete, and saved reading position.
- In-app document text reader.
- AI tutor grounded in the selected document, with quick prompts for summaries, key terms, quizzes, and flashcards.
- Dark premium navy / violet interface.
- Room database and DataStore for local app data and settings.

## Requirements
- Android Studio (recent stable version)
- JDK 17
- Android SDK 35
- Gradle 8.9+ (Android Gradle Plugin 8.7.3)

Open this folder in Android Studio, allow Gradle sync, then select **Build > Build Bundle(s) / APK(s) > Build APK(s)**.

## AI setup
Open Settings in the app and enter an Anthropic API key. The app calls the Anthropic Messages API directly. The selected document text is sent to Anthropic when you submit a tutor prompt. The key is stored in app-private DataStore preferences, but is not encrypted; this is suitable for a personal test build, not a public release. For production distribution, route AI requests through a secure backend and never embed a shared API key in an APK.

## Local-first behavior
Imported document text and reading metadata are stored locally in app-private storage and Room. Reading documents and browsing the library work offline. AI actions require internet access. No account, social feed, or public profile is included.

## Current limitations
- Supported Word format is DOCX. The legacy binary DOC format is not supported.
- Image OCR and scanned-PDF OCR are not implemented; PDF files must contain extractable text.
- Quiz and flashcard content is generated as tutor text. A dedicated interactive quiz runner, flashcard review scheduler, and progress analytics are not yet implemented.
- The Anthropic API key is stored unencrypted in private app storage.
