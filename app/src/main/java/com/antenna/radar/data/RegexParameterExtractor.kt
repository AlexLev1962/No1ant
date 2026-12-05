package com.antenna.radar.data

import com.antenna.radar.model.AntennaPaper

object RegexParameterExtractor {

    private val freqRegex = Regex("""(\d+(?:\.\d+)?(?:\s*[-–to]+\s*\d+(?:\.\d+)?)?\s*(?:GHz|THz|MHz))""", RegexOption.IGNORE_CASE)
    private val gainRegex = Regex("""(\d+(?:\.\d+)?\s*dBi)""", RegexOption.IGNORE_CASE)
    private val s11Regex = Regex("""((?:S11|return loss|reflection coefficient)[^.;,]{0,20}-?\d+(?:\.\d+)?\s*dB|VSWR[^.;,]{0,15}\d+(?:\.\d+)?(?::1)?)""", RegexOption.IGNORE_CASE)
    private val substrateRegex = Regex("""(FR-?4|Rogers\s*(?:RT/?duroid\s*)?[\w\d.-]+|Taconic\s*[\w\d.-]+|PTFE|quartz|alumina|silicon|εr\s*=\s*\d+(?:\.\d+)?)""", RegexOption.IGNORE_CASE)

    fun enrich(paper: AntennaPaper): AntennaPaper {
        val text = "${paper.title}. ${paper.abstractText}"
        val freq = freqRegex.findAll(text).map { it.value.trim() }.distinct().take(2).joinToString(", ")
            .ifBlank { inferBandFromKeywords(text) }
        val gain = gainRegex.findAll(text).map { it.value.trim() }.distinct().take(2).joinToString(", ")
            .ifBlank { "—" }
        val s11 = s11Regex.find(text)?.value?.trim() ?: "—"
        val sub = substrateRegex.find(text)?.value?.trim() ?: "—"
        val type = inferType(text)

        return paper.copy(
            frequencyBand = freq,
            gainDbi = gain,
            vswrOrS11 = s11,
            substrate = sub,
            antennaType = type
        )
    }

    private fun inferBandFromKeywords(text: String): String {
        val lower = text.lowercase()
        return when {
            "thz" in lower || "terahertz" in lower -> "THz"
            "mmwave" in lower || "millimeter-wave" in lower || "millimeter wave" in lower -> "mmWave"
            "ka-band" in lower || "ka band" in lower -> "Ka-band (26.5–40 GHz)"
            "ku-band" in lower || "ku band" in lower -> "Ku-band (12–18 GHz)"
            "x-band" in lower || "x band" in lower -> "X-band (8–12 GHz)"
            "c-band" in lower || "c band" in lower -> "C-band (4–8 GHz)"
            "s-band" in lower || "s band" in lower -> "S-band (2–4 GHz)"
            else -> "Не указан"
        }
    }

    private fun inferType(text: String): String {
        val lower = text.lowercase()
        return when {
            "ris" in lower || "reconfigurable intelligent surface" in lower || "metasurface" in lower -> "Метаповерхность / RIS"
            "phased array" in lower || "beamforming" in lower -> "ФАР / Phased Array"
            "mimo" in lower -> "MIMO-антенна"
            "patch" in lower || "microstrip" in lower -> "Микрополосковая (Patch)"
            "horn" in lower || "waveguide" in lower || "siw" in lower -> "Рупорная / SIW"
            "slot" in lower -> "Щелевая (Slot)"
            "vivaldi" in lower -> "Вивальди"
            "dielectric resonator" in lower || "dra" in lower -> "Диэлектрическая (DRA)"
            else -> "СВЧ-антенна"
        }
    }
}
