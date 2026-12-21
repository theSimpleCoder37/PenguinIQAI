package com.penguiniq.ai.ui.components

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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.penguiniq.ai.R
import com.penguiniq.ai.net.Citation
import com.penguiniq.ai.ui.theme.PillShape
import com.penguiniq.ai.ui.theme.S3
import com.penguiniq.ai.ui.theme.SurfaceShape

/*
 * Batch 4B (#17): full source detail sheet for one citation. Renders the
 * unit's title, type, page range, source path, and the exact text the model
 * was given. Reuses SheetScaffold (internal, same package) so the geometry —
 * 78% viewport cap, tablet centering, 250 ms slide, themed scrim — matches
 * the existing sheets exactly.
 */

@Composable
fun CitationDetailSheet(
    citation: Citation,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    SheetScaffold(
        title = citation.title?.takeIf { it.isNotBlank() }
            ?: stringResource(R.string.pg_citation_source_desc, citation.citationId),
        onDismiss = onDismiss,
        modifier = modifier,
    ) {
        // Header: [S1] badge + type + page range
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
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
            citation.unitType?.takeIf { it.isNotBlank() }?.let { type ->
                Text(
                    text = type.replaceFirstChar { it.uppercase() },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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
        // Source path (e.g. "Physics > Ch7 Thermal Properties > 7.5.3 Drift speed")
        citation.section?.takeIf { it.isNotBlank() }?.let { path ->
            Text(
                text = path,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
        // Full source text (scrollable, capped height so the sheet fits)
        val sourceText = citation.text
        if (sourceText.isNullOrBlank()) {
            Text(
                text = stringResource(R.string.pg_citation_detail_unavailable),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Surface(
                shape = SurfaceShape,
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(S3),
                ) {
                    Text(
                        text = sourceText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
            TextButton(
                onClick = { clipboard.setText(AnnotatedString(sourceText)) },
            ) {
                Text(
                    text = stringResource(R.string.pg_citation_copy_source),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun pageLabel(pageStart: Int?, pageEnd: Int?): String = when {
    pageStart == null -> ""
    pageEnd == null || pageEnd == pageStart -> stringResource(R.string.pg_citation_page, pageStart)
    else -> stringResource(R.string.pg_citation_pages, pageStart, pageEnd)
}