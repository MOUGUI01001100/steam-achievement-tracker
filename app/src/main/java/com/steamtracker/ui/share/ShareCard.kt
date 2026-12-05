package com.steamtracker.ui.share

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import androidx.core.content.FileProvider
import coil.ImageLoader
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.steamtracker.data.local.Game
import com.steamtracker.data.local.heroUrl
import com.steamtracker.data.local.headerUrl
import com.steamtracker.data.local.isPerfect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.cos
import kotlin.math.sin

/**
 * A share image for a game (1080 × 1350): the art, progress or "Perfect game" with the badge, and
 * rare unlocks. Shared through Android's share sheet.
 */
object ShareCard {
    suspend fun shareGame(context: Context, game: Game, rare: Int) {
        val bmp = withContext(Dispatchers.IO) { draw(context, game, rare) }
        val dir = File(context.cacheDir, "share").apply { mkdirs() }
        val file = File(dir, "steam-tracker-${game.appId}.png")
        withContext(Dispatchers.IO) { file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) } }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", file)
        val send = Intent(Intent.ACTION_SEND).setType("image/png")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_TEXT, if (game.isPerfect) "100% in ${game.name} 🏆" else "${game.unlockedAchievements}/${game.totalAchievements} achievements in ${game.name}")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(send, "Share").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private suspend fun load(context: Context, url: String): Bitmap? = runCatching {
        val r = context.imageLoader.execute(ImageRequest.Builder(context).data(url).allowHardware(false).build())
        ((r as? SuccessResult)?.drawable as? BitmapDrawable)?.bitmap
    }.getOrNull()

    private suspend fun draw(context: Context, game: Game, rare: Int): Bitmap {
        val w = 1080
        val h = 1350
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val perfect = game.isPerfect
        val accent = if (perfect) 0xFF1A9FFF.toInt() else 0xFF30D158.toInt()
        // Background
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), Paint().apply { shader = LinearGradient(0f, 0f, 0f, h.toFloat(), 0xFF0B1A33.toInt(), 0xFF05070C.toInt(), Shader.TileMode.CLAMP) })
        // Art
        val art = load(context, game.heroUrl) ?: load(context, game.headerUrl)
        val artH = 620f
        if (art != null) {
            val scale = maxOf(w / art.width.toFloat(), artH / art.height)
            val sw = art.width * scale
            val sh = art.height * scale
            c.save()
            c.clipRect(0f, 0f, w.toFloat(), artH)
            c.drawBitmap(art, null, RectF((w - sw) / 2, (artH - sh) / 2, (w + sw) / 2, (artH + sh) / 2), Paint(Paint.FILTER_BITMAP_FLAG))
            c.restore()
        }
        c.drawRect(0f, artH * 0.45f, w.toFloat(), artH + 2, Paint().apply { shader = LinearGradient(0f, artH * 0.45f, 0f, artH, 0x000B1A33, 0xFF0B1A33.toInt(), Shader.TileMode.CLAMP) })

        val bold = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt(); typeface = bold }
        val muted = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xB3FFFFFF.toInt(); textSize = 40f }
        var y = artH + 40f
        if (perfect) {
            drawBadge(c, w / 2f, y + 70f, 70f, accent)
            y += 190f
            text.textSize = 54f; text.color = accent; text.letterSpacing = 0.12f
            center(c, "PERFECT GAME", y, text)
            y += 90f
        } else y += 40f
        text.letterSpacing = 0f; text.color = 0xFFFFFFFF.toInt(); text.textSize = 72f
        for (line in wrap(game.name, text, w - 140f).take(2)) { center(c, line, y, text); y += 86f }
        y += 10f
        center(c, "${game.unlockedAchievements} of ${game.totalAchievements} achievements" + if (rare > 0) " · $rare rare" else "", y, muted)
        // Progress bar
        y += 60f
        val pct = if (game.totalAchievements > 0) game.unlockedAchievements / game.totalAchievements.toFloat() else 0f
        val track = RectF(140f, y, w - 140f, y + 22f)
        c.drawRoundRect(track, 11f, 11f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x26FFFFFF })
        c.drawRoundRect(RectF(track.left, track.top, track.left + track.width() * pct.coerceAtLeast(0.02f), track.bottom), 11f, 11f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent })
        // Footer
        val foot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x80FFFFFF.toInt(); textSize = 34f; typeface = bold; letterSpacing = 0.2f }
        center(c, "STEAM TRACKER", h - 70f, foot)
        return out
    }

    private fun center(c: Canvas, s: String, y: Float, p: Paint) = c.drawText(s, (c.width - p.measureText(s)) / 2f, y, p)

    private fun wrap(s: String, p: Paint, max: Float): List<String> {
        val lines = mutableListOf<String>()
        var cur = ""
        for (word in s.split(' ')) {
            val t = if (cur.isEmpty()) word else "$cur $word"
            if (p.measureText(t) > max && cur.isNotEmpty()) { lines += cur; cur = word } else cur = t
        }
        if (cur.isNotEmpty()) lines += cur
        return lines
    }

    /** The 8-point badge with a hole, like the app's perfect badge. */
    private fun drawBadge(c: Canvas, cx: Float, cy: Float, r: Float, color: Int) {
        val star = Path()
        for (i in 0 until 16) {
            val a = Math.PI / 8 * i - Math.PI / 2
            val rr = if (i % 2 == 0) r else r * 0.82f
            val x = cx + (rr * cos(a)).toFloat()
            val yy = cy + (rr * sin(a)).toFloat()
            if (i == 0) star.moveTo(x, yy) else star.lineTo(x, yy)
        }
        star.close()
        star.addCircle(cx, cy, r * 0.43f, Path.Direction.CW)
        star.fillType = Path.FillType.EVEN_ODD
        c.drawPath(star, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
    }
}
