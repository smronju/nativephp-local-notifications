## smronju/nativephp-local-notifications

Schedules a local notification — one-off at an exact future date and time, or
repeating every day at the same time — and cancels either. No server, no push —
works fully offline.

### Installation

```bash
composer require smronju/nativephp-local-notifications
php artisan vendor:publish --tag=nativephp-plugins-provider
php artisan native:plugin:register smronju/nativephp-local-notifications
```

### PHP Usage

Use the `LocalNotifications` facade:

@verbatim
<code-snippet name="Scheduling a local notification" lang="php">
use Smronju\NativephpLocalNotifications\Facades\LocalNotifications;

LocalNotifications::requestPermission();

LocalNotifications::schedule(
    id: 'entry-01H8X...',
    title: 'Due today',
    body: 'Rent is due today',
    at: now()->addDays(3)->setTime(9, 0),
);

LocalNotifications::scheduleDaily(
    id: 'daily-overdue-reminder',
    title: 'IOU reminder',
    body: 'You may have overdue entries — open IOU to check.',
    hour: 9,
    minute: 0,
);

LocalNotifications::cancel('entry-01H8X...');
</code-snippet>
@endverbatim

### Available Methods

- `LocalNotifications::requestPermission()`: Request notification permission if not already determined.
- `LocalNotifications::schedule(string $id, string $title, string $body, \DateTimeInterface $at)`: Schedule a one-off notification. Re-scheduling with the same `$id` replaces it.
- `LocalNotifications::scheduleDaily(string $id, string $title, string $body, int $hour, int $minute)`: Schedule a notification that repeats every day at the same local time, forever, until cancelled. `$body` is necessarily static — nothing re-evaluates it at fire time.
- `LocalNotifications::cancel(string $id)`: Cancel a previously scheduled notification, one-off or daily.

All calls are fire-and-forget — there are no events to listen for, since there's
nothing meaningful to report back (scheduling either succeeds or the OS silently
suppresses it).

### Platform Notes

- iOS: `UNUserNotificationCenter`, no special permission needed beyond the standard
  notification prompt. `scheduleDaily()` uses `UNCalendarNotificationTrigger` with
  `repeats: true` — natively recurring, no reschedule step needed.
- Android: `AlarmManager` (exact-alarm scheduling) + a `BroadcastReceiver`, so the
  notification fires even if the app process isn't running. Requests
  `SCHEDULE_EXACT_ALARM`, but on API 33+ the user must grant "Alarms & reminders"
  via system Settings — falls back to an inexact alarm if not granted, rather than
  crashing. Android has no native daily-repeating exact alarm, so `scheduleDaily()`
  schedules the next occurrence and the `BroadcastReceiver` reschedules the one
  after that every time it fires.
