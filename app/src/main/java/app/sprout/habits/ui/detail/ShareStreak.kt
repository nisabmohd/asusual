package app.sprout.habits.ui.detail

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.createBitmap
import app.sprout.habits.R
import app.sprout.habits.ui.theme.habitColors
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Hands the share picture to other apps; its own class because the GitHub build has a FileProvider too. */
class ShareProvider : FileProvider()

/**
 * The share picture (design 2026-12-24, 08): 1080 × 1350 in the habit's solid colour with the tile,
 * the name, the streak, eight weeks of dots and the app's mark. Drawn on a grid 440 wide, like the design.
 */
private object SharePicture {
    const val WIDTH = 1080
    const val HEIGHT = 1350
    const val UNIT = WIDTH / 440f
    const val SIDE = 34f

    fun draw(context: Context, ui: HabitDetailUi): Bitmap {
        val hc = habitColors(ui.habit.colorHue.toFloat(), dark = false)
        val solid = hc.solid.toArgb()
        val white = android.graphics.Color.WHITE
        fun white(alpha: Float) = ColorUtils.setAlphaComponent(white, (alpha * 255).toInt())
        val bitmap = createBitmap(WIDTH, HEIGHT)
        val canvas = Canvas(bitmap)
        canvas.drawColor(solid)
        canvas.scale(UNIT, UNIT)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = white(0.1f)
        canvas.drawCircle(384f, 56f, 124f, paint)

        fun icon(id: Int, color: Int, left: Float, top: Float, size: Float) {
            val drawable = ContextCompat.getDrawable(context, id)?.mutate() ?: return
            drawable.setTint(color)
            canvas.save()
            canvas.translate(left, top)
            // Vector drawables round their bounds, so they are sized in whole pixels of the picture.
            canvas.scale(1 / UNIT, 1 / UNIT)
            val px = (size * UNIT).toInt()
            drawable.setBounds(0, 0, px, px)
            drawable.draw(canvas)
            canvas.restore()
        }
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = white
            typeface = ResourcesCompat.getFont(context, R.font.lexend)
            fontVariationSettings = "'wght' 600"
        }
        fun write(value: String, x: Float, baseline: Float, size: Float, room: Float = 440f - SIDE - x) {
            text.textSize = size
            // A long name shrinks, down to half, instead of running off the picture.
            text.textSize = size * (room / text.measureText(value)).coerceIn(0.5f, 1f)
            var shown = value
            while (shown.length > 1 && text.measureText(shown) > room) shown = shown.dropLast(2).trimEnd() + "…"
            canvas.drawText(shown, x, baseline, text)
        }

        paint.color = white(0.18f)
        canvas.drawRoundRect(SIDE, 36f, SIDE + 63f, 99f, 18f, 18f, paint)
        icon(ui.icon, white, SIDE + 15.5f, 51.5f, 32f)
        write(ui.habit.name, 113f, 77f, 25f)

        // A broken streak shares the best one instead of a 0.
        val current = ui.currentStreak > 0
        val label = when {
            !current -> R.string.best_streak
            ui.weekly -> R.string.week_streak
            else -> R.string.day_streak
        }
        write("${if (current) ui.currentStreak else ui.bestStreak}", SIDE, 217f, 100f)
        write(context.getString(label), SIDE, 259f, 26f)

        ui.recent.forEachIndexed { i, kept ->
            if (kept == null) return@forEachIndexed
            paint.color = if (kept) white else white(0.35f)
            canvas.drawCircle(SIDE + 9f + i / 7 * 23.6f, 300f + i % 7 * 23.6f, 9f, paint)
        }

        paint.color = white
        canvas.drawRoundRect(SIDE, 498f, SIDE + 22f, 520f, 6f, 6f, paint)
        icon(R.drawable.ic_asusual, solid, SIDE + 3f, 501f, 16f)
        write(context.getString(R.string.app_name), SIDE + 31f, 515f, 16f)
        return bitmap
    }
}

/** Draws the picture and opens Android's share sheet with it. */
suspend fun shareStreak(context: Context, ui: HabitDetailUi) {
    val file = withContext(Dispatchers.IO) {
        // One file, written over each time, so nothing piles up.
        val file = File(File(context.cacheDir, "share").apply { mkdirs() }, "asusual-streak.png")
        file.outputStream().use { SharePicture.draw(context, ui).compress(Bitmap.CompressFormat.PNG, 100, it) }
        file
    }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.share", file)
    val send = Intent(Intent.ACTION_SEND)
        .setType("image/png")
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    send.clipData = android.content.ClipData.newRawUri(null, uri)
    context.startActivity(Intent.createChooser(send, null))
}
