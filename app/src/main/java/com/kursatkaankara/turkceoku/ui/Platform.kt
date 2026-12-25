package com.kursatkaankara.turkceoku.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.net.toUri

fun Context.clipboardText(): String? =
    getSystemService(ClipboardManager::class.java).primaryClip
        ?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(this)?.toString()

fun Context.copyToClipboard(text: String) =
    getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Çeviri", text))

fun Context.openInBrowser(url: String) {
    if (!url.startsWith("https://") && !url.startsWith("http://")) return
    try {
        // Ayrı görevde açılmazsa tarayıcı bu uygulamanın üstünde kalır ve sonraki paylaşım bize ulaşmaz.
        startActivity(Intent(Intent.ACTION_VIEW, url.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(this, "Bağlantıyı açacak uygulama bulunamadı", Toast.LENGTH_SHORT).show()
    }
}
