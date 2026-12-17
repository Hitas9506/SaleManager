package com.example.salemanager.di

import android.content.Context
import com.example.salemanager.data.ai.GeminiSlipExtractor
import com.example.salemanager.data.ai.PrefsQuotaStore
import com.example.salemanager.data.ai.SlipImageQuality
import com.example.salemanager.domain.assistant.DailyQuota
import com.example.salemanager.domain.repo.ProductRepository
import com.example.salemanager.domain.slip.SlipExtractor
import com.example.salemanager.domain.slip.SlipScanner
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.time.Clock
import java.time.ZoneId
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object SlipModule {
    @Provides
    @Singleton
    fun provideSlipExtractor(): SlipExtractor = GeminiSlipExtractor()

    @Provides
    @Singleton
    fun provideSlipScanner(
        extractor: SlipExtractor,
        products: ProductRepository,
        @ApplicationContext context: Context,
        clock: Clock,
        zone: ZoneId,
    ): SlipScanner {
        val quota = DailyQuota(
            store = PrefsQuotaStore(context, "slip_scan_quota"),
            clock = clock,
            zone = zone,
            limit = 30,
        )
        return SlipScanner(
            extractor = extractor,
            products = products,
            quota = quota,
            quality = SlipImageQuality::check,
        )
    }
}
