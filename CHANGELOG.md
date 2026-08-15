# Changelog

All notable changes to this project will be documented in this file.

## [1.0.0] - 2026-08-15

### Added

- `LocalNotifications::requestPermission()` requests notification permission (only meaningful on Android 13+; iOS always prompts on first use).
- `LocalNotifications::schedule($id, $title, $body, $at)` schedules a one-off notification for an exact local date and time. Scheduling again with the same `$id` replaces it.
- `LocalNotifications::cancel($id)` cancels a previously scheduled notification.
- Android: fires via `AlarmManager` + a `BroadcastReceiver`, so notifications arrive even if the app process isn't running.
