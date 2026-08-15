## smronju/nativephp-local-notifications

Schedules a one-off local notification for an exact future date and time, and
cancels it. No server, no push — works fully offline.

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

LocalNotifications::cancel('entry-01H8X...');
</code-snippet>
@endverbatim

### Available Methods

- `LocalNotifications::requestPermission()`: Request notification permission if not already determined.
- `LocalNotifications::schedule(string $id, string $title, string $body, \DateTimeInterface $at)`: Schedule a one-off notification. Re-scheduling with the same `$id` replaces it.
- `LocalNotifications::cancel(string $id)`: Cancel a previously scheduled notification.

All three are fire-and-forget — there are no events to listen for, since there's
nothing meaningful to report back (scheduling either succeeds or the OS silently
suppresses it).

### Platform Notes

- iOS: `UNUserNotificationCenter`, no special permission needed beyond the standard
  notification prompt.
- Android: `AlarmManager` (exact-alarm scheduling) + a `BroadcastReceiver`, so the
  notification fires even if the app process isn't running. Requests
  `SCHEDULE_EXACT_ALARM`, but on API 33+ the user must grant "Alarms & reminders"
  via system Settings — falls back to an inexact alarm if not granted, rather than
  crashing.
