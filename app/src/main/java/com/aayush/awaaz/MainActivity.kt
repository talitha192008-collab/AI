package com.aayush.awaaz

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.text.InputType
import android.view.Gravity
import android.widget.*
import java.security.MessageDigest

// Admin panel ka password. NOTE: app ke andar likha password kabhi
// pura surakshit nahi hota — koi .apk khol kar isse nikal sakta hai.
// Thoda surakshit rakhna ho to isse aage server par rakhna padega.
private const val ADMIN_PASSWORD = "jaibajrangbali@07"
private const val PAYMENT_TO = "ayush.sharma798@fam"

class MainActivity : Activity() {
    private lateinit var status: TextView
    private var tts: TextToSpeech? = null
    private var unlocked = false
    private val prefs by lazy { getSharedPreferences("awaaz", MODE_PRIVATE) }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        tts = TextToSpeech(this) {}
        Commands.tts = tts
        Commands.onUnlockWord = { unlocked = true; runOnUiThread { home() }; true }
        Commands.onReply = { t -> runOnUiThread { if (::status.isInitialized) status.text = t } }
        listOf(Manifest.permission.READ_CONTACTS, Manifest.permission.RECORD_AUDIO,
            Manifest.permission.READ_CALL_LOG, Manifest.permission.WRITE_CALL_LOG).filter {
            checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED
        }.let { if (it.isNotEmpty()) requestPermissions(it.toTypedArray(), 1) }
    }

    override fun onStart() { super.onStart(); if (!unlocked) lockScreen() else startService(Intent(this, WakeService::class.java)) }
    override fun onDestroy() { tts?.shutdown(); super.onDestroy() }

    private fun box() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
        setPadding(64, 64, 64, 64); setBackgroundColor(Color.rgb(18, 24, 64))
    }
    private fun label(t: String, size: Float) = TextView(this).apply {
        text = t; textSize = size; gravity = Gravity.CENTER; setTextColor(Color.WHITE); setPadding(0, 20, 0, 20)
    }
    private fun round(t: String, size: Float, action: () -> Unit) = Button(this).apply {
        text = t; textSize = size; isAllCaps = false; setTextColor(Color.rgb(18, 24, 64))
        background = GradientDrawable().apply { cornerRadius = 999f; setColor(Color.rgb(255, 196, 61)) }
        setOnClickListener { action() }
    }
    private fun small(t: String, action: () -> Unit) = TextView(this).apply {
        text = t; setTextColor(Color.rgb(170, 180, 230)); textSize = 14f; gravity = Gravity.CENTER
        setPadding(0, 18, 0, 0); setOnClickListener { action() }
    }
    private fun hash(s: String) = MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }

    private fun lockScreen() {
        val saved = prefs.getString("pin", null)
        val pin = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            gravity = Gravity.CENTER; setTextColor(Color.WHITE); textSize = 28f
        }
        setContentView(box().apply {
            addView(label(if (saved == null) "Naya app PIN banao (4+ ank)" else "App PIN daalo ya \"Jarvis unlock karo\" bolo", 20f))
            addView(pin, -1, -2)
            addView(round("Kholo", 18f) {
                val v = pin.text.toString()
                if (v.length < 4) pin.error = "Kam se kam 4 ank"
                else if (saved != null && saved != hash(v)) pin.error = "Galat PIN"
                else if (saved == null) { prefs.edit().putString("pin", hash(v)).apply(); recordVoicePrint { unlocked = true; home() } }
                else { unlocked = true; home() }
            }, -1, -2)
        })
    }

    // Awaaz record karke uska "fingerprint" save karta hai, taaki baad me
    // "unlock karo" bolne par awaaz match ho sake.
    private fun recordVoicePrint(done: () -> Unit) {
        setContentView(box().apply { addView(label("Ab 2 second bolo:\n\"Mera naam hai\"", 20f)) })
        val rec = android.speech.SpeechRecognizer.createSpeechRecognizer(this)
        var sum = 0.0; var count = 0
        rec.setRecognitionListener(object : android.speech.RecognitionListener {
            override fun onReadyForSpeech(p: Bundle?) {}
            override fun onRmsChanged(v: Float) { sum += v; count++ }
            override fun onResults(b: Bundle) {
                val avg = if (count > 0) (sum / count) else 5.0
                prefs.edit().putString("voice_fp", VoiceGuard.fingerprint((avg * 10).toInt())).apply()
                rec.destroy(); done()
            }
            override fun onError(e: Int) { rec.destroy(); done() }
            override fun onBeginningOfSpeech() {}
            override fun onBufferReceived(b: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onPartialResults(b: Bundle?) {}
            override fun onEvent(e: Int, b: Bundle?) {}
        })
        rec.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN"))
    }

    private fun home() {
        startService(Intent(this, WakeService::class.java))
        status = label("\"Jarvis\" bolo, phir seedha command bolo. Mic dabana zaroori nahi.\nJaise: \"Jarvis Rahul ko call karo\"", 16f)
        setContentView(box().apply {
            addView(label("Jarvis", 40f))
            addView(status)
            addView(round("🎙️", 56f) { listen() }, 340, 340)
            val row = LinearLayout(this@MainActivity).apply { gravity = Gravity.CENTER }
            row.addView(small("Voice set karo") { voiceSetup() })
            row.addView(TextView(this@MainActivity).apply { text = "   " })
            row.addView(small("⚙ Admin") { adminLogin() })
            addView(row)
            addView(small("⏱ Time limit (Instagram/YouTube)") { limitScreen() })
        })
    }

    private fun listen() {
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN")
        try { startActivityForResult(i, 2) } catch (e: Exception) { status.text = "Is phone me voice service nahi mili" }
    }
    override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        super.onActivityResult(req, res, data)
        if (req == 2 && res == RESULT_OK)
            data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let { Commands.run(this, it) }
    }

    // Pehli voice free; 2+ voice ke liye payment screenshot -> admin approve karega
    private fun voiceSetup() {
        val extra = prefs.getInt("voices", 1)
        val list = ListView(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_list_item_1,
                listOf("Default (free)") + (2..extra).map { "Voice $it" } + listOf("+ Nayi voice (paid)"))
        }
        val dlg = AlertDialog(this)
        list.setOnItemClickListener { _, _, pos, _ ->
            if (pos == list.count - 1) {
                Toast.makeText(this, "₹499 pay karo $PAYMENT_TO par, phir screenshot bhejo — admin approve karega", Toast.LENGTH_LONG).show()
                prefs.edit().putBoolean("pending_voice", true).apply()
            }
            dlg.dismiss()
        }
        dlg.setView(list); dlg.setTitle("Voice chuno"); dlg.show()
    }

    private fun adminLogin() {
        val pass = EditText(this).apply { inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD; hint = "Admin password" }
        AlertDialog(this).apply {
            setTitle("⚠️ Sirf Admin ke liye")
            setView(pass)
            setButton(AlertDialog.BUTTON_POSITIVE, "Kholo") { _, _ ->
                if (pass.text.toString() == ADMIN_PASSWORD) adminPanel() else Toast.makeText(this@MainActivity, "Galat password", Toast.LENGTH_SHORT).show()
            }
            setButton(AlertDialog.BUTTON_NEGATIVE, "Band karo") { _, _ -> }
        }.show()
    }

    private fun limitScreen() {
        if (!Usage.hasPermission(this)) {
            Toast.makeText(this, "Settings me 'Awaaz' ko usage access do, phir wapas aao", Toast.LENGTH_LONG).show()
            Usage.askPermission(this); return
        }
        val msg = Usage.apps.entries.joinToString("\n\n") { (name, pkg) ->
            val today = Usage.minutesToday(this, pkg)
            val month = Usage.minutesLast30Days(this, pkg)
            val limit = prefs.getInt("limit_$pkg", 0)
            "$name:\nAaj ${today} min\nPichle 30 din ${month} min\nLimit: ${if (limit > 0) "$limit min/din" else "nahi lagi"}"
        }
        AlertDialog(this).apply {
            setTitle("Time dekha")
            setMessage(msg)
            setButton(AlertDialog.BUTTON_POSITIVE, "Limit lagao") { _, _ -> setLimitDialog() }
            setButton(AlertDialog.BUTTON_NEGATIVE, "Band karo") { _, _ -> }
        }.show()
    }

    private fun setLimitDialog() {
        val names = Usage.apps.keys.toList()
        val h = EditText(this).apply { hint = "Ghante"; inputType = InputType.TYPE_CLASS_NUMBER }
        val mnt = EditText(this).apply { hint = "Minute"; inputType = InputType.TYPE_CLASS_NUMBER }
        val sec = EditText(this).apply { hint = "Second"; inputType = InputType.TYPE_CLASS_NUMBER }
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; addView(h); addView(mnt); addView(sec) }
        AlertDialog(this).apply {
            setTitle("Kiski limit? (${names.joinToString(" / ")})")
            setView(box)
            setButton(AlertDialog.BUTTON_POSITIVE, "Instagram") { _, _ -> saveLimit("com.instagram.android", h, mnt, sec) }
            setButton(AlertDialog.BUTTON_NEGATIVE, "YouTube") { _, _ -> saveLimit("com.google.android.youtube", h, mnt, sec) }
        }.show()
    }
    private fun saveLimit(pkg: String, h: EditText, mnt: EditText, sec: EditText) {
        val total = (h.text.toString().toIntOrNull() ?: 0) * 60 + (mnt.text.toString().toIntOrNull() ?: 0) +
            (sec.text.toString().toIntOrNull() ?: 0) / 60
        prefs.edit().putInt("limit_$pkg", total).apply()
        startService(Intent(this, LimitCheckService::class.java))
        Toast.makeText(this, "Limit set: $total min/din", Toast.LENGTH_SHORT).show()
    }

    private fun adminPanel() {
        val pending = prefs.getBoolean("pending_voice", false)
        AlertDialog(this).apply {
            setTitle("Admin Panel")
            setMessage(if (pending) "1 payment approval pending (screenshot WhatsApp/email par check karo)" else "Koi pending approval nahi")
            setButton(AlertDialog.BUTTON_POSITIVE, if (pending) "Approve karo" else "Band karo") { _, _ ->
                if (pending) { prefs.edit().putBoolean("pending_voice", false).putInt("voices", prefs.getInt("voices", 1) + 1).apply()
                    Toast.makeText(this@MainActivity, "Voice approve ho gayi", Toast.LENGTH_SHORT).show() }
            }
        }.show()
    }
}
// NOTE: VoiceGuard.matches() ko lockScreen() ke "unlock karo" waale path me
// jodna hai jab voice-phrase record ho chuki ho — abhi wiring baaki hai.
