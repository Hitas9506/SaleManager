package com.example.salemanager.di

import com.example.salemanager.data.firestore.FirestoreCustomerRepository
import com.example.salemanager.data.firestore.FirestoreImportRepository
import com.example.salemanager.data.firestore.FirestorePaymentRepository
import com.example.salemanager.data.firestore.FirestoreProductRepository
import com.example.salemanager.data.firestore.FirestorePurchaseRepository
import com.example.salemanager.data.firestore.FirestoreSaleRepository
import com.example.salemanager.data.firestore.FirestoreStoreEventRepository
import com.example.salemanager.data.firestore.FirestoreSupplierRepository
import com.example.salemanager.data.firestore.FirestoreUserAccountRepository
import com.example.salemanager.domain.repo.CustomerRepository
import com.example.salemanager.domain.repo.ImportRepository
import com.example.salemanager.domain.repo.PaymentRepository
import com.example.salemanager.domain.repo.ProductRepository
import com.example.salemanager.domain.repo.PurchaseRepository
import com.example.salemanager.domain.repo.SaleRepository
import com.example.salemanager.domain.repo.StoreEventRepository
import com.example.salemanager.domain.repo.SupplierRepository
import com.example.salemanager.domain.repo.UserAccountRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class DataModule {
    @Binds @Singleton
    abstract fun bindProductRepository(impl: FirestoreProductRepository): ProductRepository

    @Binds @Singleton
    abstract fun bindImportRepository(impl: FirestoreImportRepository): ImportRepository

    @Binds @Singleton
    abstract fun bindCustomerRepository(impl: FirestoreCustomerRepository): CustomerRepository

    @Binds @Singleton
    abstract fun bindSupplierRepository(impl: FirestoreSupplierRepository): SupplierRepository

    @Binds @Singleton
    abstract fun bindSaleRepository(impl: FirestoreSaleRepository): SaleRepository

    @Binds @Singleton
    abstract fun bindPurchaseRepository(impl: FirestorePurchaseRepository): PurchaseRepository

    @Binds @Singleton
    abstract fun bindPaymentRepository(impl: FirestorePaymentRepository): PaymentRepository

    @Binds @Singleton
    abstract fun bindUserAccountRepository(impl: FirestoreUserAccountRepository): UserAccountRepository

    @Binds @Singleton
    abstract fun bindStoreEventRepository(impl: FirestoreStoreEventRepository): StoreEventRepository
}
