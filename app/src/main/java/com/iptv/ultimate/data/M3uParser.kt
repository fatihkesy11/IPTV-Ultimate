package com.iptv.ultimate.data

object M3uParser {
    fun parse(content: String): List<Channel> {
        val channels = mutableListOf<Channel>()
        var name = "Bilinmeyen kanal"
        var group = "Diğer"
        var logo: String? = null
        var tvgId: String? = null
        content.lineSequence().forEach { raw ->
            val line = raw.trim()
            if (line.startsWith("#EXTINF", true)) {
                name = line.substringAfter(',', "Bilinmeyen kanal").trim().ifBlank { "Bilinmeyen kanal" }
                group = Regex("""group-title="([^"]*)"""").find(line)?.groupValues?.get(1)?.ifBlank { "Diğer" } ?: "Diğer"
                logo = Regex("""tvg-logo="([^"]*)"""").find(line)?.groupValues?.get(1)?.ifBlank { null }
                tvgId = Regex("""tvg-id="([^"]*)"""").find(line)?.groupValues?.get(1)?.ifBlank { null }
            } else if (line.startsWith("http://") || line.startsWith("https://")) {
                channels += Channel("${channels.size}_${line.hashCode()}", name, line, group, logo, tvgId = tvgId)
                name = "Bilinmeyen kanal"; group = "Diğer"; logo = null; tvgId = null
            }
        }
        return channels
    }
}
