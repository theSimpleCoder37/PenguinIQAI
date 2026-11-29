package com.penguiniq.ai.data

/*
 * MockAi.kt — fake AI reply generators, waiting words, seeded sessions
 * (roadmap tasks 3.3–3.10). Ported verbatim from data.js — these stand in for
 * the Gemini/RAG backend until the real integration (later phase).
 */
object MockAi {

    // ---------------- Fake AI reply generators (stand-in for Gemini) ----------

    val answerReplies: List<(q: String, sub: String, ch: String?) -> String> = listOf(
        { q, sub, ch ->
            """Great question! Here's an exam-ready answer from ${ch?.let { "$it ($sub)" } ?: sub}.

${q.replace(Regex("\\?+$"), "")} — the core idea is simple once you break it into steps: start from the definition, then apply the standard derivation we use in the board pattern.

Key points to write in the exam:
1. State the definition with correct SI units.
2. Show the derivation with each step labelled.
3. End with one real-life application.

Refer Fig 4.2 in your textbook — the labelled diagram carries 1 mark in the board exam."""
        },
        { q, sub, ch ->
            """Let's solve this from ${ch ?: sub}.

The trick is to identify what is given and what is asked, then pick the right formula from the chapter summary.

• Given: note the quantities with units.
• Formula: write it in symbols first.
• Substitute, calculate, and box the final answer with units.

Refer Fig 4.2 in your textbook for the standard diagram and practise it once by hand."""
        },
    )

    private val buddySimple: List<(q: String, sub: String) -> String> = listOf(
        { _, sub ->
            """No worries, let's make this super simple!

Think of it like a see-saw: whatever you do on one side, the other side must balance it. That balance idea is the heart of this topic from $sub.

Try one small example yourself and tell me what you get. We'll build it up step by step."""
        },
        { _, sub ->
            """Good one! Here's the friendly version.

Imagine you're explaining it to a friend over chai: first say WHAT it is in one line, then WHY it happens, then ONE example from daily life.

That's exactly how the topper in your class writes $sub answers. Want a practice question to try?"""
        },
    )

    private val buddyHinglish: List<(q: String, sub: String) -> String> = listOf(
        { _, sub ->
            """Arre, ye toh bahut easy hai! Dhyan se suno.

Iska matlab simple hai — jaise ek see-saw hota hai na, ek side badhao toh doosri side bhi balance karti hai. Bas yehi funda is $sub topic ka hai.

Chalo ek chhota sa example tum khud try karo, phir main check karunga. Step by step karenge, tension mat lo!"""
        },
        { _, sub ->
            """Kya baat hai, accha question hai!

Dekho, pehle ek line me WHAT samjho, phir WHY, aur end me ek daily-life example bol do. Bas! Topper bhi $sub me aise hi likhta hai.

Ek practice question du abhi? Bolo!"""
        },
    )

    fun exerciseGen(sub: String, ch: String): String =
        """Exercise — $ch
$sub · Class 11 · Practice Set

Q1. Define the key concept behind "${ch.split(' ')[0]}" and state its SI unit or mathematical form. (2 marks)

Q2. Distinguish between any two related quantities from $ch with one example each. (3 marks)

Q3. Solve: a standard board-pattern numerical based on the main formula of $ch. Show all steps. (4 marks)

Q4. Draw a neat, labelled diagram related to $ch and explain it in 3-4 lines. (3 marks)

Q5. Application: describe one real-life use of the principle studied in $ch, suitable for a 2-mark answer. (2 marks)

— Attempt all questions in 30 minutes, then revise the chapter summary."""

    private fun pick(arr: List<*>, seed: Int): Any? = arr[seed % arr.size]

    // ---------------- Info bottom sheets (placeholder content) ----------------

    data class InfoSheet(val title: String, val body: String)

