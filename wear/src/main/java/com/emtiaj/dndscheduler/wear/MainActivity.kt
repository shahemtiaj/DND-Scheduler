package com.emtiaj.dndscheduler.wear

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** One screen: turn "Quiet when I fall asleep" on or off. */
class MainActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var button: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = (resources.displayMetrics.density * 18).toInt()
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(pad, pad * 2, pad, pad * 2)
            setBackgroundColor(Color.parseColor("#0A1530"))
        }
        col.addView(TextView(this).apply {
            text = getString(R.string.title); textSize = 16f; setTypeface(typeface, Typeface.BOLD); setTextColor(Color.WHITE); gravity = Gravity.CENTER
        })
        status = TextView(this).apply { textSize = 12f; setTextColor(Color.parseColor("#C7FFFFFF")); gravity = Gravity.CENTER; setPadding(0, pad / 2, 0, pad / 2) }
        col.addView(status)
        button = Button(this).apply { setOnClickListener { toggle() } }
        col.addView(button)
        setContentView(ScrollView(this).apply { addView(col) })
        render()
    }

    private fun toggle() {
        val on = !Sleep.enabled(this)
        if (on && checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.ACTIVITY_RECOGNITION), 1); return
        }
        Sleep.register(this, on); render()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) { Sleep.register(this, true); render() }
    }

    private fun render() {
        val on = Sleep.enabled(this)
        status.text = getString(if (on) R.string.on_text else R.string.off_text)
        button.text = getString(if (on) R.string.turn_off else R.string.turn_on)
    }
}
