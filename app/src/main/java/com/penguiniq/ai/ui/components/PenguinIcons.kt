package com.penguiniq.ai.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EmojiNature
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.QuestionAnswer
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.ui.graphics.vector.ImageVector

/*
 * PenguinIcons — the 14-icon inventory (frontend.md §10; roadmap 6.8).
 * All 24 dp Material filled glyphs; the `.sm` ones render at 18 dp (dropDown,
 * arrowFwd, close-in-chip). Tints (send/check = primary) are applied by the
 * composables that use them, per the usage table.
 */
object PenguinIcons {
    val Menu: ImageVector = Icons.Default.Menu                          // topbar left
    val Settings: ImageVector = Icons.Default.Settings                  // topbar right
    val Back: ImageVector = Icons.AutoMirrored.Filled.ArrowBack         // history left
    val ChevronLeft: ImageVector = Icons.Default.ChevronLeft            // drawer close
    val ArrowFwd: ImageVector = Icons.AutoMirrored.Filled.ArrowForward  // drawer headings (sm)
    val Attach: ImageVector = Icons.Default.AttachFile                  // input bar
    val Send: ImageVector = Icons.AutoMirrored.Filled.Send              // input bar (primary tint)
    val Stop: ImageVector = Icons.Default.Stop                          // Batch 2 (#6): stop generating button
    val Regenerate: ImageVector = Icons.Default.Refresh                 // Batch 4 (#12): regenerate answer
    val Eye: ImageVector = Icons.Default.Visibility                     // API key toggle
    val EyeOff: ImageVector = Icons.Default.VisibilityOff
    val Close: ImageVector = Icons.Default.Close                        // chip remove / picker clear (sm in chip)
    val DropDown: ImageVector = Icons.Default.ArrowDropDown             // pill + dd-btns (sm)
    val Search: ImageVector = Icons.Default.Search                      // picker search lead
    val Check: ImageVector = Icons.Default.Check                        // picker selected (primary)
    val NewChat: ImageVector = Icons.Default.AddComment                 // topbar action
    val History: ImageVector = Icons.Default.AccessTime                 // chat topbar action (accessed icon)
    val Delete: ImageVector = Icons.Default.Delete                      // history swipe-to-delete (post-audit)
    val Copy: ImageVector = Icons.Default.ContentCopy
    val Sparkle: ImageVector = Icons.Default.AutoAwesome          // coach bubbles (guidance)

    // Batch 5A: usage section glyphs (Settings sheet)
    val Bolt: ImageVector = Icons.Default.Bolt                    // generation (flash-lite)
    val MenuBook: ImageVector = Icons.Default.MenuBook            // embedding (textbook)
    val Warning: ImageVector = Icons.Default.Warning              // usage warning banner

    // tool glyphs — post-audit addition (Phase 1)
    val Answer: ImageVector = Icons.Default.QuestionAnswer
    val Exercise: ImageVector = Icons.Default.Assignment
    val Buddy: ImageVector = Icons.Default.EmojiNature
}

fun toolIcon(tool: com.penguiniq.ai.data.Tool) = when (tool) {
    com.penguiniq.ai.data.Tool.ANSWER -> PenguinIcons.Answer
    com.penguiniq.ai.data.Tool.EXERCISE -> PenguinIcons.Exercise
    com.penguiniq.ai.data.Tool.BUDDY -> PenguinIcons.Buddy
}
