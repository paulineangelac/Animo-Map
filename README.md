# Animo-Map
DLSU Campus Navigation and Community Mobile App for ITISMOB 

## Mapbox setup

The Map screen uses the Mapbox Maps SDK. Each developer needs a free **public** access token (starts with `pk.`) from https://account.mapbox.com/.
Add it to `local.properties` (git-ignored, never commit it), then rebuild:

```
MAPBOX_ACCESS_TOKEN=pk.your_token_here
```

Building coordinates in `CampusMapData` are currently estimates and should be replaced with surveyed values.

## Demo data

The app keeps its data in one local SQLite database (`animomap.db`). The first time the app opens,
it creates the database and adds the demo data below. Tables, columns, and rules for changing the
database are in [DATABASE.md](DATABASE.md).

### Demo accounts

| Role | Email | Password | Username |
|---|---|---|---|
| Moderator | `moderator@dlsu.edu.ph` | `moderator123` | `moderator` |
| Student | `alex_santos@dlsu.edu.ph` | `student123` | `alexsantos` |
| Student | `mika_santiago@dlsu.edu.ph` | `student123` | `mika_s` |
| Student | `bea_reyes@dlsu.edu.ph` | `student123` | `bea_r` |
| Student | `luis_dizon@dlsu.edu.ph` | `student123` | `luis_d` |
| Student | `ana_mendoza@dlsu.edu.ph` | `student123` | `ana_m` |
| Student | `carlo_perez@dlsu.edu.ph` | `student123` | `carlo_p` |
| Student | `nina_torres@dlsu.edu.ph` | `student123` | `nina_t` |
| Student | `jay_kho@dlsu.edu.ph` | `student123` | `jay_k` |

These are fictional accounts for testing only.

- **Alex** has a New Place Recommendation in every map status (Pending, Approved, Rejected).
- **Carlo** and **Jay** have empty profiles.
- **Jay** has a reported spam post and a removed post, and is in no groups.

### Group invite codes

| Group | Code | Owner | Members |
|---|---|---|---|
| CCS Friends | `CCS4FR` | Mika | Nina, Carlo, Alex |
| Between Classes | `BTW8CL` | Luis | Ana, Bea, Mika, Alex |
| Study Squad | `STD3SQ` | Alex | Ana, Luis |
| Thesis Buddies | `THS2BD` | Nina | Bea |
| Archers Watch Party | `GREEN5` | Luis | Carlo, Ana, Mika |
| Psych Reading Group | `PSY7RG` | Ana | (owner only) |

To test joining with a code, log in as Alex and use `THS2BD` or `GREEN5`.

### Resetting the database

Changes (new accounts, posts, edits) stay saved after closing the app. To go back to the original
demo data, clear the app's storage. This also logs you out and deletes saved photos.

- On the emulator or phone: **Settings → Apps → Animo Map → Storage → Clear storage**, or uninstall the app.
- From a terminal: `adb shell pm clear com.itismob.s02.group5.animomap`

The app is set up so Android never backs up or restores its database, login, or photos. A fresh
install always starts with the original demo data.

If your emulator had the app from before database version 4, your existing data is kept, but the
new tables (comments, votes, reports, groups) start empty. Clear storage once to get all demo data.
