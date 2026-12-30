# Schedul-ER (Android)

Native Android rewrite of **Schedul-ER** built with **Kotlin** and **Jetpack Compose**, connected to the existing Supabase Auth, Postgres RLS, and RPC backend.

## Features
- **Four-class academic calendars**: ER-27, ER-28, ER-29, and ER-30 (internally mapped to class IDs `23`, `24`, `25`, and `26`)
- **Authentication & profile**: TKMCE email/password sign-in and account creation, display name updates, password change, and per-device notification toggle
- **Month calendar**: Apple-inspired light UI with tinted event-fill date cells, swipe navigation, month/year jump picker, category filter pills (`Assignment`, `Exam`, `Presentation`, custom tags), 14-day Reminders list with count badge, and selected-day agenda
- **Admin event management**: Add/edit single or date-range events, color swatches, custom categories, two-tap delete with Undo toast, bulk delete, Monthly Events Report with clipboard export, and common free last-hour day summary
- **Class Notice Board**: Unread counter with "Mark all as read", text notices (optional title), polls (`Multiple choice`, `Star rating`, `Linear scale`), likes, voting, inline editing for authors/admins, admin pinning, and deletion
- **Class Timetable**: 5 weekdays × 7 periods color-coded grid matching deterministic subject hashing, admin semester editor (`S1`–`S8`), admin period merge/unmerge tools, and Course Details modal (`Course code`, `Faculty`, `Designation`, `Room`, `Legend`)
- **Offline cache & local reminders**: Caches class events and notice read status locally in `SharedPreferences` and posts local Android notifications for 14-day, 1-day, event-day, and changed events when enabled

## Class and account mapping

| Class | Administrator email | Student email pattern |
|---|---|---|
| 23 (`ER-27`) | `er27@gmail.com` | `23XXXX@tkmce.ac.in` |
| 24 (`ER-28`) | `er28@gmail.com` | `24XXXX@tkmce.ac.in` |
| 25 (`ER-29`) | `er29@gmail.com` | `25XXXX@tkmce.ac.in` |
| 26 (`ER-30`) | `er30@gmail.com` | `26XXXX@tkmce.ac.in` |

## Configuration
Public Supabase settings are declared in `.env.example` and injected via `BuildConfig`:
- `SUPABASE_URL`
- `SUPABASE_ANON_KEY` (publishable/anon key only — never place a `service_role` key in client code)

All backend database migrations remain in `supabase/`.
