package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.common.formatRelativeMomentTime
import com.example.core.designsystem.MutedPurpleDeep
import com.example.core.designsystem.NeutralAccent
import com.example.core.designsystem.WarmBlack
import com.example.core.designsystem.WarmBorder
import com.example.core.designsystem.WarmElevatedSurface
import com.example.core.designsystem.WarmIvory
import com.example.core.designsystem.WarmSecondaryText
import com.example.core.designsystem.WarmSurface
import com.example.domain.model.ChatMessage
import com.example.domain.model.Conversation

@Composable
fun ConversationScreen(
    isArabic: Boolean,
    currentUserId: String,
    conversation: Conversation?,
    messages: List<ChatMessage>,
    onBack: () -> Unit,
    onSendMessage: (String) -> Unit
) {
    var draft by remember { mutableStateOf("") }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .background(WarmBlack)
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp)
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = WarmIvory)
                }
                Column {
                    Text(
                        text = conversation?.title ?: if (isArabic) "محادثة" else "Conversation",
                        style = MaterialTheme.typography.titleLarge,
                        color = WarmIvory
                    )
                    Text(
                        text = if (isArabic) "مستقلة عن دورة حياة اللحظة" else "Independent of Moment lifecycle",
                        style = MaterialTheme.typography.labelSmall,
                        color = NeutralAccent
                    )
                }
            }
            HorizontalDivider(color = WarmBorder)

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(messages, key = { it.id }) { msg ->
                    val isMine = msg.senderId == currentUserId
                    Box(
                        contentAlignment = if (isMine) Alignment.CenterEnd else Alignment.CenterStart,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isMine) MutedPurpleDeep.copy(alpha = 0.55f) else WarmSurface,
                            border = BorderStroke(1.dp, WarmBorder),
                            modifier = Modifier.widthIn(max = 300.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                if (!isMine) {
                                    Text(msg.senderName, style = MaterialTheme.typography.labelSmall, color = NeutralAccent)
                                }
                                Text(msg.body, style = MaterialTheme.typography.bodyMedium, color = WarmIvory)
                                Text(
                                    text = formatRelativeMomentTime(msg.createdAt?.toDate()?.time ?: 0L, isArabic),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = WarmSecondaryText
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = WarmBorder)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it.take(2000) },
                    placeholder = { Text(if (isArabic) "اكتب رسالة…" else "Write a message…", color = WarmSecondaryText) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeutralAccent,
                        unfocusedBorderColor = WarmBorder,
                        focusedTextColor = WarmIvory,
                        unfocusedTextColor = WarmIvory,
                        focusedContainerColor = WarmElevatedSurface,
                        unfocusedContainerColor = WarmElevatedSurface
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("message_input")
                )
                Spacer(Modifier.width(8.dp))
                IconButton(
                    onClick = {
                        if (draft.trim().isNotEmpty()) {
                            onSendMessage(draft.trim())
                            draft = ""
                        }
                    },
                    modifier = Modifier.testTag("send_message_btn")
                ) {
                    Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = "Send", tint = WarmIvory)
                }
            }
        }
    }
}
