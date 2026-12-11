/**
 * Data models for the XiaoQu API. Field names mirror the server response (snake_case).
 */

package com.nevkythera.neva.api

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject


@Serializable
data class BaseResponse(
    val code: Int,
    val msg: String,
    val data: JsonElement? = null,
    val timestamp: Long
) {
    fun getDownloadUrl(): String? = (data as? JsonObject)?.get("download")
        ?.toString()
        ?.removeSurrounding("\"")
}

@Serializable
data class LanzouResolveData(
    val downloadurl: String? = null,
    val filename: String? = null,
    val filesize: String? = null,
    val desc: String? = null,
)

@Serializable
data class LanzouResolveResponse(
    val code: Int = 0,
    val msg: String? = null,
    val data: LanzouResolveData? = null,
    val downloadurl: String? = null,
) {
    fun directUrl(): String? = data?.downloadurl?.takeUnless { it.isNullOrBlank() }
        ?: downloadurl?.takeUnless { it.isNullOrBlank() }
}

@Serializable
data class PostDetailResponse(
    val code: Int,
    val msg: String,
    val data: PostDetail,
    val timestamp: Long
)

@Serializable
data class PostDetail(
    val id: Long,
    val title: String,
    val content: String,
    val userid: Long,
    val create_time: String,
    val update_time: String,
    val username: String,
    val nickname: String,
    val usertx: String,
    val hierarchy: String,
    val section_name: String,
    val sub_section_name: String,
    val view: String,
    val thumbs: String,
    val comment: String,
    val img_url: List<String>? = null,
    val video_url: String? = null,
    val ip_address: String,
    val create_time_ago: String,
    val is_thumbs: Int,
    val is_collection: Int,
    val posturl: String
)

@Serializable
data class CommentListResponse(
    val code: Int,
    val msg: String,
    val data: CommentListData,
    val timestamp: Long
)

@Serializable
data class CommentListData(
    val list: List<Comment>,
    val pagecount: Int,
    val current_number: Int
)

@Serializable
data class Comment(
    val id: Long,
    val content: String,
    val userid: Long,
    val time: String,
    val username: String,
    val nickname: String,
    val usertx: String,
    val hierarchy: String,
    val parentid: Long? = null,
    val parentnickname: String? = null,
    val parentcontent: String? = null,
    val image_path: List<String>? = null,
    val sub_comments_count: Int
)

@Serializable
data class PostListResponse(
    val code: Int,
    val msg: String,
    val data: PostListData,
    val timestamp: Long
)

@Serializable
data class PostListData(
    val list: List<Post>,
    val pagecount: Int,
    val current_number: Int
)

@Serializable
data class Post(
    val postid: Long,
    val title: String,
    val content: String,
    val userid: Long,
    val create_time: String,
    val update_time: String,
    val username: String,
    val nickname: String,
    val usertx: String,
    val hierarchy: String,
    val section_name: String,
    val sub_section_name: String,
    val view: String,
    val thumbs: String,
    val comment: String,
    val img_url: List<String>? = null
)

@Serializable
data class LoginResponse(
    val code: Int,
    val msg: String,
    val data: JsonElement? = null,
    val timestamp: Long
)

@Serializable
data class LoginData(
    val usertoken: String,
    val id: Long,
    val username: String,
    val is_section_moderator: Int = 0
)

@Serializable
data class HeartbeatResponse(
    val code: Int,
    val msg: String,
    val timestamp: Long
)

@Serializable
data class UserInfoResponse(
    val code: Int,
    val msg: String,
    val data: UserData,
    val timestamp: Long
)

@Serializable
data class UserData(
    val id: Long,
    val username: String,
    val usertx: String,
    val nickname: String,
    val hierarchy: String,
    val money: Int,
    val followerscount: String,
    val fanscount: String,
    val postcount: String,
    val likecount: String,
    val exp: Int,
    val create_time: String = "",
    val signlasttime: String = "",
    val series_days: Int = 0,
    val sign_today: Boolean = false
)

@Serializable
data class AppListResponse(
    val code: Int,
    val msg: String,
    val data: AppListData,
    val timestamp: Long
)

@Serializable
data class AppListData(
    val list: List<AppItem>,
    val pagecount: Int,
    val current_number: Int
)

@Serializable
data class AppItem(
    val id: Long,
    val appname: String,
    val app_icon: String,
    val app_size: String,
    val download_count: Int,
    val create_time: String,
    val nickname: String,
    val apps_version_id: Long
)

@Serializable
data class AppDetailResponse(
    val code: Int,
    val msg: String,
    val data: AppDetail,
    val timestamp: Long
)

