# Animo Map Database

One SQLite database (`animomap.db`) is shared by every feature. The code is in
`app/src/main/java/com/itismob/s02/group5/animomap/data/`.

## How to use it

- Get the database with `AnimoMapDatabase.getInstance(context)`. Never make a second database.
- Run every read and write inside `AnimoMapDatabase.runInBackground(...)`, then update the screen
  with `runOnUiThread(...)`. See `UserRepository` and `ProfileRepository` for examples.
- Use the column constants (`PostsTable.COLUMN_TITLE`, ...) instead of typing column names.
- When one action changes more than one row or table, wrap it in a transaction
  (`beginTransaction`, `setTransactionSuccessful`, `endTransaction`), like `ProfileRepository.saveProfile`.
- Get the logged-in user's ID with `Session.getCurrentUserId(context)`.
- Times are saved as milliseconds since 1970 (`System.currentTimeMillis()`).
- Foreign keys are on, so a row can only point to rows that exist. The `CHECK` and `UNIQUE` rules
  below are enforced by SQLite too: inserting a duplicate or invalid value throws
  `SQLiteConstraintException`.

## Tables

| Table | Class | One row per | Rules |
|---|---|---|---|
| `users` | `UsersTable` | account | Email and username are unique (any capitalization). Role is `STUDENT` or `MODERATOR`. Only a salted password hash is saved. |
| `profiles` | `ProfilesTable` | account | `user_id` is the primary key. Holds bio, college, program, ID number (private), and photo. |
| `places` | `PlacesTable` | map place | Text ID, the same as `CampusMapData` (e.g. `henry_sy`). Category is `BUILDING`, `FOOD`, `RESTROOM`, `STUDY`, or `HANGOUT`. `parent_place_id` is the building a place is in or beside. Source is `BUILT_IN` or `COMMUNITY`. `published_at` is when a community place went on the map. |
| `posts` | `PostsTable` | Community post | See *Post statuses* below. `place_id` is an existing place (or null). A dropped pin is saved in `latitude` and `longitude`. `updated_at` is null until edited. |
| `post_photos` | `PostPhotosTable` | photo on a post | Unique `(post_id, position)`. Photo files go in `getFilesDir()/post_photos/`. |
| `comments` | `CommentsTable` | comment | Blank comments are rejected. `updated_at` is null until edited. |
| `post_votes` | `PostVotesTable` | upvote | Primary key `(post_id, user_id)`: one upvote per student per post. The vote count is the number of rows. Removing an upvote deletes the row. |
| `reviews` | `ReviewsTable` | rating of a place | Unique `(user_id, place_id)`: one review per student per place. Rating is 1 to 5. `comment` is `""` when the student only rated. `updated_at` is null until edited. |
| `reports` | `ReportsTable` | report of a post | Unique `(post_id, reporter_id)`: a student can report a post once. Status is `OPEN`, `KEPT`, or `REMOVED`, with `decided_by` and `decided_at` for the moderator's decision. |
| `campus_groups` | `GroupsTable` | group | Name is 3 to 40 characters, description up to 120. `invite_code` is 6 characters and unique. |
| `group_members` | `GroupMembersTable` | student in a group | Primary key `(group_id, user_id)`: a student can't join twice. Role is `OWNER` (the creator) or `MEMBER`. |

### Post statuses

Each post has two separate statuses:

- `publication_status`: whether it shows in the feed.
  - `PUBLISHED`: visible. Every new post is published right away, including New Place Recommendations.
  - `REMOVED`: removed by a moderator after a report. Never show it in the feed, on profiles, or through old links.
- `map_status`: only for New Place Recommendations. Other posts stay `NONE`. This decides whether
  the place goes on the map, not whether the post shows in the feed.
  - `PENDING`, `APPROVED`, or `REJECTED`, with `map_reviewed_by` and `map_reviewed_at`.
  - When approved, `approved_place_id` is the map place it became (a new `COMMUNITY` place, or an
    existing place). Check that it isn't already `APPROVED` before approving, so the same
    recommendation never creates two map places.

### Photos

Only the file location is saved in the database. The files are in the app's private storage:

- Profile photos: `getFilesDir()/profile_photos/`
- Post photos: `getFilesDir()/post_photos/`

## Demo data

Every table's demo rows are in its class (`insertDemo...`). The rows have fixed IDs, so other
tables can point to them, for example "report 1 is about post 12". Dates are relative to when the
database was created ("2 days ago"), so recent and popular lists always have something to show.

Demo accounts, invite codes, and how to reset are in the [README](README.md#demo-data).

## Changing the database

1. Tell the team in the group chat first, so two branches don't use the same version number.
2. Raise `DATABASE_VERSION` in `AnimoMapDatabase` by 1.
3. Add the change to `onCreate` (for new installs).
4. Add one step at the bottom of `onUpgrade` (for phones that already have the database), for
   example `if (oldVersion < 5) { db.execSQL(...); }`. Never delete or recreate a table that holds
   user data in an upgrade step. To add a column, use `ALTER TABLE ... ADD COLUMN`.
5. Run `AnimoMapDatabaseTest` on an emulator.

| Version | Change |
|---|---|
| 1 | `users` |
| 2 | `profiles` |
| 3 | `posts`, `reviews` |
| 4 | `places`, `post_photos`, `comments`, `post_votes`, `reports`, `campus_groups`, `group_members`. Posts and reviews now point to places. |
