package fr.multinfc.cartes.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters

class Converters {
    @TypeConverter
    fun toCategory(value: String): CardCategory = CardCategory.valueOf(value)

    @TypeConverter
    fun fromCategory(value: CardCategory): String = value.name
}

@Database(
    entities = [BusinessCard::class, ReceivedCard::class],
    version = 1,
    exportSchema = false,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun cardDao(): CardDao

    companion object {
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "cartes.db")
                .build()
    }
}
