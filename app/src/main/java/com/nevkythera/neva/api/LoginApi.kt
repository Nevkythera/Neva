/**
 * Login endpoint. Sends credentials as form data and returns a Result with token on success.
 */

package com.nevkythera.neva.api

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement

object LoginApi {

    sealed interface Result {
        data class Success(val token: String, val userId: Long, val username: String) : Result
        data class Failure(val message: String) : Result
    }

    suspend fun login(username: String, password: String, device: String): Result =
        withContext(Dispatchers.IO) {
            val response = XiaoQuApi.ApiServiceImpl.login(
                username = username,
                password = password,
                device = device,
            )
            if (response.isFailure) {
                return@withContext Result.Failure(
                    response.exceptionOrNull()?.message ?: "网络异常"
                )
            }
            val body = response.getOrNull()
            val dataElement = body?.data
            if (body == null || body.code != 1 || dataElement !is JsonObject) {
                return@withContext Result.Failure(body?.msg?.ifEmpty { "登录失败" } ?: "登录失败")
            }
            val data = runCatching {
                ApiConfig.json.decodeFromJsonElement<LoginData>(dataElement)
            }.getOrNull()
                ?: return@withContext Result.Failure(body.msg.ifEmpty { "登录失败" })
            if (data.usertoken.isEmpty()) {
                return@withContext Result.Failure("响应缺少 usertoken")
            }
            Result.Success(data.usertoken, data.id, data.username)
        }
}
