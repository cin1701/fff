package com.example.congluong.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "attendance_days")
data class AttendanceEntity(
  @PrimaryKey val date: String, // YYYY-MM-DD
  val shift: String,
  val workUnits: Double,
  val otHours: Double,
  val sundayHours: Double,
  val holidayHours: Double,
  val leaveCode: String?,
  val note: String,
)

@Entity(tableName = "payroll_overrides")
data class PayrollOverrideEntity(
  @PrimaryKey val monthKey: String, // YYYY-MM
  val overridesJson: String,
)

@Entity(tableName = "holiday_overrides")
data class HolidayOverrideEntity(
  @PrimaryKey val date: String, // YYYY-MM-DD
  val name: String,
  val isRemoved: Boolean,
)

@Dao
interface AttendanceDao {
  @Query("SELECT * FROM attendance_days ORDER BY date ASC")
  fun observeAll(): Flow<List<AttendanceEntity>>

  @Query("SELECT * FROM attendance_days ORDER BY date ASC")
  suspend fun getAllOnce(): List<AttendanceEntity>

  @Query("SELECT * FROM attendance_days WHERE date = :date LIMIT 1")
  suspend fun getByDateOnce(date: String): AttendanceEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(entity: AttendanceEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertAll(entities: List<AttendanceEntity>)

  @Query("DELETE FROM attendance_days WHERE date = :date")
  suspend fun deleteByDate(date: String)

  @Query("DELETE FROM attendance_days")
  suspend fun deleteAll()
}

@Dao
interface PayrollOverrideDao {
  @Query("SELECT * FROM payroll_overrides")
  fun observeAll(): Flow<List<PayrollOverrideEntity>>

  @Query("SELECT * FROM payroll_overrides")
  suspend fun getAllOnce(): List<PayrollOverrideEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(entity: PayrollOverrideEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertAll(entities: List<PayrollOverrideEntity>)

  @Query("DELETE FROM payroll_overrides WHERE monthKey = :monthKey")
  suspend fun deleteByMonth(monthKey: String)

  @Query("DELETE FROM payroll_overrides")
  suspend fun deleteAll()
}

@Dao
interface HolidayOverrideDao {
  @Query("SELECT * FROM holiday_overrides ORDER BY date ASC")
  fun observeAll(): Flow<List<HolidayOverrideEntity>>

  @Query("SELECT * FROM holiday_overrides ORDER BY date ASC")
  suspend fun getAllOnce(): List<HolidayOverrideEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(entity: HolidayOverrideEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertAll(entities: List<HolidayOverrideEntity>)

  @Query("DELETE FROM holiday_overrides WHERE date = :date")
  suspend fun deleteByDate(date: String)

  @Query("DELETE FROM holiday_overrides")
  suspend fun deleteAll()
}

@Database(
  entities = [
    AttendanceEntity::class,
    PayrollOverrideEntity::class,
    HolidayOverrideEntity::class,
  ],
  version = 1,
  exportSchema = false,
)
abstract class CongLuongDatabase : RoomDatabase() {
  abstract fun attendanceDao(): AttendanceDao

  abstract fun payrollOverrideDao(): PayrollOverrideDao

  abstract fun holidayOverrideDao(): HolidayOverrideDao

  @Transaction
  open suspend fun replaceAllData(
    attendance: List<AttendanceEntity>,
    payrollOverrides: List<PayrollOverrideEntity>,
    holidayOverrides: List<HolidayOverrideEntity>,
  ) {
    attendanceDao().deleteAll()
    payrollOverrideDao().deleteAll()
    holidayOverrideDao().deleteAll()
    if (attendance.isNotEmpty()) attendanceDao().upsertAll(attendance)
    if (payrollOverrides.isNotEmpty()) payrollOverrideDao().upsertAll(payrollOverrides)
    if (holidayOverrides.isNotEmpty()) holidayOverrideDao().upsertAll(holidayOverrides)
  }

  companion object {
    @Volatile private var instance: CongLuongDatabase? = null

    fun getInstance(context: Context): CongLuongDatabase =
      instance
        ?: synchronized(this) {
          instance
            ?: Room.databaseBuilder(
              context.applicationContext,
              CongLuongDatabase::class.java,
              "congluong.db",
            )
              .fallbackToDestructiveMigration()
              .build()
              .also { instance = it }
        }
  }
}
