package com.example.hitasshop.di

import com.example.hitasshop.data.firestore.FirestoreCustomerRepository
import com.example.hitasshop.data.firestore.FirestoreImportRepository
import com.example.hitasshop.data.firestore.FirestorePaymentRepository
import com.example.hitasshop.data.firestore.FirestoreProductRepository
import com.example.hitasshop.data.firestore.FirestorePurchaseRepository
import com.example.hitasshop.data.firestore.FirestoreSaleRepository
import com.example.hitasshop.data.firestore.FirestoreSupplierRepository
import com.example.hitasshop.domain.repo.CustomerRepository
import com.example.hitasshop.domain.repo.ImportRepository
import com.example.hitasshop.domain.repo.PaymentRepository
import com.example.hitasshop.domain.repo.ProductRepository
import com.example.hitasshop.domain.repo.PurchaseRepository
import com.example.hitasshop.domain.repo.SaleRepository
import com.example.hitasshop.domain.repo.SupplierRepository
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
}
