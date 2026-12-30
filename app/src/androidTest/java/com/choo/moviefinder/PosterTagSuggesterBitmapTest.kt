package com.choo.moviefinder

import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import coil3.SingletonImageLoader
import coil3.asDrawable
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import com.choo.moviefinder.core.util.PosterTagSuggester
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PosterTagSuggesterBitmapTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    // 화면이 그려 둔 포스터(Coil 메모리 캐시의 비트맵)는 태그 추천 뒤에도 살아 있어야 한다
    @Test
    fun loadingForTagSuggestionKeepsTheOnScreenBitmapAlive() = runBlocking {
        val poster = File(context.cacheDir, "tag_suggester_poster.png")
        poster.outputStream().use { output ->
            Bitmap.createBitmap(200, 300, Bitmap.Config.ARGB_8888)
                .compress(Bitmap.CompressFormat.PNG, 100, output)
        }
        val url = "file://${poster.absolutePath}"
        val onScreen = loadAsScreenDoes(url)
        assertEquals("전제: 화면용은 hardware", Bitmap.Config.HARDWARE, onScreen.config)

        val forMlKit = PosterTagSuggester(context).loadSoftwareBitmap(url)

        assertFalse("화면의 비트맵이 recycle됨", onScreen.isRecycled)
        assertNotEquals("ML Kit용은 소프트웨어", Bitmap.Config.HARDWARE, forMlKit?.config)
        assertEquals(false, forMlKit?.isRecycled)
        poster.delete()
        Unit
    }

    private suspend fun loadAsScreenDoes(url: String): Bitmap {
        val request = ImageRequest.Builder(context).data(url).build()
        val result = SingletonImageLoader.get(context).execute(request) as SuccessResult
        return (result.image.asDrawable(context.resources) as BitmapDrawable).bitmap
    }
}
