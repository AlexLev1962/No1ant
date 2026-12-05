package com.antenna.radar.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "papers")
data class AntennaPaper(
    @PrimaryKey val id: String,
    val title: String,
    val authors: String,
    val year: Int,
    val source: String, // OpenAlex, arXiv, Crossref
    val venue: String,
    val doiUrl: String,
    val abstractText: String,
    val citedByCount: Int,
    // Extracted RF / Microwave parameters
    val frequencyBand: String = "Не указан",
    val gainDbi: String = "—",
    val vswrOrS11: String = "—",
    val substrate: String = "—",
    val antennaType: String = "Общая СВЧ",
    val aiSummary: String = "",
    val savedAtMillis: Long = System.currentTimeMillis()
)

data class YearlyCount(
    val year: Int,
    val count: Int
)
