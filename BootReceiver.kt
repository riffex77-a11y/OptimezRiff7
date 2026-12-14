package com.optimez.riff

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val a = i.action
        if (a != Intent.ACTION_BOOT_COMPLETED && a != Intent.ACTION_MY_PACKAGE_REPLACED) return
        if (Store.bool(c, "auto") && Act.hasSecure(c)) {
            if (Store.bool(c, "opt")) Act.anim(c, true)
            Act.touch(c, Store.int(c, "tp", 0))
        }
        // Game Space: nyalakan lagi otomatis; kalau izin hilang, kirim pemberitahuan pemulihan.
        if (GS.enabled(c)) GS.ensure(c)
    }
}
