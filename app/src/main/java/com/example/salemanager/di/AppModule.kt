package com.example.salemanager.di

import com.example.salemanager.core.StorePaths
import com.example.salemanager.core.StoreSession
import com.example.salemanager.feature.auth.AuthGateway
import com.example.salemanager.feature.auth.AuthSessionCache
import com.example.salemanager.feature.auth.FirebaseAuthGateway
import com.example.salemanager.feature.auth.PrefsAuthSessionCache
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.time.Clock
import java.time.ZoneId
import javax.inject.Singleton
import kotlin.random.Random

@Module
@InstallIn(SingletonComponent::class)
abstract class AuthModule {
    @Binds
    @Singleton
    abstract fun bindAuthGateway(impl: FirebaseAuthGateway): AuthGateway

    @Binds
    @Singleton
    abstract fun bindAuthSessionCache(impl: PrefsAuthSessionCache): AuthSessionCache
}

@Module
@InstallIn(SingletonComponent::class)
object FirebaseModule {
    @Provides
    @Singleton
    fun provideFirebaseAuth(): FirebaseAuth = FirebaseAuth.getInstance()

    @Provides
    @Singleton
    fun provideFirestore(): FirebaseFirestore = FirebaseFirestore.getInstance()

    @Provides
    @Singleton
    fun provideStorePaths(storeSession: StoreSession): StorePaths =
        StorePaths { storeSession.currentStoreId }

    @Provides
    fun provideClock(): Clock = Clock.systemDefaultZone()

    @Provides
    fun provideZoneId(): ZoneId = ZoneId.of("Asia/Ho_Chi_Minh")

    @Provides
    fun provideRandom(): Random = Random.Default
}
