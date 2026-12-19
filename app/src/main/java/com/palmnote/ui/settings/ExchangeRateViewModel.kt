package com.palmnote.ui.settings

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.palmnote.app.R
import com.palmnote.data.datastore.PreferencesManager
import com.palmnote.data.db.entity.ExchangeRate
import com.palmnote.data.repository.ExchangeRateRepository
import com.palmnote.domain.model.CurrencyMeta
import com.palmnote.domain.util.ExchangeRateResolver
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class CurrencySettingsState(
    val baseCurrency: String = "CNY",
    val rates: List<ExchangeRate> = emptyList(),
    val autoUpdate: Boolean = false,
    val intervalDays: Int = PreferencesManager.DEFAULT_EXCHANGE_RATE_INTERVAL_DAYS,
    val lastUpdatedAt: Long = 0L,
    val updating: Boolean = false,
    val notice: String? = null,
    val error: String? = null
)

@HiltViewModel
class ExchangeRateViewModel @Inject constructor(
    private val repository: ExchangeRateRepository,
    private val preferencesManager: PreferencesManager,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val _state = MutableStateFlow(CurrencySettingsState())
    val state: StateFlow<CurrencySettingsState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            repository.migrateRatesToAnchorOnce()
            repository.purgeLegacyReversedAutoRatesOnce()
        }
        // 汇率表存锚点汇率；界面始终换算成「1 外币 = x 当前本位币」展示
        viewModelScope.launch {
            combine(repository.observeAll(), preferencesManager.baseCurrency) { rates, base -> rates to base }
                .collect { (allRates, base) ->
                    val today = LocalDate.now().toEpochDay()
                    val displayRates = CurrencyMeta.supported.mapNotNull { meta ->
                        if (meta.code == base) return@mapNotNull null
                        val info = ExchangeRateResolver.resolveCross(allRates, meta.code, base, today)
                            ?: return@mapNotNull null
                        ExchangeRate(
                            currency = meta.code,
                            rateToAnchor = ExchangeRateResolver.formatRate(info.rate),
                            effectiveOn = info.effectiveOn,
                            source = info.source,
                            updatedAt = 0L
                        )
                    }
                    _state.update { it.copy(baseCurrency = base, rates = displayRates) }
                }
        }
        viewModelScope.launch {
            preferencesManager.exchangeRateAutoUpdate.collect { enabled ->
                _state.update { it.copy(autoUpdate = enabled) }
            }
        }
        viewModelScope.launch {
            preferencesManager.exchangeRateUpdateIntervalDays.collect { days ->
                _state.update { it.copy(intervalDays = days) }
            }
        }
        viewModelScope.launch {
            preferencesManager.lastExchangeRateUpdateAt.collect { at ->
                _state.update { it.copy(lastUpdatedAt = at) }
            }
        }
    }

    fun setAutoUpdate(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.setExchangeRateAutoUpdate(enabled) }
    }

    fun setIntervalDays(days: Int) {
        if (days !in setOf(1, 7, 30)) return
        viewModelScope.launch { preferencesManager.setExchangeRateUpdateIntervalDays(days) }
    }

    fun updateNow() {
        if (_state.value.updating) return
        viewModelScope.launch {
            _state.update { it.copy(updating = true, notice = null, error = null) }
            repository.syncFromNetwork().fold(
                onSuccess = { count ->
                    _state.update {
                        it.copy(
                            updating = false,
                            notice = context.getString(R.string.currency_update_success, count)
                        )
                    }
                },
                onFailure = { e ->
                    _state.update {
                        it.copy(updating = false, error = e.message ?: "更新失败")
                    }
                }
            )
        }
    }

    /** 应用进入前台时调用：仅开启自动更新且距上次更新超过间隔才联网拉取。 */
    fun syncAutoIfDue() {
        if (_state.value.updating) return
        viewModelScope.launch {
            repository.migrateRatesToAnchorOnce()
            repository.purgeLegacyReversedAutoRatesOnce()
            if (!preferencesManager.exchangeRateAutoUpdate.first()) return@launch
            val intervalDays = preferencesManager.exchangeRateUpdateIntervalDays.first().coerceAtLeast(1)
            val last = preferencesManager.lastExchangeRateUpdateAt.first()
            val now = System.currentTimeMillis()
            if (last > 0L && now - last < intervalDays * 24L * 60L * 60L * 1000L) return@launch
            _state.update { it.copy(updating = true, error = null) }
            repository.syncFromNetwork().onFailure { e ->
                _state.update { it.copy(updating = false, error = e.message ?: "更新失败") }
            }.onSuccess {
                _state.update { it.copy(updating = false) }
            }
        }
    }

    fun importUri(uri: Uri) {
        viewModelScope.launch {
            _state.update { it.copy(notice = null, error = null) }
            repository.importFromUri(uri).fold(
                onSuccess = { count ->
                    _state.update {
                        it.copy(notice = context.getString(R.string.currency_import_success, count))
                    }
                },
                onFailure = { e ->
                    _state.update { it.copy(error = e.message ?: "导入失败") }
                }
            )
        }
    }

    fun saveRate(currency: String, rawRate: String) {
        viewModelScope.launch {
            runCatching {
                repository.editManual(currency, rawRate, LocalDate.now().toEpochDay())
            }.onSuccess {
                _state.update { it.copy(notice = context.getString(R.string.currency_edit_success), error = null) }
            }.onFailure { e ->
                _state.update { it.copy(error = e.message ?: "保存失败") }
            }
        }
    }

    fun changeBaseCurrency(code: String) {
        viewModelScope.launch {
            _state.update { it.copy(error = null, notice = null) }
            repository.changeBaseCurrency(code).onFailure { e ->
                _state.update { it.copy(error = e.message ?: "切换失败") }
            }
        }
    }

    fun clearMessages() {
        _state.update { it.copy(notice = null, error = null) }
    }
}