    val INFO: Map<String, InfoSheet> = mapOf(
        "about" to InfoSheet(
            "About",
            "PenguinIQ AI is a study companion for HSC Class 11 Science. It answers questions, builds practice sets and explains ideas with help from your syllabus and textbook.",
        ),
        "tutorial" to InfoSheet(
            "Tutorial",
            "1) Choose Class 11 and add your Gemini API key in Settings. 2) Pick Answer Maker, Exercise Maker or Learner Buddy. 3) Choose a subject (and, for exercises, a chapter). 4) Ask a question, attach a photo in Answer Maker or Learner Buddy, or generate a practice set in Exercise Maker. Your saved sessions appear in History.",
        ),
        "help" to InfoSheet(
            "Help",
            "Get a free Gemini API key at aistudio.google.com, then paste it in Settings. Your key is encrypted on this device. Chat and exercise history is stored in the app's local database; if Android backup is on, it may be included in your device backup. A photo you attach is sent to Gemini with that request. If a request fails, check your internet and key, then try again.",
        ),
    )

    // ---------------- Seeded sessions (demo content) --------------------------

    private fun ansAI(sub: String) =
        """Here's the short board-exam version:

1. Definition first, with correct units.
2. Then the derivation in labelled steps.
3. Finish with one application.

Refer Fig 4.2 in your textbook for the diagram."""

    private fun uid(): String = "s" + java.util.UUID.randomUUID().toString().replace("-", "").take(7)

    fun seedSessions(): List<Session> {
        val a = { role: MessageRole, text: String -> Message(role, text) }
        val now = System.currentTimeMillis()
        fun daysAgo(n: Double): Long = now - Math.round(n * 86_400_000.0)

        val answer = listOf(
            Session(uid(), Tool.ANSWER, "Explain Ohm's law with derivation", daysAgo(0.3), "Physics", "Electric Current Through Conductors",
                listOf(a(MessageRole.USER, "Explain Ohm's law with derivation"), a(MessageRole.AI, ansAI("Physics")))),
            Session(uid(), Tool.ANSWER, "Why does myopia happen?", daysAgo(1.0), "Physics", "Optics",
                listOf(a(MessageRole.USER, "Why does myopia happen?"), a(MessageRole.AI, ansAI("Physics")))),
            Session(uid(), Tool.ANSWER, "Ionic vs covalent bond difference", daysAgo(2.0), "Chemistry", "Chemical Bonding",
                listOf(a(MessageRole.USER, "Ionic vs covalent bond difference"), a(MessageRole.AI, ansAI("Chemistry")))),
            Session(uid(), Tool.ANSWER, "Evaluate lim x→0 sin x / x", daysAgo(4.0), "Maths 2", "Limits",
                listOf(a(MessageRole.USER, "Evaluate lim x→0 sin x / x"), a(MessageRole.AI,
                    "The limit equals 1.\n\nWrite sin x in its series form, divide each term by x, and let x→0 — every term after the first vanishes.\n\nRefer Fig 4.2 in your textbook for the squeeze-theorem picture."))),
            Session(uid(), Tool.ANSWER, "Explain the process of digestion", daysAgo(6.0), "Biology", "Human Nutrition",
                listOf(a(MessageRole.USER, "Explain the process of digestion"), a(MessageRole.AI, ansAI("Biology")))),
        )

        val exercise = listOf(
            Session(uid(), Tool.EXERCISE, "Exercise — Laws of Motion", daysAgo(0.5), "Physics", "Laws of Motion",
                emptyList(), exerciseGen("Physics", "Laws of Motion")),
            Session(uid(), Tool.EXERCISE, "Exercise — States of Matter: Gaseous and Liquid States", daysAgo(1.5), "Chemistry", "States of Matter: Gaseous and Liquid States",
                emptyList(), exerciseGen("Chemistry", "States of Matter: Gaseous and Liquid States")),
            Session(uid(), Tool.EXERCISE, "Exercise — Differentiation", daysAgo(3.0), "Maths 2", "Differentiation",
                emptyList(), exerciseGen("Maths 2", "Differentiation")),
            Session(uid(), Tool.EXERCISE, "Exercise — Cell Structure And Organization", daysAgo(5.0), "Biology", "Cell Structure And Organization",
                emptyList(), exerciseGen("Biology", "Cell Structure And Organization")),
        )

        val buddy = listOf(
            Session(uid(), Tool.BUDDY, "Photosynthesis samjhao", daysAgo(0.15), "Biology", "Photosynthesis",
                listOf(a(MessageRole.USER, "Photosynthesis samjhao"), a(MessageRole.AI, buddyHinglish[0]("", "Biology")))),
            Session(uid(), Tool.BUDDY, "What is acceleration?", daysAgo(1.0), "Physics", "Motion in a Plane",
                listOf(a(MessageRole.USER, "What is acceleration?"), a(MessageRole.AI, buddySimple[0]("", "Physics")))),
            Session(uid(), Tool.BUDDY, "Mole concept easy way me", daysAgo(2.5), "Chemistry", "Some Basic Concepts of Chemistry",
                listOf(a(MessageRole.USER, "Mole concept easy way me"), a(MessageRole.AI, buddyHinglish[1]("", "Chemistry")))),
            Session(uid(), Tool.BUDDY, "Trigonometry basics please", daysAgo(4.0), "Maths 1", "Trigonometry - 1",
                listOf(a(MessageRole.USER, "Trigonometry basics please"), a(MessageRole.AI, buddySimple[1]("", "Maths 1")))),
        )

        return answer + exercise + buddy
    }

