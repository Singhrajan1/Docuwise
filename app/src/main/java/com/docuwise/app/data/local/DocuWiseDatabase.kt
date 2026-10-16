package com.docuwise.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import com.docuwise.app.data.model.BinItemEntity
import com.docuwise.app.data.model.DocumentCategory
import com.docuwise.app.data.model.DocumentEntity
import com.docuwise.app.data.model.DocumentFormat
import com.docuwise.app.data.model.DuplicateGroupEntity
import com.docuwise.app.data.model.DuplicateType
import com.docuwise.app.data.model.FileRevisionEntity
import com.docuwise.app.data.model.SearchFeedbackEntity

class Converters {
    @TypeConverter
    fun fromFormat(format: DocumentFormat?): String = (format ?: DocumentFormat.OTHER).name

    @TypeConverter
    fun toFormat(name: String?): DocumentFormat = if (name != null) {
        try {
            DocumentFormat.valueOf(name)
        } catch (_: Exception) {
            DocumentFormat.OTHER
        }
    } else DocumentFormat.OTHER

    @TypeConverter
    fun fromCategory(category: DocumentCategory?): String = (category ?: DocumentCategory.GENERAL).name

    @TypeConverter
    fun toCategory(name: String?): DocumentCategory = if (name != null) {
        try {
            DocumentCategory.valueOf(name)
        } catch (_: Exception) {
            DocumentCategory.GENERAL
        }
    } else DocumentCategory.GENERAL

    @TypeConverter
    fun fromDuplicateType(type: DuplicateType?): String = (type ?: DuplicateType.EXACT).name

    @TypeConverter
    fun toDuplicateType(name: String?): DuplicateType = if (name != null) {
        try {
            DuplicateType.valueOf(name)
        } catch (_: Exception) {
            DuplicateType.EXACT
        }
    } else DuplicateType.EXACT
}

@Database(
    entities = [
        DocumentEntity::class,
        DuplicateGroupEntity::class,
        BinItemEntity::class,
        FileRevisionEntity::class,
        SearchFeedbackEntity::class
    ],
    version = 2,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class DocuWiseDatabase : RoomDatabase() {

    abstract fun documentDao(): DocumentDao
    abstract fun binDao(): BinDao
    abstract fun searchFeedbackDao(): SearchFeedbackDao

    companion object {
        @Volatile
        private var INSTANCE: DocuWiseDatabase? = null

        fun getDatabase(context: Context): DocuWiseDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    DocuWiseDatabase::class.java,
                    "docuwise_database"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
