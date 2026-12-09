<div align="center">📚 Reading Table

Your personal academic workspace.

Organize your subjects, manage learning resources, and build your own digital study environment — all in one place.

<br>"Platform" (https://img.shields.io/badge/Platform-Android-3C8B62?style=for-the-badge&logo=android&logoColor=white)
"Language" (https://img.shields.io/badge/Language-Kotlin-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)
"UI" (https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white)
"Database" (https://img.shields.io/badge/Database-Room-286B49?style=for-the-badge)

A local-first academic library designed for students.

</div>---

📖 About the Project

Reading Table is a customizable academic organization application designed to help students manage their study materials in a structured digital environment.

The idea is simple: create a personal digital library where subjects, collections, documents, notes, and other learning resources can live together.

Rather than following a fixed academic structure, Reading Table aims to give users the freedom to organize their learning materials according to their own preferences.

🎯 Project Goals

- Create a clean and intuitive academic workspace.
- Organize learning materials without unnecessary complexity.
- Keep essential features available offline.
- Provide a comfortable document-reading experience.
- Support both physical and digital study materials.
- Introduce optional cloud backup and sharing capabilities.

---

🗂️ Organization Structure

Reading Table follows a flexible hierarchy:

Personal Library
│
├── Workspace (Optional)
│   │
│   ├── Subject
│   │   │
│   │   ├── Collection
│   │   │   │
│   │   │   └── Resource
│   │   │       │
│   │   │       └── Chapter (Optional)
│   │   │           │
│   │   │           └── Pages
│   │   │
│   │   └── Collection
│   │
│   └── Subject
│
└── Independent Subjects

The structure is intentionally flexible:

- Workspaces are optional.
- Subjects can exist independently.
- Collections help group related resources.
- Resources can contain documents and other learning materials.
- Chapters are optional and can represent sections of a document without physically splitting the original file.

---

✨ Features & Development Progress

<span>🟢 Implemented</span>

Feature| Description
Home Dashboard| Central overview of the academic library.
Bottom Navigation| Access Home, Library, Saved and Settings.
Subject Management| Create subjects with custom colours.
Duplicate Prevention| Prevents subjects with duplicate names.
Subject Search| Search through existing subjects.
Local Database| Persistent storage using Room and SQLite.
Theme Switching| Light and dark appearance modes.
Subject Ordering| Maintain an organized subject list.

🟡 Planned Features

Category| Planned Functionality
Library| Collections, resources, subject editing and deletion.
Document Management| Import PDFs and images.
Document Reader| Zoom, bookmarks, highlights and annotations.
Scanner| Capture and organize physical notebook pages.
Search| Search across library structure and documents.
OCR| Extract text from scanned documents, including English and Bangla.
Backup| Optional cloud backup and restoration.
Synchronization| Synchronize data across multiple devices.
Sharing| Share selected resources and pages through controlled links.
Collaboration| Friends and shared workspaces.

«Development note: Planned features are not necessarily available in the current application.»

---

🎨 Design Philosophy

Reading Table aims for a premium, distraction-free interface.

The design direction combines:

- Warm ivory backgrounds.
- Forest-green and emerald accents.
- Muted bronze highlights.
- Elegant typography.
- Rounded surfaces and subtle depth.
- Carefully designed vector icons with solid colours.
- A restrained glass-inspired visual language.

The goal is to make the application feel like a well-organized digital study desk rather than a conventional file manager.

---

🛠️ Technology Stack

Technology| Purpose
Kotlin| Primary programming language
Jetpack Compose| Declarative UI development
Material 3| UI components and design foundation
Room| Local database abstraction
SQLite| Local structured data storage
ViewModel| UI state management
Kotlin Coroutines| Asynchronous operations
StateFlow| Reactive state observation
SharedPreferences| Lightweight settings persistence

Future Infrastructure

Technology| Intended Purpose
Supabase Auth| User authentication
PostgreSQL| Cloud database
Supabase Storage| Cloud file storage
WorkManager| Background backup and synchronization
Android Keystore| Secure credential storage

---

🏗️ Architecture

Reading Table follows a layered application architecture.

Presentation Layer
       │
       ▼
Application / Domain Layer
       │
       ▼
Data Layer
       │
       ├── Repository
       │
       ├── Room Database
       │
       └── Local File Storage

Current Architecture

- MainActivity: Application entry point and Compose interface.
- SubjectViewModel: Manages subject-related UI state and operations.
- SubjectRepository: Handles subject data operations.
- SubjectDao: Provides database queries.
- AppDatabase: Defines the Room database.
- Subject: Represents the subject entity.

---

📁 Project Structure

ReadingTable/
│
├── app/
│   │
│   └── src/
│       │
│       └── main/
│           │
│           ├── java/
│           │   └── com/
│           │       └── readingtable/
│           │           └── app/
│           │               │
│           │               ├── MainActivity.kt
│           │               ├── Subjectdata.kt
│           │               └── SubjectViewModel.kt
│           │
│           └── AndroidManifest.xml
│
└── README.md

The structure will evolve as additional modules and features are introduced.

---

🔐 Privacy & Data Management

Reading Table is being developed with a local-first approach.

This means:

- Core library functionality should work without an internet connection.
- User-created data should be stored locally on the device.
- Cloud services will remain optional.
- Sharing permissions should be controlled by the user.
- Account and cloud features should use appropriate authorization and security policies.

---

🚀 Development Roadmap

- [x] Initial Android project setup
- [x] Jetpack Compose application foundation
- [x] Home, Library, Saved and Settings screens
- [x] Light and dark themes
- [x] Room database integration
- [x] Subject creation and persistence
- [x] Subject search and duplicate prevention
- [ ] Collection management
- [ ] Resource management
- [ ] Subject editing and deletion
- [ ] Document import
- [ ] PDF reader
- [ ] Notebook scanning
- [ ] Bookmarks and annotations
- [ ] Advanced search and OCR
- [ ] Cloud backup and synchronization
- [ ] Secure sharing
- [ ] Shared workspaces

---

📱 Development Environment

Item| Details
Project Name| Reading Table
Platform| Android
Development Language| Kotlin
UI Framework| Jetpack Compose
IDE| CodeAssist
Minimum Android Version| Android 8.0 (API 26)
Target Android Version| Android 16 (API 36)
Development Approach| Mobile-first

---

🤝 Development Principles

Reading Table is being developed around a few core principles:

1. Local-first: Essential functionality should not depend on an internet connection.
2. User-controlled organization: Users decide how their learning materials are structured.
3. Privacy-focused: Personal study materials remain private by default.
4. Modular development: Features should be developed and tested incrementally.
5. Performance: The application should remain responsive on everyday Android devices.
6. Simplicity: Avoid unnecessary features that distract from studying.

---

📌 Project Status

Current stage: Foundation and subject management

The initial application foundation is operational. The next development milestone is implementing collections inside subjects, followed by resource and document management.

---

<div align="center">Made for a better way to learn. 📚

Reading Table

Organize your knowledge. Build your own study space.

</div>
