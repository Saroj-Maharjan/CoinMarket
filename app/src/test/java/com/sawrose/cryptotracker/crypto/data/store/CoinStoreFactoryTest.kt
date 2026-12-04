package com.sawrose.cryptotracker.crypto.data.store

import com.sawrose.cryptotracker.core.domain.util.NetworkError
import com.sawrose.cryptotracker.core.domain.util.Result
import com.sawrose.cryptotracker.crypto.data.OfflineFirstCoinRepository
import com.sawrose.cryptotracker.crypto.data.local.CoinDao
import com.sawrose.cryptotracker.crypto.data.local.CoinEntity
import com.sawrose.cryptotracker.crypto.data.local.CoinPriceEntity
import com.sawrose.cryptotracker.crypto.data.local.FailedSyncEntity
import com.sawrose.cryptotracker.crypto.data.store.bookkeeper.CoinBookkeeperFactory
import com.sawrose.cryptotracker.crypto.data.store.fetcher.CoinFetcherFactory
import com.sawrose.cryptotracker.crypto.data.store.sot.CoinSourceOfTruthFactory
import com.sawrose.cryptotracker.crypto.data.store.updater.CoinUpdaterFactory
import com.sawrose.cryptotracker.crypto.domain.Coin
import com.sawrose.cryptotracker.crypto.domain.CoinDataSource
import com.sawrose.cryptotracker.crypto.domain.CoinPrice
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mobilenativefoundation.store.store5.StoreReadResponse
import java.time.ZoneOffset
import java.time.ZonedDateTime

class CoinStoreFactoryTest {
    private fun createRepository(
        dataSource: FakeCoinDataSource = FakeCoinDataSource(),
        dao: FakeCoinDao = FakeCoinDao(),
    ): OfflineFirstCoinRepository {
        val store =
            CoinStoreFactory(
                fetcherFactory = CoinFetcherFactory(dataSource),
                sourceOfTruthFactory = CoinSourceOfTruthFactory(dao),
                updaterFactory = CoinUpdaterFactory(),
                bookkeeperFactory = CoinBookkeeperFactory(dao),
            ).create()
        return OfflineFirstCoinRepository(store)
    }

    @Test
    fun getCoins_fetchesRemoteAndCachesInDao() =
        runBlocking {
            val expectedCoins = listOf(sampleCoin())
            val dao = FakeCoinDao()
            val repo = createRepository(FakeCoinDataSource(coinsResult = Result.Success(expectedCoins)), dao)

            val response = repo.getCoins().first { it is StoreReadResponse.Data }
            assertEquals(expectedCoins, (response as StoreReadResponse.Data).value)
            assertEquals(1, dao.observeCoins().first().size)
        }

    @Test
    fun getCoinHistory_fetchesRemoteAndCachesInDao() =
        runBlocking {
            val now = ZonedDateTime.of(2026, 1, 1, 12, 0, 0, 0, ZoneOffset.UTC)
            val expectedHistory = listOf(CoinPrice(priceUsd = 95_000.0, dateTime = now))
            val dao = FakeCoinDao()
            val repo = createRepository(FakeCoinDataSource(historyResult = Result.Success(expectedHistory)), dao)

            val response =
                repo.getCoinHistory("bitcoin", now.minusDays(5), now).first { it is StoreReadResponse.Data }
            assertEquals(expectedHistory, (response as StoreReadResponse.Data).value)
            assertEquals(1, dao.observeHistory("bitcoin").first().size)
        }

    @Test
    fun writeCoinsAndHistory_persistThroughStoreToDao() =
        runBlocking {
            val now = ZonedDateTime.of(2026, 1, 1, 12, 0, 0, 0, ZoneOffset.UTC)
            val dao = FakeCoinDao()
            val repo = createRepository(FakeCoinDataSource(), dao)
            val coins = listOf(sampleCoin("ethereum", 2, "Ethereum", "ETH"))
            val history = listOf(CoinPrice(priceUsd = 3_500.0, dateTime = now))

            repo.writeCoins(coins)
            repo.writeCoinHistory("ethereum", now.minusDays(1), now, history)

            assertEquals(listOf("ethereum"), dao.observeCoins().first().map { it.id })
            assertEquals(listOf(3_500.0), dao.observeHistory("ethereum").first().map { it.priceUsd })
        }

