package com.example.hitasshop.di

import android.content.Context
import com.example.hitasshop.data.ai.GeminiSlipExtractor
import com.example.hitasshop.data.ai.PrefsQuotaStore
import com.example.hitasshop.data.ai.SlipImageQuality
import com.example.hitasshop.domain.assistant.DailyQuota
import com.example.hitasshop.domain.repo.ProductRepository
import com.example.hitasshop.domain.slip.SlipExtractor
import com.example.hitasshop.domain.slip.SlipScanner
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