    // ---------------- Waiting words (rotated every 480ms by the ViewModel) ----

    private val WAITING_WORDS: Map<Tool, List<String>> = mapOf(
        Tool.ANSWER to listOf(
            "Thinking…", "Pondering…", "Reasoning…", "Recalling…",
            "Turning pages…", "Searching your textbook…", "Connecting the dots…", "Almost there…",
        ),
        Tool.BUDDY to listOf(
            "Thinking…", "Warming up…", "Breaking it down…", "Finding easy words…",
            "Pondering…", "Sipping chai…", "Almost there…",
        ),
        Tool.EXERCISE to listOf(
            "Preparing…", "Composing…", "Checking marks…",
            "Sharpening pencils…", "Balancing marks…", "Framing Q1…", "Almost done…",
        ),
    )

    /** An attached image always starts with "Reading the diagram…" — context-aware. */
    fun waitWordsFor(tool: Tool, hasImage: Boolean): List<String> =
        (if (hasImage) listOf("Reading the diagram…") else emptyList()) +
            (WAITING_WORDS[tool] ?: WAITING_WORDS.getValue(Tool.ANSWER))

    /** Deterministic reply pick: seed = q.length (data.js replyFor). */
    fun replyFor(tool: Tool, q: String, sub: String, ch: String?, mode: BuddyMode): String {
        val seed = q.length
        val safeSub = sub.ifEmpty { "your subject" }
        return when (tool) {
            Tool.BUDDY -> {
                val f = (if (mode == BuddyMode.HINGLISH) buddyHinglish else buddySimple)[seed % 2]
                f(q, safeSub)
            }
            else -> {
                @Suppress("UNCHECKED_CAST")
                val f = answerReplies[seed % answerReplies.size] as (String, String, String?) -> String
                f(q, safeSub, ch)
            }
        }
    }
}

/** titlize() (roadmap task 3.9) — collapse ws, trim, >30 → 30 + "…", empty → "Image message". */
fun titlize(raw: String): String {
    val s = raw.replace(Regex("\\s+"), " ").trim()
    return when {
        s.isEmpty() -> "Image message"
        s.length > 30 -> s.take(30) + "…"
        else -> s
    }
}

/** fmtDate (roadmap task 3.10) — Today / Yesterday / "d MMM" (en-IN). */
fun fmtDate(ts: Long, now: Long = System.currentTimeMillis()): String {
    val cal = java.util.Calendar.getInstance()
    fun dayOf(t: Long): Int {
        cal.timeInMillis = t
        return cal.get(java.util.Calendar.DAY_OF_YEAR) + 1000 * cal.get(java.util.Calendar.YEAR)
    }
    return when (dayOf(ts)) {
        dayOf(now) -> "Today"
        dayOf(now) - 1 -> "Yesterday"
        else -> {
            val fmt = java.text.SimpleDateFormat("d MMM", java.util.Locale("en", "IN"))
            fmt.format(java.util.Date(ts))
        }
    }
}
