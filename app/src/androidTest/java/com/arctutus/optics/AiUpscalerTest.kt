package com.arctutus.optics

import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.arctutus.optics.imaging.AiUpscaler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AiUpscalerTest {

    @Test
    fun upscale_syntheticCrop_returnsTargetSizeWithContent() {
        // 256x192 checker/gradient crop (2x2 tiles -> fast even on CPU fallback)
        val crop = Bitmap.createBitmap(256, 192, Bitmap.Config.ARGB_8888)
        for (y in 0 until crop.height) {
            for (x in 0 until crop.width) {
                val checker = ((x / 16) + (y / 16)) % 2 == 0
                crop.setPixel(x, y, if (checker) Color.rgb(x * 255 / crop.width, 128, 200) else Color.rgb(40, y * 255 / crop.height, 60))
            }
        }

        val out = AiUpscaler.upscale(ApplicationProvider.getApplicationContext(), crop, 512, 384)

        crop.recycle()
        assertNotNull("AI upscale returned null (model/GPU unavailable)", out)
        assertEquals(512, out!!.width)
        assertEquals(384, out.height)
        // Output must not be a flat/blank bitmap
        val distinct = HashSet<Int>()
        val px = IntArray(out.width * out.height)
        out.getPixels(px, 0, out.width, 0, 0, out.width, out.height)
        for (p in px) distinct.add(p)
        assertTrue("output looks blank/flat distinct=$distinct", distinct.size > 20)
        out.recycle()
    }
}
