package com.arctutus.optics.imaging

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.core.graphics.scale
import com.google.ai.edge.litert.Accelerator
import com.google.ai.edge.litert.CompiledModel
import kotlin.math.ceil
import kotlin.math.min

/**
 * Local AI super-resolution for the digital-zoom crop, using
 * realesr-general-x4v3 (LiteRT, BSD-3) from
 * https://huggingface.co/litert-community/real-esrgan-x4v3-litert
 *
 * Model I/O (fixed shapes): input [1,128,128,3] NHWC RGB 0..1,
 * output [1,3,512,512] NCHW RGB 0..1 (x4). Larger crops are tiled at 128px
 * with edge-clamp padding. Returns null on any failure so callers can fall
 * back to plain bitmap scaling. Note: this hallucinates plausible detail;
 * it does not recover real information.
 */
object AiUpscaler {

    private const val MODEL_ASSET = "realesr_general_x4v3.tflite"
    private const val TILE = 128
    private const val SCALE = 4
    private const val OUT_TILE = TILE * SCALE

    // shortcut: cap work so a CPU-only device never spends minutes per photo
    private const val MAX_TILES = 400

    // Second pass only when it is cheap: at moderate needed ratios (just
    // over 4x) pass 2 would be hundreds of tiles for a small gain over
    // pass 1 + plain scaling. At extreme ratios (e.g. 100x here, needed
    // 12.5x) pass 2 input is small (88 tiles) and worth it.
    private const val SECOND_PASS_MAX_TILES = 160

    @Volatile private var model: CompiledModel? = null
    @Volatile private var gpuFailed = false
    private val lock = Any()

    fun upscale(context: Context, crop: Bitmap, targetW: Int, targetH: Int, onProgress: ((done: Int, total: Int) -> Unit)? = null): Bitmap? {
        if (tileCount(crop.width, crop.height) > MAX_TILES) return null

        return try {
            synchronized(lock) {
                val m = modelLocked(context) ?: return null
                val inputs = m.createInputBuffers()
                val outputs = m.createOutputBuffers()

                // Pass 1: model x4. If the target still needs more than x4
                // over the crop (e.g. 100x request on an 8x-capped device =
                // 12.5x), run a second AI pass instead of stretching the
                // rest with plain bitmap scaling.
                val needed = maxOf(targetW.toFloat() / crop.width, targetH.toFloat() / crop.height)
                val pass1Tiles = tileCount(crop.width, crop.height)
                val pass2Tiles = tileCount(crop.width * SCALE, crop.height * SCALE)
                val willPass2 = needed > SCALE.toFloat() && pass2Tiles <= SECOND_PASS_MAX_TILES
                val totalTiles = pass1Tiles + if (willPass2) pass2Tiles else 0
                var doneTiles = 0
                val tick: (() -> Unit)? = onProgress?.let { cb -> { doneTiles++; cb(doneTiles, totalTiles) } }
                var current = runTiles(m, inputs, outputs, crop, tick) ?: return null
                if (willPass2) {
                    val second = runTiles(m, inputs, outputs, current, tick)
                    if (second != null) {
                        if (second !== current) current.recycle()
                        current = second
                    }
                }
                // createBitmap/scale may return their input instance when
                // sizes coincide; never recycle the bitmap we return.
                val scaled = current.scale(targetW, targetH)
                if (current !== scaled) current.recycle()
                scaled
            }
        } catch (e: Exception) {
            android.util.Log.e("ZoomUnify", "upscale failed", e)
            // Drop the cached model only; create-time GPU failures already
            // set gpuFailed in modelLocked. A transient run failure (OOM
            // etc.) must not disable GPU for the process lifetime.
            synchronized(lock) { model = null }
            null
        } catch (e: OutOfMemoryError) {
            android.util.Log.e("ZoomUnify", "upscale OOM", e)
            synchronized(lock) { model = null }
            null
        }
    }

    private fun tileCount(w: Int, h: Int): Int =
        ceil(w.toDouble() / TILE).toInt() * ceil(h.toDouble() / TILE).toInt()

