package com.akira.island.ui

import android.app.Activity
import android.os.Bundle
import android.widget.Toast
import com.akira.island.service.IslandService

/** Dibuka Android saat tombol asisten ditekan lama: tampilkan Siri lalu langsung tutup. */
class AssistActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!IslandService.showSiri()) {
            Toast.makeText(this, "Aktifkan dulu layanan aksesibilitas Hoisly.", Toast.LENGTH_LONG).show()
        }
        finish()
    }
}
