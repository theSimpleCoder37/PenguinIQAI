package com.penguiniq.ai.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.penguiniq.ai.data.AttachImage
import com.penguiniq.ai.data.MockAi
import com.penguiniq.ai.data.Session
import com.penguiniq.ai.data.Tool
import com.penguiniq.ai.ui.theme.PenguinIQTheme
import com.penguiniq.ai.ui.theme.S3
import com.penguiniq.ai.ui.theme.ThemePref

/*
 * Phase 6 acceptance gallery (roadmap: "components ka preview gallery dono
 * themes me exact dikhe"). Renders every shared component in both themes at
 * 360×800. Temporary dev artifact — replaced by real screens in Phase 11+.
 */
@Composable
fun ComponentGallery(modifier: Modifier = Modifier) {
    Column(
        verticalArrangement = Arrangement.spacedBy(S3),
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        GallerySection("TopBar") {
            PenguinTopBar(onMenuClick = {}, center = TopBarCenter.TOOL_PILL, tool = Tool.ANSWER, showNewChat = true)
            PenguinTopBar(
                onMenuClick = {}, leftIcon = PenguinIcons.Back, leftContentDescription = "Back",
                center = TopBarCenter.TITLE, title = "History — Answer Maker", showSettings = false,
            )
        }
        GallerySection("Buttons") {
            PenguinPrimaryButton("Get Started", onClick = {})
            PenguinTertiaryButton("Generate Exercise", onClick = {}, busy = true)
            Row(horizontalArrangement = Arrangement.spacedBy(S3)) {
                PenguinDropdownButton("Select Subject", onClick = {}, modifier = Modifier.weight(1f))
                PenguinDropdownButton("Select Chapter", onClick = {}, enabled = false, modifier = Modifier.weight(1f))
            }
            SegmentedPill(listOf("Simple English", "Hinglish"), 0, {})
        }
        GallerySection("Chat") {
            WaitingWords(listOf("Thinking…"))
            UserBubble("Why does myopia happen?")
            AiText(MockAi.answerReplies.first()("Why does myopia happen?", "Physics", "Optics"))
            AttachChip(AttachImage("physics-diagram.jpg", ""), onRemove = {})
            InputBar("derivation of", {}, sendEnabled = true, onSend = {}, onAttach = {})
        }
        GallerySection("Sessions") {
            MockAi.seedSessions().take(3).forEach { session ->
                SessionRow(session = session, onClick = {})
            }
        }
    }
}

@Composable
private fun GallerySection(title: String, content: @Composable () -> Unit) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
    )
    Column(verticalArrangement = Arrangement.spacedBy(S3)) { content() }
}


@Preview(name = "Components — Dark (360×800)", showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun GalleryDarkPreview() {
    PenguinIQTheme(themePref = ThemePref.DARK) { ComponentGallery() }
}

@Preview(name = "Components — Light (360×800)", showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun GalleryLightPreview() {
    PenguinIQTheme(themePref = ThemePref.LIGHT) { ComponentGallery() }
}
