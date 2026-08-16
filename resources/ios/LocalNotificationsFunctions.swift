import Foundation
import UserNotifications

// MARK: - LocalNotifications Function Namespace

/// Namespace: "LocalNotifications.*"
enum LocalNotificationsFunctions {

    // MARK: - LocalNotifications.RequestPermission

    /// Request permission to show notifications, if not already determined.
    ///
    /// Fire-and-forget: returns immediately once the request has been made. If the
    /// user has already answered (either way) this is a no-op — `requestAuthorization`
    /// only prompts once per install; re-asking is a Settings-app action outside this
    /// plugin's scope.
    class RequestPermission: BridgeFunction {
        func execute(parameters: [String: Any]) throws -> [String: Any] {
            UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .sound, .badge]) { _, _ in }

            return BridgeResponse.success(data: ["success": true])
        }
    }

    // MARK: - LocalNotifications.Schedule

    /// Schedule a one-off notification for an exact local date and time.
    ///
    /// Parameters:
    ///   - id: string — stable identifier; scheduling again with the same id replaces it
    ///   - title: string
    ///   - body: string
    ///   - at: string — "yyyy-MM-dd HH:mm:ss", local wall-clock time (no timezone)
    class Schedule: BridgeFunction {
        func execute(parameters: [String: Any]) throws -> [String: Any] {
            guard let id = parameters["id"] as? String, !id.isEmpty else {
                throw BridgeError.invalidParameters("id is required")
            }
            guard let title = parameters["title"] as? String else {
                throw BridgeError.invalidParameters("title is required")
            }
            guard let body = parameters["body"] as? String else {
                throw BridgeError.invalidParameters("body is required")
            }
            guard let atString = parameters["at"] as? String, let at = Self.parse(atString) else {
                throw BridgeError.invalidParameters("at must be a valid \"yyyy-MM-dd HH:mm:ss\" date")
            }

            let content = UNMutableNotificationContent()
            content.title = title
            content.body = body
            content.sound = .default

            let components = Calendar.current.dateComponents(
                [.year, .month, .day, .hour, .minute, .second],
                from: at
            )
            let trigger = UNCalendarNotificationTrigger(dateMatching: components, repeats: false)
            let request = UNNotificationRequest(identifier: id, content: content, trigger: trigger)

            UNUserNotificationCenter.current().add(request)

            return BridgeResponse.success(data: ["success": true])
        }

        private static func parse(_ value: String) -> Date? {
            let formatter = DateFormatter()
            formatter.dateFormat = "yyyy-MM-dd HH:mm:ss"
            formatter.calendar = Calendar.current
            formatter.timeZone = TimeZone.current
            return formatter.date(from: value)
        }
    }

    // MARK: - LocalNotifications.ScheduleDaily

    /// Schedule a notification that repeats every day at the same local time,
    /// forever, until `Cancel`led — fires even if the app has never been reopened
    /// since scheduling.
    ///
    /// Parameters:
    ///   - id: string — stable identifier; scheduling again with the same id replaces it
    ///   - title: string
    ///   - body: string — necessarily static: nothing re-evaluates it at fire time,
    ///     since the app process is not involved in a daily repeat firing
    ///   - hour: int (0-23), minute: int (0-59) — local wall-clock time
    ///
    /// `UNCalendarNotificationTrigger` with only hour/minute set and `repeats: true`
    /// is natively daily-recurring — unlike Android, nothing here needs to
    /// reschedule itself after firing.
    class ScheduleDaily: BridgeFunction {
        func execute(parameters: [String: Any]) throws -> [String: Any] {
            guard let id = parameters["id"] as? String, !id.isEmpty else {
                throw BridgeError.invalidParameters("id is required")
            }
            guard let title = parameters["title"] as? String else {
                throw BridgeError.invalidParameters("title is required")
            }
            guard let body = parameters["body"] as? String else {
                throw BridgeError.invalidParameters("body is required")
            }
            guard let hour = (parameters["hour"] as? NSNumber)?.intValue, (0...23).contains(hour) else {
                throw BridgeError.invalidParameters("hour must be 0-23")
            }
            guard let minute = (parameters["minute"] as? NSNumber)?.intValue, (0...59).contains(minute) else {
                throw BridgeError.invalidParameters("minute must be 0-59")
            }

            let content = UNMutableNotificationContent()
            content.title = title
            content.body = body
            content.sound = .default

            var components = DateComponents()
            components.hour = hour
            components.minute = minute

            let trigger = UNCalendarNotificationTrigger(dateMatching: components, repeats: true)
            let request = UNNotificationRequest(identifier: id, content: content, trigger: trigger)

            UNUserNotificationCenter.current().add(request)

            return BridgeResponse.success(data: ["success": true])
        }
    }

    // MARK: - LocalNotifications.Cancel

    /// Cancel a previously scheduled notification. A no-op if `id` has nothing
    /// scheduled or already delivered.
    class Cancel: BridgeFunction {
        func execute(parameters: [String: Any]) throws -> [String: Any] {
            guard let id = parameters["id"] as? String, !id.isEmpty else {
                throw BridgeError.invalidParameters("id is required")
            }

            let center = UNUserNotificationCenter.current()
            center.removePendingNotificationRequests(withIdentifiers: [id])
            center.removeDeliveredNotifications(withIdentifiers: [id])

            return BridgeResponse.success(data: ["success": true])
        }
    }
}
