package com.emtiaj.dndscheduler

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.emtiaj.dndscheduler.engine.MosqueDirectory
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Talks to the real Google Maps and OpenStreetMap. Skipped unless LIVE_NET=1, so normal runs
 * stay offline. Run with: LIVE_NET=1 ./gradlew testDebugUnitTest --tests '*LiveMosqueNetTest*'
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class LiveMosqueNetTest {
    private fun live() = assumeTrue(System.getenv("LIVE_NET") == "1")

    @Test fun aMosqueSharedFromTheMapsAppIsReadWithItsExactSpot() = runBlocking {
        live()
        // Ten times over: Google's answers vary (sometimes packed with gzip unasked).
        repeat(9) {
            val again = MosqueDirectory.fromShare("Baitul Ahrar Jame Mosjid Gunoi\nhttps://maps.app.goo.gl/FvEtKZ4eemTCGFQP6")
            println("LIVE share try ${it + 1} -> $again")
            assertNotNull("try ${it + 1}", again)
        }
        // Shared from Google Maps on a phone, Dec 2026: a named place, no coordinates in the link.
        val r = MosqueDirectory.fromShare("Baitul Ahrar Jame Mosjid Gunoi\nhttps://maps.app.goo.gl/FvEtKZ4eemTCGFQP6")
        assertNotNull("the share should be read", r)
        println("LIVE share -> $r")
        assertTrue(MosqueDirectory.metres(r!!.lat, r.lng, 24.5057024, 91.4213036) < 30)
        assertTrue(r.name.contains("Baitul Ahrar"))
    }

    @Test fun mosquesNearMeFindTheVillageMosque() = runBlocking {
        live()
        repeat(4) {
            val n = MosqueDirectory.googleNearby(24.5057, 91.4213)
            println("LIVE nearby try ${it + 1} -> ${n?.size}")
            assertTrue(n!!.any { e -> MosqueDirectory.metres(e.lat, e.lng, 24.5057024, 91.4213036) < 50 })
        }
        val g = MosqueDirectory.googleNearby(24.5057, 91.4213)
        println("LIVE google -> ${g?.size} ${g?.take(5)}")
        assertNotNull(g)
        assertTrue("Baitul Ahrar within 50 m", g!!.any { MosqueDirectory.metres(it.lat, it.lng, 24.5057024, 91.4213036) < 50 })
        val all = MosqueDirectory.nearbyOnline(24.5057, 91.4213)
        println("LIVE all -> ${all?.size}")
        assertTrue(all!!.size >= g.size)
    }
}
