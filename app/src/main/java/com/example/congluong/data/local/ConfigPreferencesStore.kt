package com.example.congluong.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.congluong.domain.model.GeneralConfig
import com.example.congluong.domain.model.SalaryConfig
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.configDataStore by preferencesDataStore(name = "congluong_config")

class ConfigPreferencesStore(
  private val context: Context,
) {
  private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
  private val generalAdapter = moshi.adapter(GeneralConfig::class.java)
  private val salaryAdapter = moshi.adapter(SalaryConfig::class.java)

  private object Keys {
    val SCHEMA_VERSION = intPreferencesKey("schema_version")
    val GENERAL_CONFIG = stringPreferencesKey("general_config_json")
    val SALARY_CONFIG = stringPreferencesKey("salary_config_json")
  }

  val generalConfigFlow: Flow<GeneralConfig> =
    context.configDataStore.data
      .catch { emit(androidx.datastore.preferences.core.emptyPreferences()) }
      .map { prefs ->
        val raw = prefs[Keys.GENERAL_CONFIG]
        if (raw.isNullOrBlank()) {
          GeneralConfig()
        } else {
          runCatching { generalAdapter.fromJson(raw) }.getOrNull() ?: GeneralConfig()
        }
      }

  val salaryConfigFlow: Flow<SalaryConfig> =
    context.configDataStore.data
      .catch { emit(androidx.datastore.preferences.core.emptyPreferences()) }
      .map { prefs ->
        val raw = prefs[Keys.SALARY_CONFIG]
        if (raw.isNullOrBlank()) {
          SalaryConfig()
        } else {
          runCatching { salaryAdapter.fromJson(raw) }.getOrNull() ?: SalaryConfig()
        }
      }

  suspend fun saveGeneralConfig(config: GeneralConfig) {
    context.configDataStore.edit { prefs ->
      prefs[Keys.SCHEMA_VERSION] = CURRENT_SCHEMA_VERSION
      prefs[Keys.GENERAL_CONFIG] = generalAdapter.toJson(config)
    }
  }

  suspend fun saveSalaryConfig(config: SalaryConfig) {
    context.configDataStore.edit { prefs ->
      prefs[Keys.SCHEMA_VERSION] = CURRENT_SCHEMA_VERSION
      prefs[Keys.SALARY_CONFIG] = salaryAdapter.toJson(config)
    }
  }

  companion object {
    const val CURRENT_SCHEMA_VERSION = 2
  }
}
