package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.common.AppLanguage
import com.example.core.common.AppLanguageMode
import com.example.core.common.MOMENTA_INTEREST_TOPICS
import com.example.core.designsystem.EditorialChip
import com.example.core.designsystem.EditorialPrimaryButton
import com.example.core.designsystem.MomentaBrandMark
import com.example.core.designsystem.MomentaColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    initialDisplayName: String,
    initialEmail: String?,
    currentLanguage: AppLanguage,
    languageMode: AppLanguageMode = AppLanguageMode.AUTO,
    onLanguageModeChange: (AppLanguageMode) -> Unit = {},
    onComplete: (displayName: String, pseudonym: String, bio: String, language: AppLanguage, interests: List<String>) -> Unit
) {
    val palette = MomentaColors.current
    var displayName by remember { mutableStateOf(initialDisplayName.ifBlank { "" }) }
    var pseudonym by remember { mutableStateOf("") }
    var bio by remember { mutableStateOf("") }
    val selectedInterests = remember { mutableStateListOf<String>() }
    var saving by remember { mutableStateOf(false) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = palette.neutralAccent,
        unfocusedBorderColor = palette.border,
        focusedTextColor = palette.primaryText,
        unfocusedTextColor = palette.primaryText,
        focusedLabelColor = palette.neutralAccent,
        unfocusedLabelColor = palette.secondaryText,
        cursorColor = palette.primaryText,
        focusedContainerColor = palette.elevatedSurface,
        unfocusedContainerColor = palette.elevatedSurface
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(24.dp)
    ) {
        Column(modifier = Modifier.widthIn(max = 560.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MomentaBrandMark(size = 42.dp)
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.primaryText
                )
            }

            Spacer(Modifier.height(28.dp))
            Text(
                text = stringResource(R.string.onboarding_title),
                style = MaterialTheme.typography.headlineLarge,
                color = palette.primaryText
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.onboarding_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.secondaryText
            )

            Spacer(Modifier.height(24.dp))
            Text(
                text = stringResource(R.string.onboarding_language),
                style = MaterialTheme.typography.labelLarge,
                color = palette.neutralAccent
            )
            Spacer(Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AppLanguageMode.entries.forEach { mode ->
                    EditorialChip(
                        label = mode.selectorLabel(currentLanguage),
                        selected = languageMode == mode,
                        accentColor = palette.mutedPurple,
                        onClick = { onLanguageModeChange(mode) }
                    )
                }
            }

            Spacer(Modifier.height(20.dp))
            OutlinedTextField(
                value = displayName,
                onValueChange = { displayName = it.take(60) },
                label = { Text(stringResource(R.string.onboarding_display_name)) },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("onboarding_display_name_input")
            )
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = pseudonym,
                onValueChange = { pseudonym = it.take(40) },
                label = { Text(stringResource(R.string.onboarding_pseudonym)) },
                prefix = { Text("@", color = palette.secondaryText) },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("onboarding_pseudonym_input")
            )
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = bio,
                onValueChange = { bio = it.take(280) },
                label = { Text(stringResource(R.string.onboarding_bio)) },
                minLines = 2,
                maxLines = 4,
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("onboarding_bio_input")
            )

            Spacer(Modifier.height(24.dp))
            Text(
                text = stringResource(R.string.onboarding_interests),
                style = MaterialTheme.typography.labelLarge,
                color = palette.neutralAccent
            )
            Spacer(Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MOMENTA_INTEREST_TOPICS.forEach { topic ->
                    val chosen = topic in selectedInterests
                    EditorialChip(
                        label = topic,
                        selected = chosen,
                        accentColor = palette.mutedPurple,
                        onClick = {
                            if (chosen) selectedInterests.remove(topic)
                            else if (selectedInterests.size < 12) selectedInterests.add(topic)
                        }
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            if (!initialEmail.isNullOrBlank()) {
                Text(
                    text = "Private account email: $initialEmail (never shown publicly)",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.secondaryText
                )
            }

            Spacer(Modifier.height(28.dp))
            EditorialPrimaryButton(
                text = stringResource(R.string.onboarding_complete_cta),
                enabled = displayName.trim().isNotEmpty(),
                loading = saving,
                testTag = "onboarding_submit_button",
                onClick = {
                    saving = true
                    onComplete(
                        displayName.trim(),
                        pseudonym.trim(),
                        bio.trim(),
                        currentLanguage,
                        selectedInterests.toList()
                    )
                }
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}
