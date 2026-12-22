package com.aayush.awaaz

import android.app.*
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

// Hamesha sunta rehta hai. Note: Android battery-saving ki wajah se
// isse kabhi-kabhi phone khud rok sakta hai — ye sabhi phones me
// 100% bharosemand nahi hai, Android ki limit hai, bug nahi.
class WakeService : Service() {
    private var rec: SpeechRecognizer? = null
    private var rmsSum = 0.0
    private var rmsCount = 0
    override fun onBind(i: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val ch = "awaaz"
        if (Build.VERSION.SDK_INT >= 26) {
            val mgr = getSystemService(NotificationManager::class.java)
            mgr.createNotificationChannel(NotificationChannel(ch, "Awaaz sun raha hai", NotificationManager.IMPORTANCE_LOW))
        }
        val n = Notification.Builder(this, ch).setContentTitle("Jarvis sun raha hai")
            .setContentText("\"Jarvis\" bolo").setSmallIcon(android.R.drawable.ic_btn_speak_now).build()
        startForeground(1, n)
        startListening()
    }

    private fun startListening() {
        rec?.destroy()
        rec = SpeechRecognizer.createSpeechRecognizer(this).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(p: Bundle?) { rmsSum = 0.0; rmsCount = 0 }
                override fun onRmsChanged(v: Float) { rmsSum += v; rmsCount++ }
                override fun onResults(b: Bundle) {
                    b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.let {
                        val c = it.lowercase()
                        if ("jarvis" in c) {
                            val rest = c.substringAfter("jarvis").trim()
                            val avgRms = if (rmsCount > 0) (rmsSum / rmsCount) else 0.0
                            if (rest.contains("unlock")) Commands.tryUnlock(this@WakeService, (avgRms * 10).toInt())
                            else Commands.run(this@WakeService, rest)
                        }
                    }
                    startListening()
                }
                override fun onError(e: Int) { startListening() }
                override fun onBeginningOfSpeech() {}
                override fun onBufferReceived(b: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onPartialResults(b: Bundle?) {}
                override fun onEvent(e: Int, b: Bundle?) {}
            })
            startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN"))
        }
    }
    override fun onDestroy() { rec?.destroy(); super.onDestroy() }
}
