package com.dailyflow.app.data.database

import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import android.content.Context
import com.dailyflow.app.data.dao.*
import com.dailyflow.app.data.model.*
import net.sqlcipher.database.SQLiteDatabase
import net.sqlcipher.database.SupportFactory

@Database(
    entities = [Task::class, Note::class, Category::class, RecurringTemplate::class],
    version = 12,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class DailyFlowDatabase : RoomDatabase() {
    
    abstract fun taskDao(): TaskDao
    abstract fun noteDao(): NoteDao
    abstract fun categoryDao(): CategoryDao
    abstract fun recurringTemplateDao(): RecurringTemplateDao
    
    companion object {
        @Volatile
        private var INSTANCE: DailyFlowDatabase? = null
        
        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE categories ADD COLUMN isArchived INTEGER NOT NULL DEFAULT 0")
            }
        }
        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS recurring_templates (
                        id TEXT NOT NULL PRIMARY KEY,
                        title TEXT NOT NULL,
                        description TEXT,
                        categoryId TEXT,
                        priority TEXT NOT NULL,
                        startDateTime TEXT NOT NULL,
                        durationMinutes INTEGER NOT NULL,
                        recurrenceRule TEXT NOT NULL,
                        reminderEnabled INTEGER NOT NULL,
                        reminderMinutes INTEGER,
                        createdAt TEXT NOT NULL,
                        updatedAt TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                database.execSQL("ALTER TABLE tasks ADD COLUMN seriesId TEXT")
                database.execSQL("ALTER TABLE tasks ADD COLUMN isException INTEGER NOT NULL DEFAULT 0")
                database.execSQL("ALTER TABLE tasks ADD COLUMN originalStartDateTime TEXT")
                database.execSQL("ALTER TABLE tasks ADD COLUMN sequenceNumber INTEGER")
            }
        }
        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(database: SupportSQLiteDatabase) {
                if (!hasColumn(database, "notes", "isChecklist")) {
                    database.execSQL("ALTER TABLE notes ADD COLUMN isChecklist INTEGER NOT NULL DEFAULT 0")
                }
                if (!hasColumn(database, "notes", "checklistItems")) {
                    database.execSQL("ALTER TABLE notes ADD COLUMN checklistItems TEXT")
                }
            }
        }
        private val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(database: SupportSQLiteDatabase) {
                if (!hasColumn(database, "notes", "attachedFileUri")) {
                    database.execSQL("ALTER TABLE notes ADD COLUMN attachedFileUri TEXT")
                }
            }
        }
        private val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(database: SupportSQLiteDatabase) {
                if (!hasColumn(database, "tasks", "attachedFileUri")) {
                    database.execSQL("ALTER TABLE tasks ADD COLUMN attachedFileUri TEXT")
                }
            }
        }
        private val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(database: SupportSQLiteDatabase) {
                if (!hasColumn(database, "tasks", "externalCalendarId")) {
                    database.execSQL("ALTER TABLE tasks ADD COLUMN externalCalendarId INTEGER")
                }
                if (!hasColumn(database, "tasks", "externalCalendarEventId")) {
                    database.execSQL("ALTER TABLE tasks ADD COLUMN externalCalendarEventId INTEGER")
                }
            }
        }
        private val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(database: SupportSQLiteDatabase) {
                if (!hasColumn(database, "categories", "sortOrder")) {
                    database.execSQL("ALTER TABLE categories ADD COLUMN sortOrder INTEGER NOT NULL DEFAULT 0")
                }
                if (!hasColumn(database, "categories", "defaultCalendarId")) {
                    database.execSQL("ALTER TABLE categories ADD COLUMN defaultCalendarId INTEGER")
                }
                if (!hasColumn(database, "categories", "defaultDurationMinutes")) {
                    database.execSQL("ALTER TABLE categories ADD COLUMN defaultDurationMinutes INTEGER")
                }
                if (!hasColumn(database, "categories", "keywords")) {
                    database.execSQL("ALTER TABLE categories ADD COLUMN keywords TEXT")
                }
                if (!hasColumn(database, "tasks", "tags")) {
                    database.execSQL("ALTER TABLE tasks ADD COLUMN tags TEXT NOT NULL DEFAULT ''")
                }
                if (!hasColumn(database, "notes", "tags")) {
                    database.execSQL("ALTER TABLE notes ADD COLUMN tags TEXT NOT NULL DEFAULT ''")
                }
            }
        }
        private val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(database: SupportSQLiteDatabase) {
                if (!hasColumn(database, "tasks", "subtasks")) {
                    database.execSQL("ALTER TABLE tasks ADD COLUMN subtasks TEXT")
                }
                if (!hasColumn(database, "notes", "isPinned")) {
                    database.execSQL("ALTER TABLE notes ADD COLUMN isPinned INTEGER NOT NULL DEFAULT 0")
                }
            }
        }

        fun getDatabase(context: Context, passphrase: String): DailyFlowDatabase {
            return INSTANCE ?: synchronized(this) {
                val factory = SupportFactory(SQLiteDatabase.getBytes(passphrase.toCharArray()))
                
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    DailyFlowDatabase::class.java,
                    "dailyflow_database"
                )
                .addMigrations(MIGRATION_4_5)
                .addMigrations(MIGRATION_5_6)
                .addMigrations(MIGRATION_6_7)
                .addMigrations(MIGRATION_7_8)
                .addMigrations(MIGRATION_8_9)
                .addMigrations(MIGRATION_9_10)
                .addMigrations(MIGRATION_10_11)
                .addMigrations(MIGRATION_11_12)
                .openHelperFactory(factory)
                .fallbackToDestructiveMigration()
                .build()
                
                INSTANCE = instance
                instance
            }
        }

        private fun hasColumn(database: SupportSQLiteDatabase, table: String, column: String): Boolean {
            val cursor = database.query("PRAGMA table_info(`$table`)")
            cursor.use {
                val nameIndex = cursor.getColumnIndex("name")
                while (cursor.moveToNext()) {
                    if (nameIndex >= 0 && column.equals(cursor.getString(nameIndex), ignoreCase = true)) {
                        return true
                    }
                }
            }
            return false
        }
    }
}
