package com.example.salemanager.di

import android.content.Context
import com.example.salemanager.data.ai.FirebaseAiModelGateway
import com.example.salemanager.data.ai.PrefsQuotaStore
import com.example.salemanager.domain.assistant.ChatAgent
import com.example.salemanager.domain.assistant.DailyQuota
import com.example.salemanager.domain.assistant.ModelGateway
import com.example.salemanager.domain.assistant.QuotaStore
import com.example.salemanager.domain.assistant.ToolExecutor
import com.example.salemanager.domain.repo.CustomerRepository
import com.example.salemanager.domain.repo.ProductRepository
import com.example.salemanager.domain.repo.SaleRepository
import com.example.salemanager.domain.repo.SupplierRepository
import com.example.salemanager.feature.assistant.SourceCardMapper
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
object AssistantModule {
    @Provides
    @Singleton
    fun provideModelGateway(): ModelGateway = FirebaseAiModelGateway()

    @Provides
    @Singleton
    fun provideQuotaStore(@ApplicationContext context: Context): QuotaStore =
        PrefsQuotaStore(context, "assistant_quota")

    @Provides
    @Singleton
    fun provideDailyQuota(store: QuotaStore, clock: Clock, zone: ZoneId): DailyQuota =
        DailyQuota(store, clock, zone, limit = 50)

    @Provides
    @Singleton
    fun provideToolExecutor(
        products: ProductRepository,
        customers: CustomerRepository,
        suppliers: SupplierRepository,
        sales: SaleRepository,
        clock: Clock,
        zone: ZoneId,
    ): ToolExecutor = ToolExecutor(products, customers, suppliers, sales, clock, zone)

    @Provides
    @Singleton
    fun provideChatAgent(
        gateway: ModelGateway,
        executor: ToolExecutor,
        products: ProductRepository,
        quota: DailyQuota,
        clock: Clock,
        zone: ZoneId,
    ): ChatAgent = ChatAgent(gateway, executor, products, quota, clock, zone)

    @Provides
    @Singleton
    fun provideSourceCardMapper(
        products: ProductRepository,
        customers: CustomerRepository,
        suppliers: SupplierRepository,
    ): SourceCardMapper = SourceCardMapper(products, customers, suppliers)
}
