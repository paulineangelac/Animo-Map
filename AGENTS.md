# Animo Map: Agent Instructions

## Project Context

Animo Map is an Android application for De La Salle University Manila students. Its main sections are Map, Community, and Groups, connected through a shared bottom navigation bar.

- **Map:** Locate campus destinations and get campus directions.
- **Community:** Share recommendations, reviews, photos, ratings, and comments about campus places.
- **Groups:** Create private groups, coordinate with friends, and optionally share campus building presence.

Use [PROJECT_DESCRIPTION.md](PROJECT_DESCRIPTION.md) as the source of truth for product features, requirements, scope, and constraints. Develop the application as one integrated product.

Follow [DESIGN_SYSTEM.md](DESIGN_SYSTEM.md) for the visual identity, palette, typography, UI principles, and screen-reference guidance.

## Technology and Course Alignment

This is an academic project for ITISMOB (Mobile Development) at De La Salle University.

### Project Technology

- **IDE:** Android Studio
- **Language:** Java
- **UI:** XML layouts and Android Views
- **Build system:** Gradle Kotlin DSL
- **Minimum SDK:** API 24
- **Package:** `com.itismob.s02.group5.animomap`

Follow the existing repository configuration. Do not change technologies, SDK versions, or project architecture without approval.

### Coding Standards, Code Quality & Course Concepts

All code changes must follow clean-code practices and remain consistent with the existing Android project structure. Prioritize readability, maintainability, consistent naming conventions, proper formatting, and meaningful comments.
Prefer beginner-friendly implementations based on my course's course taught concepts, including:
1. Android architecture, project structure, and debugging.
2. Layouts, Views, and UI components.
3. Activities, lifecycle, and Intents.
4. RecyclerView, Adapters, ViewHolders, and LayoutManagers.
5. Options Menu, navigation, and SharedPreferences.
6. SQLite databases and CRUD operations.
7. UI prototyping and implementation.
8. Networking, APIs, and JSON parsing.

Use advanced technologies or external libraries only when necessary. Avoid overengineering, unnecessary abstractions, and overly complex implementations. Keep code understandable and maintainable for all team members.

## Implementation Rules
- Inspect existing code before making changes.
- Implement only the requested feature and preserve existing functionality and navigation.
- Reuse existing classes, layouts, and components when appropriate.
- Avoid unnecessary dependencies and complex architecture.
- Do not modify unrelated screens or files or overwrite existing work.
- Do not implement future features unless requested.
- Keep implementations simple, readable, and appropriate for a beginner Android developer.

### Database Implementation

- Use Android's native SQLite APIs (`SQLiteOpenHelper`, `SQLiteDatabase`, `ContentValues`, and `Cursor`).
- Reuse the existing `AnimoMapDatabase`, database schema, repositories, models, session management, and background executor.
- Do not introduce Room, Firebase, Realm, Supabase, ORMs, or other database frameworks without approval.
- Prefer simple CRUD operations and readable SQL queries over complex abstractions.
- Use parameterized queries, properly close database resources, and preserve existing records and migrations.
- Do not create separate databases or duplicate existing database functionality.

### Documentation

- Document substantial feature implementations in the relevant project documentation.
- Explain the files modified or created, database tables used, CRUD operations, and how data flows between the UI, repositories, and SQLite.
- Add meaningful comments to important database methods in simple explanations.
- Include beginner-friendly explanations, testing instructions, expected results, assumptions, and known limitations.
- Only document functionality that has actually been implemented and verified.
