package com.sawrose.cryptotracker.crypto.data.store.bookkeeper

import com.sawrose.cryptotracker.crypto.data.local.CoinDao
import com.sawrose.cryptotracker.crypto.data.local.FailedSyncEntity
import com.sawrose.cryptotracker.crypto.data.store.CoinOperation
import com.sawrose.cryptotracker.crypto.data.store.Factory
import org.mobilenativefoundation.store.store5.Bookkeeper

/**
 * Creates the Room-backed [Bookkeeper] mapping matching queries and mutations to shared sync keys.
 */
class CoinBookkeeperFactory(
    private val coinDao: CoinDao,
) : Factory<Bookkeeper<CoinOperation>> {
    override fun create(): Bookkeeper<CoinOperation> =
        Bookkeeper.by(
            getLastFailedSync = { operation ->
                require(operation is CoinOperation.Query)
                coinDao.getFailedSync(keyFor(operation))
            },
            setLastFailedSync = { operation, timestamp ->
                require(operation is CoinOperation.Mutation)
                coinDao.insertFailedSync(FailedSyncEntity(keyFor(operation), timestamp))
                true
            },
            clear = { operation ->
                coinDao.deleteFailedSync(keyFor(operation))
                true
            },
            clearAll = {
                coinDao.deleteAllFailedSyncs()
                true
            },
        )

    private fun keyFor(operation: CoinOperation): String =
        when (operation) {
            CoinOperation.Query.AllCoins,
            CoinOperation.Mutation.WriteCoins,
            -> "COINS_LIST"

            is CoinOperation.Query.CoinHistory -> "COIN_HISTORY_${operation.coinId}"
            is CoinOperation.Mutation.WriteCoinHistory -> "COIN_HISTORY_${operation.coinId}"
        }
}
