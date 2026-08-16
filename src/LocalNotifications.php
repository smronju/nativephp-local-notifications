<?php

namespace Smronju\NativephpLocalNotifications;

use DateTimeInterface;

class LocalNotifications
{
    /**
     * Request permission to show notifications, if the user hasn't already
     * been asked. Fire-and-forget — there is no result to act on, since the
     * OS handles showing (or silently suppressing) notifications either way.
     */
    public function requestPermission(): void
    {
        if (function_exists('nativephp_call')) {
            nativephp_call('LocalNotifications.RequestPermission', '{}');
        }
    }

    /**
     * Schedule a one-off notification for an exact local date and time.
     *
     * Scheduling again with the same `$id` replaces any notification already
     * scheduled under it — call {@see cancel()} first only if you want the
     * old one gone without a replacement.
     */
    public function schedule(string $id, string $title, string $body, DateTimeInterface $at): void
    {
        if (function_exists('nativephp_call')) {
            nativephp_call('LocalNotifications.Schedule', json_encode([
                'id' => $id,
                'title' => $title,
                'body' => $body,
                'at' => $at->format('Y-m-d H:i:s'),
            ]));
        }
    }

    /**
     * Schedule a notification that repeats every day at the same local time,
     * forever, until {@see cancel()} — fires even if the app has never been
     * reopened since scheduling.
     *
     * `$body` is necessarily static: nothing re-evaluates it at fire time,
     * since the app process is not involved in a daily repeat firing.
     * Scheduling again with the same `$id` replaces any daily reminder
     * already scheduled under it.
     */
    public function scheduleDaily(string $id, string $title, string $body, int $hour, int $minute): void
    {
        if (function_exists('nativephp_call')) {
            nativephp_call('LocalNotifications.ScheduleDaily', json_encode([
                'id' => $id,
                'title' => $title,
                'body' => $body,
                'hour' => $hour,
                'minute' => $minute,
            ]));
        }
    }

    /**
     * Cancel a previously scheduled notification, one-off or daily. A no-op
     * if `$id` has nothing scheduled.
     */
    public function cancel(string $id): void
    {
        if (function_exists('nativephp_call')) {
            nativephp_call('LocalNotifications.Cancel', json_encode(['id' => $id]));
        }
    }
}
