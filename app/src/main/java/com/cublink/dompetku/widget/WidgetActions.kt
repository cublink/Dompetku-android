package com.cublink.dompetku.widget

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.cublink.dompetku.MainActivity

/** Aksi yang dikirim widget ke MainActivity. */
object WidgetActions {
    const val VOICE = "com.cublink.dompetku.widget.VOICE"
    const val PHOTO = "com.cublink.dompetku.widget.PHOTO"
    const val MANUAL = "com.cublink.dompetku.widget.MANUAL"
    const val OPEN = "com.cublink.dompetku.widget.OPEN"

    fun intent(context: Context, action: String): Intent =
        Intent(context, MainActivity::class.java)
            .setAction(action)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)

    fun pending(context: Context, action: String): PendingIntent =
        PendingIntent.getActivity(
            context,
            0,
            intent(context, action),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
}
