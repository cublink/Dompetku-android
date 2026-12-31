package com.cublink.dompetku.util

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Status sembunyikan total saldo, dipakai bersama Beranda dan menu Aset. Disimpan di HP ini saja. */
object BalancePrivacy {
    var hidden by mutableStateOf(false)
        private set

    private fun prefs(context: Context) = context.getSharedPreferences("asset_view", Context.MODE_PRIVATE)

    fun load(context: Context) {
        hidden = prefs(context).getBoolean("hidden", false)
    }

    fun toggle(context: Context) {
        hidden = !hidden
        prefs(context).edit().putBoolean("hidden", hidden).apply()
    }
}
