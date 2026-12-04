package com.sawrose.cryptotracker.crypto.data.store.sot

import com.sawrose.cryptotracker.crypto.data.local.CoinDao
import com.sawrose.cryptotracker.crypto.data.local.CoinEntity
import com.sawrose.cryptotracker.crypto.data.local.CoinPriceEntity
import com.sawrose.cryptotracker.crypto.data.mappers.toCoin
import com.sawrose.cryptotracker.crypto.data.mappers.toCoinEntity
import com.sawrose.cryptotracker.crypto.data.mappers.toCoinPrice
import com.sawrose.cryptotracker.crypto.data.mappers.toCoinPriceEntity
import com.sawrose.cryptotracker.crypto.data.store.CoinOperation
import com.sawrose.cryptotracker.crypto.data.store.CoinOutput
import com.sawrose.cryptotracker.crypto.data.store.Factory
import kotlinx.coroutines.flow.map
import org.mobilenativefoundation.store.store5.SourceOfTruth

/**
 * Creates the Room-backed [SourceOfTruth] for [CoinOperation] reads, writes, and deletes.
 */
class CoinSourceOfTruthFactory(
    private val coinDao: CoinDao,
) : Factory<SourceOfTruth<CoinOperation, CoinOutput, CoinOutput>> {
    override fun create(): SourceOfTruth<CoinOperation, CoinOutput, CoinOutput> =
        SourceOfTruth.of(
            reader = { operation ->
                require(operation is CoinOperation.Query)
                when (operation) {
                    CoinOperation.Query.AllCoins -> {
                        coinDao.observeCoins().map { entities ->
                            if (entities.isEmpty()) null else CoinOutput.Coins(entities.map(CoinEntity::toCoin))
                        }
                    }

                    is CoinOperation.Query.CoinHistory -> {
                        coinDao.observeHistory(operation.coinId).map { entities ->
                            if (entities.isEmpty()) null else CoinOutput.History(entities.map(CoinPriceEntity::toCoinPrice))
                        }
                    }
                }
            },
            writer = { operation, output ->
                when (operation) {
                    CoinOperation.Query.AllCoins,
                    CoinOperation.Mutation.WriteCoins,
                    -> {
                        require(output is CoinOutput.Coins)
                        coinDao.replaceCoins(output.values.map { it.toCoinEntity() })
                    }

                    is CoinOperation.Query.CoinHistory -> {
                        require(output is CoinOutput.History)
                        coinDao.replaceHistory(
                            coinId = operation.coinId,
                            prices = output.values.map { it.toCoinPriceEntity(operation.coinId) },
                        )
                    }

                    is CoinOperation.Mutation.WriteCoinHistory -> {
                        require(output is CoinOutput.History)
                        coinDao.replaceHistory(
                            coinId = operation.coinId,
                            prices = output.values.map { it.toCoinPriceEntity(operation.coinId) },
                        )
                    }
                }
            },
            delete = { operation ->
                when (operation) {
                    CoinOperation.Query.AllCoins,
                    CoinOperation.Mutation.WriteCoins,
                    -> coinDao.deleteAllCoins()

                    is CoinOperation.Query.CoinHistory -> coinDao.deleteHistory(operation.coinId)
                    is CoinOperation.Mutation.WriteCoinHistory -> coinDao.deleteHistory(operation.coinId)
                }
            },
            deleteAll = {
                coinDao.deleteAllCoins()
                coinDao.deleteAllHistory()
            },
        )
}