    /** Runs the x4 model over [src] in 128px tiles; returns a new src*4 bitmap, or null on failure. Caller owns it. */
    private fun runTiles(
        m: CompiledModel,
        inputs: List<com.google.ai.edge.litert.TensorBuffer>,
        outputs: List<com.google.ai.edge.litert.TensorBuffer>,
        src: Bitmap,
        onTileDone: (() -> Unit)? = null,
    ): Bitmap? {
        val tilesX = ceil(src.width.toDouble() / TILE).toInt()
        val tilesY = ceil(src.height.toDouble() / TILE).toInt()
        val pixels = IntArray(src.width * src.height)
        src.getPixels(pixels, 0, src.width, 0, 0, src.width, src.height)
        val big = Bitmap.createBitmap(tilesX * OUT_TILE, tilesY * OUT_TILE, Bitmap.Config.ARGB_8888)
        val input = FloatArray(TILE * TILE * 3)
        val tileOut = IntArray(OUT_TILE * OUT_TILE)
        try {
            for (ty in 0 until tilesY) {
                for (tx in 0 until tilesX) {
                    fillTileInput(pixels, src.width, src.height, tx * TILE, ty * TILE, input)
                    inputs[0].writeFloat(input)
                    m.run(inputs, outputs)
                    val o = outputs[0].readFloat() // NCHW: [3][512][512]
                    fillTileOutput(o, tileOut)
                    big.setPixels(tileOut, 0, OUT_TILE, tx * OUT_TILE, ty * OUT_TILE, OUT_TILE, OUT_TILE)
                    onTileDone?.invoke()
                }
            }
            val cropped4x = Bitmap.createBitmap(
                big, 0, 0,
                min(src.width * SCALE, big.width),
                min(src.height * SCALE, big.height),
            )
            // big is scratch space unless createBitmap returned it as-is;
            // in that case it IS the owned result and the caller recycles it.
            if (cropped4x !== big) big.recycle()
            return cropped4x
        } catch (e: Exception) {
            android.util.Log.e("ZoomUnify", "runTiles failed src=${src.width}x${src.height}", e)
            big.recycle()
            return null
        } catch (e: OutOfMemoryError) {
            android.util.Log.e("ZoomUnify", "runTiles OOM src=${src.width}x${src.height}", e)
            big.recycle()
            return null
        }
    }

    /**
     * Classical (non-AI) unsharp mask: out = pixel + amount * (pixel - blurred),
     * per channel, skipping channels whose edge diff is at/below [threshold]
     * so smooth areas are not re-noised. Blur is a [blurDivisor]x down/up
     * round trip (radius ~blurDivisor px at this bitmap's resolution).
     * Intended as a PRE-sharpen step before AI upscaling: crisper input
     * edges give the model more to reconstruct (text especially).
     * Returns [src] itself when it is mutable (in-place); pass a copy when
     * the original must stay untouched.
     */
    fun sharpenEdges(src: Bitmap, amount: Float = 1.0f, blurDivisor: Int = 2, threshold: Int = 6): Bitmap {
        val bitmap = if (src.isMutable) src else src.copy(Bitmap.Config.ARGB_8888, true) ?: return src
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        val blurSmall = bitmap.scale(maxOf(1, w / blurDivisor), maxOf(1, h / blurDivisor))
        val blur = blurSmall.scale(w, h)
        blurSmall.recycle()
        val blurPixels = IntArray(w * h)
        blur.getPixels(blurPixels, 0, w, 0, 0, w, h)
        blur.recycle()

        fun sharpenChannel(c: Int, b: Int): Int {
            val diff = c - b
            if (diff in -threshold..threshold) return c
            return (c + diff * amount).toInt().coerceIn(0, 255)
        }
        for (i in pixels.indices) {
            val p = pixels[i]
            val b = blurPixels[i]
            val r = sharpenChannel((p shr 16) and 0xFF, (b shr 16) and 0xFF)
            val g = sharpenChannel((p shr 8) and 0xFF, (b shr 8) and 0xFF)
            val bl = sharpenChannel(p and 0xFF, b and 0xFF)
            pixels[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or bl
        }
        bitmap.setPixels(pixels, 0, w, 0, 0, w, h)
        return bitmap
    }

    private fun fillTileInput(pixels: IntArray, w: Int, h: Int, originX: Int, originY: Int, input: FloatArray) {
        var i = 0
        for (y in 0 until TILE) {
            val sy = min(originY + y, h - 1)
            val row = sy * w
            for (x in 0 until TILE) {
                val sx = min(originX + x, w - 1)
                val p = pixels[row + sx]
                input[i++] = Color.red(p) / 255f
                input[i++] = Color.green(p) / 255f
                input[i++] = Color.blue(p) / 255f
            }
        }
    }

    private fun fillTileOutput(o: FloatArray, tileOut: IntArray) {
        val plane = OUT_TILE * OUT_TILE
        for (idx in tileOut.indices) {
            val r = (o[idx].coerceIn(0f, 1f) * 255f).toInt()
            val g = (o[plane + idx].coerceIn(0f, 1f) * 255f).toInt()
            val b = (o[2 * plane + idx].coerceIn(0f, 1f) * 255f).toInt()
            tileOut[idx] = Color.rgb(r, g, b)
        }
    }

    private fun modelLocked(context: Context): CompiledModel? {
        model?.let { return it }
        if (!gpuFailed) {
            tryCreate(context, Accelerator.GPU)?.let { model = it; return it }
            gpuFailed = true
        }
        tryCreate(context, Accelerator.CPU)?.let { model = it; return it }
        return null
    }

    private fun tryCreate(context: Context, accelerator: Accelerator): CompiledModel? = try {
        CompiledModel.create(
            context.assets,
            MODEL_ASSET,
            CompiledModel.Options(accelerator),
            null,
        )
    } catch (e: Exception) {
        null
    }
}
