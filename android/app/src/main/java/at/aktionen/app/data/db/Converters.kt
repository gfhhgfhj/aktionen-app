package at.aktionen.app.data.db

import androidx.room.TypeConverter
import at.aktionen.app.data.model.DataJson
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer

class Converters {
    private val stringList = ListSerializer(String.serializer())

    @TypeConverter
    fun fromStringList(value: List<String>): String = DataJson.encodeToString(stringList, value)

    @TypeConverter
    fun toStringList(value: String): List<String> =
        if (value.isBlank()) emptyList() else DataJson.decodeFromString(stringList, value)
}
