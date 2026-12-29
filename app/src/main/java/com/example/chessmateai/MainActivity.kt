package com.example.chessmateai

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    private val captureRequestCode = 1001
    private val notificationRequestCode = 1002
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        status = TextView(this).apply {
            text = "ChessMate AI\\n\\nMilestone 1: screen capture test"
            textSize = 22f
            gravity = Gravity.CENTER
            setPadding(24, 32, 24, 32)
        }
        val start = Button(this).apply {
            text = "Start screen capture"
            setOnClickListener { requestNotificationPermissionThenCapture() }
        }
        val stop = Button(this).apply {
            text = "Stop capture"
            setOnClickListener {
                stopService(Intent(this@MainActivity, ScreenCaptureService::class.java))
                status.text = "ChessMate AI\\n\\nCapture stopped."
            }
        }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(24, 24, 24, 24)
            addView(status)
            addView(start)
            addView(stop)
        })
    }

    private fun requestNotificationPermissionThenCapture() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), notificationRequestCode)
            return
        }
        launchScreenCapturePermission()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == notificationRequestCode) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                launchScreenCapturePermission()
            } else {
                status.text = "ChessMate AI\\n\\nPlease allow notifications for the capture status, then tap Start screen capture again."
            }
        }
    }

    private fun launchScreenCapturePermission() {
        val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        startActivityForResult(manager.createScreenCaptureIntent(), captureRequestCode)
    }

    @Deprecated("Kept for broad Android compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == captureRequestCode && resultCode == RESULT_OK && data != null) {
            val service = Intent(this, ScreenCaptureService::class.java).apply {
                putExtra(ScreenCaptureService.RESULT_CODE, resultCode)
                putExtra(ScreenCaptureService.RESULT_DATA, data)
            }
            startForegroundService(service)
            status.text = "ChessMate AI\\n\\nScreen capture permission accepted. Check the notification shade for the active capture notice."
        } else if (requestCode == captureRequestCode) {
            status.text = "ChessMate AI\\n\\nScreen capture was not started. Tap Start screen capture to try again."
        }
    }
}
