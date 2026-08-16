<?php

namespace Smronju\NativephpLocalNotifications\Facades;

use Illuminate\Support\Facades\Facade;

/**
 * @method static void requestPermission()
 * @method static void schedule(string $id, string $title, string $body, \DateTimeInterface $at)
 * @method static void scheduleDaily(string $id, string $title, string $body, int $hour, int $minute)
 * @method static void cancel(string $id)
 *
 * @see \Smronju\NativephpLocalNotifications\LocalNotifications
 */
class LocalNotifications extends Facade
{
    protected static function getFacadeAccessor(): string
    {
        return \Smronju\NativephpLocalNotifications\LocalNotifications::class;
    }
}
