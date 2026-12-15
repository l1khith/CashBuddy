package com.cashbuddy.di

import com.cashbuddy.ocr.OcrEngine
import com.cashbuddy.ocr.TesseractOcrEngine
import com.cashbuddy.platform.AppReviewLauncher
import com.cashbuddy.review.FdroidAppReviewLauncher
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

val platformModule = module {
    single<OcrEngine> { TesseractOcrEngine(androidContext()) }
    single<AppReviewLauncher> { FdroidAppReviewLauncher(androidContext()) }
}
