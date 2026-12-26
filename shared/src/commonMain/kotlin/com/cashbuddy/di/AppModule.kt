package com.cashbuddy.di

import com.cashbuddy.core.CategoryEngine
import com.cashbuddy.core.DuplicateReconciler
import com.cashbuddy.core.ScreenshotParserEngine
import com.cashbuddy.data.repository.AccountRepositoryImpl
import com.cashbuddy.data.repository.CategoryRepositoryImpl
import com.cashbuddy.data.repository.DebugLogRepositoryImpl
import com.cashbuddy.data.repository.LearnedTokenRepositoryImpl
import com.cashbuddy.data.repository.MerchantRuleRepositoryImpl
import com.cashbuddy.data.repository.RawMessageRepositoryImpl
import com.cashbuddy.data.repository.SettingsRepositoryImpl
import com.cashbuddy.data.repository.SignalObservationRepositoryImpl
import com.cashbuddy.data.repository.SqlDelightBudgetRepository
import com.cashbuddy.data.repository.TrainingDataRepositoryImpl
import com.cashbuddy.data.repository.TransactionRepositoryImpl
import com.cashbuddy.debug.DebugConfig
import com.cashbuddy.debug.DebugLogger
import com.cashbuddy.domain.repository.AccountRepository
import com.cashbuddy.domain.repository.BudgetRepository
import com.cashbuddy.domain.repository.CategoryRepository
import com.cashbuddy.domain.repository.DataResetStore
import com.cashbuddy.domain.repository.DebugLogRepository
import com.cashbuddy.domain.repository.LearnedTokenRepository
import com.cashbuddy.domain.repository.MerchantRuleRepository
import com.cashbuddy.domain.repository.MergeTransactionStore
import com.cashbuddy.domain.repository.RawMessageRepository
import com.cashbuddy.domain.repository.SettingsRepository
import com.cashbuddy.domain.repository.SignalObservationRepository
import com.cashbuddy.domain.repository.TrainingDataRepository
import com.cashbuddy.domain.repository.TransactionRepository
import com.cashbuddy.domain.usecase.BatchCategorizeUseCase
import com.cashbuddy.domain.usecase.CalculateBalanceUseCase
import com.cashbuddy.domain.usecase.ConfirmTransactionUseCase
import com.cashbuddy.domain.usecase.DetectAndStoreRecurrencesUseCase
import com.cashbuddy.domain.usecase.ExportDataUseCase
import com.cashbuddy.domain.usecase.GetDateRangeSummaryUseCase
import com.cashbuddy.domain.usecase.GetRecentTransactionsUseCase
import com.cashbuddy.domain.usecase.GetTransactionsByDateRangeWithLimitUseCase
import com.cashbuddy.domain.usecase.GetUnreviewedCountUseCase
import com.cashbuddy.domain.usecase.ImportDataUseCase
import com.cashbuddy.domain.usecase.ManualAddTransactionUseCase
import com.cashbuddy.domain.usecase.MergeAccountsUseCase
import com.cashbuddy.domain.usecase.ModifyTransactionUseCase
import com.cashbuddy.domain.usecase.RejectTransactionUseCase
import com.cashbuddy.domain.usecase.SaveAccountUseCase
import com.cashbuddy.domain.usecase.SetPrimaryAccountUseCase
import com.cashbuddy.presentation.accounts.AccountsViewModel
import com.cashbuddy.presentation.addtransaction.AddTransactionViewModel
import com.cashbuddy.presentation.budget.BudgetViewModel
import com.cashbuddy.presentation.categories.ManageCategoriesViewModel
import com.cashbuddy.presentation.debug.DebugLogViewModel
import com.cashbuddy.presentation.home.HomeViewModel
import com.cashbuddy.presentation.personalization.PersonalizationViewModel
import com.cashbuddy.presentation.review.ReviewReducer
import com.cashbuddy.presentation.review.ReviewViewModel
import com.cashbuddy.presentation.settings.SettingsViewModel
import com.cashbuddy.presentation.stats.StatsViewModel
import com.cashbuddy.presentation.transactions.TransactionDetailViewModel
import com.cashbuddy.presentation.transactions.TransactionListViewModel
import kotlinx.coroutines.CoroutineDispatcher
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.bind
import org.koin.dsl.module

