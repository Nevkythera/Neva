/**
 * Typed navigation routes and their string conversions for the Wear navigation graph.
 */

package com.nevkythera.neva.ui

import android.util.Base64
import androidx.navigation.NavBackStackEntry

sealed interface Route {
    data object Home : Route
    data object About : Route
    data object Login : Route
    data object Account : Route
    data object Message : Route
    data object BrowseHistory : Route
    data object LikedPosts : Route
    data class PostDetail(val postId: Long) : Route
    data class UserDetail(val userId: Long) : Route
    data object Settings : Route
    data object DisplaySettings : Route
    data object AppColor : Route
    data object DeveloperOptions : Route
    data object AlbumPicker : Route
    data object Community : Route
    data class SearchResult(val query: String) : Route
    data object PostSearch : Route
    data object CreatePost : Route
    data object AppPlaza : Route
    data class AppSearch(val query: String) : Route
    data class AppDetail(val appsId: Long, val appsVersionId: Long) : Route
    data object DownloadProgress : Route
}

object NevaRoutes {
    const val HOME = "home"
    const val ABOUT = "about"
    const val LOGIN = "login"
    const val ACCOUNT = "account"
    const val MESSAGE = "message"
    const val BROWSE_HISTORY = "browse_history"
    const val LIKED_POSTS = "liked_posts"
    const val SETTINGS = "settings"
    const val DISPLAY_SETTINGS = "display_settings"
    const val APP_COLOR = "app_color"
    const val DEVELOPER_OPTIONS = "developer_options"
    const val ALBUM_PICKER = "album_picker"
    const val COMMUNITY = "community"

    const val POST_DETAIL = "post_detail/{postId}"
    const val ARG_POST_ID = "postId"

    const val USER_DETAIL = "user_detail/{userId}"
    const val ARG_USER_ID = "userId"

    const val SEARCH_RESULT = "search_result/{query}"
    const val ARG_QUERY = "query"

    const val POST_SEARCH = "post_search"
    const val CREATE_POST = "create_post"

    const val APP_PLAZA = "app_plaza"
    const val APP_SEARCH = "app_search/{query}"
    const val APP_DETAIL = "app_detail/{appsId}/{appsVersionId}"
    const val ARG_APPS_ID = "appsId"
    const val ARG_VERSION_ID = "appsVersionId"

    const val DOWNLOAD_PROGRESS = "download_progress"

    fun navRoute(route: Route): String = when (route) {
        Route.Home -> HOME
        Route.About -> ABOUT
        Route.Login -> LOGIN
        Route.Account -> ACCOUNT
        Route.Message -> MESSAGE
        Route.BrowseHistory -> BROWSE_HISTORY
        Route.LikedPosts -> LIKED_POSTS
        is Route.PostDetail -> "post_detail/${route.postId}"
        is Route.UserDetail -> "user_detail/${route.userId}"
        Route.Settings -> SETTINGS
        Route.DisplaySettings -> DISPLAY_SETTINGS
        Route.AppColor -> APP_COLOR
        Route.DeveloperOptions -> DEVELOPER_OPTIONS
        Route.AlbumPicker -> ALBUM_PICKER
        Route.Community -> COMMUNITY
        is Route.SearchResult -> "search_result/${encodeQuery(route.query)}"
        Route.PostSearch -> POST_SEARCH
        Route.CreatePost -> CREATE_POST
        Route.AppPlaza -> APP_PLAZA
        is Route.AppSearch -> "app_search/${encodeQuery(route.query)}"
        is Route.AppDetail -> "app_detail/${route.appsId}/${route.appsVersionId}"
        Route.DownloadProgress -> DOWNLOAD_PROGRESS
    }

    fun fromEntry(entry: NavBackStackEntry): Route? = when (entry.destination.route) {
        HOME -> Route.Home
        ABOUT -> Route.About
        LOGIN -> Route.Login
        ACCOUNT -> Route.Account
        MESSAGE -> Route.Message
        BROWSE_HISTORY -> Route.BrowseHistory
        LIKED_POSTS -> Route.LikedPosts
        POST_DETAIL -> entry.arguments?.getLong(ARG_POST_ID)?.let { Route.PostDetail(it) }
        USER_DETAIL -> entry.arguments?.getLong(ARG_USER_ID)?.let { Route.UserDetail(it) }
        SETTINGS -> Route.Settings
        DISPLAY_SETTINGS -> Route.DisplaySettings
        APP_COLOR -> Route.AppColor
        DEVELOPER_OPTIONS -> Route.DeveloperOptions
        ALBUM_PICKER -> Route.AlbumPicker
        COMMUNITY -> Route.Community
        SEARCH_RESULT -> entry.arguments?.getString(ARG_QUERY)?.let { decodeQuery(it) }?.let { Route.SearchResult(it) }
        POST_SEARCH -> Route.PostSearch
        CREATE_POST -> Route.CreatePost
        APP_PLAZA -> Route.AppPlaza
        APP_SEARCH -> entry.arguments?.getString(ARG_QUERY)?.let { decodeQuery(it) }?.let { Route.AppSearch(it) }
        APP_DETAIL -> {
            val id = entry.arguments?.getLong(ARG_APPS_ID)
            val vid = entry.arguments?.getLong(ARG_VERSION_ID)
            if (id != null && vid != null) Route.AppDetail(id, vid) else null
        }
        DOWNLOAD_PROGRESS -> Route.DownloadProgress
        else -> null
    }

    private const val EMPTY_QUERY_PLACEHOLDER = "_"

    private fun encodeQuery(query: String): String =
        if (query.isEmpty()) EMPTY_QUERY_PLACEHOLDER
        else Base64.encodeToString(query.toByteArray(Charsets.UTF_8), Base64.URL_SAFE or Base64.NO_WRAP)

    private fun decodeQuery(encoded: String): String =
        if (encoded == EMPTY_QUERY_PLACEHOLDER) ""
        else runCatching {
            String(Base64.decode(encoded, Base64.URL_SAFE or Base64.NO_WRAP), Charsets.UTF_8)
        }.getOrDefault("")
}
