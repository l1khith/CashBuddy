package com.cashbuddy.di

import com.cashbuddy.ocr.MlKitOcrEngine
import com.cashbuddy.ocr.OcrEngine
import com.cashbuddy.platform.AppReviewLauncher
import com.cashbuddy.review.PlayAppReviewLauncher
import org.koin.android.ext.koin.androidApplication
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

val platformModule = module {
    single<OcrEngine> { MlKitOcrEngine(androidContext()) }
    single<AppReviewLauncher> { PlayAppReviewLauncher(androidApplication()) }
}
