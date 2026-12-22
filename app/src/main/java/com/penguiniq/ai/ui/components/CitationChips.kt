package com.penguiniq.ai.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.penguiniq.ai.R
import com.penguiniq.ai.net.Citation
import com.penguiniq.ai.ui.theme.IconButtonSize
import com.penguiniq.ai.ui.theme.PenguinIQTheme
import com.penguiniq.ai.ui.theme.S1
import com.penguiniq.ai.ui.theme.SourceIndexLinkMinWidth
import com.penguiniq.ai.ui.theme.ThemePref

/*
 * Citation index — Phase 2.
 *
 * Still a quiet secondary index rather than action buttons, but each source id
 * now sits on a small tonal chip (32 dp visual inside a 40 × 48 dp target), so
 * the links are recognisably tappable in both themes.
 */

@Composable
private fun CitationLink(
    citation: Citation,
    onClick: () -> Unit,
) {
    val title = citationDisplayTitle(citation)
    val description = if (title.isEmpty()) {
        stringResource(R.string.pg_citation_source_desc, citation.citationId)
    } else {
        stringResource(R.string.pg_citation_source_desc_titled, citation.citationId, title)
    }
    Box(
        modifier = Modifier
            .heightIn(min = IconButtonSize)
            .widthIn(min = SourceIndexLinkMinWidth)
            .clip(RoundedCornerShape(12.dp))
            .clickable(
                onClickLabel = stringResource(R.string.pg_citation_open),
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { contentDescription = description }
            .padding(horizontal = 3.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
        ) {
            Text(
                text = citation.citationId,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                maxLines = 1,
                modifier = Modifier
                    .padding(horizontal = 9.dp, vertical = 5.dp)
                    .clearAndSetSemantics { },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CitationChips(
    citations: List<Citation>,
    onCitationClick: (Citation) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (citations.isEmpty()) return
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth(),
    ) {
        Text(
            text = stringResource(if (citations.size == 1) R.string.pg_citation_source else R.string.pg_citation_sources),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.width(S1))
        FlowRow(modifier = Modifier.weight(1f)) {
            citations.forEach { citation ->
                CitationLink(citation = citation, onClick = { onCitationClick(citation) })
            }
        }
    }
}

/** Prefer the unit title; fall back to the section's last segment. */
private fun citationDisplayTitle(citation: Citation): String =
    citation.title?.takeIf { it.isNotBlank() }
        ?: citation.section?.substringAfterLast(">")?.trim()?.takeIf { it.isNotBlank() }
        ?: ""

@Preview(name = "Citation index — Dark (360×160)", showBackground = true, widthDp = 360, heightDp = 160)
@Composable
private fun CitationChipsDarkPreview() {
    PenguinIQTheme(themePref = ThemePref.DARK) {
        CitationChips(
            citations = previewCitations(),
            onCitationClick = {},
            modifier = Modifier.padding(16.dp),
        )
    }
}

@Preview(name = "Citation index — Light (360×160)", showBackground = true, widthDp = 360, heightDp = 160)
@Composable
private fun CitationChipsLightPreview() {
    PenguinIQTheme(themePref = ThemePref.LIGHT) {
        CitationChips(
            citations = previewCitations(),
            onCitationClick = {},
            modifier = Modifier.padding(16.dp),
        )
    }
}

private fun previewCitations(): List<Citation> = listOf(
    Citation(
        citationId = "S1", unitId = "u1", chapter = null,
        section = "Physics > Ch7 > 7.5.3", pageStart = 114, pageEnd = 114,
        title = "Drift Speed", unitType = "concept", text = null,
    ),
    Citation(
        citationId = "S2", unitId = "u2", chapter = null,
        section = "Physics > Ch7 > 7.5.4", pageStart = 115, pageEnd = 116,
        title = "Ohm's Law", unitType = "concept", text = null,
    ),
    Citation(
        citationId = "S3", unitId = "u3", chapter = null,
        section = "Physics > Ch7 > 7.5.5", pageStart = 117, pageEnd = 117,
        title = "Circuit Diagram", unitType = "diagram", text = null,
    ),
)
