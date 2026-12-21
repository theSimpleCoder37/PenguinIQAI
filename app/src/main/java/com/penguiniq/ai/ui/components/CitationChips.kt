package com.penguiniq.ai.ui.components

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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.penguiniq.ai.ui.theme.R_SM
import com.penguiniq.ai.ui.theme.S1
import com.penguiniq.ai.ui.theme.SourceIndexLinkMinWidth
import com.penguiniq.ai.ui.theme.ThemePref

/*
 * Batch 4B (#17) → UI refresh: citations are secondary metadata, not actions.
 *
 * The earlier 48 dp filled pills carried a 140 dp truncated title each. Six
 * sources therefore outweighed a three-line answer, looked like buttons and
 * wrapped a lone S6 onto a second row. This is a footnote-style index now:
 * no container, no truncated title, one row of S1…S6 links. The full title
 * stays available to TalkBack and in CitationDetailSheet on tap.
 */

/**
 * One source link: visually just the citation id, with a 40 × 48 dp hit area.
 * The fill/background was removed deliberately; the height keeps the tap
 * target comfortable while the row stays visually quiet.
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
            .clip(RoundedCornerShape(R_SM))
            .clickable(
                onClickLabel = stringResource(R.string.pg_citation_open),
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { contentDescription = description }
            .padding(horizontal = S1),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = citation.citationId,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            // The link's full description above replaces the bare "S1"
            // text for screen readers; avoid announcing both.
            modifier = Modifier.clearAndSetSemantics { },
        )
    }
}

/**
 * Wrapping row of citation links, prefixed by a quiet Source/Sources label.
 * No-op when empty. FlowRow is only a narrow-window fallback; six links fit
 * on one line at 360 dp, and the full-width tablet footer fits all of them.
 */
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

@Preview(name = "Citation index — Dark (360×800)", showBackground = true, widthDp = 360, heightDp = 160)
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

@Preview(name = "Citation index — Light (360×800)", showBackground = true, widthDp = 360, heightDp = 160)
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
    Citation(
        citationId = "S4", unitId = "u4", chapter = null,
        section = "Physics > Ch7 > 7.5.6", pageStart = 118, pageEnd = 118,
        title = "Resistance", unitType = "concept", text = null,
    ),
    Citation(
        citationId = "S5", unitId = "u5", chapter = null,
        section = "Physics > Ch7 > 7.5.7", pageStart = 119, pageEnd = 120,
        title = "Series and parallel circuits", unitType = "concept", text = null,
    ),
    Citation(
        citationId = "S6", unitId = "u6", chapter = null,
        section = "Physics > Ch7 > 7.5.8", pageStart = 121, pageEnd = 121,
        title = "Electrical power", unitType = "concept", text = null,
    ),
)
