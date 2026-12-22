package com.iptv.ultimate.data

data class Channel(
    val id: String,
    val name: String,
    val url: String,
    val group: String = "Diğer",
    val logo: String? = null,
    val mediaType: String = "live",
    val tvgId: String? = null
)
