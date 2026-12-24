package com.cashbuddy.presentation.accounts

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cashbuddy.core.MerchantLabels
import com.cashbuddy.domain.model.Account
import com.cashbuddy.domain.model.AccountType
import com.cashbuddy.domain.repository.AccountRepository
import com.cashbuddy.domain.repository.SettingsRepository
import com.cashbuddy.domain.usecase.MergeAccountsUseCase
import com.cashbuddy.domain.usecase.SaveAccountUseCase
import com.cashbuddy.domain.usecase.SetPrimaryAccountUseCase
import com.cashbuddy.platform.notifyTransactionsUpdated
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@Immutable
data class AccountListItemUi(
    val account: Account,
    val txCount: Long = 0L
)

@Immutable
data class AccountsUiState(
    val isLoading: Boolean = true,
    val accounts: List<Account> = emptyList(),
    val totalLiquidBalance: Double = 0.0,
    val totalCreditCardDue: Double = 0.0,
    val legacyAutoCreatedCount: Int = 0,
    val unlinkedAccount: Account? = null,
    val unlinkedTxCount: Long = 0L,
    val routeUnlinkedToPrimary: Boolean = false
)

class AccountsViewModel(
    private val accountRepository: AccountRepository,
    private val settingsRepository: SettingsRepository,
    private val saveAccountUseCase: SaveAccountUseCase,
    private val setPrimaryAccountUseCase: SetPrimaryAccountUseCase,
    private val mergeAccountsUseCase: MergeAccountsUseCase
) : ViewModel() {
    private val _effects = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val effects: SharedFlow<String> = _effects.asSharedFlow()

    private val _unlinkedCount = MutableStateFlow(0L)

    val uiState: StateFlow<AccountsUiState> = combine(
        accountRepository.getAll(),
        settingsRepository.getRouteUnlinkedToPrimary(),
        _unlinkedCount
    ) { allAccounts, routeToPrimary, unlinkedCount ->
        val active = allAccounts.filter { it.isActive }
        val unlinked = active.firstOrNull {
            it.name.equals(MerchantLabels.UNLINKED_ACCOUNT, ignoreCase = true)
        }
        if (unlinked != null) {
            refreshUnlinkedCount(unlinked.id)
        }
        val totalLiquid = active
            .filter { it.includeInTotal }
            .sumOf { it.balance }
        val cardDue = active
            .filter { it.type == AccountType.CREDIT_CARD && it.balance < 0.0 }
            .sumOf { -it.balance }
        val legacyAutoCreated = active.count { acc ->
            !acc.isPrimary &&
                (
                    acc.name.startsWith("Account ••") ||
                        acc.name.startsWith("Bank ••") ||
                        acc.name.equals(MerchantLabels.UNLINKED_ACCOUNT, ignoreCase = true)
                )
        }

        AccountsUiState(
            isLoading = false,
            accounts = active,
            totalLiquidBalance = totalLiquid,
            totalCreditCardDue = cardDue,
            legacyAutoCreatedCount = legacyAutoCreated,
            unlinkedAccount = unlinked,
            unlinkedTxCount = unlinkedCount,
            routeUnlinkedToPrimary = routeToPrimary
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AccountsUiState()
    )

    private fun refreshUnlinkedCount(unlinkedId: Long) {
        viewModelScope.launch {
            runCatching { accountRepository.countTransactionsForAccount(unlinkedId) }
                .onSuccess { _unlinkedCount.value = it }
        }
    }

    fun saveAccount(
        existingId: Long?,
        name: String,
        type: AccountType,
        last4: String?,
        targetBalance: Double,
        isPrimary: Boolean,
        includeInTotal: Boolean
    ) {
        viewModelScope.launch {
            runCatching {
                saveAccountUseCase(
                    existingId = existingId,
                    name = name,
                    type = type,
                    last4 = last4,
                    bankName = name,
                    targetCurrentBalance = targetBalance,
                    isPrimary = isPrimary,
                    includeInTotal = includeInTotal
                )
            }.onSuccess {
                _effects.emit(if (existingId == null) "Account added" else "Account updated")
            }.onFailure { err ->
                _effects.emit(err.message ?: "Failed to save account")
            }
        }
    }

    fun setPrimaryAccount(accountId: Long) {
        viewModelScope.launch {
            runCatching { setPrimaryAccountUseCase(accountId) }
                .onSuccess { _effects.emit("Primary account updated") }
        }
    }

    fun mergeAccount(
        sourceId: Long,
        targetId: Long
    ) {
        viewModelScope.launch {
            runCatching { mergeAccountsUseCase(sourceId, targetId) }
                .onSuccess { _effects.emit("Accounts merged") }
                .onFailure { err -> _effects.emit(err.message ?: "Merge failed") }
        }
    }

    fun consolidateAutoCreatedIntoPrimary() {
        viewModelScope.launch {
            val active = uiState.value.accounts
            val primary = active.firstOrNull { it.isPrimary } ?: active.firstOrNull() ?: return@launch
            val autoCreated = active.filter { acc ->
                acc.id != primary.id &&
                    (
                        acc.name.startsWith("Account ••") ||
                            acc.name.startsWith("Bank ••") ||
                            acc.name.equals(MerchantLabels.UNLINKED_ACCOUNT, ignoreCase = true)
                    )
            }
            if (autoCreated.isEmpty()) return@launch
            runCatching {
                autoCreated.forEach { acc ->
                    mergeAccountsUseCase(sourceId = acc.id, targetId = primary.id)
                }
            }.onSuccess {
                _effects.emit("Merged ${autoCreated.size} auto-created accounts into ${primary.name}")
            }.onFailure { err ->
                _effects.emit(err.message ?: "Consolidation failed")
            }
        }
    }

    fun deleteAccountIfEmpty(account: Account) {
        viewModelScope.launch {
            val count = accountRepository.countTransactionsForAccount(account.id)
            if (count > 0L) {
                _effects.emit("Merge or reassign $count transactions before deleting")
                return@launch
            }
            if (account.isPrimary) {
                _effects.emit("Set another account as Primary before deleting")
                return@launch
            }
            accountRepository.deleteById(account.id)
            notifyTransactionsUpdated()
            _effects.emit("Deleted ${account.name}")
        }
    }

    fun destroyAccount(
        account: Account,
        deleteTransactions: Boolean
    ) {
        viewModelScope.launch {
            val active = uiState.value.accounts
            if (active.size <= 1) {
                _effects.emit("Cannot destroy your only account")
                return@launch
            }
            val fallbackPrimary = active.firstOrNull { it.id != account.id && it.isPrimary }
                ?: active.firstOrNull { it.id != account.id }
            if (account.isPrimary && fallbackPrimary != null) {
                setPrimaryAccountUseCase(fallbackPrimary.id)
            }
            accountRepository.destroyAccount(
                accountId = account.id,
                fallbackPrimaryId = if (deleteTransactions) null else fallbackPrimary?.id,
                deleteTransactions = deleteTransactions
            )
            notifyTransactionsUpdated()
            _effects.emit(
                if (deleteTransactions) {
                    "Destroyed ${account.name} and its transactions"
                } else {
                    "Destroyed ${account.name} (moved transactions to ${fallbackPrimary?.name ?: "Primary"})"
                }
            )
        }
    }

    fun setRouteUnlinkedToPrimary(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setRouteUnlinkedToPrimary(enabled)
        }
    }
}
