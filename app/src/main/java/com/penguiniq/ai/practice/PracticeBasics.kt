package com.penguiniq.ai.practice

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.penguiniq.ai.R
import kotlinx.coroutines.delay

@Composable
fun VariablesPractice() {
    val appName = "Penguin IQ"
    var totalTools = 3
    val versionNumber = 1.0
    val isReady = true

    Column(modifier = Modifier.padding(16.dp)) {
        Text("App: $appName")
        Text("Tools: $totalTools")
        Text("Version: $versionNumber")
        Text("Ready: $isReady")
    }
}

fun makeTitle(subject: String, chapter: Int): String {
    return "$subject - Chapter $chapter"
}

fun totalMarks(theory: Int, practical: Int): Int = theory + practical

@Composable
fun FunctionsPractice() {
    val title = makeTitle("Physics", 7)
    val marks = totalMarks(70, 30)

    Column(modifier = Modifier.padding(16.dp)) {
        Text(title)
        Text("Total marks: $marks")
    }
}

fun gradeFor(marks: Int): String {
    return when {
        marks >= 75 -> "Distinction"
        marks >= 35 -> "Pass"
        else -> "Fail"
    }
}

val subjects = listOf("Physics", "Chemistry", "Biology", "Maths 1", "Maths 2")

fun subjectsText(): String {
    var result = ""
    for (subject in subjects) {
        result = result + "$subject\n"
    }
    return result
}

@Composable
fun ConditionsPractice() {
    Column(modifier = Modifier.padding(16.dp)) {
        Text("Marks 80: ${gradeFor(80)}")
        Text("Marks 40: ${gradeFor(40)}")
        Text("Marks 20: ${gradeFor(20)}")
        Text(subjectsText())
    }
}

data class Message(
    val role: String,
    val text: String,
    val image: String? = null
)

@Composable
fun ClassesPractice() {
    val userMsg = Message("user", "Explain Ohm's law")
    val aiMsg = Message("ai", "Here is the answer...")

    Column(modifier = Modifier.padding(16.dp)) {
        Text(userMsg.toString())
        Text(aiMsg.toString())
        Text("Same text? ${userMsg == Message("user", "Explain Ohm's law")}")
    }
}

@Composable
fun NullSafetyPractice() {
    val chapter: String? = null
    val selectedChapter: String? = "Optics"
    val attached: String? = "photo.png"

    Column(modifier = Modifier.padding(16.dp)) {
        Text("Chapter: ${chapter ?: "Whole subject"}")
        Text("Chapter: ${selectedChapter ?: "Whole subject"}")
        Text("Length: ${selectedChapter?.length}")
        attached?.let { name ->
            Text("Attached file: $name")
        }
    }
}

enum class Tool(val label: String) {
    ANSWER("Answer Maker"),
    EXERCISE("Exercise Maker"),
    BUDDY("Learner Buddy")
}

sealed class UiEvent {
    object NewChat : UiEvent()
    data class PickSubject(val name: String) : UiEvent()
    data class PickChapter(val name: String?) : UiEvent()
    data class PickTool(val tool: Tool) : UiEvent()
}

fun describeEvent(event: UiEvent): String {
    return when (event) {
        is UiEvent.NewChat -> "New chat requested"
        is UiEvent.PickSubject -> "Subject: ${event.name}"
        is UiEvent.PickChapter -> "Chapter: ${event.name ?: "Whole subject"}"
        is UiEvent.PickTool -> "Tool: ${event.tool.label}"
    }
}

@Composable
fun EnumSealedPractice() {
    Column(modifier = Modifier.padding(16.dp)) {
        Text("Tool: ${Tool.BUDDY.label}")
        Text(describeEvent(UiEvent.NewChat))
        Text(describeEvent(UiEvent.PickSubject("Physics")))
        Text(describeEvent(UiEvent.PickChapter(null)))
        Text(describeEvent(UiEvent.PickTool(Tool.EXERCISE)))
    }
}

@Composable
fun ComposeIntro() {
    Text("Welcome to Penguin IQ")
    Text("This is my first Composable")
}

@Composable
fun LayoutPractice() {
    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Column item 1")
        Text("Column item 2")

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Row Left")
            Text("Row Right")
        }

        Row(modifier = Modifier.fillMaxWidth()) {
            Text("Fixed")
            Text(
                "Flexible (takes rest)",
                modifier = Modifier.weight(1f)
            )
        }

        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Text("Box Center")
        }
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 800)
@Composable
fun ComposeIntroPreview() {
    ComposeIntro()
}

