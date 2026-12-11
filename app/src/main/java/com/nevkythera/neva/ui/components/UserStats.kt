/**
 * Shared profile stats grid used by the account screen and other user profiles.
 */

package com.nevkythera.neva.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text

/**
 * Two-row stats grid: level/exp/posts and following/fans/likes.
 * Keeps the account screen and other user profiles visually identical.
 */
@Composable
fun UserStats(
    hierarchy: String?,
    exp: Int?,
    postcount: String?,
    followerscount: String?,
    fanscount: String?,
    likecount: String?,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth()) {
            StatCell(label = "等级", value = hierarchy?.ifEmpty { "-" } ?: "-")
            StatDivider()
            StatCell(label = "经验", value = formatStatCount(exp?.toLong()))
            StatDivider()
            StatCell(label = "帖子", value = formatStatCount(postcount?.toLongOrNull()))
        }
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            StatCell(label = "关注", value = formatStatCount(followerscount?.toLongOrNull()))
            StatDivider()
            StatCell(label = "粉丝", value = formatStatCount(fanscount?.toLongOrNull()))
            StatDivider()
            StatCell(label = "获赞", value = formatStatCount(likecount?.toLongOrNull()))
        }
    }
}

@Composable
private fun RowScope.StatCell(label: String, value: String) {
    Column(
        modifier = Modifier.weight(1f),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun StatDivider() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(32.dp)
            .background(MaterialTheme.colorScheme.outlineVariant),
    )
}

private fun formatStatCount(value: Long?): String {
    val n = value ?: return "-"
    return when {
        n >= 1_000_000 -> "${n / 1_000_000}M"
        n >= 10_000 -> "${n / 1_000}k"
        else -> n.toString()
    }
}
