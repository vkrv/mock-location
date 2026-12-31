package io.github.vkrv.pinmover.service

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.media.app.NotificationCompat as MediaNotificationCompat
import io.github.vkrv.pinmover.MainActivity
import io.github.vkrv.pinmover.R
import io.github.vkrv.pinmover.domain.CoordinateFormatter
import io.github.vkrv.pinmover.domain.GeoCoordinate
import io.github.vkrv.pinmover.engine.JoystickStore
import io.github.vkrv.pinmover.engine.NotificationCopy
import io.github.vkrv.pinmover.engine.PlaybackFix
import io.github.vkrv.pinmover.overlay.OverlayPermission
import io.github.vkrv.pinmover.overlay.OverlayPreferences

/**
 * Builds the ongoing session notification.
 *
 * Route playback uses [MediaNotificationCompat.MediaStyle] so Rewind,
 * Pause/Resume, and Fast-forward appear as compact icon actions. PinMover is
 * not a media app: no MediaSession token is attached, so lock-screen media
 * controls and media-button routing stay with the user's music app. Stop
 * remains a standard action and the screen-off Stop path.
 */
object MockNotificationFactory {
    const val CHANNEL_ID = "pinmover_mock_location"
    const val NOTIFICATION_ID = 1001

    fun build(
        context: Context,
        target: GeoCoordinate,
        routeName: String,
        fix: PlaybackFix?,
    ): Notification {
        val openApp = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val stop = servicePendingIntent(context, 1, MockLocationService.ACTION_STOP)
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_pinmover)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openApp)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)

        if (fix != null) {
            val paused = fix.paused
            val rewind = servicePendingIntent(context, 2, MockLocationService.ACTION_REWIND)
            val toggle = servicePendingIntent(context, 3, MockLocationService.ACTION_TOGGLE_PAUSE)
            val forward = servicePendingIntent(context, 4, MockLocationService.ACTION_FAST_FORWARD)
            builder
                .setContentTitle(NotificationCopy.routeTitle(routeName))
                .setContentText(NotificationCopy.routeStatus(fix))
                .setStyle(
                    MediaNotificationCompat.MediaStyle()
                        .setShowActionsInCompactView(0, 1, 2),
                )
                .setCategory(NotificationCompat.CATEGORY_SERVICE)
                .addAction(
                    R.drawable.ic_notif_rewind,
                    context.getString(R.string.playback_rewind),
                    rewind,
                )
                .addAction(
                    if (paused) R.drawable.ic_notif_play else R.drawable.ic_notif_pause,
                    context.getString(if (paused) R.string.playback_resume else R.string.playback_pause),
                    toggle,
                )
                .addAction(
                    R.drawable.ic_notif_forward,
                    context.getString(R.string.playback_fast_forward),
                    forward,
                )
                .addAction(
                    R.drawable.ic_notif_stop,
                    context.getString(R.string.stop_mocking),
                    stop,
                )
            val prefs = OverlayPreferences(context)
            val widgetHidden = prefs.widgetClosed ||
                !prefs.showPlaybackWidget ||
                !OverlayPermission.canDraw(context)
            if (widgetHidden && OverlayPermission.canDraw(context) && prefs.showPlaybackWidget) {
                builder.addAction(
                    R.drawable.ic_notif_controls,
                    context.getString(R.string.notification_show_controls),
                    servicePendingIntent(context, 5, MockLocationService.ACTION_SHOW_CONTROLS),
                )
            } else if (prefs.widgetClosed) {
                builder.addAction(
                    R.drawable.ic_notif_controls,
                    context.getString(R.string.notification_show_controls),
                    servicePendingIntent(context, 5, MockLocationService.ACTION_SHOW_CONTROLS),
                )
            }
            if (JoystickStore.current()?.routePausedForJoystick == true) {
                builder.addAction(
                    R.drawable.ic_notif_play,
                    context.getString(R.string.widget_resume_route),
                    servicePendingIntent(context, 6, MockLocationService.ACTION_RESUME_ROUTE),
                )
            }
        } else {
            builder
                .setContentTitle(context.getString(R.string.notification_title))
                .setContentText(
                    context.getString(
                        R.string.notification_text,
                        CoordinateFormatter.formatPair(target),
                    ),
                )
                .addAction(R.drawable.ic_notif_stop, context.getString(R.string.stop_mocking), stop)
        }
        return builder.build()
    }

    private fun servicePendingIntent(context: Context, requestCode: Int, action: String): PendingIntent =
        PendingIntent.getService(
            context,
            requestCode,
            Intent(context, MockLocationService::class.java).setAction(action),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
}
