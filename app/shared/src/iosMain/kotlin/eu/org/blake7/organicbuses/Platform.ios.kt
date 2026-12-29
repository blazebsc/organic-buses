@file:OptIn(ExperimentalForeignApi::class)

package eu.org.blake7.organicbuses

import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSUUID
import platform.Foundation.NSURL
import platform.Foundation.NSUserDefaults
import platform.UIKit.UIApplication
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIModalPresentationFullScreen
import platform.UserNotifications.UNAuthorizationOptionAlert
import platform.UserNotifications.UNAuthorizationOptionBadge
import platform.UserNotifications.UNAuthorizationOptionSound
import platform.UserNotifications.UNAuthorizationStatusAuthorized
import platform.UserNotifications.UNAuthorizationStatusEphemeral
import platform.UserNotifications.UNAuthorizationStatusNotDetermined
import platform.UserNotifications.UNAuthorizationStatusProvisional
import platform.UserNotifications.UNMutableNotificationContent
import platform.UserNotifications.UNNotificationRequest
import platform.UserNotifications.UNNotificationSound
import platform.UserNotifications.UNTimeIntervalNotificationTrigger
import platform.UserNotifications.UNUserNotificationCenter

class IosPlatform : Platform {
    override val name: String = "iOS"
}

actual fun getPlatform(): Platform = IosPlatform()

private const val NOTIFIED_ALERT_KEYS = "notified_alert_keys"

private fun notificationCenter() = UNUserNotificationCenter.currentNotificationCenter()

private fun whenNotificationAuthorized(action: () -> Unit) {
    val center = notificationCenter()
    center.getNotificationSettingsWithCompletionHandler { settings ->
        when (settings?.authorizationStatus) {
            UNAuthorizationStatusAuthorized,
            UNAuthorizationStatusProvisional,
            UNAuthorizationStatusEphemeral,
            -> action()
            UNAuthorizationStatusNotDetermined -> center.requestAuthorizationWithOptions(
                UNAuthorizationOptionAlert or UNAuthorizationOptionSound or UNAuthorizationOptionBadge,
            ) { granted, _ ->
                if (granted) action()
            }
            else -> Unit
        }
    }
}

private fun scheduleLocalNotification(
    identifier: String,
    delaySeconds: Double,
    title: String,
    message: String,
) {
    whenNotificationAuthorized {
        val content = UNMutableNotificationContent().apply {
            setTitle(title)
            setBody(message)
            setSound(UNNotificationSound.defaultSound)
        }
        val trigger = UNTimeIntervalNotificationTrigger.triggerWithTimeInterval(
            delaySeconds.coerceAtLeast(1.0),
            false,
        )
        val request = UNNotificationRequest.requestWithIdentifier(
            identifier,
            content,
            trigger,
        )
        notificationCenter().addNotificationRequest(request) { _ -> }
    }
}

actual fun platformPrepareTripAlerts() {
    notificationCenter().getNotificationSettingsWithCompletionHandler { settings ->
        if (settings?.authorizationStatus == UNAuthorizationStatusNotDetermined) {
            notificationCenter().requestAuthorizationWithOptions(
                UNAuthorizationOptionAlert or UNAuthorizationOptionSound or UNAuthorizationOptionBadge,
            ) { _, _ -> }
        }
    }
}

actual fun platformNotifyTripAlert(title: String, message: String) {
    scheduleLocalNotification(
        "organic-buses-alert-${NSUUID().UUIDString}",
        1.0,
        title,
        message,
    )
}

actual fun platformLoadNotifiedAlertKeys(): List<String> =
    NSUserDefaults.standardUserDefaults.stringForKey(NOTIFIED_ALERT_KEYS)
        ?.split('\n')
        ?.filter { it.isNotBlank() }
        .orEmpty()

actual fun platformSaveNotifiedAlertKeys(keys: List<String>) {
    NSUserDefaults.standardUserDefaults.setObject(
        keys.joinToString("\n"),
        NOTIFIED_ALERT_KEYS,
    )
}

actual fun platformInstallAvailable(): Boolean = false

actual fun platformPromptInstall(): Boolean = false

actual fun platformReadDeepLink(): InitialDeepLink? = iosDeepLink

private var iosDeepLink: InitialDeepLink? = null

fun initIosDeepLink(url: String?) {
    iosDeepLink = parseDeepLinkUrl(url)
}

actual fun platformUpdateUrlState(
    regionId: String?,
    routeId: String?,
    stopId: String?,
    destinationId: String?,
    tripToken: String?,
) = Unit

actual fun platformShareTrip(title: String, text: String, url: String): Boolean = runCatching {
    val root = UIApplication.sharedApplication.keyWindow?.rootViewController ?: return false
    val items: List<Any?> = listOf(title, text, NSURL.URLWithString(url) ?: url)
    val controller = UIActivityViewController(activityItems = items, applicationActivities = null)
    controller.modalPresentationStyle = UIModalPresentationFullScreen
    root.presentViewController(controller, animated = true, completion = null)
    true
}.getOrDefault(false)

actual fun platformScheduleTripAlert(delaySeconds: Int, title: String, message: String) {
    scheduleLocalNotification("organic-buses-reminder", delaySeconds.toDouble(), title, message)
}

private const val WIDGET_APP_GROUP = "group.eu.org.blake7.organicbuses"
private const val WIDGET_RELOAD_NOTIFICATION = "OrganicBusesWidgetNeedsReload"

actual fun platformUpdateWidgetSnapshot(title: String, subtitle: String, lines: List<String>) {
    val defaults = NSUserDefaults(suiteName = WIDGET_APP_GROUP) ?: NSUserDefaults.standardUserDefaults
    defaults.setObject(title, "title")
    defaults.setObject(subtitle, "subtitle")
    defaults.setObject(lines.joinToString("\n"), "lines")
    defaults.synchronize()
    NSNotificationCenter.defaultCenter.postNotificationName(WIDGET_RELOAD_NOTIFICATION, null)
    NSNotificationCenter.defaultCenter.postNotificationName(
        "OrganicBusesWatchSnapshot",
        null,
        mapOf<Any?, Any?>(
            "title" to title,
            "subtitle" to subtitle,
            "lines" to lines.joinToString("\n"),
        ),
    )
}

actual fun platformLanguageTag(): String? = (NSUserDefaults.standardUserDefaults.objectForKey("AppleLanguages") as? List<*>)?.firstOrNull() as? String

private const val LIVE_ACTIVITY_NOTIFICATION = "OrganicBusesTripLiveActivity"

actual fun platformUpdateTripLiveActivity(
    title: String,
    detail: String,
    destination: String,
    endsAtEpoch: Long,
    active: Boolean,
) {
    val info = mapOf<Any?, Any?>(
        "title" to title,
        "detail" to detail,
        "destination" to destination,
        "endsAtEpoch" to endsAtEpoch.toString(),
        "active" to active,
    )
    NSNotificationCenter.defaultCenter.postNotificationName(
        LIVE_ACTIVITY_NOTIFICATION,
        null,
        info,
    )
}
