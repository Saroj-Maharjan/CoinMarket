package com.sawrose.cryptotracker.crypto.data.store.updater

import com.sawrose.cryptotracker.crypto.data.store.CoinOperation
import com.sawrose.cryptotracker.crypto.data.store.CoinOutput
import com.sawrose.cryptotracker.crypto.data.store.CoinWriteResponse
import com.sawrose.cryptotracker.crypto.data.store.Factory
import org.mobilenativefoundation.store.store5.Updater
import org.mobilenativefoundation.store.store5.UpdaterResult

/**
 * Creates the Store5 [Updater] that handles local write mutations and eager conflict resolution.
 */
class CoinUpdaterFactory : Factory<Updater<CoinOperation, CoinOutput, CoinWriteResponse>> {
    override fun create(): Updater<CoinOperation, CoinOutput, CoinWriteResponse> =
        Updater.by(
            post = { operation, output ->
                handleOperation(operation, output)
            },
            onCompletion = null,
        )

    private fun handleOperation(
        operation: CoinOperation,
        output: CoinOutput,
    ): UpdaterResult {
        // shortcut: CoinCap API is read-only, so post acknowledges locally until a remote write endpoint exists.
        return when (operation) {
            CoinOperation.Query.AllCoins,
            CoinOperation.Mutation.WriteCoins,
            -> {
                require(output is CoinOutput.Coins)
                UpdaterResult.Success.Typed(CoinWriteResponse.Coins(output.values.size))
            }

            is CoinOperation.Query.CoinHistory,
            is CoinOperation.Mutation.WriteCoinHistory,
            -> {
                require(output is CoinOutput.History)
                UpdaterResult.Success.Typed(CoinWriteResponse.History(output.values.size))
            }
        }
    }
}
