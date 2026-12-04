package com.sawrose.cryptotracker.crypto.data.store

import org.mobilenativefoundation.store.store5.Bookkeeper
import org.mobilenativefoundation.store.store5.Converter
import org.mobilenativefoundation.store.store5.ExperimentalStoreApi
import org.mobilenativefoundation.store.store5.Fetcher
import org.mobilenativefoundation.store.store5.MutableStoreBuilder
import org.mobilenativefoundation.store.store5.SourceOfTruth
import org.mobilenativefoundation.store.store5.Updater

/**
 * Assembles the unified [CoinStore] from its [Factory] components, following Trails' Store5 layout.
 */
@OptIn(ExperimentalStoreApi::class)
class CoinStoreFactory(
    private val fetcherFactory: Factory<Fetcher<CoinOperation, CoinOutput>>,
    private val sourceOfTruthFactory: Factory<SourceOfTruth<CoinOperation, CoinOutput, CoinOutput>>,
    private val updaterFactory: Factory<Updater<CoinOperation, CoinOutput, CoinWriteResponse>>,
    private val bookkeeperFactory: Factory<Bookkeeper<CoinOperation>>,
) : Factory<CoinStore> {
    override fun create(): CoinStore =
        MutableStoreBuilder
            .from(
                fetcher = fetcherFactory.create(),
                sourceOfTruth = sourceOfTruthFactory.create(),
                converter = createConverter(),
            ).build(
                updater = updaterFactory.create(),
                bookkeeper = bookkeeperFactory.create(),
            )

    private fun createConverter(): Converter<CoinOutput, CoinOutput, CoinOutput> =
        Converter
            .Builder<CoinOutput, CoinOutput, CoinOutput>()
            .fromNetworkToLocal { it }
            .fromOutputToLocal { it }
            .build()
}
