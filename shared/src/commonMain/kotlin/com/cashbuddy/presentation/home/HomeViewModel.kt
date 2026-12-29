package com.cashbuddy.presentation.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cashbuddy.domain.model.Account
import com.cashbuddy.domain.model.DateRangeHelper
import com.cashbuddy.domain.model.TimePeriod
import com.cashbuddy.domain.repository.AccountRepository
import com.cashbuddy.domain.usecase.CalculateBalanceUseCase
import com.cashbuddy.domain.usecase.GetDateRangeSummaryUseCase
import com.cashbuddy.domain.usecase.GetRecentTransactionsUseCase
import com.cashbuddy.domain.usecase.GetTransactionsByDateRangeWithLimitUseCase
import com.cashbuddy.domain.usecase.GetUnreviewedCountUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(
    private val calculateBalanceUseCase: CalculateBalanceUseCase,
    private val getRecentTransactionsUseCase: GetRecentTransactionsUseCase,
    private val getUnreviewedCountUseCase: GetUnreviewedCountUseCase,
    private val getDateRangeSummaryUseCase: GetDateRangeSummaryUseCase,
    private val getTransactionsByDateRangeWithLimitUseCase: GetTransactionsByDateRangeWithLimitUseCase,
    private val recurringPatternRepository: com.cashbuddy.domain.repository.RecurringPatternRepository? = null,
    private val transactionRepository: com.cashbuddy.domain.repository.TransactionRepository? = null,
    private val accountRepository: AccountRepository? = null
) : ViewModel() {
    init {
        viewModelScope.launch(com.cashbuddy.platform.ioDispatcher) {
            if (recurringPatternRepository != null && transactionRepository != null) {
                try {
                    val patterns = recurringPatternRepository.getAll().firstOrNull() ?: emptyList()
                    val lastUpdated = patterns.maxOfOrNull { it.lastUpdated } ?: 0L
                    val now = com.cashbuddy.platform.currentTimeMillis()
                    if (now - lastUpdated > 24L * 3600_000L || patterns.isEmpty()) {
                        val allTxs = transactionRepository.getAll().firstOrNull() ?: emptyList()
                        val detected = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                            com.cashbuddy.core.analytics.RecurrenceDetector
                                .detect(allTxs, now)
                        }
                        if (detected.isNotEmpty()) {
                            recurringPatternRepository.upsertAll(detected)
                        }
                    }
                } catch (_: Throwable) {
                    // Non-blocking background startup recurrence check
                }
            }
        }
    }

    val unreviewedCount: StateFlow<Int> = getUnreviewedCountUseCase()
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = 0
        )

    private val _selectedPeriod = MutableStateFlow(TimePeriod.TODAY)

    private val _effects = MutableSharedFlow<HomeUiEffect>(extraBufferCapacity = 1)
    val effects: SharedFlow<HomeUiEffect> = _effects.asSharedFlow()

    private val periodDataFlow = _selectedPeriod.flatMapLatest { period ->
        val range = DateRangeHelper.calculateDateRange(period)
        combine(
            getDateRangeSummaryUseCase(range.startTimestamp, range.endTimestamp),
            if (period == TimePeriod.ALL_TIME) {
                getRecentTransactionsUseCase(limit = 15)
            } else {
                getTransactionsByDateRangeWithLimitUseCase(range.startTimestamp, range.endTimestamp, limit = 15)
            }
        ) { summary, txs ->
            Triple(period, summary, txs)
        }
    }

    private val activeAccountsFlow = (accountRepository?.getAll() ?: flowOf(emptyList<Account>()))
        .map { list -> list.filter { it.isActive } }

    val uiState: StateFlow<HomeUiState> = combine(
        calculateBalanceUseCase(),
        activeAccountsFlow,
        getUnreviewedCountUseCase(),
        periodDataFlow,
        OptimisticTransactionStore.pending
    ) { balance, accounts, unreviewed, (period, summary, txs), optimisticTxs ->
        val optimisticDelta = optimisticTxs.sumOf {
            if (it.type == com.cashbuddy.domain.model.TransactionType.CREDIT) it.amount else -it.amount
        }
        val optimisticDebit = optimisticTxs
            .filter { it.type == com.cashbuddy.domain.model.TransactionType.DEBIT }
            .sumOf { it.amount }
        val optimisticCredit = optimisticTxs
            .filter { it.type == com.cashbuddy.domain.model.TransactionType.CREDIT }
            .sumOf { it.amount }
        HomeUiState(
            isLoading = false,
            balance = balance + optimisticDelta,
            accounts = accounts,
            recentTransactions = (optimisticTxs + txs).take(15),
            unreviewedCount = unreviewed,
            selectedPeriod = period,
            periodDebit = summary.totalDebit + optimisticDebit,
            periodCredit = summary.totalCredit + optimisticCredit,
            periodTransactionCount = summary.transactionCount + optimisticTxs.size,
            error = null
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = HomeUiState()
    )

    fun onPeriodSelected(period: TimePeriod) {
        _selectedPeriod.value = period
    }

    fun onReviewBannerClicked() {
        viewModelScope.launch {
            _effects.emit(HomeUiEffect.NavigateToReview())
        }
    }

    fun onTransactionClicked(transactionId: Long) {
        viewModelScope.launch {
            _effects.emit(HomeUiEffect.NavigateToTransactionDetail(transactionId))
        }
    }

    fun onAddTransactionClicked() {
        viewModelScope.launch {
            _effects.emit(HomeUiEffect.NavigateToAddTransaction)
        }
    }
}
