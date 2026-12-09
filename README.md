<div align="center">📚 Reading Table

Personal Academic Library & Workspace

"ANDROID" · "KOTLIN" · "JETPACK COMPOSE" · "ROOM DATABASE"

</div>---

1. Overview

- Customizable academic organization app.
- Designed for students at all academic levels.
- Local-first and offline-capable.
- Organizes subjects, collections, resources and documents.
- Optional cloud backup and sharing planned.

2. Organization Structure

Personal Library
├── Workspace (Optional)
│   ├── Subject
│   │   ├── Collection
│   │   │   └── Resource
│   │   │       └── Chapter (Optional)
│   │   │           └── Pages
│   │   └── Collection
│   └── Subject
└── Independent Subjects

- Workspaces: Optional organizational groups.
- Subjects: Main academic categories.
- Collections: Groups of related resources.
- Resources: Documents and learning materials.
- Chapters: Optional document sections.
- Pages: Individual document or scanned pages.

3. Features

Implemented

- [x] Home dashboard
- [x] Bottom navigation
- [x] Subject creation
- [x] Custom subject colours
- [x] Subject search
- [x] Duplicate-name prevention
- [x] Subject ordering
- [x] Room database persistence
- [x] Light and dark themes

Planned

Library Management

- [ ] Collections
- [ ] Resource management
- [ ] Subject editing and deletion
- [ ] Archive and trash

Documents

- [ ] PDF and image import
- [ ] PDF reader
- [ ] Bookmarks and annotations
- [ ] Reading progress

Scanner

- [ ] Batch document scanning
- [ ] Crop and perspective correction
- [ ] Page rearrangement
- [ ] Append pages to existing resources

Search

- [ ] Advanced library search
- [ ] OCR text extraction
- [ ] English and Bangla recognition

Cloud & Collaboration

- [ ] User authentication
- [ ] Cloud backup and restoration
- [ ] Multi-device synchronization
- [ ] Secure resource sharing
- [ ] Friends and shared workspaces

4. Design System

Element| Design
Primary| Forest Green "#286B49"
Secondary| Emerald "#3C8B62"
Accent| Bronze "#B28A53"
Background| Warm Ivory "#F7F3E9"
Text| Charcoal "#26332C"
Typography| Serif headings + Sans-serif body
Style| Premium, minimal, glass-inspired
Icons| Custom solid-colour vectors

5. Technology Stack

Technology| Purpose
Kotlin| Programming language
Jetpack Compose| UI framework
Material 3| Design components
Room| Local database
SQLite| Data storage
ViewModel| UI state management
StateFlow| Reactive state
Coroutines| Asynchronous operations
SharedPreferences| Settings persistence

Planned Infrastructure

- Supabase Auth — Authentication
- PostgreSQL — Cloud database
- Supabase Storage — File storage
- WorkManager — Background synchronization
- Android Keystore — Credential security

6. Architecture

Presentation
     │
     ▼
ViewModel
     │
     ▼
Repository
     │
     ▼
Data Layer
     ├── Room Database
     ├── SQLite
     └── Local File Storage

7. Project Structure

ReadingTable/
└── app/
    └── src/
        └── main/
            ├── java/
            │   └── com/readingtable/app/
            │       ├── MainActivity.kt
            │       ├── Subjectdata.kt
            │       └── SubjectViewModel.kt
            └── AndroidManifest.xml

8. Privacy & Storage

- Local-first architecture.
- Offline access to core features.
- App-private file storage.
- Optional cloud services.
- Private-by-default sharing.
- Controlled access permissions.
- Account and data deletion support planned.

9. Development Roadmap

- [x] Project foundation
- [x] Navigation and UI
- [x] Theme system
- [x] Room integration
- [x] Subject management
- [ ] Collection management
- [ ] Resource management
- [ ] Document import
- [ ] PDF reader
- [ ] Scanner
- [ ] Search and OCR
- [ ] Cloud backup and sync
- [ ] Sharing and collaboration

10. Development Environment

Configuration| Value
IDE| CodeAssist
Language| Kotlin
Platform| Android
Minimum SDK| API 26
Target SDK| API 36
UI| Jetpack Compose
Development| Android device

---

<div align="center">Reading Table · Academic Organization

</div>