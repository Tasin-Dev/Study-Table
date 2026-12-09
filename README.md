<div align="center">📚 Reading Table

Personal Academic Library & Workspace

"Android" (https://img.shields.io/badge/Platform-Android-3DDC84?style=flat-square&logo=android&logoColor=white)
"Kotlin" (https://img.shields.io/badge/Language-Kotlin-7F52FF?style=flat-square&logo=kotlin&logoColor=white)
"Compose" (https://img.shields.io/badge/UI-Jetpack_Compose-4285F4?style=flat-square)
"Room" (https://img.shields.io/badge/Database-Room-286B49?style=flat-square)

</div>---

1. Overview

- Academic organization application.
- Designed for students at all levels.
- Local-first and offline-capable.
- Organizes subjects, collections, resources and documents.
- Optional cloud backup and sharing planned.

2. Library Hierarchy

Personal Library
|
+-- Workspace (Optional)
|   |
|   +-- Subject
|   |   |
|   |   +-- Collection
|   |   |   |
|   |   |   +-- Resource
|   |   |       |
|   |   |       +-- Chapter (Optional)
|   |   |           |
|   |   |           +-- Pages
|   |   |
|   |   +-- Collection
|   |
|   +-- Subject
|
+-- Independent Subjects

- Workspace: Optional grouping for subjects.
- Subject: Main academic category.
- Collection: Group of related resources.
- Resource: Document or learning material.
- Chapter: Optional section within a resource.
- Pages: Individual document or scanned pages.

3. Features

Implemented

- [x] Home dashboard
- [x] Bottom navigation
- [x] Light and dark themes
- [x] Subject creation
- [x] Custom subject colours
- [x] Duplicate-name prevention
- [x] Subject search
- [x] Subject ordering
- [x] Room database persistence

Planned

Library Management

- [ ] Collections
- [ ] Resource management
- [ ] Edit and delete subjects
- [ ] Archive and trash

Documents

- [ ] PDF and image import
- [ ] PDF reader
- [ ] Bookmarks and annotations
- [ ] Reading progress

Scanner

- [ ] Batch page scanning
- [ ] Crop and rotate
- [ ] Perspective correction
- [ ] Page rearrangement

Search

- [ ] Advanced search
- [ ] English and Bangla OCR
- [ ] Search scanned documents

Cloud & Collaboration

- [ ] User authentication
- [ ] Cloud backup and restore
- [ ] Multi-device synchronization
- [ ] Secure sharing links
- [ ] Shared workspaces

4. Design System

Element| Specification
Style| Premium, minimal, glass-inspired
Primary| Forest Green "#286B49"
Secondary| Emerald "#3C8B62"
Accent| Bronze "#B28A53"
Background| Ivory "#F7F3E9"
Text| Charcoal "#26332C"
Typography| Serif + Sans-serif
Icons| Custom solid-colour vectors

5. Technology Stack

Technology| Purpose
Kotlin| Programming language
Jetpack Compose| UI framework
Material 3| UI components
Room| Local database
SQLite| Data storage
ViewModel| UI state management
StateFlow| Reactive state
Coroutines| Asynchronous operations
SharedPreferences| Settings

Planned Infrastructure

- Supabase Auth — Authentication
- PostgreSQL — Cloud database
- Supabase Storage — File storage
- WorkManager — Background synchronization
- Android Keystore — Credential security

6. Architecture

Presentation Layer
        |
        v
    ViewModel
        |
        v
    Repository
        |
        v
     Data Layer
      /      \
     v        v
 Room DB   File Storage

7. Project Structure

ReadingTable/
|
+-- app/
|   |
|   +-- src/
|       |
|       +-- main/
|           |
|           +-- java/
|           |   |
|           |   +-- com/readingtable/app/
|           |       |
|           |       +-- MainActivity.kt
|           |       +-- Subjectdata.kt
|           |       +-- SubjectViewModel.kt
|           |
|           +-- AndroidManifest.xml
|
+-- README.md

8. Privacy & Storage

- Local-first architecture.
- Offline access to core features.
- App-private file storage.
- Optional cloud services.
- Private-by-default sharing.
- Access control and account deletion planned.

9. Development Roadmap

- [x] Project foundation
- [x] Navigation and UI
- [x] Theme system
- [x] Room database integration
- [x] Subject management
- [ ] Collection management
- [ ] Resource management
- [ ] Document import
- [ ] PDF reader
- [ ] Notebook scanner
- [ ] Search and OCR
- [ ] Cloud backup and synchronization
- [ ] Sharing and collaboration

10. Development Environment

Configuration| Value
IDE| CodeAssist
Platform| Android
Language| Kotlin
Minimum SDK| API 26
Target SDK| API 36
UI Framework| Jetpack Compose

---

<div align="center">Reading Table

Organize your knowledge.

</div>
