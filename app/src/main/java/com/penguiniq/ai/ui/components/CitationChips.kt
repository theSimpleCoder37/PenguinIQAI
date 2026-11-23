package com.penguiniq.ai.ui.components

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.penguiniq.ai.net.Citation
import com.penguiniq.ai.ui.theme.PenguinIQTheme
import com.penguiniq.ai.ui.theme.ThemePref

/*
 * Batch 4B (#17): citation chips rendered above the AI message meta row.
 * One chip per retrieved unit; tap → CitationDetailSheet (full source text).
 * Chips scroll horizontally when they exceed the answer width — capped at
 * 140 dp per title so long textbook headings stay readable without
 * crowding the row.
 */

/** One tappable pill: "[S1] Drift Speed". */
@Composable
fun CitationChip(
    citation: Citation,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Prefer the unit title ("Drift Speed"); fall back to the last segment
    // of the source path (e.g. "7.5.3 Drift speed") when the title is absent.
    val label = citation.title?.takeIf { it.isNotBlank() }
        ?: citation.section?.substringAfterLast(">")?.trim()?.takeIf { it.isNotBlank() }
        ?: ""
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(100),
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = modifier.heightIn(min = 32.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
            Text(
                text = citation.citationId,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            if (label.isNotEmpty()) {
                Spacer(Modifier.width(6.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 140.dp),
                )
            }
        }
    }
}

/** Wrapping row of citation chips. No-op when empty. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CitationChips(
    citations: List<Citation>,
    onCitationClick: (Citation) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (citations.isEmpty()) return
    // FlowRow instead of a horizontal scroller: the last chip was previously
    // clipped at the screen edge with no affordance that the row scrolls.
    // Wrapping keeps every citation visible and tappable on all widths.
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        citations.forEach { citation ->
            CitationChip(citation = citation, onClick = { onCitationClick(citation) })
        }
    }
}

@Preview(name = "Citation chips — Dark", showBackground = true, widthDp = 360, heightDp = 200)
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

@Preview(name = "Citation chips — Light", showBackground = true, widthDp = 360, heightDp = 200)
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