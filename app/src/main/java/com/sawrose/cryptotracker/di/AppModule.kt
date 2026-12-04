package com.sawrose.cryptotracker.di

import androidx.room.Room
import com.sawrose.cryptotracker.core.data.networking.HttpClientFactory
import com.sawrose.cryptotracker.crypto.data.OfflineFirstCoinRepository
import com.sawrose.cryptotracker.crypto.data.local.CryptoDatabase
import com.sawrose.cryptotracker.crypto.data.networking.RemoteCoinDataSource
import com.sawrose.cryptotracker.crypto.data.store.CoinStore
import com.sawrose.cryptotracker.crypto.data.store.CoinStoreFactory
import com.sawrose.cryptotracker.crypto.data.store.bookkeeper.CoinBookkeeperFactory
import com.sawrose.cryptotracker.crypto.data.store.fetcher.CoinFetcherFactory
import com.sawrose.cryptotracker.crypto.data.store.sot.CoinSourceOfTruthFactory
import com.sawrose.cryptotracker.crypto.data.store.updater.CoinUpdaterFactory
import com.sawrose.cryptotracker.crypto.domain.CoinDataSource
import com.sawrose.cryptotracker.crypto.domain.CoinRepository
import com.sawrose.cryptotracker.crypto.presentation.coin_list.CoinListViewModel
import io.ktor.client.engine.cio.CIO
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.bind
import org.koin.dsl.module
import org.mobilenativefoundation.store.store5.ExperimentalStoreApi

@OptIn(ExperimentalStoreApi::class)
val appModule =
    module {
        single { HttpClientFactory.create(CIO.create()) }
        singleOf(::RemoteCoinDataSource).bind<CoinDataSource>()

        // Room Database & DAO
        single {
            Room
                .databaseBuilder(
                    androidContext(),
                    CryptoDatabase::class.java,
                    "crypto.db",
                ).build()
        }
        single { get<CryptoDatabase>().coinDao }

        // Store5 (Trails-style factory wiring)
        singleOf(::CoinFetcherFactory)
        singleOf(::CoinSourceOfTruthFactory)
        singleOf(::CoinUpdaterFactory)
        singleOf(::CoinBookkeeperFactory)
        single {
            CoinStoreFactory(
                fetcherFactory = get<CoinFetcherFactory>(),
                sourceOfTruthFactory = get<CoinSourceOfTruthFactory>(),
                updaterFactory = get<CoinUpdaterFactory>(),
                bookkeeperFactory = get<CoinBookkeeperFactory>(),
            )
        }
        single<CoinStore> { get<CoinStoreFactory>().create() }

        // Repository
        singleOf(::OfflineFirstCoinRepository).bind<CoinRepository>()

        viewModelOf(::CoinListViewModel)
    }
