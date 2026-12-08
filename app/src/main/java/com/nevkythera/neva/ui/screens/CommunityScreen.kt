/**
 * Community pager hosting the Following and other community tabs.
 */

package com.nevkythera.neva.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.ScalingLazyListState
import androidx.wear.compose.foundation.pager.HorizontalPager
import androidx.wear.compose.foundation.pager.rememberPagerState
import androidx.wear.compose.material3.HorizontalPageIndicator
import androidx.wear.compose.material3.PageIndicatorDefaults
import com.nevkythera.neva.data.SessionStore

@Composable
fun CommunityScreen(
    listState: ScalingLazyListState,
    sessionStore: SessionStore,
    onPostClick: (Long) -> Unit,
    onSearchClick: () -> Unit,
    onPublishClick: () -> Unit,
    onLoginClick: () -> Unit,
    onUserClick: (Long) -> Unit = {},
) {
    val pagerState = rememberPagerState(
        initialPage = 0,
        pageCount = { COMMUNITY_PAGE_COUNT },
    )
    val followingListState = remember { ScalingLazyListState(0, 0) }

    Box(modifier = Modifier.fillMaxSize()) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
        ) { page ->
            when (page) {
                0 -> MessageScreen(
                    listState = listState,
                    sessionStore = sessionStore,
                    source = FeedSource.Community,
                    onPostClick = onPostClick,
                    onSearchClick = onSearchClick,
                    onPublishClick = onPublishClick,
                )
                1 -> FollowingScreen(
                    listState = followingListState,
                    sessionStore = sessionStore,
                    onLoginClick = onLoginClick,
                    onPostClick = onPostClick,
                    onUserClick = onUserClick,
                )
            }
        }

        HorizontalPageIndicator(
            pagerState = pagerState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 4.dp),
            selectedColor = PageIndicatorDefaults.selectedColor,
            unselectedColor = PageIndicatorDefaults.unselectedColor,
            backgroundColor = PageIndicatorDefaults.backgroundColor,
        )
    }
}

private const val COMMUNITY_PAGE_COUNT = 2
