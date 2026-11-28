package com.vd.bankvoice

import android.content.Context

class Prefs(c: Context) {
    private val p = c.getSharedPreferences("cfg", Context.MODE_PRIVATE)
    var enabled get() = p.getBoolean("enabled", true); set(v) = p.edit().putBoolean("enabled", v).apply()
    var readContent get() = p.getBoolean("content", true); set(v) = p.edit().putBoolean("content", v).apply()
    var readBalance get() = p.getBoolean("balance", false); set(v) = p.edit().putBoolean("balance", v).apply()
    var readDecrease get() = p.getBoolean("decrease", false); set(v) = p.edit().putBoolean("decrease", v).apply()
    var shortNumber get() = p.getBoolean("short", false); set(v) = p.edit().putBoolean("short", v).apply()
    var keyword get() = p.getString("kw", "biến động")!!; set(v) = p.edit().putString("kw", v).apply()
    var readBank get() = p.getBoolean("bank", true); set(v) = p.edit().putBoolean("bank", v).apply()
    var rate get() = p.getFloat("rate", 0.95f); set(v) = p.edit().putFloat("rate", v).apply()
    /** 0 = Tự động, 1 = Chỉ giọng máy, 2 = Giọng Google online */
    var engine get() = p.getInt("engine", 0); set(v) = p.edit().putInt("engine", v).apply()
}
