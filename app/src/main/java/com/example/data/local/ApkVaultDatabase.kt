package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        VaultApkEntity::class,
        InstallHistoryEntity::class,
        VirtualProfileEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class ApkVaultDatabase : RoomDatabase() {
    abstract fun vaultApkDao(): VaultApkDao
    abstract fun installHistoryDao(): InstallHistoryDao
    abstract fun virtualProfileDao(): VirtualProfileDao

    companion object {
        const val DB_NAME = "apk_vault.db"

        @Volatile
        private var INSTANCE: ApkVaultDatabase? = null

        fun getInstance(context: Context): ApkVaultDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ApkVaultDatabase::class.java,
                    DB_NAME,
                ).build().also { INSTANCE = it }
            }
        }
    }
}
