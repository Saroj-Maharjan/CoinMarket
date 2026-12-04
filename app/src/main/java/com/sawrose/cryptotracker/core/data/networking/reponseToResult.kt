package com.sawrose.cryptotracker.core.data.networking

import com.sawrose.cryptotracker.core.domain.util.NetworkError
import com.sawrose.cryptotracker.core.domain.util.Result
import io.ktor.client.call.NoTransformationFoundException
import io.ktor.client.call.body
import io.ktor.client.statement.HttpResponse

suspend inline fun <reified T> responseToResult(response: HttpResponse): Result<T, NetworkError> =
    when (response.status.value) {
        in 200..299 -> {
            try {
                val data = response.body<T>()
                Result.Success(data)
            } catch (e: NoTransformationFoundException) {
                Result.Error(NetworkError.SERIALIZATION_ERROR)
            }
        }

        408 -> {
            Result.Error(NetworkError.REQUEST_TIMEOUT)
        }

        429 -> {
            Result.Error(NetworkError.TOO_MANY_REQUESTS)
        }

        in 500 until 600 -> {
            Result.Error(NetworkError.SERVER_ERROR)
        }

        else -> {
            Result.Error(NetworkError.UNKNOWN_ERROR)
        }
    }
