package com.kanzati.prescriptioneye.di

import android.content.Context
import com.kanzati.prescriptioneye.data.db.DrugDao
import com.kanzati.prescriptioneye.data.db.DrugDatabase
import com.kanzati.prescriptioneye.data.db.ScanHistoryDao
import com.kanzati.prescriptioneye.data.repository.DrugRepositoryImpl
import com.kanzati.prescriptioneye.domain.repository.DrugRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDrugDatabase(@ApplicationContext context: Context): DrugDatabase =
        DrugDatabase.getInstance(context)

    @Provides
    @Singleton
    fun provideDrugDao(database: DrugDatabase): DrugDao =
        database.drugDao()

    @Provides
    @Singleton
    fun provideScanHistoryDao(database: DrugDatabase): ScanHistoryDao =
        database.scanHistoryDao()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindDrugRepository(impl: DrugRepositoryImpl): DrugRepository
}
