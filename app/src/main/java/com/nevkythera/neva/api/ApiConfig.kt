@file:OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)

/**
 * API endpoints, shared HttpClient, and lenient JSON configuration for the network layer.
 */

package com.nevkythera.neva.api

import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.header
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

class NevaNetworkException(message: String, cause: Throwable? = null) : Exception(message, cause)

object ApiConfig {
    var apiBaseUrl: String = "https://api.smallfun.cn/"
    var uploadBaseUrl: String = "https://file.smallfun.cn/"
    var lanzouBaseUrl: String = "http://py.smallfun.cn"

    const val BILI_BASE_URL = "https://api.bilibili.com/"
    const val GITEE_RELEASE_URL = "https://gitee.com/api/v5/repos/Voltula/bbq/releases/latest"
    const val LANZOU_RESOLVE_URL = "https://api.pearapi.ai/api/lanzou/api.php"

    val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
        encodeDefaults = true
    }
}

internal fun createHttpClient(timeoutMillis: Long = 30_000L): HttpClient = HttpClient {
    install(ContentNegotiation) {
        json(ApiConfig.json)
    }
    install(HttpTimeout) {
        requestTimeoutMillis = timeoutMillis
        connectTimeoutMillis = timeoutMillis
        socketTimeoutMillis = timeoutMillis
    }
    defaultRequest {
        header(HttpHeaders.Accept, ContentType.Application.Json.toString())
        header(HttpHeaders.ContentType, ContentType.Application.FormUrlEncoded.toString())
    }
}
