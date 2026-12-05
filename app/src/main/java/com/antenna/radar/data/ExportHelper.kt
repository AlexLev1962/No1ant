package com.antenna.radar.data

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.antenna.radar.model.AntennaPaper
import java.io.File

object ExportHelper {

    fun exportCsv(context: Context, papers: List<AntennaPaper>) {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "microwave_antennas_export.csv")
        val sb = StringBuilder()
        sb.appendLine("Year,Source,Title,Type,FrequencyBand,Gain_dBi,VSWR_S11,Substrate,Citations,DOI_URL,AI_Summary")
        for (p in papers) {
            sb.appendLine(
                listOf(
                    p.year.toString(),
                    csvEscape(p.source),
                    csvEscape(p.title),
                    csvEscape(p.antennaType),
                    csvEscape(p.frequencyBand),
                    csvEscape(p.gainDbi),
                    csvEscape(p.vswrOrS11),
                    csvEscape(p.substrate),
                    p.citedByCount.toString(),
                    csvEscape(p.doiUrl),
                    csvEscape(p.aiSummary)
                ).joinToString(",")
            )
        }
        file.writeText(sb.toString(), Charsets.UTF_8)
        shareFile(context, file, "text/csv", "Экспорт таблицы СВЧ-антенн (CSV)")
    }

    fun exportMarkdownForNotebook(context: Context, papers: List<AntennaPaper>) {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "microwave_antennas_notebooklm.md")
        val sb = StringBuilder()
        sb.appendLine("# База публикаций по СВЧ-антеннам")
        sb.appendLine()
        for (p in papers) {
            sb.appendLine("## ${p.title} (${p.year})")
            sb.appendLine("- **Источник:** ${p.source} | ${p.venue} | Цитирований: ${p.citedByCount}")
            sb.appendLine("- **Тип:** ${p.antennaType}")
            sb.appendLine("- **Диапазон:** ${p.frequencyBand} | **КУ:** ${p.gainDbi} | **КСВН/S11:** ${p.vswrOrS11} | **Подложка:** ${p.substrate}")
            if (p.doiUrl.isNotBlank()) sb.appendLine("- **Ссылка:** ${p.doiUrl}")
            if (p.aiSummary.isNotBlank()) sb.appendLine("- **Вывод AI:** ${p.aiSummary}")
            if (p.abstractText.isNotBlank()) sb.appendLine("\n${p.abstractText}\n")
            sb.appendLine()
        }
        file.writeText(sb.toString(), Charsets.UTF_8)
        shareFile(context, file, "text/markdown", "Экспорт для NotebookLM (Markdown)")
    }

    private fun shareFile(context: Context, file: File, mime: String, title: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun csvEscape(value: String): String {
       val clean = value.replace("\"", "\"\"").replace("\n", " ")
     return "\"$clean\""
    }
}
