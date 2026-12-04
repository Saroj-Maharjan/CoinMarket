package com.sawrose.cryptotracker.crypto.data

import com.sawrose.cryptotracker.crypto.data.store.CoinOperation
import com.sawrose.cryptotracker.crypto.data.store.CoinOutput
import com.sawrose.cryptotracker.crypto.data.store.CoinStore
import com.sawrose.cryptotracker.crypto.data.store.CoinWriteResponse
import com.sawrose.cryptotracker.crypto.domain.Coin
import com.sawrose.cryptotracker.crypto.domain.CoinPrice
import com.sawrose.cryptotracker.crypto.domain.CoinRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.mobilenativefoundation.store.store5.ExperimentalStoreApi
import org.mobilenativefoundation.store.store5.StoreReadRequest
import org.mobilenativefoundation.store.store5.StoreReadResponse
import org.mobilenativefoundation.store.store5.StoreWriteRequest
import java.time.ZonedDateTime

@OptIn(ExperimentalStoreApi::class)
class OfflineFirstCoinRepository(
    private val coinStore: CoinStore,
) : CoinRepository {
    override fun getCoins(): Flow<StoreReadResponse<List<Coin>>> =
        coinStore
            .stream<CoinWriteResponse>(
                StoreReadRequest.cached(
                    key = CoinOperation.Query.AllCoins,
                    refresh = true,
                ),
            ).map { response ->
                response.mapData { (it as CoinOutput.Coins).values }
            }

    override fun getCoinHistory(
        coinId: String,
        start: ZonedDateTime,
        endRange: ZonedDateTime,
    ): Flow<StoreReadResponse<List<CoinPrice>>> =
        coinStore
            .stream<CoinWriteResponse>(
                StoreReadRequest.cached(
                    key = CoinOperation.Query.CoinHistory(coinId, start, endRange),
                    refresh = true,
                ),
            ).map { response ->
                response.mapData { (it as CoinOutput.History).values }
            }

    override suspend fun writeCoins(coins: List<Coin>) {
        coinStore.write(
            StoreWriteRequest.of<CoinOperation, CoinOutput, CoinWriteResponse>(
                key = CoinOperation.Mutation.WriteCoins,
                value = CoinOutput.Coins(coins),
            ),
        )
    }

    override suspend fun writeCoinHistory(
        coinId: String,
        start: ZonedDateTime,
        endRange: ZonedDateTime,
        history: List<CoinPrice>,
    ) {
        coinStore.write(
            StoreWriteRequest.of<CoinOperation, CoinOutput, CoinWriteResponse>(
                key = CoinOperation.Mutation.WriteCoinHistory(coinId),
                value = CoinOutput.History(history),
            ),
        )
    }

    private inline fun <T : Any> StoreReadResponse<CoinOutput>.mapData(
        transform: (CoinOutput) -> T,
    ): StoreReadResponse<T> =
        when (this) {
            is StoreReadResponse.Data -> StoreReadResponse.Data(transform(value), origin)
            is StoreReadResponse.Loading -> this
            is StoreReadResponse.NoNewData -> this
            is StoreReadResponse.Error -> this
        }
}
