package com.sawrose.cryptotracker.crypto.data.store

/**
 * Factory abstraction matching Trails' Store5 component wiring.
 */
interface Factory<T : Any> {
    fun create(): T
}
