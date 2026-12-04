package com.project.course.myfinance

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.Rect
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.lifecycle.lifecycleScope
import com.canhub.cropper.CropImageView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

class AvatarEditorActivity : BaseNetworkActivity() {

    companion object {
        const val EXTRA_IMAGE_URI = "extra_image_uri"
    }

    private lateinit var cropImageView: CropImageView
    private lateinit var seekBarBlur: SeekBar
    private lateinit var tvBlurValue: TextView
    private lateinit var progressEditor: ProgressBar

    private var baseBitmap: Bitmap? = null
    private var blurJob: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_avatar_editor)

        cropImageView = findViewById(R.id.cropImageView)
        seekBarBlur = findViewById(R.id.seekBarBlur)
        tvBlurValue = findViewById(R.id.tvBlurValue)
        progressEditor = findViewById(R.id.progressEditor)

        val imageUri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(EXTRA_IMAGE_URI, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(EXTRA_IMAGE_URI)
        }

        if (imageUri == null) {
            Toast.makeText(this, "Не вдалося відкрити фото", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        findViewById<ImageView>(R.id.btnEditorBack).setOnClickListener { finish() }

        findViewById<Button>(R.id.btnCenterCrop).setOnClickListener {
            centerCropWindow()
        }

        findViewById<Button>(R.id.btnRotate).setOnClickListener {
            cropImageView.rotateImage(90)
        }

        findViewById<Button>(R.id.btnFlip).setOnClickListener {
            cropImageView.flipImageHorizontally()
        }

        seekBarBlur.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                tvBlurValue.text = "$progress%"
                if (fromUser) {
                    applyBlurPreview(progress)
                }
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        findViewById<Button>(R.id.btnEditorSave).setOnClickListener {
            saveAndReturnCroppedImage()
        }

        loadInitialBitmap(imageUri)
    }

    private fun loadInitialBitmap(uri: Uri) {
        progressEditor.visibility = View.VISIBLE
        lifecycleScope.launch(Dispatchers.IO) {
            val loaded = decodeNormalizedBitmap(uri, 1080)
            withContext(Dispatchers.Main) {
                progressEditor.visibility = View.GONE
                if (loaded != null) {
                    baseBitmap = loaded
                    cropImageView.setImageBitmap(loaded)
                } else {
                    Toast.makeText(
                        this@AvatarEditorActivity,
                        "Помилка завантаження фото",
                        Toast.LENGTH_SHORT
                    ).show()
                    finish()
                }
            }
        }
    }

    private fun centerCropWindow() {
        val whole = cropImageView.wholeImageRect ?: return
        val current = cropImageView.cropRect
        val maxSide = min(whole.width(), whole.height())
        val side = if (current != null && current.width() > 0 && current.width() <= maxSide) {
            current.width()
        } else {
            maxSide
        }
        val left = whole.left + (whole.width() - side) / 2
        val top = whole.top + (whole.height() - side) / 2
        cropImageView.cropRect = Rect(left, top, left + side, top + side)
    }

    private fun applyBlurPreview(progress: Int) {
        val source = baseBitmap ?: return
        blurJob?.cancel()
        blurJob = lifecycleScope.launch(Dispatchers.Default) {
            val resultBitmap = when {
                progress <= 0 -> source
                progress <= 50 -> stackBlur(source, progress * 2)
                else -> {
                    val halfW = max(1, source.width / 2)
                    val halfH = max(1, source.height / 2)
                    val downscaled = Bitmap.createScaledBitmap(source, halfW, halfH, true)
                    val blurredHalf = stackBlur(downscaled, progress)
                    if (blurredHalf != downscaled) downscaled.recycle()
                    val upscaled = Bitmap.createScaledBitmap(blurredHalf, source.width, source.height, true)
                    if (upscaled != blurredHalf) blurredHalf.recycle()
                    upscaled
                }
            }

            withContext(Dispatchers.Main) {
                val savedRotation = cropImageView.rotatedDegrees
                val savedFlipH = cropImageView.isFlippedHorizontally
                val savedFlipV = cropImageView.isFlippedVertically
                val savedCropRect = cropImageView.cropRect?.let { Rect(it) }

                cropImageView.setImageBitmap(resultBitmap)

                if (savedRotation != 0) cropImageView.rotatedDegrees = savedRotation
                if (savedFlipH) cropImageView.flipImageHorizontally()
                if (savedFlipV) cropImageView.flipImageVertically()
                if (savedCropRect != null) {
                    cropImageView.cropRect = savedCropRect
                }
            }
        }
    }

    private fun saveAndReturnCroppedImage() {
        val cropped = cropImageView.croppedImage
        if (cropped == null) {
            Toast.makeText(this, "Не вдалося обрізати фото", Toast.LENGTH_SHORT).show()
            return
        }

        progressEditor.visibility = View.VISIBLE
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val outFile = File(cacheDir, "edited_avatar_${System.currentTimeMillis()}.jpg")
                FileOutputStream(outFile).use { out ->
                    cropped.compress(Bitmap.CompressFormat.JPEG, 95, out)
                }
                withContext(Dispatchers.Main) {
                    progressEditor.visibility = View.GONE
                    val resultIntent = Intent().setData(Uri.fromFile(outFile))
                    setResult(Activity.RESULT_OK, resultIntent)
                    finish()
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    progressEditor.visibility = View.GONE
                    Toast.makeText(
                        this@AvatarEditorActivity,
                        "Помилка збереження фото",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    private fun decodeNormalizedBitmap(uri: Uri, maxSide: Int): Bitmap? {
        return try {
            val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, boundsOptions)
            }

            var inSample = 1
            while (boundsOptions.outWidth / inSample > maxSide * 2 ||
                boundsOptions.outHeight / inSample > maxSide * 2
            ) {
                inSample *= 2
            }

            val decodeOptions = BitmapFactory.Options().apply { inSampleSize = inSample }
            val rawBitmap = contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOptions)
            } ?: return null

            val exifRotation = try {
                contentResolver.openInputStream(uri)?.use { input ->
                    val exif = ExifInterface(input)
                    when (exif.getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )) {
                        ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                        else -> 0f
                    }
                } ?: 0f
            } catch (_: Exception) {
                0f
            }

            val longest = max(rawBitmap.width, rawBitmap.height)
            val scale = if (longest > maxSide) maxSide.toFloat() / longest else 1f

            if (exifRotation == 0f && scale == 1f) {
                rawBitmap
            } else {
                val matrix = Matrix().apply {
                    if (exifRotation != 0f) postRotate(exifRotation)
                    if (scale != 1f) postScale(scale, scale)
                }
                val transformed = Bitmap.createBitmap(
                    rawBitmap, 0, 0, rawBitmap.width, rawBitmap.height, matrix, true
                )
                if (transformed != rawBitmap) rawBitmap.recycle()
                transformed
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun stackBlur(sentBitmap: Bitmap, radius: Int): Bitmap {
        val bitmap = sentBitmap.copy(Bitmap.Config.ARGB_8888, true)
        if (radius < 1) return bitmap

        val w = bitmap.width
        val h = bitmap.height
        val pix = IntArray(w * h)
        bitmap.getPixels(pix, 0, w, 0, 0, w, h)

        val wm = w - 1
        val hm = h - 1
        val wh = w * h
        val div = radius + radius + 1

        val r = IntArray(wh)
        val g = IntArray(wh)
        val b = IntArray(wh)
        var rsum: Int
        var gsum: Int
        var bsum: Int
        var x: Int
        var y: Int
        var i: Int
        var p: Int
        var yp: Int
        var yi: Int
        var yw: Int
        val vmin = IntArray(max(w, h))

        var divsum = (div + 1) shr 1
        divsum *= divsum
        val dv = IntArray(256 * divsum)
        i = 0
        while (i < 256 * divsum) {
            dv[i] = i / divsum
            i++
        }

        yi = 0
        yw = 0

        val stack = Array(div) { IntArray(3) }
        var stackpointer: Int
        var stackstart: Int
        var sir: IntArray
        var rbs: Int
        val r1 = radius + 1
        var routsum: Int
        var goutsum: Int
        var boutsum: Int
        var rinsum: Int
        var ginsum: Int
        var binsum: Int

        y = 0
        while (y < h) {
            bsum = 0
            gsum = 0
            rsum = 0
            boutsum = 0
            goutsum = 0
            routsum = 0
            binsum = 0
            ginsum = 0
            rinsum = 0
            i = -radius
            while (i <= radius) {
                p = pix[yi + min(wm, max(i, 0))]
                sir = stack[i + radius]
                sir[0] = (p and 0xff0000) shr 16
                sir[1] = (p and 0x00ff00) shr 8
                sir[2] = p and 0x0000ff
                rbs = r1 - abs(i)
                rsum += sir[0] * rbs
                gsum += sir[1] * rbs
                bsum += sir[2] * rbs
                if (i > 0) {
                    rinsum += sir[0]
                    ginsum += sir[1]
                    binsum += sir[2]
                } else {
                    routsum += sir[0]
                    goutsum += sir[1]
                    boutsum += sir[2]
                }
                i++
            }
            stackpointer = radius

            x = 0
            while (x < w) {
                r[yi] = dv[rsum]
                g[yi] = dv[gsum]
                b[yi] = dv[bsum]

                rsum -= routsum
                gsum -= goutsum
                bsum -= boutsum

                stackstart = stackpointer - radius + div
                sir = stack[stackstart % div]

                routsum -= sir[0]
                goutsum -= sir[1]
                boutsum -= sir[2]

                if (y == 0) {
                    vmin[x] = min(x + radius + 1, wm)
                }
                p = pix[yw + vmin[x]]

                sir[0] = (p and 0xff0000) shr 16
                sir[1] = (p and 0x00ff00) shr 8
                sir[2] = p and 0x0000ff

                rinsum += sir[0]
                ginsum += sir[1]
                binsum += sir[2]

                rsum += rinsum
                gsum += ginsum
                bsum += binsum

                stackpointer = (stackpointer + 1) % div
                sir = stack[stackpointer % div]

                routsum += sir[0]
                goutsum += sir[1]
                boutsum += sir[2]

                rinsum -= sir[0]
                ginsum -= sir[1]
                binsum -= sir[2]

                yi++
                x++
            }
            yw += w
            y++
        }

        x = 0
        while (x < w) {
            bsum = 0
            gsum = 0
            rsum = 0
            boutsum = 0
            goutsum = 0
            routsum = 0
            binsum = 0
            ginsum = 0
            rinsum = 0
            yp = -radius * w
            i = -radius
            while (i <= radius) {
                yi = max(0, yp) + x
                sir = stack[i + radius]
                sir[0] = r[yi]
                sir[1] = g[yi]
                sir[2] = b[yi]
                rbs = r1 - abs(i)
                rsum += r[yi] * rbs
                gsum += g[yi] * rbs
                bsum += b[yi] * rbs
                if (i > 0) {
                    rinsum += sir[0]
                    ginsum += sir[1]
                    binsum += sir[2]
                } else {
                    routsum += sir[0]
                    goutsum += sir[1]
                    boutsum += sir[2]
                }
                if (i < hm) {
                    yp += w
                }
                i++
            }
            yi = x
            stackpointer = radius
            y = 0
            while (y < h) {
                pix[yi] = (-0x1000000 and pix[yi]) or (dv[rsum] shl 16) or (dv[gsum] shl 8) or dv[bsum]

                rsum -= routsum
                gsum -= goutsum
                bsum -= boutsum

                stackstart = stackpointer - radius + div
                sir = stack[stackstart % div]

                routsum -= sir[0]
                goutsum -= sir[1]
                boutsum -= sir[2]

                if (x == 0) {
                    vmin[y] = min(y + r1, hm) * w
                }
                p = x + vmin[y]

                sir[0] = r[p]
                sir[1] = g[p]
                sir[2] = b[p]

                rinsum += sir[0]
                ginsum += sir[1]
                binsum += sir[2]

                rsum += rinsum
                gsum += ginsum
                bsum += binsum

                stackpointer = (stackpointer + 1) % div
                sir = stack[stackpointer]

                routsum += sir[0]
                goutsum += sir[1]
                boutsum += sir[2]

                rinsum -= sir[0]
                ginsum -= sir[1]
                binsum -= sir[2]

                yi += w
                y++
            }
            x++
        }

        bitmap.setPixels(pix, 0, w, 0, 0, w, h)
        return bitmap
    }
}