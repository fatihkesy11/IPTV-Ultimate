package com.iptv.ultimate.data

object M3uParser {
    private val attributePattern = Regex("""([\\w-]+)\\s*=\\s*"([^"]*)"""")

    fun parse(content: String): List<Channel> {
        val channels = mutableListOf<Channel>()
        var name = "Bilinmeyen kanal"
        var group = "Diğer"
        var logo: String? = null
        var tvgId: String? = null
        var tvgName: String? = null

        content.lineSequence().forEach { raw ->
            val line = raw.trim().removePrefix("\uFEFF")
            when {
                line.startsWith("#EXTINF", ignoreCase = true) -> {
                    val attributes = attributePattern.findAll(line)
                        .associate { it.groupValues[1].lowercase(Locale.ROOT) to it.groupValues[2].trim() }
                    val displayName = line.substringAfter(',', "").trim()
                    name = displayName.ifBlank { attributes["tvg-name"].orEmpty() }
                        .ifBlank { attributes["tvg-id"].orEmpty() }
                        .ifBlank { "Bilinmeyen kanal" }
                    group = attributes["group-title"].orEmpty().ifBlank { "Diğer" }
                    logo = attributes["tvg-logo"]?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
                    tvgId = attributes["tvg-id"]?.takeIf { it.isNotBlank() }
                    tvgName = attributes["tvg-name"]?.takeIf { it.isNotBlank() }
                }
                line.startsWith("#EXTGRP:", ignoreCase = true) -> {
                    group = line.substringAfter(':').trim().ifBlank { group }
                }
                line.startsWith("http://", ignoreCase = true) || line.startsWith("https://", ignoreCase = true) -> {
                    channels += Channel(
                        id = "${channels.size}_${line.hashCode()}",
                        name = name,
                        url = line,
                        group = group,
                        logo = logo,
                        tvgId = tvgId
                    )
                    name = "Bilinmeyen kanal"
                    group = "Diğer"
                    logo = null
                    tvgId = null
                    tvgName = null
                }
            }
        }
        return channels
    }
}