val appModule = module {
    // Coroutine Dispatcher for Repositories
    // Audit fix P2: Dispatchers.Default is CPU-thread-confined; on Android, SQLite/JDBC-style
    // driver calls made from Default threads can starve the CPU pool. Use the platform
    // IO dispatcher (Android: Dispatchers.IO; iOS: dedicated background dispatcher).
    single<CoroutineDispatcher> { com.cashbuddy.platform.ioDispatcher }

    // Pure Kotlin Core Engines (Multiplatform)
    single { CategoryEngine() }
    single { ScreenshotParserEngine(get()) }
    single {
        com.cashbuddy.core.prob
            .SourceDetector()
    }
    single {
        com.cashbuddy.core.prob
            .RecentStateRepository()
    }
    single {
        com.cashbuddy.core.prob
            .TokenEvidenceExtractor(get())
    }
    single {
        com.cashbuddy.core.prob.gate
            .GateModelProvider()
    }
    single {
        com.cashbuddy.core.prob
            .EvidenceExtractor(recentStateRepository = get(), tokenEvidenceExtractor = get())
    }
    single {
        com.cashbuddy.core.prob
            .FieldConfidenceEstimator()
    }
    single {
        com.cashbuddy.core.prob
            .PolicyEngine()
    }
    single { com.cashbuddy.core.prob.DedupEngine }
    // Atomic duplicate-merge writes (audit fix B1/B2): mark-merged + merge_log + balance
    // revert must be one driver-level transaction.
    single<MergeTransactionStore> {
        com.cashbuddy.data.repository
            .SqlDelightMergeStore(database = get(), dispatcher = get())
    }
    // Atomic clear-all writes (audit fix P1-C).
    single<DataResetStore> {
        com.cashbuddy.data.repository
            .SqlDelightDataResetStore(database = get(), dispatcher = get())
    }
    single { DuplicateReconciler(get(), get()) }
    single {
        com.cashbuddy.core.prob
            .AccountRegistry(get())
    }
    single<com.cashbuddy.domain.repository.RecurringPatternRepository> {
        com.cashbuddy.data.repository
            .RecurringPatternRepositoryImpl(db = get(), dispatcher = get())
    }
    single {
        com.cashbuddy.core.budget
            .BudgetEngine(transactionRepository = get(), recurringPatternRepository = getOrNull())
    }
    single {
        com.cashbuddy.core.budget
            .BudgetAlertScheduler(get(), get(), getOrNull())
    }
    singleOf(::SignalObservationRepositoryImpl) bind SignalObservationRepository::class
    singleOf(::RawMessageRepositoryImpl) bind RawMessageRepository::class
    single<DebugLogRepository> { DebugLogRepositoryImpl(database = get(), dispatcher = get()) }
    single { DebugConfig(isDebugBuild = false, settingsRepository = get()) }
    single { DebugLogger(repository = get(), config = get()) }
    single<com.cashbuddy.core.prob.Calibrator> {
        com.cashbuddy.core.prob
            .LikelihoodCalibrator(get())
    }
    single {
        com.cashbuddy.core.prob
            .ProbabilisticClassifier(get(), get(), get(), get())
    }
    single {
        com.cashbuddy.core.prob.MessagePipeline(
            sourceDetector = get(),
            evidenceExtractor = get(),
            classifier = get(),
            policy = get(),
            dedup = get(),
            accountRegistry = get(),
            categoryEngine = get(),
            transactionRepo = get(),
            rawMessageRepo = get(),
            categoryRepo = get(),
            debugLogger = get(),
            recentStateRepository = get(),
            settingsRepo = get(),
            budgetAlertScheduler = getOrNull(),
            recurringPatternRepo = getOrNull(),
            anomalyNotifier = getOrNull(),
            calibrator = getOrNull(),
            ingestStore = com.cashbuddy.data.repository
                .TransactionIngestStore(database = get(), dispatcher = get()),
            learnedTokenRepository = getOrNull()
        )
    }

    // Repositories
    singleOf(::TransactionRepositoryImpl) bind TransactionRepository::class
    singleOf(::AccountRepositoryImpl) bind AccountRepository::class
    singleOf(::CategoryRepositoryImpl) bind CategoryRepository::class
    singleOf(::SqlDelightBudgetRepository) bind BudgetRepository::class
    singleOf(::SettingsRepositoryImpl) bind SettingsRepository::class
    singleOf(::MerchantRuleRepositoryImpl) bind MerchantRuleRepository::class
    singleOf(::TrainingDataRepositoryImpl) bind TrainingDataRepository::class
    singleOf(::LearnedTokenRepositoryImpl) bind LearnedTokenRepository::class

    // Use Cases
    factoryOf(::DetectAndStoreRecurrencesUseCase)
    factory { CalculateBalanceUseCase(get(), getOrNull()) }
    factoryOf(::SaveAccountUseCase)
    factoryOf(::SetPrimaryAccountUseCase)
    factoryOf(::MergeAccountsUseCase)
    factoryOf(::GetRecentTransactionsUseCase)
    factoryOf(::GetTransactionsByDateRangeWithLimitUseCase)
    factoryOf(::GetDateRangeSummaryUseCase)
    factoryOf(::GetUnreviewedCountUseCase)
    factory {
        ManualAddTransactionUseCase(
            transactionRepository = get(),
            accountRepository = get(),
            merchantRuleRepository = get(),
            categoryEngine = get(),
            learnedTokenRepository = get()
        )
    }
    factory {
        ConfirmTransactionUseCase(
            repository = get(),
            merchantRuleRepository = get(),
            categoryEngine = get(),
            learnedTokenRepository = get(),
            debugLogRepository = getOrNull(),
            calibrator = getOrNull()
        )
    }
    factory {
        RejectTransactionUseCase(
            repository = get(),
            learnedTokenRepository = get(),
            debugLogRepository = getOrNull(),
            calibrator = getOrNull()
        )
    }
    factory {
        ModifyTransactionUseCase(
            repository = get(),
            trainingDataRepository = get(),
            merchantRuleRepository = get(),
            categoryEngine = get(),
            learnedTokenRepository = get()
        )
    }
    factoryOf(::ExportDataUseCase)
    factoryOf(::ImportDataUseCase)
    factoryOf(::ReviewReducer)
    factoryOf(::BatchCategorizeUseCase)

    // ViewModels
    viewModelOf(::HomeViewModel)
    viewModel { ReviewViewModel(get(), get(), get(), get(), get(), get(), getOrNull(), getOrNull(), getOrNull(), getOrNull()) }
    viewModelOf(::TransactionListViewModel)
    viewModel { (id: Long) -> TransactionDetailViewModel(id, get(), get(), get(), get(), getOrNull(), getOrNull(), getOrNull()) }
    viewModel { StatsViewModel(get(), get(), get(), getOrNull()) }
    viewModel {
        BudgetViewModel(
            budgetRepository = get(),
            categoryRepository = get(),
            budgetEngine = get(),
            transactionRepository = getOrNull()
        )
    }
    viewModel { (category: String, period: String) ->
        com.cashbuddy.presentation.budget.BudgetDrilldownViewModel(
            category = category,
            periodName = period,
            transactionRepository = get(),
            budgetEngine = get()
        )
    }
    single<com.cashbuddy.platform.PlatformDiagnosticsProvider> { com.cashbuddy.platform.PlatformDiagnosticsProvider() }

    viewModel { SettingsViewModel(get(), get(), get(), get(), get(), getOrNull(), getOrNull(), getOrNull(), getOrNull(), getOrNull(), getOrNull(), getOrNull(), getOrNull(), getOrNull(), getOrNull()) }
    viewModelOf(::AccountsViewModel)
    viewModel { PersonalizationViewModel(get(), get(), get(), get(), getOrNull(), getOrNull()) }
    viewModelOf(::ManageCategoriesViewModel)
    viewModelOf(::AddTransactionViewModel)
    viewModel { DebugLogViewModel(get(), get(), getOrNull()) }
}
