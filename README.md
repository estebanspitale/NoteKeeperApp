# Overview

**Note Keeper App** is a native Android mobile application developed in Kotlin using Jetpack Compose. As a software engineer seeking to build practical, user-centric mobile solutions, I designed this app to provide a clean, responsive, and reliable personal note-taking experience backed by cloud storage.

The application allows users to register or sign in with email and password via Firebase Authentication, and create, view, edit, and delete notes with custom titles and content. Notes are stored and synchronized in Google Cloud Firestore under each user's space (`users/{uid}/notes`), ensuring persistence across sessions and devices, alongside multi-screen navigation between the note manager and an informational "About" screen.

[Software Demo Video](https://www.youtube.com/watch?v=cZMISfk5d1o)

# Development Environment

- **IDE:** Android Studio
- **Programming Language:** Kotlin
- **UI Framework:** Jetpack Compose (Material 3)
- **Cloud Database & Authentication:** Google Cloud Firestore and Firebase Authentication
- **Testing Environment:** Android Virtual Device (Pixel 6 Emulator running Android API 35) and physical Android device
- **Version Control:** Git & GitHub

# Useful Websites

- [Firebase Documentation](https://firebase.google.com/docs)
- [Cloud Firestore Documentation](https://firebase.google.com/docs/firestore)
- [Firebase Authentication for Android](https://firebase.google.com/docs/auth/android/start)
- [Android Developers - Jetpack Compose Documentation](https://developer.android.com/jetpack/compose)
- [Kotlin Official Documentation](https://kotlinlang.org/docs/home.html)

# Future Work

- **Search and Filter Functionality:** Add a search bar to quickly filter saved notes by title or keyword.
- **Categories and Color Tags:** Allow users to organize notes into custom folders or assign color-coded labels.
- **Offline Caching & Security Rules:** Refine Firestore security rules for production and strengthen offline persistence handling.
- **Timestamps:** Automatically record and display the creation and last-modified dates for each note.
