package com.adel.proyek385

data class Report(
    var id: String = "",
    val lokasi: String = "",
    val jenisSampah: String = "",
    val deskripsi: String = "",
    val imageUrl: String = "",
    val timestamp: Long = 0,
    val status: String = ""
)
