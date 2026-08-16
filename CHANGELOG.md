# Changelog

All notable changes to this project will be documented in this file.

## [1.1.0] - 2026-08-17

### Added

- `LocalNotifications::scheduleDaily($id, $title, $body, $hour, $minute)` schedules a notification that repeats every day at the same local time, forever, until cancelled — fires even if the app is never reopened after scheduling. `$body` is necessarily static.
- `LocalNotifications::cancel($id)` now cancels daily reminders too, not just one-off ones.
- iOS: `scheduleDaily()` uses `UNCalendarNotificationTrigger(repeats: true)` — natively recurring.
- Android: `scheduleDaily()` schedules the next occurrence; the `BroadcastReceiver` reschedules the one after that every time it fires, since Android has no native daily-repeating exact alarm.

## [1.0.0] - 2026-08-15

### Added

- `LocalNotifications::requestPermission()` requests notification permission (only meaningful on Android 13+; iOS always prompts on first use).
- `LocalNotifications::schedule($id, $title, $body, $at)` schedules a one-off notification for an exact local date and time. Scheduling again with the same `$id` replaces it.
- `LocalNotifications::cancel($id)` cancels a previously scheduled notification.
- Android: fires via `AlarmManager` + a `BroadcastReceiver`, so notifications arrive even if the app process isn't running.
