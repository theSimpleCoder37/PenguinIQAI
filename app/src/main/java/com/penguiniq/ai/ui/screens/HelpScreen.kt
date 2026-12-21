package com.penguiniq.ai.ui.screens

/*
 * Help — a single scrollable page: the "why answers look different"
 * explainer, five questions first-time users actually ask, and the WhatsApp
 * community join button with its public-group pre-flight dialog.
 *
 * Owner decisions baked in: no email anywhere (WhatsApp is the only support
 * channel), social links open directly (no confirm), and only the WhatsApp
 * group gets a confirmation because it is a public room.
 */

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.penguiniq.ai.R
import com.penguiniq.ai.ui.components.PenguinIcons
import com.penguiniq.ai.ui.components.PenguinTopBar
import com.penguiniq.ai.ui.components.TopBarCenter
import com.penguiniq.ai.ui.theme.SurfaceShape

/** FAQ entry: question + answer pair (strings from resources). */
private data class Faq(val questionRes: Int, val answerRes: Int)

@Composable
private fun faqEntries(): List<Faq> = listOf(
    Faq(
        questionRes = R.string.pg_help_faq1_q,
        answerRes = R.string.pg_help_faq1_a,
    ),
    Faq(
        questionRes = R.string.pg_help_faq2_q,
        answerRes = R.string.pg_help_faq2_a,
    ),
    Faq(
        questionRes = R.string.pg_help_faq3_q,
        answerRes = R.string.pg_help_faq3_a,
    ),
    Faq(
        questionRes = R.string.pg_help_faq4_q,
        answerRes = R.string.pg_help_faq4_a,
    ),
    Faq(
        questionRes = R.string.pg_help_faq5_q,
        answerRes = R.string.pg_help_faq5_a,
    ),
)

@Composable
fun HelpScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uriHandler = LocalUriHandler.current
    var showWhatsAppConfirm by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier
            .fillMaxSize()
            .navigationBarsPadding(),
    ) {
        PenguinTopBar(
            onMenuClick = onBack,
            leftIcon = PenguinIcons.Back,
            leftContentDescription = stringResource(R.string.pg_msg_back),
            center = TopBarCenter.TITLE,
            title = stringResource(R.string.pg_help_title),
            showSettings = false,
        )
        LazyColumn(
            modifier = Modifier
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(32.dp),
        ) {
            item { HelpDifferent() }
            item { HelpFaq() }
            item {
                HelpCommunity(
                    onJoin = { showWhatsAppConfirm = true },
                )
            }
        }
    }

    if (showWhatsAppConfirm) {
        AlertDialog(
            onDismissRequest = { showWhatsAppConfirm = false },
            title = { Text(stringResource(R.string.pg_whatsapp_confirm_title)) },
            text = { Text(stringResource(R.string.pg_whatsapp_confirm_body)) },
            confirmButton = {
                TextButton(onClick = {
                    showWhatsAppConfirm = false
                    AboutLinks.whatsapp?.let { runCatching { uriHandler.openUri(it) } }
                }) {
                    Text(stringResource(R.string.pg_whatsapp_confirm_cta))
                }
            },
            dismissButton = {
                TextButton(onClick = { showWhatsAppConfirm = false }) {
                    Text(stringResource(R.string.pg_delete_cancel))
                }
            },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = SurfaceShape,
        )
    }
}

@Composable
private fun HelpDifferent() {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.pg_help_heading),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = stringResource(R.string.pg_help_line1),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = stringResource(R.string.pg_help_line2),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = stringResource(R.string.pg_help_line3),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun HelpFaq() {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(
            text = stringResource(R.string.pg_help_faq_heading),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.semantics { heading() },
        )
        faqEntries().forEach { faq ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(faq.questionRes),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(faq.answerRes),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}


@Composable
private fun HelpCommunity(onJoin: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = stringResource(R.string.pg_help_community_heading),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = stringResource(R.string.pg_help_community_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        // Owner QA (2026-12-09): the plain text button did not read as tappable.
        // A filled button with the WhatsApp glyph and a trailing arrow is the
        // clearest "this opens something" affordance in the app's vocabulary.
        Surface(
            onClick = onJoin,
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_whatsapp),
                    contentDescription = null, // the label carries the meaning
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = stringResource(R.string.pg_help_community_cta),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
