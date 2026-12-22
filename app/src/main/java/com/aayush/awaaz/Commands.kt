package com.aayush.awaaz

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.CallLog
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.speech.tts.TextToSpeech

// Jo bhi command samjhe, yahin se chalta hai — mic se ya "Jarvis" wake word se.
object Commands {
    var tts: TextToSpeech? = null
    var onUnlockWord: (() -> Boolean)? = null   // app PIN check karke app ka apna lock khole
    var onReply: ((String) -> Unit)? = null

    // "unlock" bola gaya ho to pehle voice-print match karo, tabhi onUnlockWord chale.
    fun tryUnlock(ctx: Context, rmsAvg: Int): Boolean {
        val prefs = ctx.getSharedPreferences("awaaz", Context.MODE_PRIVATE)
        val saved = prefs.getString("voice_fp", null)
        val ok = VoiceGuard.matches(saved, rmsAvg)
        onReply?.invoke(if (ok) "Awaaz match hui, app unlock ho gayi" else "Ye awaaz match nahi hui — PIN se kholo")
        if (ok) onUnlockWord?.invoke()
        return ok
    }

    fun run(ctx: Context, cmdIn: String) {
        val c = cmdIn.trim()
        val reply = { t: String -> onReply?.invoke(t); tts?.speak(t, TextToSpeech.QUEUE_FLUSH, null, "a") }
        var m: MatchResult?
        when {
            c.contains("history khali") || c.contains("call log khali") -> {
                try { ctx.contentResolver.delete(CallLog.Calls.CONTENT_URI, null, null); reply("Call history khali ho gayi") }
                catch (e: Exception) { reply("Call history delete nahi hui, permission check karo") }
            }
            c.contains("sms khali") -> reply("SMS delete nahi kar sakta — sirf Messages app aisa kar sakti hai Android ke rule ke mutabik")
            run { m = Regex("(.+?) (?:video )?search karo(?: aur| phir)? ?(.*)").find(c); m } != null -> {
                val (q) = m!!.destructured
                ctx.startActivity(Intent(Intent.ACTION_VIEW,
                    Uri.parse("https://www.youtube.com/results?search_query=" + Uri.encode(q))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                reply("$q search kar raha hoon")
            }
            run { m = Regex("(.+?) ko (.*?)(?:message|msg|sms)(.*)").find(c); m } != null -> {
                val (name, kind, rest) = m!!.destructured
                val custom = rest.substringAfter(" ki ", "").trim()
                val text = when {
                    custom.isNotEmpty() -> custom
                    "lamba" in kind || "long" in kind -> "Namaste! Kaise ho? Kaafi time se baat nahi hui, socha haal chaal pooch loon."
                    else -> "Hi, kaise ho?"
                }
                number(ctx, name)?.let {
                    reply("Message taiyaar, Send dabao")
                    ctx.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + Uri.encode(it)))
                        .putExtra("sms_body", text).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                } ?: reply("$name contact me nahi mila")
            }
            run { m = Regex("(.+?) ko (?:call|phone)").find(c); m } != null -> {
                val name = m!!.groupValues[1]
                number(ctx, name)?.let {
                    ctx.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(it))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                } ?: reply("$name contact me nahi mila")
            }
            run { m = Regex("(?:open (.+)|(.+?) (?:kholo|khol do|open))").find(c); m } != null -> {
                val name = (m!!.groupValues[1].ifEmpty { m!!.groupValues[2] }).trim()
                val pm = ctx.packageManager
                val main = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                val app = pm.queryIntentActivities(main, 0).firstOrNull { it.loadLabel(pm).toString().equals(name, true) }
                val launch = app?.let { pm.getLaunchIntentForPackage(it.activityInfo.packageName) }
                if (launch != null) ctx.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) else reply("$name app nahi mili")
            }
            else -> reply("Samajh nahi aaya: $c")
        }
    }

    private fun number(ctx: Context, name: String): String? {
        ctx.contentResolver.query(Phone.CONTENT_URI, arrayOf(Phone.NUMBER),
            "${Phone.DISPLAY_NAME} = ? COLLATE NOCASE", arrayOf(name.trim()), null)?.use {
            if (it.moveToFirst()) return it.getString(0)
        }
        return null
    }
}
