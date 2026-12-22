package com.iptv.ultimate.data

data class SeriesItem(
    val id: String,
    val name: String,
    val category: String,
    val cover: String?,
    val server: String,
    val username: String,
    val password: String
)
