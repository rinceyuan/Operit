package com.ai.assistance.operit.ui.features.chat.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ai.assistance.operit.R
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import coil.compose.rememberAsyncImagePainter

private const val CHAT_HEADER_CHARACTER_NAME_MAX_LENGTH = 8

private fun String.toChatHeaderName(maxLength: Int = CHAT_HEADER_CHARACTER_NAME_MAX_LENGTH): String {
        return if (length <= maxLength) this else take(maxLength) + "…"
}

@Composable
fun ChatHeader(
        showChatHistorySelector: Boolean,
        onToggleChatHistorySelector: () -> Unit,
        modifier: Modifier = Modifier,
        onLaunchFloatingWindow: () -> Unit = {},
        isFloatingMode: Boolean = false,
        historyIconColor: Int? = null,
        pipIconColor: Int? = null,
        runningTaskCount: Int = 0,
        activeCharacterName: String,
        activeCharacterAvatarUri: String?,
        onCharacterClick: () -> Unit,
        currentChatTitle: String = ""
) {
        val showCharacterLabel =
                activeCharacterName.isNotBlank() && activeCharacterName != "全能助手"
        val displayCharacterName = activeCharacterName.toChatHeaderName()
        val displaySessionTitle =
                currentChatTitle.ifBlank { stringResource(R.string.new_conversation) }
        val sessionIconTint =
                historyIconColor?.let { Color(it) }
                        ?: if (showChatHistorySelector) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f)

        Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = modifier
        ) {
                // 左上角会话管理按钮：保留原来的时钟图标 + 展开/收起翻转的上下箭头，横向加宽且保持一致的无底色线条风格
                Box(
                        modifier =
                                Modifier
                                        .height(30.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(
                                                color =
                                                        if (showChatHistorySelector)
                                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                                        else Color.Transparent
                                        )
                                        .clickable(onClick = onToggleChatHistorySelector)
                                        .padding(start = 5.dp, end = 3.dp),
                        contentAlignment = Alignment.Center
                ) {
                        Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(1.dp)
                        ) {
                                Icon(
                                        imageVector = Icons.Default.History,
                                        contentDescription =
                                                if (showChatHistorySelector) stringResource(R.string.hide_history)
                                                else stringResource(R.string.show_history),
                                        tint = sessionIconTint,
                                        modifier = Modifier.size(20.dp)
                                )
                                if (runningTaskCount >= 2) {
                                        Text(
                                                text = runningTaskCount.toString(),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary,
                                                maxLines = 1,
                                                modifier = Modifier.padding(start = 1.dp)
                                        )
                                }
                                Icon(
                                        imageVector =
                                                if (showChatHistorySelector) Icons.Default.KeyboardArrowUp
                                                else Icons.Default.KeyboardArrowDown,
                                        contentDescription = null,
                                        tint = sessionIconTint,
                                        modifier = Modifier.size(16.dp)
                                )
                        }
                }

                // Character Switcher (仅非默认“全能助手”时显示简短角色名标签)
                Row(
                        modifier =
                                Modifier
                                        .clip(CircleShape)
                                        .clickable(onClick = onCharacterClick)
                                        .padding(horizontal = 3.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                        Box(
                                modifier =
                                        Modifier
                                                .size(21.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.secondaryContainer),
                                contentAlignment = Alignment.Center
                        ) {
                                if (activeCharacterAvatarUri != null) {
                                    Image(
                                        painter = rememberAsyncImagePainter(model = Uri.parse(activeCharacterAvatarUri)),
                                        contentDescription = "Character Avatar",
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop
                                    )
                                } else {
                                    Icon(
                                        Icons.Rounded.Person,
                                        contentDescription = "Character Avatar",
                                        modifier = Modifier.padding(3.dp)
                                    )
                                }
                        }
                        if (showCharacterLabel) {
                                Text(
                                        text = displayCharacterName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.widthIn(max = 56.dp)
                                )
                        }
                }

                // 当前会话标题：字号调小一号（13.5.sp），配合释放的横向空间大幅减少省略截断
                Text(
                        text = displaySessionTitle,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = (-0.1).sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier =
                                Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable(onClick = onToggleChatHistorySelector)
                                        .padding(horizontal = 3.dp, vertical = 2.dp)
                )
        }
}
