package com.babitta.music.core.database

import androidx.room.TypeConverter

class Converters {
    @TypeConverter
    fun fromFloatList(peaks: List<Float>): String =
        peaks.joinToString(separator = ",") { "%.3f".format(it) }

    @TypeConverter
    fun toFloatList(raw: String): List<Float> =
        if (raw.isBlank()) emptyList()
        else raw.split(",").mapNotNull { it.toFloatOrNull() }
}
