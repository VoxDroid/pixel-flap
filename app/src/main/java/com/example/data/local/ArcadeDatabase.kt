package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        PlayerProfileEntity::class,
        RunRecordEntity::class,
        DailyRecordEntity::class,
        GhostReplayEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class ArcadeDatabase : RoomDatabase() {
    abstract fun arcadeDao(): ArcadeDao

    companion object {
        @Volatile
        private var instance: ArcadeDatabase? = null

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE player_profile ADD COLUMN ecoModeEnabled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE player_profile ADD COLUMN difficultyMode TEXT NOT NULL DEFAULT 'ARCADE'")
                db.execSQL("ALTER TABLE player_profile ADD COLUMN dashUpgradeLevel INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE player_profile ADD COLUMN powerUpgradeLevel INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE player_profile ADD COLUMN starterShieldUnlocked INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE player_profile ADD COLUMN bountyStageCsv TEXT NOT NULL DEFAULT '0,1,2'")
                db.execSQL("ALTER TABLE player_profile ADD COLUMN bountyProgressCsv TEXT NOT NULL DEFAULT '0,0,0'")
                db.execSQL("ALTER TABLE player_profile ADD COLUMN bountiesCompleted INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE run_records ADD COLUMN difficultyMode TEXT NOT NULL DEFAULT 'ARCADE'")
            }
        }

        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE player_profile ADD COLUMN bgmEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE player_profile ADD COLUMN diveUpgradeLevel INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE player_profile ADD COLUMN totalDiveBounces INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE run_records ADD COLUMN biomeReached TEXT NOT NULL DEFAULT 'SUNLIT_CITADEL'")
                db.execSQL("ALTER TABLE run_records ADD COLUMN isDailyRun INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE run_records ADD COLUMN diveBounces INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `daily_records` (
                        `dateKey` INTEGER NOT NULL,
                        `bestScore` INTEGER NOT NULL,
                        `medalName` TEXT NOT NULL,
                        `attempts` INTEGER NOT NULL,
                        `rewardClaimedTier` INTEGER NOT NULL,
                        PRIMARY KEY(`dateKey`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `ghost_replays` (
                        `trackId` TEXT NOT NULL,
                        `bestScore` INTEGER NOT NULL,
                        `skinId` TEXT NOT NULL,
                        `framesPayload` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`trackId`)
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): ArcadeDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ArcadeDatabase::class.java,
                    "pixel_flap_arcade.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