@Composable
fun ModifierPractice() {
    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            modifier = Modifier
                .size(120.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF80D3E6))
                .border(2.dp, Color(0xFF0B7895), RoundedCornerShape(16.dp))
        )

        Text(
            "Tap me",
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFFF7A44F))
                .clickable { println("Tapped!") }
                .padding(16.dp)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xFFEFF5F9))
                .border(1.dp, Color.Gray, RoundedCornerShape(24.dp))
                .padding(4.dp)
        ) {
            Text("Paste your key", modifier = Modifier.padding(12.dp))
        }
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 800)
@Composable
fun ModifierPracticePreview() {
    ModifierPractice()
}

@Preview(showBackground = true, widthDp = 360, heightDp = 800)
@Composable
fun LayoutPracticePreview() {
    LayoutPractice()
}

@Preview(showBackground = true, widthDp = 360, heightDp = 800)
@Composable
fun VariablesPracticePreview() {
    VariablesPractice()
}

@Preview(showBackground = true, widthDp = 360, heightDp = 800)
@Composable
fun FunctionsPracticePreview() {
    FunctionsPractice()
}

@Preview(showBackground = true, widthDp = 360, heightDp = 800)
@Composable
fun ConditionsPracticePreview() {
    ConditionsPractice()
}

@Preview(showBackground = true, widthDp = 360, heightDp = 800)
@Composable
fun ClassesPracticePreview() {
    ClassesPractice()
}

@Preview(showBackground = true, widthDp = 360, heightDp = 800)
@Composable
fun NullSafetyPracticePreview() {
    NullSafetyPractice()
}

@Preview(showBackground = true, widthDp = 360, heightDp = 800)
@Composable
fun EnumSealedPracticePreview() {
    EnumSealedPractice()
}

@Composable
fun ElementsPractice() {
    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            "Penguin IQ",
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold
        )

        IconButton(onClick = { println("menu") }) {
            Icon(Icons.Default.Menu, contentDescription = "Menu")
        }

        Button(onClick = { println("generate") }) {
            Text("Generate Exercise")
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFF263345)
        ) {
            Text(
                "User bubble",
                color = Color.White,
                modifier = Modifier.padding(12.dp)
            )
        }

        Image(
            painter = painterResource(id = R.drawable.ic_launcher_foreground),
            contentDescription = "Penguin",
            modifier = Modifier.size(64.dp)
        )
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 800)
@Composable
fun ElementsPracticePreview() {
    ElementsPractice()
}

@Composable
fun StatePractice() {
    var count by remember { mutableStateOf(0) }
    var draft by rememberSaveable { mutableStateOf("") }
    val canSend by remember {
        derivedStateOf { draft.isNotBlank() }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Count: $count")
        Button(onClick = { count++ }) { Text("Increase") }

        OutlinedTextField(
            value = draft,
            onValueChange = { draft = it },
            label = { Text("Ask anything...") }
        )

        Button(
            onClick = { draft = ""; count = 0 },
            enabled = canSend
        ) { Text("Send (enabled when text)") }
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 800)
@Composable
fun StatePracticePreview() {
    StatePractice()
}

data class PracticeMsg(val id: String, val text: String)

@Composable
fun LazyListPractice() {
    var count by remember { mutableStateOf(3) }
    val list = remember(count) {
        (1..count).map { PracticeMsg("m$it", "Message number $it") }
    }
    val listState = rememberLazyListState()

    LaunchedEffect(list.size) {
        if (list.isNotEmpty()) listState.animateScrollToItem(list.lastIndex)
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Button(onClick = { count++ }) { Text("Add message ($count)") }

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(list, key = { it.id }) { msg ->
                Text(msg.text)
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 800)
@Composable
fun LazyListPracticePreview() {
    LazyListPractice()
}

@Composable
fun EffectsPractice() {
    var loaded by remember { mutableStateOf(false) }
    var visible by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        delay(1500)
        loaded = true
    }

    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0.2f,
        animationSpec = tween(500, easing = FastOutSlowInEasing),
        label = "alpha"
    )

    val infinite = rememberInfiniteTransition(label = "bob")
    val offsetY by infinite.animateFloat(
        initialValue = 0f,
        targetValue = -12f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "offsetY"
    )

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(if (loaded) "Loaded! (after delay)" else "Loading... (wait 1.5s)")

        Text(
            "Fading text",
            modifier = Modifier.graphicsLayer { this.alpha = alpha }
        )

        Box(
            modifier = Modifier
                .size(60.dp)
                .graphicsLayer { translationY = offsetY }
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF80D3E6))
        )

        Button(onClick = { visible = !visible }) { Text("Toggle fade") }
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 800)
@Composable
fun EffectsPracticePreview() {
    EffectsPractice()
}
