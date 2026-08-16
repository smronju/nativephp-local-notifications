/**
 * LocalNotifications Plugin for NativePHP Mobile
 *
 * Not used by IOU itself (it's a native-UI-only app, no web view), but kept so the
 * plugin works from a web-view context too, per NativePHP plugin conventions.
 *
 * @example
 * import { localNotifications } from '@smronju/nativephp-local-notifications';
 *
 * await localNotifications.requestPermission();
 * await localNotifications.schedule({
 *     id: 'entry-01H...',
 *     title: 'Due today',
 *     body: 'Rent is due today',
 *     at: '2026-08-20 09:00:00',
 * });
 * await localNotifications.scheduleDaily({
 *     id: 'daily-overdue-reminder',
 *     title: 'IOU reminder',
 *     body: 'You may have overdue entries — open IOU to check.',
 *     hour: 9,
 *     minute: 0,
 * });
 * await localNotifications.cancel({ id: 'entry-01H...' });
 */

const baseUrl = '/_native/api/call';

/**
 * Internal bridge call function
 * @private
 */
async function bridgeCall(method, params = {}) {
    const response = await fetch(baseUrl, {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
            'X-CSRF-TOKEN': document.querySelector('meta[name="csrf-token"]')?.content || ''
        },
        body: JSON.stringify({ method, params })
    });

    const result = await response.json();

    if (result.status === 'error') {
        throw new Error(result.message || 'Native call failed');
    }

    const nativeResponse = result.data;
    if (nativeResponse && nativeResponse.data !== undefined) {
        return nativeResponse.data;
    }

    return nativeResponse;
}

/**
 * Request permission to show notifications, if not already determined.
 * @returns {Promise<any>}
 */
export async function requestPermission() {
    return bridgeCall('LocalNotifications.RequestPermission');
}

/**
 * Schedule a one-off notification for an exact local date and time.
 * @param {{id: string, title: string, body: string, at: string}} options -
 *   `at` as "yyyy-MM-dd HH:mm:ss" local wall-clock time.
 * @returns {Promise<any>}
 */
export async function schedule(options) {
    return bridgeCall('LocalNotifications.Schedule', options);
}

/**
 * Schedule a notification that repeats every day at the same local time,
 * forever, until cancelled.
 * @param {{id: string, title: string, body: string, hour: number, minute: number}} options
 * @returns {Promise<any>}
 */
export async function scheduleDaily(options) {
    return bridgeCall('LocalNotifications.ScheduleDaily', options);
}

/**
 * Cancel a previously scheduled notification, one-off or daily.
 * @param {{id: string}} options
 * @returns {Promise<any>}
 */
export async function cancel(options) {
    return bridgeCall('LocalNotifications.Cancel', options);
}

/**
 * LocalNotifications namespace object
 */
export const localNotifications = {
    requestPermission,
    schedule,
    scheduleDaily,
    cancel
};

export default localNotifications;
