package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface VaultApkDao {
    @Query("SELECT * FROM vault_apks ORDER BY importedAt DESC")
    fun observeAll(): Flow<List<VaultApkEntity>>

    @Query("SELECT * FROM vault_apks ORDER BY importedAt DESC")
    suspend fun getAll(): List<VaultApkEntity>

    @Query("SELECT * FROM vault_apks WHERE id = :id LIMIT 1")
    fun observeById(id: Long): Flow<VaultApkEntity?>

    @Query("SELECT * FROM vault_apks WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): VaultApkEntity?

    @Query("SELECT * FROM vault_apks WHERE sha256Hash = :hash LIMIT 1")
    suspend fun getBySha256(hash: String): VaultApkEntity?

    @Query("SELECT * FROM vault_apks WHERE packageName = :packageName ORDER BY versionCode DESC")
    suspend fun getByPackageName(packageName: String): List<VaultApkEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: VaultApkEntity): Long

    @Update
    suspend fun update(entity: VaultApkEntity)

    @Query("DELETE FROM vault_apks WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("UPDATE vault_apks SET lastOpenedAt = :timestamp WHERE id = :id")
    suspend fun updateLastOpened(id: Long, timestamp: Long)

    @Query("UPDATE vault_apks SET displayModeOverride = :mode WHERE id = :id")
    suspend fun updateDisplayModeOverride(id: Long, mode: String?)

    @Query("UPDATE vault_apks SET executionMode = :mode WHERE id = :id")
    suspend fun updateExecutionMode(id: Long, mode: String)

    @Query("UPDATE vault_apks SET category = :category WHERE id = :id")
    suspend fun updateCategory(id: Long, category: String)

    @Query("UPDATE vault_apks SET integrityValid = :valid, lastVerifiedAt = :timestamp WHERE id = :id")
    suspend fun updateIntegrity(id: Long, valid: Boolean, timestamp: Long)

    @Query(
        "UPDATE vault_apks SET installedStatus = :status, installedVersionName = :installedVersionName, " +
            "installedVersionCode = :installedVersionCode, installedCertSha256 = :installedCert WHERE id = :id"
    )
    suspend fun updateInstalledState(
        id: Long,
        status: String,
        installedVersionName: String?,
        installedVersionCode: Long?,
        installedCert: String?,
    )
}

@Dao
interface InstallHistoryDao {
    @Query("SELECT * FROM install_history ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<InstallHistoryEntity>>

    @Query("SELECT * FROM install_history WHERE packageName = :packageName ORDER BY timestamp DESC")
    fun observeForPackage(packageName: String): Flow<List<InstallHistoryEntity>>

    @Query("SELECT * FROM install_history ORDER BY timestamp DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<InstallHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: InstallHistoryEntity): Long

    @Query("DELETE FROM install_history")
    suspend fun clearAll()
}

@Dao
interface VirtualProfileDao {
    @Query("SELECT * FROM virtual_profiles ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<VirtualProfileEntity>>

    @Query("SELECT * FROM virtual_profiles WHERE packageName = :packageName LIMIT 1")
    suspend fun getByPackage(packageName: String): VirtualProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: VirtualProfileEntity)

    @Query("DELETE FROM virtual_profiles WHERE packageName = :packageName")
    suspend fun deleteByPackage(packageName: String)
}