    @Test
    fun bookkeeper_sharesKeysAcrossMatchingMutationAndQuery() =
        runBlocking {
            val now = ZonedDateTime.of(2026, 1, 1, 12, 0, 0, 0, ZoneOffset.UTC)
            val dao = FakeCoinDao()
            val bookkeeper = CoinBookkeeperFactory(dao).create()

            assertTrue(bookkeeper.setLastFailedSync(CoinOperation.Mutation.WriteCoins, 123L))
            assertEquals(123L, bookkeeper.getLastFailedSync(CoinOperation.Query.AllCoins))
            assertTrue(bookkeeper.clear(CoinOperation.Query.AllCoins))
            assertNull(bookkeeper.getLastFailedSync(CoinOperation.Query.AllCoins))

            val historyQuery = CoinOperation.Query.CoinHistory("bitcoin", now.minusDays(1), now)
            assertTrue(bookkeeper.setLastFailedSync(CoinOperation.Mutation.WriteCoinHistory("bitcoin"), 456L))
            assertEquals(456L, bookkeeper.getLastFailedSync(historyQuery))
            assertTrue(bookkeeper.clearAll())
            assertNull(bookkeeper.getLastFailedSync(historyQuery))
        }

    @Test
    fun getCoins_remoteError_emitsExceptionWithNetworkErrorName() =
        runBlocking {
            val repo =
                createRepository(
                    FakeCoinDataSource(coinsResult = Result.Error(NetworkError.NO_INTERNET_CONNECTION)),
                    FakeCoinDao(),
                )

            val response = repo.getCoins().first { it is StoreReadResponse.Error }
            val error = response as StoreReadResponse.Error.Exception
            assertEquals(NetworkError.NO_INTERNET_CONNECTION.name, error.error.message)
        }

    private fun sampleCoin(
        id: String = "bitcoin",
        rank: Int = 1,
        name: String = "Bitcoin",
        symbol: String = "BTC",
    ) = Coin(
        id = id,
        rank = rank,
        name = name,
        symbol = symbol,
        marketCapUsd = 1_000_000.0,
        priceUsd = 90_000.0,
        changePercent24Hr = 1.5,
    )

    private class FakeCoinDataSource(
        private val coinsResult: Result<List<Coin>, NetworkError> = Result.Success(emptyList()),
        private val historyResult: Result<List<CoinPrice>, NetworkError> = Result.Success(emptyList()),
    ) : CoinDataSource {
        override suspend fun getCoins(): Result<List<Coin>, NetworkError> = coinsResult

        override suspend fun getCoinHistory(
            coinId: String,
            start: ZonedDateTime,
            endRange: ZonedDateTime,
        ): Result<List<CoinPrice>, NetworkError> = historyResult
    }

    private class FakeCoinDao : CoinDao {
        private val coins = MutableStateFlow<List<CoinEntity>>(emptyList())
        private val prices = MutableStateFlow<List<CoinPriceEntity>>(emptyList())
        private val failedSyncs = mutableMapOf<String, Long>()

        override fun observeCoins(): Flow<List<CoinEntity>> = coins

        override suspend fun insertCoins(coins: List<CoinEntity>) {
            val byId = this.coins.value.associateBy { it.id }.toMutableMap()
            coins.forEach { byId[it.id] = it }
            this.coins.value = byId.values.sortedBy { it.rank }
        }

        override suspend fun deleteAllCoins() {
            coins.value = emptyList()
        }

        override fun observeHistory(coinId: String): Flow<List<CoinPriceEntity>> =
            prices.map { list -> list.filter { it.coinId == coinId }.sortedBy { it.dateTime } }

        override suspend fun insertHistory(prices: List<CoinPriceEntity>) {
            val byKey = this.prices.value.associateBy { it.coinId to it.dateTime }.toMutableMap()
            prices.forEach { byKey[it.coinId to it.dateTime] = it }
            this.prices.value = byKey.values.toList()
        }

        override suspend fun deleteHistory(coinId: String) {
            prices.value = prices.value.filterNot { it.coinId == coinId }
        }

        override suspend fun deleteAllHistory() {
            prices.value = emptyList()
        }

        override suspend fun getFailedSync(key: String): Long? = failedSyncs[key]

        override suspend fun insertFailedSync(failedSync: FailedSyncEntity) {
            failedSyncs[failedSync.key] = failedSync.timestamp
        }

        override suspend fun deleteFailedSync(key: String) {
            failedSyncs.remove(key)
        }

        override suspend fun deleteAllFailedSyncs() {
            failedSyncs.clear()
        }
    }
}
