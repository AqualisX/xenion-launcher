package com.xenoorigin.xenion.cloud

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class ProfilesTest {
    @get:Rule val tmp = TemporaryFolder()
    private val token = """{"access_token":"acc","expires_in":3600,"refresh_token":"ref","user":{"id":"u1","email":"a@b.co"}}"""
    private var answer: Pair<Int, String>? = 200 to "\"ok\""
    private val urls = mutableListOf<String>()

    private class MemStore : Cloud.Store {
        var saved: String? = null
        override fun save(filesDir: File, refresh: String) { saved = refresh }
        override fun load(filesDir: File): String? = saved
        override fun clear(filesDir: File) { saved = null }
    }

    @Before fun setUp() {
        Cloud.store = MemStore()
        Cloud.resetForTest()
        Cloud.transport = { _, url, _, _ ->
            urls += url
            if (url.contains("grant_type=password")) 200 to token else answer
        }
    }

    @After fun tearDown() = Cloud.resetForTest()

    @Test fun parsesProfile() {
        assertEquals(
            MyProfile("Xeno_F1", "ABCD2345", "aurora", true),
            Profiles.parse("""{"name":"Xeno_F1","friend_code":"ABCD2345","banner":"aurora","show_activity":true}"""),
        )
        assertEquals(
            MyProfile(null, "ABCD2345", "tide", false),
            Profiles.parse("""{"name":null,"friend_code":"ABCD2345","banner":"tide","show_activity":false}"""),
        )
        assertNull(Profiles.parse("null"))
        assertNull(Profiles.parse("""{"name":"x"}"""))
        assertEquals("tide", Profiles.parse("""{"name":null,"friend_code":"ABCD2345","banner":"<b>","show_activity":true}""")!!.banner)
    }

    @Test fun updateReturnsTheServersWord() {
        val dir = tmp.newFolder()
        Cloud.signInEmail(dir, "a@b.co", "secret123")
        answer = 200 to "\"name_taken\""
        assertEquals("name_taken", Profiles.update(dir, "Xeno_F1", "tide", true))
        assertTrue(urls.last().endsWith("/rpc/profile_update"))
        answer = null
        assertEquals("offline", Profiles.update(dir, "Xeno_F1", "tide", true))
        assertEquals("bad_name", Profiles.update(dir, "no spaces!", "tide", true))
    }

    @Test fun bannerBytesFitLimit() {
        val r = Random(7)
        val px = IntArray(4000 * 3000) { (0xFF shl 24) or r.nextInt(0xFFFFFF) }
        val big = Bitmap.createBitmap(px, 4000, 3000, Bitmap.Config.ARGB_8888)
        val bytes = Profiles.bannerBytes(big)
        assertTrue("${bytes.size} bytes", bytes.size <= Profiles.MAX_BYTES)
        val back = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        assertEquals(1200, back.width)
        assertEquals(400, back.height)
    }

    @Test fun tallPicturesAreCroppedToTheMiddle() {
        val tall = Bitmap.createBitmap(300, 900, Bitmap.Config.ARGB_8888)
        val bytes = Profiles.bannerBytes(tall)
        val back = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        assertEquals(1200 to 400, back.width to back.height)
    }
}
