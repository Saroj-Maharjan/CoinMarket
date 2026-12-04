package com.sawrose.cryptotracker.crypto.data.store

import com.sawrose.cryptotracker.crypto.domain.Coin
import com.sawrose.cryptotracker.crypto.domain.CoinPrice
import org.mobilenativefoundation.store.store5.ExperimentalStoreApi
import org.mobilenativefoundation.store.store5.MutableStore
import java.time.ZonedDateTime

/**
 * Unified Store5 operation key covering both reads ([Query]) and writes ([Mutation]).
 */
sealed interface CoinOperation {
    sealed interface Query : CoinOperation {
        data object AllCoins : Query

        data class CoinHistory(
            val coinId: String,
            val start: ZonedDateTime,
            val endRange: ZonedDateTime,
        ) : Query
    }

    sealed interface Mutation : CoinOperation {
        data object WriteCoins : Mutation

        data class WriteCoinHistory(
            val coinId: String,
        ) : Mutation
    }
}

/**
 * Unified output payload stored and emitted by [CoinStore].
 */
sealed interface CoinOutput {
    data class Coins(
        val values: List<Coin>,
    ) : CoinOutput

    data class History(
        val values: List<CoinPrice>,
    ) : CoinOutput
}

/**
 * Typed write response emitted by [CoinStore] mutations.
 */
sealed interface CoinWriteResponse {
    data class Coins(
        val count: Int,
    ) : CoinWriteResponse

    data class History(
        val count: Int,
    ) : CoinWriteResponse
}

@OptIn(ExperimentalStoreApi::class)
typealias CoinStore = MutableStore<CoinOperation, CoinOutput>