@Serializable
data class AppDetail(
    val id: Long,
    val appname: String,
    val app_icon: String,
    val app_size: String,
    val app_explain: String?,
    val app_introduce: String?,
    val app_introduction_image: String?,
    val is_pay: Int,
    val pay_money: Int,
    val download: String?,
    val create_time: String,
    val update_time: String,
    val userid: Long,
    val appid: Int,
    val category_id: Int,
    val sub_category_id: Int,
    val category_name: String,
    val category_icon: String,
    val sub_category_name: String,
    val username: String,
    val nickname: String,
    val usertx: String,
    val sex: Int,
    val signature: String,
    val exp: Int,
    val version: String,
    val apps_version_id: Long,
    val version_create_time: String,
    val app_introduction_image_array: List<String>?,
    val ip_address: String,
    val sexName: String,
    val badge: List<JsonObject>,
    val vip: Boolean,
    val hierarchy: String,
    val is_user_pay: Boolean,
    val download_count: Int,
    val comment_count: Int,
    val user_pay_count: Int,
    val reward_count: Int,
    val posturl: String?
)

@Serializable
data class MessageNotificationResponse(
    val code: Int,
    val msg: String,
    val data: MessageNotificationData,
    val timestamp: Long
)

@Serializable
data class MessageNotificationData(
    val list: List<MessageNotification>,
    val pagecount: Int,
    val current_number: Int
)

@Serializable
data class MessageNotification(
    val id: Long,
    val title: String,
    val content: String,
    val send_to: Long,
    val appid: Int,
    val type: Int,
    val time: String,
    val postid: Long?,
    val pic_url: String?,
    val user_id: Long,
    val status: Int,
    val is_admin: Int
)

@Serializable
data class BrowseHistoryResponse(
    val code: Int,
    val msg: String,
    val data: BrowseHistoryData,
    val timestamp: Long
)

@Serializable
data class BrowseHistoryData(
    val list: List<BrowseHistoryItem>,
    val pagecount: Int,
    val current_number: Int
)

@Serializable
data class BrowseHistoryItem(
    val postid: Long,
    val title: String,
    val content: String,
    val userid: Long,
    val create_time: String,
    val update_time: String,
    val username: String,
    val nickname: String,
    val usertx: String,
    val hierarchy: String,
    val section_name: String,
    val sub_section_name: String,
    val view: String,
    val thumbs: String,
    val comment: String,
    val img_url: List<String>? = null
)

@Serializable
data class AppCommentListResponse(
    val code: Int,
    val msg: String,
    val data: AppCommentListData,
    val timestamp: Long
)

@Serializable
data class AppCommentListData(
    val list: List<AppComment>,
    val pagecount: Int,
    val current_number: Int
)

@Serializable
data class AppComment(
    val id: Long,
    val content: String,
    val userid: Long,
    val time: String,
    val username: String,
    val nickname: String,
    val usertx: String,
    val hierarchy: String,
    val parentid: Long? = null,
    val parentnickname: String? = null,
    val parentcontent: String? = null,
    val image_path: List<String>? = null
)

@Serializable
data class UserListResponse(
    val code: Int,
    val msg: String,
    val data: UserListData,
    val timestamp: Long
)

@Serializable
data class UserListData(
    val list: List<UserItem>,
    val pagecount: Int,
    val current_number: Int
)

@Serializable
data class UserItem(
    val id: Long,
    val username: String,
    val nickname: String,
    val usertx: String,
    val sex: Int,
    val signature: String,
    val title: List<String>,
    val badge: List<JsonObject>,
    val vip: Boolean,
    val hierarchy: String,
    val status: Int,
    val sexName: String
)

@Serializable
data class UserInformationResponse(
    val code: Int,
    val msg: String,
    val data: UserInformationData,
    val timestamp: Long
)

@Serializable
data class UserInformationData(
    val id: Long,
    val follow_status: String,
    val username: String,
    val usertx: String,
    val nickname: String,
    val money: Int,
    val exp: Int,
    val followerscount: String,
    val fanscount: String,
    val postcount: String,
    val likecount: String,
    val hierarchy: String,
    val last_activity_time: String?,
    val series_days: Int?,
    val commentcount: String?,
    val signature: String = "",
    val ip_address: String = "",
    val vip: Boolean = false,
)

@Serializable
data class BillingResponse(
    val code: Int,
    val msg: String,
    val data: BillingData,
    val timestamp: Long
)

@Serializable
data class BillingData(
    val list: List<BillingItem>,
    val pagecount: Int,
    val current_number: Int
)

@Serializable
data class BillingItem(
    val id: Long,
    val transaction_type: Int,
    val transaction_date: String,
    val transaction_amount: String,
    val remark: String,
    val type: Int
)

@Serializable
data class RankingUser(
    val id: Long,
    val username: String,
    val nickname: String,
    val usertx: String,
    val money: Int? = null,
    val exp: Int? = null,
    val title: List<String>?,
    val badge: List<JsonObject>?
)

@Serializable
data class RankingListResponse(
    val code: Int,
    val msg: String,
    val data: List<RankingUser>,
    val timestamp: Long
)

@Serializable
data class AppCategory(
    val categoryId: Int?,
    val subCategoryId: Int?,
    val categoryName: String
)

@Serializable
data class UploadResponse(
    val code: Int,
    val msg: String,
    val exists: Int? = null,
    val downurl: String?,
    val viewurl: String?
)

@Serializable
data class UpdateInfo(
    val tag_name: String,
    val body: String,
    val assets: List<Asset>
) {
    @Serializable
    data class Asset(
        val browser_download_url: String,
        val name: String
    )
}
