package com.example.congluong.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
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

@Entity(tableName = "debt_records")
data class DebtRecordEntity(
  @PrimaryKey val id: String,
  val direction: String,
  val counterpartyName: String,
  val principalAmount: Long,
  val createdDate: String,
  val dueDate: String?,
  val reminderEnabled: Boolean,
  val reminderHour: Int,
  val reminderMinute: Int,
  val reminderDaysBefore: Int,
  val note: String,
  val isSettledOverride: Boolean,
  val updatedAtMillis: Long,
)

@Entity(
  tableName = "debt_payments",
  foreignKeys = [
    ForeignKey(
      entity = DebtRecordEntity::class,
      parentColumns = ["id"],
      childColumns = ["debtId"],
      onDelete = ForeignKey.CASCADE,
    ),
  ],
  indices = [Index(value = ["debtId"])],
)
data class DebtPaymentEntity(
  @PrimaryKey val id: String,
  val debtId: String,
  val amount: Long,
  val paidDate: String,
  val note: String,
  val createdAtMillis: Long,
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

@Dao
interface DebtDao {
  @Query("SELECT * FROM debt_records ORDER BY updatedAtMillis DESC")
  fun observeAllDebts(): Flow<List<DebtRecordEntity>>

  @Query("SELECT * FROM debt_records ORDER BY updatedAtMillis DESC")
  suspend fun getAllDebtsOnce(): List<DebtRecordEntity>

  @Query("SELECT * FROM debt_records WHERE id = :id LIMIT 1")
  suspend fun getDebtByIdOnce(id: String): DebtRecordEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertDebt(entity: DebtRecordEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertDebts(entities: List<DebtRecordEntity>)

  @Query("DELETE FROM debt_records WHERE id = :id")
  suspend fun deleteDebtById(id: String)

  @Query("DELETE FROM debt_records")
  suspend fun deleteAllDebts()

  @Query("SELECT * FROM debt_payments ORDER BY paidDate DESC, createdAtMillis DESC")
  fun observeAllPayments(): Flow<List<DebtPaymentEntity>>

  @Query("SELECT * FROM debt_payments ORDER BY paidDate DESC, createdAtMillis DESC")
  suspend fun getAllPaymentsOnce(): List<DebtPaymentEntity>

  @Query("SELECT * FROM debt_payments WHERE debtId = :debtId ORDER BY paidDate DESC, createdAtMillis DESC")
  suspend fun getPaymentsForDebtOnce(debtId: String): List<DebtPaymentEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertPayment(entity: DebtPaymentEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertPayments(entities: List<DebtPaymentEntity>)

  @Query("DELETE FROM debt_payments WHERE id = :id")
  suspend fun deletePaymentById(id: String)

  @Query("DELETE FROM debt_payments")
  suspend fun deleteAllPayments()
}

@Database(
  entities = [
    AttendanceEntity::class,
    PayrollOverrideEntity::class,
    HolidayOverrideEntity::class,
    DebtRecordEntity::class,
    DebtPaymentEntity::class,
  ],
  version = 2,
  exportSchema = false,
)
abstract class CongLuongDatabase : RoomDatabase() {
  abstract fun attendanceDao(): AttendanceDao

  abstract fun payrollOverrideDao(): PayrollOverrideDao

  abstract fun holidayOverrideDao(): HolidayOverrideDao

  abstract fun debtDao(): DebtDao

  @Transaction
  open suspend fun replaceAllData(
    attendance: List<AttendanceEntity>,
    payrollOverrides: List<PayrollOverrideEntity>,
    holidayOverrides: List<HolidayOverrideEntity>,
    debts: List<DebtRecordEntity> = emptyList(),
    debtPayments: List<DebtPaymentEntity> = emptyList(),
  ) {
    attendanceDao().deleteAll()
    payrollOverrideDao().deleteAll()
    holidayOverrideDao().deleteAll()
    debtDao().deleteAllPayments()
    debtDao().deleteAllDebts()
    if (attendance.isNotEmpty()) attendanceDao().upsertAll(attendance)
    if (payrollOverrides.isNotEmpty()) payrollOverrideDao().upsertAll(payrollOverrides)
    if (holidayOverrides.isNotEmpty()) holidayOverrideDao().upsertAll(holidayOverrides)
    if (debts.isNotEmpty()) debtDao().upsertDebts(debts)
    val debtIds = debts.map { it.id }.toSet()
    val validPayments = debtPayments.filter { it.debtId in debtIds }
    if (validPayments.isNotEmpty()) debtDao().upsertPayments(validPayments)
  }

  companion object {
    @Volatile private var instance: CongLuongDatabase? = null

    val MIGRATION_1_2: Migration =
      object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `debt_records` (
              `id` TEXT NOT NULL,
              `direction` TEXT NOT NULL,
              `counterpartyName` TEXT NOT NULL,
              `principalAmount` INTEGER NOT NULL,
              `createdDate` TEXT NOT NULL,
              `dueDate` TEXT,
              `reminderEnabled` INTEGER NOT NULL,
              `reminderHour` INTEGER NOT NULL,
              `reminderMinute` INTEGER NOT NULL,
              `reminderDaysBefore` INTEGER NOT NULL,
              `note` TEXT NOT NULL,
              `isSettledOverride` INTEGER NOT NULL,
              `updatedAtMillis` INTEGER NOT NULL,
              PRIMARY KEY(`id`)
            )
            """.trimIndent()
          )
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `debt_payments` (
              `id` TEXT NOT NULL,
              `debtId` TEXT NOT NULL,
              `amount` INTEGER NOT NULL,
              `paidDate` TEXT NOT NULL,
              `note` TEXT NOT NULL,
              `createdAtMillis` INTEGER NOT NULL,
              PRIMARY KEY(`id`),
              FOREIGN KEY(`debtId`) REFERENCES `debt_records`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent()
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_debt_payments_debtId` ON `debt_payments` (`debtId`)"
          )
        }
      }

    fun getInstance(context: Context): CongLuongDatabase =
      instance
        ?: synchronized(this) {
          instance
            ?: Room.databaseBuilder(
              context.applicationContext,
              CongLuongDatabase::class.java,
              "congluong.db",
            )
              .addMigrations(MIGRATION_1_2)
              .fallbackToDestructiveMigration()
              .build()
              .also { instance = it }
        }
  }
}
