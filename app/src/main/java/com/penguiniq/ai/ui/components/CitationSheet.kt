package com.penguiniq.ai.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.penguiniq.ai.R
import com.penguiniq.ai.net.Citation
import com.penguiniq.ai.ui.theme.PillShape
import com.penguiniq.ai.ui.theme.S3
import com.penguiniq.ai.ui.theme.SmallCardShape

/*
 * Full source detail sheet — Phase 2. Reuses SheetScaffold, but the header
 * badge, path and quoted textbook text now read as one deliberate source card.
 */
@Composable
fun CitationDetailSheet(
    citation: Citation,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val clipboard = LocalClipboardManager.current
    SheetScaffold(
        title = citation.title?.takeIf { it.isNotBlank() }
            ?: stringResource(R.string.pg_citation_source_desc, citation.citationId),
        onDismiss = onDismiss,
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Surface(
                shape = PillShape,
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Text(
                    text = citation.citationId,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
            citation.unitType?.takeIf { it.isNotBlank() }?.let { type ->
                Text(
                    text = type.replaceFirstChar { it.uppercase() },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            val pages = pageLabel(citation.pageStart, citation.pageEnd)
            if (pages.isNotEmpty()) {
                Text(
                    text = pages,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        citation.section?.takeIf { it.isNotBlank() }?.let { path ->
            Text(
                text = path,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
        val sourceText = citation.text
        if (sourceText.isNullOrBlank()) {
            Surface(
                shape = SmallCardShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(R.string.pg_citation_detail_unavailable),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                )
            }
        } else {
            Surface(
                shape = SmallCardShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                ) {
                    Text(
                        text = sourceText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
            PenguinOutlineButton(
                text = stringResource(R.string.pg_citation_copy_source),
                onClick = { clipboard.setText(AnnotatedString(sourceText)) },
                leadingIcon = PenguinIcons.Copy,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun pageLabel(pageStart: Int?, pageEnd: Int?): String = when {
    pageStart == null -> ""
    pageEnd == null || pageEnd == pageStart -> stringResource(R.string.pg_citation_page, pageStart)
    else -> stringResource(R.string.pg_citation_pages, pageStart, pageEnd)
}
