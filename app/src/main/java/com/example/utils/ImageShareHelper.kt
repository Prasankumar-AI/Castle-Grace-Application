package com.example.utils

import android.content.Context
import android.graphics.*
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

object ImageShareHelper {

    suspend fun getShareableImageUri(
        context: Context,
        verseText: String,
        verseRef: String,
        imageUrl: String
    ): Uri? = withContext(Dispatchers.IO) {
        try {
            // 1. Download image using Coil
            val loader = context.imageLoader
            val request = ImageRequest.Builder(context)
                .data(imageUrl)
                .allowHardware(false) // Needs to be software-backed so we can extract map and draw on it!
                .build()

            val result = loader.execute(request)
            val originalBitmap = if (result is SuccessResult) {
                val drawable = result.drawable
                if (drawable is android.graphics.drawable.BitmapDrawable) {
                    drawable.bitmap
                } else {
                    null
                }
            } else {
                null
            }

            // Fallback to solid color bitmap if download fails
            val bitmap = originalBitmap?.copy(Bitmap.Config.ARGB_8888, true) 
                ?: Bitmap.createBitmap(1080, 1080, Bitmap.Config.ARGB_8888).apply {
                    val canvas = Canvas(this)
                    canvas.drawColor(Color.parseColor("#121212")) // Dark matte slate fallback
                }

            val canvas = Canvas(bitmap)
            val width = bitmap.width
            val height = bitmap.height

            // 2. Draw dark scrim / overlay
            val scrimPaint = Paint().apply {
                color = Color.BLACK
                alpha = 160 // 0-255 transparency
                style = Paint.Style.FILL
            }
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), scrimPaint)

            // Draw golden border
            val borderPaint = Paint().apply {
                color = Color.parseColor("#E9C349") // Sanctuary Gold accent
                strokeWidth = 14f
                style = Paint.Style.STROKE
                alpha = 140
            }
            canvas.drawRect(24f, 24f, width.toFloat() - 24f, height.toFloat() - 24f, borderPaint)

            // Draw quotes
            val quotePaint = Paint().apply {
                color = Color.parseColor("#E9C349") // Gold quotes
                textSize = (width * 0.15f).coerceAtMost(160f)
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
                alpha = 90
            }
            canvas.drawText("“", width * 0.15f, height * 0.2f, quotePaint)

            // 3. Draw Verse Text (multiline handling via StaticLayout)
            val textPaint = TextPaint().apply {
                color = Color.WHITE
                textSize = (width * 0.045f).coerceIn(40f, 65f) // Auto-scaled
                isAntiAlias = true
                typeface = Typeface.create(Typeface.SERIF, Typeface.ITALIC)
            }

            val padding = width * 0.15f
            val maxTextWidth = (width - padding * 2).toInt()

            val textLayout = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                StaticLayout.Builder.obtain(verseText, 0, verseText.length, textPaint, maxTextWidth)
                    .setAlignment(Layout.Alignment.ALIGN_CENTER)
                    .setLineSpacing(0f, 1.25f)
                    .build()
            } else {
                @Suppress("DEPRECATION")
                StaticLayout(verseText, textPaint, maxTextWidth, Layout.Alignment.ALIGN_CENTER, 1.25f, 0f, false)
            }

            // 4. Draw Reference Text below verse
            val refPaint = TextPaint().apply {
                color = Color.parseColor("#E9C349") // Golden reference text
                textSize = (width * 0.038f).coerceIn(32f, 48f)
                isAntiAlias = true
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }

            val refLayout = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                StaticLayout.Builder.obtain(verseRef, 0, verseRef.length, refPaint, maxTextWidth)
                    .setAlignment(Layout.Alignment.ALIGN_CENTER)
                    .build()
            } else {
                @Suppress("DEPRECATION")
                StaticLayout(verseRef, refPaint, maxTextWidth, Layout.Alignment.ALIGN_CENTER, 1f, 0f, false)
            }

            // Calculate vertical offsets for centered placement
            val totalTextHeight = textLayout.height + 40 + refLayout.height
            var startY = (height - totalTextHeight) / 2f
            if (startY < height * 0.25f) startY = height * 0.25f // Ensure quotes are not fully overlapped

            // Draw verse text
            canvas.save()
            canvas.translate(padding, startY)
            textLayout.draw(canvas)
            canvas.restore()

            // Draw reference text
            canvas.save()
            canvas.translate(padding, startY + textLayout.height + 40f)
            refLayout.draw(canvas)
            canvas.restore()

            // Draw brand watermark
            val brandPaint = Paint().apply {
                color = Color.WHITE
                textSize = (width * 0.025f).coerceAtLeast(24f)
                alpha = 110
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("Shared from Sacred Sanctuary app • Daily Grace", width / 2f, height - (width * 0.07f), brandPaint)

            // Save completed bitmap to cache
            val cachePath = File(context.cacheDir, "images")
            cachePath.mkdirs()
            val file = File(cachePath, "shared_scripture_${System.currentTimeMillis()}.png")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }

            // Secure URI using com.example.fileprovider
            FileProvider.getUriForFile(context, "com.example.fileprovider", file)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
}
