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
  - `REMOVED`: deleted by the author or removed by a moderator after a report. The feed, profiles, saved posts, and post links hide it.
- `map_status`: only for New Place Recommendations. Other posts stay `NONE`. This decides whether
  the place goes on the map, not whether the post shows in the feed.
  - `PENDING`, `APPROVED`, or `REJECTED`, with `map_reviewed_by` and `map_reviewed_at`.
  - When approved, `approved_place_id` is the map place it became (a new `COMMUNITY` place, or an
    existing place). Check that it isn't already `APPROVED` before approving, so the same
    recommendation never creates two map places.

### My Contributions

- **Posts.** Tapping a post opens Post Details. The author's three-dot menu in Profile and Post Details
  uses the same confirmation and `ContributionsRepository.deleteOwnPost` call on the database executor.
  The SQLite update matches the post ID and signed-in author ID and changes `PUBLISHED` to `REMOVED`.
  The post, photos, and reports stay in local storage. Moderators can resolve existing reports. A deleted
  pending recommendation cannot be approved, and any already approved map place remains available.
- **Reviews.** Profile reads the signed-in user's written `reviews` joined with `places`. Tapping a
  review opens the place by ID, expands its reviews, and shows the user's entry in the All Time list.
- **Comments.** Profile reads the signed-in user's `comments` joined with published `posts`. A row
  links to Post Details by post ID and scrolls to the comment by comment ID. If the comment disappears
  before opening, Post Details scrolls to the comments heading. The author's three-dot menu in both
  screens confirms removal before `deleteOwnComment` deletes the matching comment ID and author ID.

To check deletion, cancel once and confirm once. A cancelled post or comment should remain visible.
After confirmation, check the originating screen and the other tab. A removed post should also disappear
from a second account's saved posts and from the author's public profile. A deleted comment should
disappear from My Comments and its original post while other comments remain visible.

### Place ratings and reviews

Stored in the `reviews` table (no schema change, so no version bump). Code: `PlaceReviewRepository`
(`ui/map/`), shown by `PlaceDetailsController` on the map place card and by `ContributionsRepository`
on Profile > My Reviews.

Data flow: the place card calls the repository inside `runInBackground`, the repository reads or
writes `reviews` (joined with `users` for the author's name), and the card redraws on the main thread.

| Action | Method | SQL | Rules |
|---|---|---|---|
| Rate | `saveRating` | `INSERT` the first time, `UPDATE` after | 1 to 5 stars only. Rating again edits the same row and keeps the text. |
| Write or edit a review | `saveReview` | `UPDATE` the student's row | Needs a rating first. Text is trimmed, needs a letter or number, max 300 characters. |
| Show a place | `loadReviews` | `COUNT`/`AVG`, the student's row, the written reviews | Count and average include ratings with no text. |
| Delete | `deleteReview` | `DELETE` the student's row | Removes the stars and text together, only for the logged-in student. The place card asks first. |
| My Reviews | `ContributionsRepository.loadMyReviews` | `SELECT` | Most recently written or edited first. |

One review per student per place is enforced by `UNIQUE (user_id, place_id)`.

Sort options (written reviews only). "Last change" is `updated_at`, or `created_at` if never edited.

- **Most Recent**: changed in the last 30 days, newest first.
- **Most Relevant**: longest text first (more detail helps readers), ties go to the newest.
- **All Time**: every written review, oldest first.

Tests: `PlaceReviewRulesTest` (unit) and `PlaceReviewRepositoryTest` (emulator, uses temporary students
that are deleted afterwards). Known limits: moderators can't delete other students' reviews, and "Most Relevant" does not use
votes because reviews have no votes table.

### Recently Added, Popular Hotspots, and Recent Places

Shown in the map search panel when the search box is empty. Recently added is a chip row above the
list (`MapFragment.showRecentlyAdded()`); the list below has Recent, then Popular hotspots. The
category chips filter all three. Tapping one selects the place by its ID.
Code: `PlacePopularityRepository` (hotspot SQL), `PlaceRepository` (loads and caches the lists,
and runs the Recently added query), `MapSearchAdapter` (section headings), `MapFragment`.

Data flow: `PlaceRepository.loadPlaces()` runs in the background when the map comes back into view.
It asks `PlacePopularityRepository` for the hotspot IDs, flags the hotspot places, and caches the
hotspot list. It also reads the newest approved community places for the Recently added row. A place's flame marker and "Hotspot" label come from that flag.

| List | Tables read | Rules |
|---|---|---|
| Recently added | `places` | `source = COMMUNITY` and `published_at` not null, newest first, at most 5. Approvals that only link to an existing place add no new place. |
| Popular hotspots | `places`, `reviews`, `post_votes`, `posts` | Last 30 days. 2 points per rating of 4 stars or more, 1 point per upvote on a published post about the place (its `place_id`, or the `approved_place_id` it became). At least 3 points, top 3. Ties go to the higher average rating, then the name. |
| Recent places | none (SharedPreferences) | The last 6 places the account selected, saved under the key `recent_places_<userId>`. Kept separate from Recently added. |

Pending and rejected recommendations are never places, so they can't appear in any list or on the
map. A place is only created when a moderator approves the recommendation.

Tests: `PlacePopularityRepositoryTest` (emulator, uses temporary students, places and posts that are
deleted afterwards) and `RecentPlacesTest`. Known limits: the same place name can still be approved
twice (no duplicate check at approval yet), and Recent places saved before this change (one shared list)
are not carried over to accounts.

### Groups, memberships, and invite codes

Stored in `campus_groups` and `group_members` (no schema change, so no version bump). Code:
`GroupsDataSource` (`ui/groups/`), shown by `GroupsFragment` (My Groups) and `GroupDetailsActivity`.

| Action | Method | SQL | Rules |
|---|---|---|---|
| My Groups | `getMyGroups` | `SELECT` groups `JOIN group_members` for the logged-in user, with member counts | Most recently joined first. Empty when logged out. |
| Group details | `findGroupForMember` | `SELECT` the group and its members (`users` + `profiles` for name, username, photo) | Returns null unless the logged-in user is a member. |
| Create | `createGroup` | `INSERT` the group, then the creator as `OWNER`, in one transaction | Name 3 to 40 characters and not the same as one of your groups, description up to 120. New 6-character invite code, checked to be unused (and `UNIQUE`). |
| Join with code | `findByCode`, `joinGroup` | `SELECT` by `invite_code`, then `INSERT` as `MEMBER` | Joining twice adds nothing (checked first, and blocked by the primary key). |

Campus presence (who shares which building) is demo data in memory, not saved. The logged-in
student's own sharing turns off when they log out.

Tests: `GroupsDataSourceTest` (unit) and `GroupsDatabaseTest` (emulator, uses temporary students
that are deleted afterwards).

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
