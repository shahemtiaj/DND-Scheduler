package com.emtiaj.dndscheduler

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.AdaptiveIconDrawable
import androidx.core.content.ContextCompat
import androidx.test.core.app.ApplicationProvider
import org.junit.Assume
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Renders the real compiled launcher icon (run with -Proborazzi.record=true). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class)
class IconRender {
    @Test fun render() {
        Assume.assumeTrue(System.getProperty("roborazzi.test.record") == "true")
        val ctx = ApplicationProvider.getApplicationContext<Application>()
        val icon = ContextCompat.getDrawable(ctx, R.mipmap.ic_launcher) as AdaptiveIconDrawable
        val out = Bitmap.createBitmap(1300, 460, Bitmap.Config.ARGB_8888)
        val c = Canvas(out); c.drawColor(Color.parseColor("#E9EEF6"))
        icon.setBounds(30, 30, 430, 430); icon.draw(c)
        val mono = icon.monochrome!!.mutate()
        val bgMono = android.graphics.Paint().apply { color = Color.parseColor("#D9E3FF") }
        c.drawRoundRect(460f, 30f, 860f, 430f, 110f, 110f, bgMono)
        mono.setTint(Color.parseColor("#1F3A8A")); mono.setBounds(460 - 60, -30, 860 + 60, 490); mono.draw(c)
        val stat = ContextCompat.getDrawable(ctx, R.drawable.ic_stat_focus)!!.mutate()
        val p = android.graphics.Paint().apply { color = Color.parseColor("#0B1C4B") }
        c.drawRoundRect(890f, 30f, 1290f, 430f, 40f, 40f, p)
        stat.setBounds(940, 80, 1240, 380); stat.draw(c)
        File("build/outputs/icon_check.png").apply { parentFile?.mkdirs() }.outputStream().use { out.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
