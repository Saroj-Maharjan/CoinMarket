package com.sawrose.cryptotracker.crypto.data.store.fetcher

import com.sawrose.cryptotracker.core.domain.util.Result
import com.sawrose.cryptotracker.crypto.domain.CoinDataSource
import com.sawrose.cryptotracker.crypto.data.store.CoinOperation
import com.sawrose.cryptotracker.crypto.data.store.CoinOutput
import com.sawrose.cryptotracker.crypto.data.store.Factory
import kotlinx.coroutines.flow.flow
import org.mobilenativefoundation.store.store5.Fetcher

/**
 * Creates the Store5 [Fetcher] that routes [CoinOperation.Query] requests to [CoinDataSource].
 */
class CoinFetcherFactory(
    private val remoteCoinDataSource: CoinDataSource,
) : Factory<Fetcher<CoinOperation, CoinOutput>> {
    override fun create(): Fetcher<CoinOperation, CoinOutput> =
        Fetcher.ofFlow { operation ->
            // Fetcher is only invoked for read queries, never local mutations.
            require(operation is CoinOperation.Query)
            flow {
                when (operation) {
                    CoinOperation.Query.AllCoins -> {
                        when (val result = remoteCoinDataSource.getCoins()) {
                            is Result.Success -> emit(CoinOutput.Coins(result.data))
                            // Unchecked exception avoids UndeclaredThrowableException wrapping under debug coroutine proxies.
                            is Result.Error -> throw IllegalStateException(result.error.name)
                        }
                    }

                    is CoinOperation.Query.CoinHistory -> {
                        val result =
                            remoteCoinDataSource.getCoinHistory(
                                coinId = operation.coinId,
                                start = operation.start,
                                endRange = operation.endRange,
                            )
                        when (result) {
                            is Result.Success -> emit(CoinOutput.History(result.data))
                            is Result.Error -> throw IllegalStateException(result.error.name)
                        }
                    }
                }
            }
        }
}
