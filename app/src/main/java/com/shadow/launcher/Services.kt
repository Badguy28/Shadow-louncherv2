package com.shadow.launcher

import android.graphics.*
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder
import androidx.compose.runtime.mutableStateOf

object Badges { val counts = mutableStateOf(mapOf<String, Int>()) }

class BadgeService : NotificationListenerService() {
    private fun update() {
        Badges.counts.value = runCatching {
            activeNotifications.filter { it.isClearable && it.notification.flags and 0x200 == 0 }
                .groupingBy { it.packageName }.eachCount()
        }.getOrDefault(emptyMap())
    }
    override fun onListenerConnected() = update()
    override fun onNotificationPosted(n: StatusBarNotification) = update()
    override fun onNotificationRemoved(n: StatusBarNotification) = update()
}

class LiveWall : WallpaperService() {
    override fun onCreateEngine(): Engine = object : Engine() {
        val handler = Handler(Looper.getMainLooper())
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        var tick = 0
        val loop = Runnable { draw() }

        override fun onVisibilityChanged(visible: Boolean) {
            handler.removeCallbacks(loop)
            if (visible) draw()
        }
        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            handler.removeCallbacks(loop)
            super.onSurfaceDestroyed(holder)
        }
        fun shape(c: Canvas, color: Int, vararg p: Float) {
            val path = Path()
            path.moveTo(p[0], p[1])
            for (i in 2 until p.size step 2) path.lineTo(p[i], p[i + 1])
            path.close()
            paint.color = color
            c.drawPath(path, paint)
        }
        fun draw() {
            val prefs = getSharedPreferences("s", 0)
            val girl = prefs.getBoolean("girl", false)
            val theme = prefs.getInt("theme", 0)
            val accent = (if (girl) longArrayOf(0xFFFF4D8D, 0xFF8B2EFF, 0xFFE6D6FF, 0xFFC86BFF, 0xFFFF2E9A)
                else longArrayOf(0xFFFF1A1A, 0xFF9B4DFF, 0xFFDDDDDD, 0xFF2E8BFF, 0xFFE10600))[theme].toInt()
            val c = runCatching { surfaceHolder.lockCanvas() }.getOrNull()
            if (c != null) {
                val w = c.width.toFloat()
                val h = c.height.toFloat()
                c.drawColor(Color.BLACK)
                paint.color = accent
                paint.alpha = 170
                c.drawCircle(w * .6f, h * .33f, w * .36f, paint)
                paint.alpha = 255
                paint.strokeWidth = 4f
                for (i in 0..40) {
                    val x = (i * 137 % 100) / 100f * w
                    val start = (i * 61 % 100) / 100f * h
                    if (theme == 1) {
                        val y = (start + tick * 22) % h
                        c.drawLine(x, y, x - 6, y + 35, paint)
                    } else c.drawCircle(x, (start - tick * 3 + h * 1000) % h, 4f, paint)
                }
                val m = w * .55f
                val edge = Color.LTGRAY
                if (girl) {
                    shape(c, edge, m - w * .13f, h * .36f, m + w * .13f, h * .36f, m + w * .16f, h * .53f, m - w * .16f, h * .53f)
                    shape(c, Color.BLACK, m - w * .09f, h * .44f, m + w * .09f, h * .44f, m + w * .05f, h * .56f, m + w * .28f, h, m - w * .28f, h, m - w * .05f, h * .56f)
                } else {
                    shape(c, Color.BLACK, m - w * .25f, h * .48f, m, h * .43f, m + w * .25f, h * .48f, m + w * .2f, h, m - w * .2f, h)
                    shape(c, Color.WHITE, m - w * .06f, h * .445f, m + w * .06f, h * .445f, m, h * .58f)
                    shape(c, Color.BLACK, m - w * .015f, h * .45f, m + w * .015f, h * .45f, m + w * .025f, h * .54f, m, h * .565f, m - w * .025f, h * .54f)
                }
                paint.color = Color.BLACK
                c.drawOval(m - w * .11f, h * .31f, m + w * .11f, h * .44f, paint)
                paint.color = Color.WHITE
                c.drawOval(m - w * .06f, h * .375f, m - w * .02f, h * .382f, paint)
                c.drawOval(m + w * .02f, h * .375f, m + w * .06f, h * .382f, paint)
                surfaceHolder.unlockCanvasAndPost(c)
                tick++
            }
            handler.removeCallbacks(loop)
            if (isVisible) handler.postDelayed(loop, 33)
        }
    }
}
