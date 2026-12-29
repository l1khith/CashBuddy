package com.cashbuddy.presentation.transactions

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cashbuddy.core.prob.Tokenizer
import com.cashbuddy.domain.model.Account
import com.cashbuddy.domain.model.Category
import com.cashbuddy.domain.model.Transaction
import com.cashbuddy.domain.model.TransactionType
import com.cashbuddy.domain.repository.AccountRepository
import com.cashbuddy.domain.repository.CategoryRepository
import com.cashbuddy.domain.repository.LearnedTokenRepository
import com.cashbuddy.domain.repository.MerchantRuleRepository
import com.cashbuddy.domain.repository.TrainingDataRepository
import com.cashbuddy.domain.repository.TransactionRepository
import com.cashbuddy.platform.currentTimeMillis
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

@Immutable
data class TransactionDetailUiState(
    val transaction: Transaction? = null,
    val categories: List<Category> = emptyList(),
    val accounts: List<Account> = emptyList(),
    val isRecurringHabit: Boolean = false,
    val isLoading: Boolean = true
)

class TransactionDetailViewModel(
    private val transactionId: Long,
    private val transactionRepository: TransactionRepository,
    private val categoryRepository: CategoryRepository,
    private val trainingDataRepository: TrainingDataRepository,
    private val merchantRuleRepository: MerchantRuleRepository,
    private val learnedTokenRepository: LearnedTokenRepository? = null,
    private val recurringPatternRepository: com.cashbuddy.domain.repository.RecurringPatternRepository? = null,
    private val accountRepository: AccountRepository? = null
) : ViewModel() {
    private val _uiState = MutableStateFlow(TransactionDetailUiState())
    val uiState: StateFlow<TransactionDetailUiState> = _uiState.asStateFlow()

    private val _navBackEffect = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val navBackEffect: SharedFlow<Unit> = _navBackEffect.asSharedFlow()

    private suspend fun recordTokens(
        rawText: String,
        isTransaction: Boolean
    ) {
        val learnedTokenRepository = learnedTokenRepository ?: return
        val tokens = Tokenizer.tokenize(rawText)
        if (tokens.isNotEmpty()) {
            learnedTokenRepository.record(isTransaction = isTransaction, tokens = tokens)
        }
    }

    init {
        viewModelScope.launch {
            val accountsFlow = (accountRepository?.getAll() ?: flowOf(emptyList<Account>()))
                .map { list -> list.filter { it.isActive } }
            combine(
                transactionRepository.getById(transactionId),
                categoryRepository.getAll(),
                accountsFlow
            ) { tx, cats, accs ->
                val isRecurring = if (tx != null && recurringPatternRepository != null) {
                    val patterns = recurringPatternRepository.findByMerchant(tx.merchant)
                    patterns.any { p ->
                        val pAmt = p.amountPaise / 100.0
                        if (pAmt > 0.0) {
                            kotlin.math.abs(tx.amount - pAmt) / pAmt <= 0.10
                        } else {
                            false
                        }
                    }
                } else {
                    false
                }

                TransactionDetailUiState(
                    transaction = tx,
                    categories = cats,
                    accounts = accs,
                    isRecurringHabit = isRecurring,
                    isLoading = false
                )
            }.collect { newState ->
                _uiState.value = newState
            }
        }
    }

    fun onCategoryChanged(newCategoryId: Long) {
        viewModelScope.launch {
            val tx = _uiState.value.transaction ?: return@launch
            val oldCategoryName = tx.categoryName
            val newCategory = _uiState.value.categories.find { it.id == newCategoryId }
            val updated = tx.copy(
                categoryId = newCategoryId,
                categoryName = newCategory?.name,
                categoryColor = newCategory?.color
            )
            transactionRepository.update(updated)
            com.cashbuddy.platform.notifyTransactionsUpdated()
            _uiState.value = _uiState.value.copy(transaction = updated)
            recordTokens(tx.rawText, isTransaction = true)

            val targetLabel = newCategory?.name ?: return@launch
            if (!targetLabel.equals(oldCategoryName, ignoreCase = true)) {
                trainingDataRepository.recordCorrection(
                    merchant = tx.merchant,
                    sourceApp = tx.sourceApp,
                    rawText = tx.rawText,
                    oldCategory = oldCategoryName,
                    newCategory = targetLabel,
                    timestamp = currentTimeMillis()
                )
                merchantRuleRepository.learnRule(
                    merchant = tx.merchant,
                    categoryId = newCategoryId,
                    priority = 100L
                )
            }
        }
    }

    fun onAccountChanged(newAccountId: Long) {
        viewModelScope.launch {
            val tx = _uiState.value.transaction ?: return@launch
            val acc = _uiState.value.accounts.find { it.id == newAccountId }
            val updated = tx.copy(
                accountId = newAccountId,
                accountName = acc?.name ?: tx.accountName
            )
            transactionRepository.update(updated)
            com.cashbuddy.platform.notifyTransactionsUpdated()
            _uiState.value = _uiState.value.copy(transaction = updated)
        }
    }

    fun onUpdateTransaction(
        amount: Double,
        type: TransactionType,
        merchant: String,
        categoryId: Long,
        accountId: Long? = null
    ) {
        viewModelScope.launch {
            val tx = _uiState.value.transaction ?: return@launch
            val oldCategoryName = tx.categoryName
            val newCategory = _uiState.value.categories.find { it.id == categoryId }
            val resolvedAccountId = accountId ?: tx.accountId
            val resolvedAccount = resolvedAccountId?.let { aid -> _uiState.value.accounts.find { it.id == aid } }
            val updated = tx.copy(
                amount = amount,
                type = type,
                merchant = merchant.trim().ifBlank { "Unknown Merchant" },
                categoryId = categoryId,
                categoryName = newCategory?.name,
                categoryColor = newCategory?.color,
                accountId = resolvedAccountId,
                accountName = resolvedAccount?.name ?: tx.accountName
            )
            transactionRepository.update(updated)
            com.cashbuddy.platform.notifyTransactionsUpdated()
            _uiState.value = _uiState.value.copy(transaction = updated)
            recordTokens(tx.rawText, isTransaction = true)

            val targetLabel = newCategory?.name
            if (targetLabel != null && !targetLabel.equals(oldCategoryName, ignoreCase = true)) {
                trainingDataRepository.recordCorrection(
                    merchant = updated.merchant,
                    sourceApp = tx.sourceApp,
                    rawText = tx.rawText,
                    oldCategory = oldCategoryName,
                    newCategory = targetLabel,
                    timestamp = currentTimeMillis()
                )
                // Zero-Map rule hygiene: Never learn rules for blank or sentinel merchants
                if (updated.merchant.isNotBlank() && !updated.merchant.equals("Unknown Merchant", ignoreCase = true) && !updated.merchant.equals("Manual Entry", ignoreCase = true)) {
                    merchantRuleRepository.learnRule(
                        merchant = updated.merchant,
                        categoryId = categoryId,
                        priority = 100L
                    )
                }
            }
        }
    }

    fun onDeleteClicked() {
        viewModelScope.launch {
            val tx = _uiState.value.transaction
            if (tx != null && tx.rawText.isNotBlank()) {
                recordTokens(tx.rawText, isTransaction = false)
            }
            transactionRepository.deleteById(transactionId)
            com.cashbuddy.platform.notifyTransactionsUpdated()
            _navBackEffect.emit(Unit)
        }
    }
}
