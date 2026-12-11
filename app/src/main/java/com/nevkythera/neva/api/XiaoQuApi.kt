/**
 * Main XiaoQu API client. All requests share a safeApiCall skeleton that retries, detects
 * expired tokens, and decodes responses. The token is passed explicitly by callers.
 */

package com.nevkythera.neva.api

import io.ktor.client.call.body
import io.ktor.client.request.forms.FormDataContent
import io.ktor.client.request.forms.MultiPartFormDataContent
import io.ktor.client.request.forms.formData
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.prepareGet
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.request.url
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.utils.io.readAvailable
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.Parameters
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.time.Duration.Companion.milliseconds

object XiaoQuApi {

    private const val MAX_RETRIES = 3
    private val RETRY_DELAY = 1000.milliseconds
    private const val API_PREFIX = "api/"
    private const val CODE_TOKEN_EXPIRED = 401

    private val httpClient = createHttpClient()

    // Reuse downloaded avatar bytes across cards; bounded LRU avoids unbounded memory growth.
    private val imageBytesCache = object : LinkedHashMap<String, ByteArray>(128, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ByteArray>?): Boolean = size > 96
    }
    // Short-lived failure memo stops repeated requests to dead image hosts while scrolling.
    private val imageFailureCache = java.util.concurrent.ConcurrentHashMap<String, Long>()
    private const val IMAGE_FAILURE_TTL_MS = 60_000L

    private suspend inline fun <reified T> safeApiCall(block: suspend () -> HttpResponse): Result<T> {
        repeat(MAX_RETRIES) { attempt ->
            try {
                val response = block()
                if (!response.status.isSuccess()) {
                    throw NevaNetworkException("HTTP Error: ${response.status}")
                }
                val text = response.bodyAsText()

                detectTokenExpired(text)

                return Result.success(ApiConfig.json.decodeFromString<T>(text))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (attempt == MAX_RETRIES - 1) return Result.failure(e)
                delay(RETRY_DELAY)
            }
        }
        return Result.failure(NevaNetworkException("Failed after $MAX_RETRIES attempts"))
    }

    private fun detectTokenExpired(text: String) {
        try {
            val root = ApiConfig.json.parseToJsonElement(text) as? JsonObject ?: return
            val code = (root["code"] as? JsonPrimitive)?.content?.toIntOrNull()
            if (code == CODE_TOKEN_EXPIRED) TokenExpiredBus.notifyExpired()
        } catch (_: Exception) {
        }
    }

    private suspend inline fun <reified T> request(
        url: String,
        method: HttpMethod = HttpMethod.Post,
        parameters: Parameters = Parameters.Empty
    ): Result<T> = safeApiCall {
        val absoluteUrl = if (url.startsWith("http://") || url.startsWith("https://")) {
            url
        } else {
            val base = ApiConfig.apiBaseUrl.removeSuffix("/")
            val path = url.removePrefix("/")
            "$base/$path"
        }
        httpClient.request(absoluteUrl) {
            this.method = method
            setBody(FormDataContent(parameters))
        }
    }

    interface ApiService {
        suspend fun login(appid: Int = 1, username: String, password: String, device: String): Result<LoginResponse>
        suspend fun heartbeat(appid: Int = 1, token: String): Result<HeartbeatResponse>
        suspend fun getPostsList(appid: Int = 1, limit: Int, page: Int, sort: String = "create_time", sortOrder: String = "desc", sectionId: Int? = null, userId: Long? = null): Result<PostListResponse>
        suspend fun getUserInfo(appid: Int = 1, token: String): Result<UserInfoResponse>
        suspend fun getPostDetail(appid: Int = 1, token: String, postId: Long): Result<PostDetailResponse>
        suspend fun getPostComments(appid: Int = 1, postId: Long, limit: Int, page: Int, sort: String = "time", sortOrder: String = "desc"): Result<CommentListResponse>
        suspend fun createPost(appid: Int = 1, token: String, title: String, content: String, sectionId: Int, imageUrls: String? = null, paidReading: Int = 0, downloadMethod: Int = 0): Result<BaseResponse>
        suspend fun getAppsList(appid: Int = 1, limit: Int, page: Int, sort: String = "update_time", sortOrder: String = "desc", categoryId: Int? = null, subCategoryId: Int? = null, appName: String? = null, userId: Long? = null): Result<AppListResponse>
        suspend fun getAppsInformation(appid: Int = 1, token: String, appsId: Long, appsVersionId: Long): Result<AppDetailResponse>
        suspend fun getAppsCommentList(appid: Int = 1, appsId: Long, appsVersionId: Long, limit: Int, page: Int, sortOrder: String = "asc"): Result<AppCommentListResponse>
        suspend fun postComment(appid: Int = 1, token: String, content: String, userId: Long, postId: Long? = null, parentId: Long? = null, imageUrl: String? = null): Result<BaseResponse>
        suspend fun getMessageNotifications(appid: Int = 1, token: String, limit: Int, page: Int): Result<MessageNotificationResponse>
        suspend fun getBrowseHistory(appid: Int = 1, token: String, limit: Int = 10, page: Int): Result<BrowseHistoryResponse>
        suspend fun getLikesRecords(appid: Int = 1, token: String, limit: Int = 10, page: Int): Result<PostListResponse>
        suspend fun searchPosts(appid: Int = 1, query: String, limit: Int = 10, page: Int, sort: String = "create_time", sortOrder: String = "desc", userId: Long? = null): Result<PostListResponse>
        suspend fun getHotPostsList(appid: Int = 1, limit: Int, page: Int, sortOrder: String = "desc", sort: String = "score"): Result<PostListResponse>
        suspend fun getMyFollowingPosts(appid: Int = 1, token: String, limit: Int, page: Int): Result<PostListResponse>
        suspend fun likePost(appid: Int = 1, token: String, postId: Long): Result<BaseResponse>
        suspend fun deletePost(appid: Int = 1, token: String, postId: Long): Result<BaseResponse>
        suspend fun getFanList(appid: Int = 1, token: String, limit: Int = 10, page: Int): Result<UserListResponse>
        suspend fun getFollowList(appid: Int = 1, token: String, limit: Int = 10, page: Int): Result<UserListResponse>
        suspend fun getUserInformation(appid: Int = 1, userId: Long, token: String): Result<UserInformationResponse>
        suspend fun deleteComment(appid: Int = 1, token: String, commentId: Long): Result<BaseResponse>
        suspend fun getUserBilling(appid: Int = 1, token: String, limit: Int, page: Int): Result<BillingResponse>
        suspend fun payForApp(appid: Int = 1, token: String, appsId: Long, appsVersionId: Long, money: Int, type: Int = 0): Result<BaseResponse>
        suspend fun addDownloadCount(appid: Int = 1, appsId: Long): Result<BaseResponse>
        suspend fun rewardPost(appid: Int = 1, token: String, postId: Long, money: Int, payment: Int = 0): Result<BaseResponse>
        suspend fun postAppComment(appid: Int = 1, token: String, content: String, appsId: Long, appsVersionId: Long, parentId: Long? = null, imageUrl: String? = null): Result<BaseResponse>
        suspend fun deleteAppComment(appid: Int = 1, token: String, commentId: Long): Result<BaseResponse>
        suspend fun userSignIn(appid: Int = 1, token: String): Result<BaseResponse>
        suspend fun register(appid: Int = 1, username: String, password: String, email: String, device: String, captcha: String): Result<BaseResponse>
        suspend fun modifyUserInfo(appid: Int = 1, token: String, nickname: String? = null, qq: String? = null): Result<BaseResponse>
        suspend fun releaseApp(appid: Int = 1, usertoken: String, appname: String, icon: String?, app_size: String, app_introduce: String, app_introduction_image: String?, file: String, app_explain: String?, app_version: String, is_pay: Int, pay_money: String?, category_id: Int, sub_category_id: Int): Result<BaseResponse>
        suspend fun updateApp(appid: Int = 1, usertoken: String, apps_id: Long, appname: String, icon: String?, app_size: String, app_introduce: String, app_introduction_image: String, file: String, app_explain: String?, app_version: String, is_pay: Int, pay_money: String?, category_id: Int, sub_category_id: Int): Result<BaseResponse>
        suspend fun deleteApp(appid: Int = 1, usertoken: String, apps_id: Long, app_version_id: Long): Result<BaseResponse>
        suspend fun getRankingList(appid: Int = 1, sort: String = "money", sortOrder: String = "desc", limit: Int = 15, page: Int): Result<RankingListResponse>
        suspend fun followUser(appid: Int = 1, token: String, followedId: Long): Result<BaseResponse>
        suspend fun uploadAvatar(appid: Int, token: String, file: ByteArray, filename: String): Result<BaseResponse>
        suspend fun getLatestRelease(): Result<UpdateInfo>
    }

    object ApiServiceImpl : ApiService {
        override suspend fun login(appid: Int, username: String, password: String, device: String): Result<LoginResponse> =
            request("${API_PREFIX}login", parameters = Parameters.build {
                append("appid", appid.toString())
                append("username", username)
                append("password", password)
                append("device", device)
            })

        override suspend fun heartbeat(appid: Int, token: String): Result<HeartbeatResponse> =
            request("${API_PREFIX}user_heartbeat", parameters = Parameters.build {
                append("appid", appid.toString())
                append("usertoken", token)
            })

        override suspend fun getPostsList(appid: Int, limit: Int, page: Int, sort: String, sortOrder: String, sectionId: Int?, userId: Long?): Result<PostListResponse> =
            request("${API_PREFIX}get_posts_list", parameters = Parameters.build {
                append("appid", appid.toString())
                append("limit", limit.toString())
                append("page", page.toString())
                append("sort", sort)
                append("sortOrder", sortOrder)
                sectionId?.let { append("sectionid", it.toString()) }
                userId?.let { append("userid", it.toString()) }
            })

        override suspend fun getUserInfo(appid: Int, token: String): Result<UserInfoResponse> =
            request("${API_PREFIX}get_user_other_information", parameters = Parameters.build {
                append("appid", appid.toString())
                append("usertoken", token)
            })

        override suspend fun getPostDetail(appid: Int, token: String, postId: Long): Result<PostDetailResponse> =
            request("${API_PREFIX}get_post_information", parameters = Parameters.build {
                append("appid", appid.toString())
                append("usertoken", token)
                append("postid", postId.toString())
            })

        override suspend fun getPostComments(appid: Int, postId: Long, limit: Int, page: Int, sort: String, sortOrder: String): Result<CommentListResponse> =
            request("${API_PREFIX}get_list_comments", parameters = Parameters.build {
                append("appid", appid.toString())
                append("postid", postId.toString())
                append("limit", limit.toString())
                append("page", page.toString())
                append("sort", sort)
                append("sortOrder", sortOrder)
            })

        override suspend fun createPost(appid: Int, token: String, title: String, content: String, sectionId: Int, imageUrls: String?, paidReading: Int, downloadMethod: Int): Result<BaseResponse> =
            request("${API_PREFIX}post", parameters = Parameters.build {
                append("appid", appid.toString())
                append("usertoken", token)
                append("title", title)
                append("content", content)
                append("subsectionid", sectionId.toString())
                imageUrls?.let { append("network_picture", it) }
                append("paid_reading", paidReading.toString())
                append("file_download_method", downloadMethod.toString())
            })

        override suspend fun getAppsList(appid: Int, limit: Int, page: Int, sort: String, sortOrder: String, categoryId: Int?, subCategoryId: Int?, appName: String?, userId: Long?): Result<AppListResponse> =
            request("${API_PREFIX}get_apps_list", parameters = Parameters.build {
                append("appid", appid.toString())
                append("limit", limit.toString())
                append("page", page.toString())
                append("sort", sort)
                append("sortOrder", sortOrder)
                categoryId?.let { append("category_id", it.toString()) }
                subCategoryId?.let { append("sub_category_id", it.toString()) }
                appName?.let { append("appname", it) }
                userId?.let { append("userid", it.toString()) }
            })

        override suspend fun getAppsInformation(appid: Int, token: String, appsId: Long, appsVersionId: Long): Result<AppDetailResponse> =
            request("${API_PREFIX}get_apps_information", parameters = Parameters.build {
                append("appid", appid.toString())
                append("usertoken", token)
                append("apps_id", appsId.toString())
                append("apps_version_id", appsVersionId.toString())
            })

        override suspend fun getAppsCommentList(appid: Int, appsId: Long, appsVersionId: Long, limit: Int, page: Int, sortOrder: String): Result<AppCommentListResponse> =
            request("${API_PREFIX}get_apps_comment_list", parameters = Parameters.build {
                append("appid", appid.toString())
                append("apps_id", appsId.toString())
                append("apps_version_id", appsVersionId.toString())
                append("limit", limit.toString())
                append("page", page.toString())
                append("sortOrder", sortOrder)
            })

        override suspend fun postComment(appid: Int, token: String, content: String, userId: Long, postId: Long?, parentId: Long?, imageUrl: String?): Result<BaseResponse> =
            request("${API_PREFIX}post_comment", parameters = Parameters.build {
                append("appid", appid.toString())
                append("usertoken", token)
                append("userid", userId.toString())
                append("content", content)
                postId?.let { append("postid", it.toString()) }
                parentId?.let { append("parentid", it.toString()) }
                imageUrl?.let { append("img", it) }
            })

        override suspend fun getMessageNotifications(appid: Int, token: String, limit: Int, page: Int): Result<MessageNotificationResponse> =
            request("${API_PREFIX}get_message_notifications", parameters = Parameters.build {
                append("appid", appid.toString())
                append("usertoken", token)
                append("limit", limit.toString())
                append("page", page.toString())
            })

        override suspend fun getBrowseHistory(appid: Int, token: String, limit: Int, page: Int): Result<BrowseHistoryResponse> =
            request("${API_PREFIX}browse_history", parameters = Parameters.build {
                append("appid", appid.toString())
                append("usertoken", token)
                append("limit", limit.toString())
                append("page", page.toString())
            })

        override suspend fun getLikesRecords(appid: Int, token: String, limit: Int, page: Int): Result<PostListResponse> =
            request("${API_PREFIX}get_likes_records", parameters = Parameters.build {
                append("appid", appid.toString())
                append("usertoken", token)
                append("limit", limit.toString())
                append("page", page.toString())
            })

        override suspend fun searchPosts(appid: Int, query: String, limit: Int, page: Int, sort: String, sortOrder: String, userId: Long?): Result<PostListResponse> =
            request("${API_PREFIX}get_posts_list", parameters = Parameters.build {
                append("appid", appid.toString())
                append("keyword", query)
                append("limit", limit.toString())
                append("page", page.toString())
                append("sort", sort)
                append("sortOrder", sortOrder)
                userId?.let { append("userid", it.toString()) }
            })

        override suspend fun getHotPostsList(appid: Int, limit: Int, page: Int, sortOrder: String, sort: String): Result<PostListResponse> =
            request("${API_PREFIX}get_posts_list", parameters = Parameters.build {
                append("appid", appid.toString())
                append("limit", limit.toString())
                append("page", page.toString())
                append("sortOrder", sortOrder)
                append("sort", sort)
            })

        override suspend fun getMyFollowingPosts(appid: Int, token: String, limit: Int, page: Int): Result<PostListResponse> =
            request("${API_PREFIX}get_my_following_posts", parameters = Parameters.build {
                append("appid", appid.toString())
                append("usertoken", token)
                append("limit", limit.toString())
                append("page", page.toString())
            })

        override suspend fun likePost(appid: Int, token: String, postId: Long): Result<BaseResponse> =
            request("${API_PREFIX}like_posts", parameters = Parameters.build {
                append("appid", appid.toString())
                append("usertoken", token)
                append("postid", postId.toString())
            })

        override suspend fun deletePost(appid: Int, token: String, postId: Long): Result<BaseResponse> =
            request("${API_PREFIX}delete_post", parameters = Parameters.build {
                append("appid", appid.toString())
                append("usertoken", token)
                append("postid", postId.toString())
            })

        override suspend fun getFanList(appid: Int, token: String, limit: Int, page: Int): Result<UserListResponse> =
            request("${API_PREFIX}get_fan_list", parameters = Parameters.build {
                append("appid", appid.toString())
                append("usertoken", token)
                append("limit", limit.toString())
                append("page", page.toString())
            })

        override suspend fun getFollowList(appid: Int, token: String, limit: Int, page: Int): Result<UserListResponse> =
            request("${API_PREFIX}get_follow_list", parameters = Parameters.build {
                append("appid", appid.toString())
                append("usertoken", token)
                append("limit", limit.toString())
                append("page", page.toString())
            })

        override suspend fun getUserInformation(appid: Int, userId: Long, token: String): Result<UserInformationResponse> =
            request("${API_PREFIX}get_user_information", parameters = Parameters.build {
                append("appid", appid.toString())
                append("userid", userId.toString())
                append("usertoken", token)
            })

        override suspend fun deleteComment(appid: Int, token: String, commentId: Long): Result<BaseResponse> =
            request("${API_PREFIX}delete_comment", parameters = Parameters.build {
                append("appid", appid.toString())
                append("usertoken", token)
                append("commentid", commentId.toString())
            })

        override suspend fun getUserBilling(appid: Int, token: String, limit: Int, page: Int): Result<BillingResponse> =
            request("${API_PREFIX}get_user_billing", parameters = Parameters.build {
                append("appid", appid.toString())
                append("usertoken", token)
                append("limit", limit.toString())
                append("page", page.toString())
            })

        override suspend fun payForApp(appid: Int, token: String, appsId: Long, appsVersionId: Long, money: Int, type: Int): Result<BaseResponse> =
            request("${API_PREFIX}pay_for_apps", parameters = Parameters.build {
                append("appid", appid.toString())
                append("usertoken", token)
                append("apps_id", appsId.toString())
                append("apps_version_id", appsVersionId.toString())
                append("money", money.toString())
                append("type", type.toString())
            })

        override suspend fun addDownloadCount(appid: Int, appsId: Long): Result<BaseResponse> =
            request("${API_PREFIX}add_download_count", parameters = Parameters.build {
                append("appid", appid.toString())
                append("apps_id", appsId.toString())
            })

        override suspend fun rewardPost(appid: Int, token: String, postId: Long, money: Int, payment: Int): Result<BaseResponse> =
            request("${API_PREFIX}reward_posts", parameters = Parameters.build {
                append("appid", appid.toString())
                append("usertoken", token)
                append("postid", postId.toString())
                append("money", money.toString())
                append("payment", payment.toString())
            })

        override suspend fun postAppComment(appid: Int, token: String, content: String, appsId: Long, appsVersionId: Long, parentId: Long?, imageUrl: String?): Result<BaseResponse> =
            request("${API_PREFIX}apps_add_comment", parameters = Parameters.build {
                append("appid", appid.toString())
                append("usertoken", token)
                append("content", content)
                append("apps_id", appsId.toString())
                append("apps_version_id", appsVersionId.toString())
                parentId?.let { append("parentid", it.toString()) }
                imageUrl?.let { append("img", it) }
            })

        override suspend fun deleteAppComment(appid: Int, token: String, commentId: Long): Result<BaseResponse> =
            request("${API_PREFIX}delete_apps_comment", parameters = Parameters.build {
                append("appid", appid.toString())
                append("usertoken", token)
                append("comment_id", commentId.toString())
            })

        override suspend fun userSignIn(appid: Int, token: String): Result<BaseResponse> =
            request("${API_PREFIX}user_sign_in", parameters = Parameters.build {
                append("appid", appid.toString())
                append("usertoken", token)
            })

        override suspend fun register(appid: Int, username: String, password: String, email: String, device: String, captcha: String): Result<BaseResponse> =
            request("${API_PREFIX}register", parameters = Parameters.build {
                append("appid", appid.toString())
                append("username", username)
                append("password", password)
                append("email", email)
                append("device", device)
                append("captcha", captcha)
            })

        override suspend fun modifyUserInfo(appid: Int, token: String, nickname: String?, qq: String?): Result<BaseResponse> =
            request("${API_PREFIX}modify_user_information", parameters = Parameters.build {
                append("appid", appid.toString())
                append("usertoken", token)
                nickname?.let { append("nickname", it) }
                qq?.let { append("qq", it) }
            })

        override suspend fun releaseApp(appid: Int, usertoken: String, appname: String, icon: String?, app_size: String, app_introduce: String, app_introduction_image: String?, file: String, app_explain: String?, app_version: String, is_pay: Int, pay_money: String?, category_id: Int, sub_category_id: Int): Result<BaseResponse> =
            request("${API_PREFIX}release_apps", parameters = Parameters.build {
                append("appid", appid.toString())
                append("usertoken", usertoken)
                append("appname", appname)
                icon?.let { append("icon", it) }
                append("app_size", app_size)
                append("app_introduce", app_introduce)
                app_introduction_image?.let { append("app_introduction_image", it) }
                append("file", file)
                app_explain?.let { append("app_explain", it) }
                append("app_version", app_version)
                append("is_pay", is_pay.toString())
                pay_money?.let { append("pay_money", it) }
                append("category_id", category_id.toString())
                append("sub_category_id", sub_category_id.toString())
            })

        override suspend fun updateApp(appid: Int, usertoken: String, apps_id: Long, appname: String, icon: String?, app_size: String, app_introduce: String, app_introduction_image: String, file: String, app_explain: String?, app_version: String, is_pay: Int, pay_money: String?, category_id: Int, sub_category_id: Int): Result<BaseResponse> =
            request("${API_PREFIX}release_new_version", parameters = Parameters.build {
                append("appid", appid.toString())
                append("usertoken", usertoken)
                append("apps_id", apps_id.toString())
                append("appname", appname)
                icon?.let { append("icon", it) }
                append("app_size", app_size)
                append("app_introduce", app_introduce)
                append("app_introduction_image", app_introduction_image)
                append("file", file)
                app_explain?.let { append("app_explain", it) }
                append("app_version", app_version)
                append("is_pay", is_pay.toString())
                pay_money?.let { append("pay_money", it) }
                append("category_id", category_id.toString())
                append("sub_category_id", sub_category_id.toString())
            })

        override suspend fun deleteApp(appid: Int, usertoken: String, apps_id: Long, app_version_id: Long): Result<BaseResponse> =
            request("${API_PREFIX}delete_apps", parameters = Parameters.build {
                append("appid", appid.toString())
                append("usertoken", usertoken)
                append("apps_id", apps_id.toString())
                append("app_version_id", app_version_id.toString())
            })

        override suspend fun getRankingList(appid: Int, sort: String, sortOrder: String, limit: Int, page: Int): Result<RankingListResponse> =
            request("${API_PREFIX}ranking_list", parameters = Parameters.build {
                append("appid", appid.toString())
                append("sort", sort)
                append("sortOrder", sortOrder)
                append("limit", limit.toString())
                append("page", page.toString())
            })

        override suspend fun getLatestRelease(): Result<UpdateInfo> = safeApiCall {
            httpClient.get(ApiConfig.GITEE_RELEASE_URL)
        }

        override suspend fun followUser(appid: Int, token: String, followedId: Long): Result<BaseResponse> =
            request("${API_PREFIX}follow_users", parameters = Parameters.build {
                append("appid", appid.toString())
                append("usertoken", token)
                append("followedid", followedId.toString())
            })

        override suspend fun uploadAvatar(appid: Int, token: String, file: ByteArray, filename: String): Result<BaseResponse> = runCatching {
            val base = ApiConfig.apiBaseUrl.removeSuffix("/")
            val absoluteUrl = "$base/${API_PREFIX}upload_avatar"
            val response: HttpResponse = httpClient.request(absoluteUrl) {
                method = HttpMethod.Post
                setBody(MultiPartFormDataContent(formData {
                    append("appid", appid.toString())
                    append("usertoken", token)
                    append("file", file, Headers.build {
                        append(HttpHeaders.ContentType, "image/png")
                        append(HttpHeaders.ContentDisposition, "filename=\"$filename\"")
                    })
                }))
            }
            if (!response.status.isSuccess()) throw NevaNetworkException("Upload failed: ${response.status}")
            val text = response.bodyAsText()
            detectTokenExpired(text)
            ApiConfig.json.decodeFromString<BaseResponse>(text)
        }
    }

    suspend fun uploadImageToBed(fileBytes: ByteArray, filename: String): Result<String> = runCatching {
        val absoluteUrl = "${ApiConfig.uploadBaseUrl.removeSuffix("/")}/api.php"
        val response: HttpResponse = httpClient.request(absoluteUrl) {
            method = HttpMethod.Post
            setBody(MultiPartFormDataContent(formData {
                append("file", fileBytes, Headers.build {
                    append(HttpHeaders.ContentType, "image/jpeg")
                    append(HttpHeaders.ContentDisposition, "filename=\"$filename\"")
                })
            }))
        }
        if (!response.status.isSuccess()) throw NevaNetworkException("Upload failed: ${response.status}")
        val body = response.bodyAsText()
        val uploadResp = ApiConfig.json.decodeFromString<UploadResponse>(body)
        if (uploadResp.code == 0 && !uploadResp.downurl.isNullOrBlank()) {
            uploadResp.downurl
        } else {
            throw NevaNetworkException("上传失败: ${uploadResp.msg}")
        }
    }

    suspend fun checkConnection(): Result<String> = try {
        val base = ApiConfig.apiBaseUrl.removeSuffix("/")
        val response: HttpResponse = httpClient.request("$base/${API_PREFIX}get_posts_list") {
            method = HttpMethod.Post
            setBody(FormDataContent(Parameters.build {
                append("appid", "1")
                append("limit", "1")
                append("page", "1")
            }))
        }
        if (!response.status.isSuccess()) throw NevaNetworkException("HTTP ${response.status}")
        Result.success(response.bodyAsText())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    // Fetch a single image URL with the same semantics as the official <img src> path:
    // one request, no URL rewriting; failures propagate so callers fall back to a placeholder.
    suspend fun downloadImage(url: String): Result<ByteArray> {
        synchronized(imageBytesCache) { imageBytesCache[url] }?.let { return Result.success(it) }

        val failedAt = imageFailureCache[url]
        if (failedAt != null && System.currentTimeMillis() - failedAt < IMAGE_FAILURE_TTL_MS) {
            return Result.failure(NevaNetworkException("Recent failure"))
        }

        if (url.isBlank()) return Result.failure(NevaNetworkException("Empty URL"))

        val imageHeaders: io.ktor.client.request.HttpRequestBuilder.() -> Unit = {
            header(
                HttpHeaders.UserAgent,
                "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Mobile Safari/537.36",
            )
            header(HttpHeaders.Accept, "image/avif,image/webp,image/apng,image/*,*/*;q=0.8")
        }

        return try {
            val response: HttpResponse = httpClient.get(url, imageHeaders)
            if (!response.status.isSuccess()) {
                imageFailureCache[url] = System.currentTimeMillis()
                Result.failure(NevaNetworkException("HTTP ${response.status}"))
            } else {
                val bytes: ByteArray = response.body()
                if (!isImageBytes(bytes)) {
                    imageFailureCache[url] = System.currentTimeMillis()
                    Result.failure(NevaNetworkException("Not an image"))
                } else {
                    synchronized(imageBytesCache) { imageBytesCache[url] = bytes }
                    imageFailureCache.remove(url)
                    Result.success(bytes)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            imageFailureCache[url] = System.currentTimeMillis()
            Result.failure(e)
        }
    }

    private fun isImageBytes(bytes: ByteArray): Boolean {
        if (bytes.size < 12) return false
        val png = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
        val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte())
        val gif = byteArrayOf(0x47, 0x49, 0x46, 0x38)
        val webp = byteArrayOf(0x52, 0x49, 0x46, 0x46)
        return bytes.copyOf(png.size).contentEquals(png) ||
            bytes.copyOf(jpeg.size).contentEquals(jpeg) ||
            bytes.copyOf(gif.size).contentEquals(gif) ||
            (bytes.copyOf(webp.size).contentEquals(webp) &&
                bytes.copyOfRange(8, 12).contentEquals(byteArrayOf(0x57, 0x45, 0x42, 0x50)))
    }

    suspend fun downloadApp(
        url: String,
        dest: java.io.File,
        onProgress: (Int) -> Unit = {},
        knownSize: Long = -1L,
    ): Result<java.io.File> = try {
        val response = httpClient.prepareGet(url) {
            header(HttpHeaders.UserAgent, "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 Chrome/120.0 Mobile Safari/537.36")
        }.execute()
        if (!response.status.isSuccess()) {
            Result.failure(NevaNetworkException("HTTP ${response.status}"))
        } else {
            val headerLength = response.headers[HttpHeaders.ContentLength]?.toLongOrNull() ?: -1L
            val total = if (headerLength > 0) headerLength else knownSize
            val channel = response.bodyAsChannel()
            java.io.BufferedOutputStream(dest.outputStream()).use { out ->
                val buffer = ByteArray(64 * 1024)
                var downloaded = 0L
                var lastPct = -1
                while (!channel.isClosedForRead) {
                    val read = channel.readAvailable(buffer, 0, buffer.size)
                    if (read <= 0) break
                    out.write(buffer, 0, read)
                    downloaded += read
                    val pct = if (total > 0) {
                        (downloaded * 100 / total).toInt().coerceIn(0, 100)
                    } else {
                        // No size available: asymptotic estimate keeps climbing toward 99%,
                        // giving visible motion without claiming completion early.
                        (99.0 * (1.0 - kotlin.math.exp(-downloaded / (8L * 1024 * 1024).toDouble())))
                            .toInt().coerceIn(0, 99)
                    }
                    if (pct != lastPct) { onProgress(pct); lastPct = pct }
                }
                out.flush()
            }
            if (dest.length() == 0L) {
                dest.delete()
                Result.failure(NevaNetworkException("下载内容为空"))
            } else {
                Result.success(dest)
            }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        dest.delete()
        Result.failure(e)
    }

    suspend fun resolveLanzouLink(shareUrl: String, pwd: String?): Result<LanzouResolveResponse> = try {
        val response = httpClient.get(ApiConfig.LANZOU_RESOLVE_URL) {
            url {
                parameters.append("url", shareUrl)
                if (!pwd.isNullOrBlank()) parameters.append("pwd", pwd)
            }
            header(HttpHeaders.UserAgent, "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 Chrome/120.0 Mobile Safari/537.36")
        }
        if (!response.status.isSuccess()) {
            Result.failure(NevaNetworkException("HTTP ${response.status}"))
        } else {
            Result.success(ApiConfig.json.decodeFromString<LanzouResolveResponse>(response.bodyAsText()))
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    object JsonConverter {
        fun toJson(appDetail: AppDetail): String = ApiConfig.json.encodeToString(appDetail)
        fun fromJson(jsonString: String): AppDetail? = runCatching {
            ApiConfig.json.decodeFromString<AppDetail>(jsonString)
        }.getOrNull()
    }
}
