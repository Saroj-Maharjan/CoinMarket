package com.sawrose.cryptotracker.core.data.networking

import com.sawrose.cryptotracker.BuildConfig

fun constructUrl(url: String): String =
    when {
        url.contains(BuildConfig.BASE_URL) -> url
        url.startsWith("/") -> BuildConfig.BASE_URL + url.drop(1)
        else -> BuildConfig.BASE_URL + url
    }
