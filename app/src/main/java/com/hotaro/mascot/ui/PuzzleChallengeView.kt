package com.hotaro.mascot.ui

import android.content.Context
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.hotaro.mascot.ui.theme.*
import kotlin.random.Random

@Composable
fun ColumnScope.PuzzleChallengeView(zenModeEnabled: Boolean, onSnoozeAlarm: () -> Unit, onStopAlarm: () -> Unit) {
    val context = LocalContext.current
    val prefs = context.getSharedPreferences("strict_clock_prefs", Context.MODE_PRIVATE)

    val puzzleType = prefs.getString("puzzle_type", "Memory Match") ?: "Memory Match"
    val puzzleDifficulty = prefs.getString("puzzle_difficulty", "Medium") ?: "Medium"
    val puzzleCount = prefs.getInt("puzzle_count", 1).coerceAtLeast(1)

    var puzzlesSolved by remember { mutableStateOf(0) }
    var alarmStopped by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f),
        colors = CardDefaults.cardColors(containerColor = surfaceDark),
        shape = RoundedCornerShape(32.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "${puzzleType.uppercase()} • ${puzzleDifficulty.uppercase()}",
                color = primaryDark,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Puzzles solved: $puzzlesSolved / $puzzleCount",
                color = onSurfaceDark,
                fontSize = 16.sp
            )
            Spacer(modifier = Modifier.height(18.dp))

            // Puzzle Content - key(puzzlesSolved) ensures each puzzle round starts with fresh state
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                key(puzzlesSolved) {
                    val onPuzzleCompleted: () -> Unit = {
                        if (!alarmStopped) {
                            if (puzzlesSolved + 1 >= puzzleCount) {
                                alarmStopped = true
                                puzzlesSolved++
                                onStopAlarm()
                            } else {
                                puzzlesSolved++
                            }
                        }
                    }

                    when (puzzleType) {
                        "Memory Match" -> MemoryMatchGame(difficulty = puzzleDifficulty, onSolved = onPuzzleCompleted)
                        "Sequence" -> SequenceGame(difficulty = puzzleDifficulty, onSolved = onPuzzleCompleted)
                        "Sliding Puzzle" -> SlidingPuzzleGame(difficulty = puzzleDifficulty, onSolved = onPuzzleCompleted)
                        "Color Trick" -> ColorTrickGame(difficulty = puzzleDifficulty, onSolved = onPuzzleCompleted)
                        else -> MemoryMatchGame(difficulty = puzzleDifficulty, onSolved = onPuzzleCompleted)
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (!zenModeEnabled) {
                Button(
                    onClick = onSnoozeAlarm,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = surfaceVariantDark),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text("Snooze (+5 min)", color = onSurfaceVariantDark, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
fun MemoryMatchGame(difficulty: String = "Medium", onSolved: () -> Unit) {
    val pairCount = when (difficulty) {
        "Easy" -> 4
        "Hard" -> 8
        else -> 6
    }
    val allIcons = listOf("🍎", "🍌", "🍉", "🍇", "🍓", "🍒", "🍑", "🍍")
    val deck = remember(pairCount) {
        val chosen = allIcons.take(pairCount)
        (chosen + chosen).shuffled(Random(System.nanoTime()))
    }

    val flippedIndices = remember { mutableStateListOf<Int>() }
    val matchedIndices = remember { mutableStateListOf<Int>() }
    var isProcessing by remember { mutableStateOf(false) }
    var hasTriggeredSolved by remember { mutableStateOf(false) }

    LaunchedEffect(flippedIndices.size) {
        if (flippedIndices.size == 2) {
            isProcessing = true
            val first = flippedIndices[0]
            val second = flippedIndices[1]
            if (deck[first] == deck[second]) {
                matchedIndices.add(first)
                matchedIndices.add(second)
                flippedIndices.clear()
                if (matchedIndices.size == deck.size && !hasTriggeredSolved) {
                    hasTriggeredSolved = true
                    delay(350)
                    onSolved()
                }
            } else {
                delay(650)
                flippedIndices.clear()
            }
            isProcessing = false
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier.fillMaxSize()
    ) {
        Text(
            text = "Pairs matched: ${matchedIndices.size / 2} / $pairCount",
            color = onSurfaceVariantDark,
            fontSize = 14.sp
        )
        Spacer(modifier = Modifier.height(14.dp))
        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.widthIn(max = 320.dp)
        ) {
            items(deck.size) { index ->
                val isFlipped = flippedIndices.contains(index) || matchedIndices.contains(index)
                val isMatched = matchedIndices.contains(index)

                Box(
                    modifier = Modifier
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            when {
                                isMatched -> primaryContainerDark
                                isFlipped -> surfaceVariantDark
                                else -> primaryDark
                            }
                        )
                        .clickable(enabled = !isFlipped && !isProcessing && !hasTriggeredSolved) {
                            flippedIndices.add(index)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (isFlipped) {
                        Text(deck[index], fontSize = 26.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun SequenceGame(difficulty: String = "Medium", onSolved: () -> Unit) {
    val sequenceLength = when (difficulty) {
        "Easy" -> 4
        "Hard" -> 7
        else -> 5
    }
    var sequence by remember { mutableStateOf(List(sequenceLength) { Random.nextInt(9) }) }
    var userIndex by remember { mutableStateOf(0) }
    var showingSequence by remember { mutableStateOf(true) }
    var activeIndex by remember { mutableStateOf(-1) }
    var tappedFeedbackIndex by remember { mutableStateOf(-1) }
    var isError by remember { mutableStateOf(false) }
    var hasTriggeredSolved by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(sequence, isError) {
        if (hasTriggeredSolved) return@LaunchedEffect
        if (isError) {
            delay(500)
            isError = false
            sequence = List(sequenceLength) { Random.nextInt(9) }
            return@LaunchedEffect
        }

        showingSequence = true
        userIndex = 0
        delay(700)
        for (index in sequence) {
            activeIndex = index
            delay(450)
            activeIndex = -1
            delay(180)
        }
        showingSequence = false
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = when {
                hasTriggeredSolved -> "Completed!"
                isError -> "Wrong tile! Watch again..."
                showingSequence -> "Watch carefully..."
                else -> "Repeat the sequence ($userIndex / $sequenceLength)"
            },
            color = if (isError) errorDark else onSurfaceDark,
            fontSize = 17.sp,
            fontWeight = FontWeight.Medium
        )
        Spacer(modifier = Modifier.height(20.dp))

        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.width(240.dp)
        ) {
            items(9) { index ->
                val isActive = index == activeIndex || index == tappedFeedbackIndex
                val color by animateColorAsState(
                    targetValue = when {
                        isError -> errorDark
                        isActive -> primaryContainerDark
                        else -> primaryDark
                    },
                    label = "color"
                )

                Box(
                    modifier = Modifier
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(color)
                        .clickable(enabled = !showingSequence && !isError && !hasTriggeredSolved) {
                            if (userIndex < sequence.size && index == sequence[userIndex]) {
                                userIndex++
                                scope.launch {
                                    tappedFeedbackIndex = index
                                    delay(180)
                                    if (tappedFeedbackIndex == index) tappedFeedbackIndex = -1
                                }
                                if (userIndex >= sequenceLength && !hasTriggeredSolved) {
                                    hasTriggeredSolved = true
                                    scope.launch {
                                        delay(250)
                                        onSolved()
                                    }
                                }
                            } else {
                                isError = true
                            }
                        }
                )
            }
        }
    }
}

@Composable
fun SlidingPuzzleGame(difficulty: String = "Medium", onSolved: () -> Unit) {
    val scrambleMoves = when (difficulty) {
        "Easy" -> 25
        "Hard" -> 120
        else -> 60
    }
    var board by remember { mutableStateOf(generateSolvableSlidingPuzzle(scrambleMoves)) }
    var moves by remember { mutableStateOf(0) }
    var hasTriggeredSolved by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Order the numbers 1 to 8", color = onSurfaceDark, fontSize = 17.sp, fontWeight = FontWeight.Medium)
        Spacer(modifier = Modifier.height(4.dp))
        Text("Moves: $moves", color = onSurfaceVariantDark, fontSize = 13.sp)
        Spacer(modifier = Modifier.height(18.dp))

        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.width(260.dp)
        ) {
            items(board.size) { index ->
                val num = board[index]
                val isEmpty = num == 8
                val isInCorrectSlot = !isEmpty && num == index

                Box(
                    modifier = Modifier
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            when {
                                isEmpty -> surfaceVariantDark.copy(alpha = 0.25f)
                                isInCorrectSlot -> primaryContainerDark
                                else -> primaryDark
                            }
                        )
                        .clickable(enabled = !isEmpty && !hasTriggeredSolved) {
                            val emptyIndex = board.indexOf(8)
                            val isAdjacent = (index == emptyIndex - 1 && emptyIndex % 3 != 0) ||
                                (index == emptyIndex + 1 && emptyIndex % 3 != 2) ||
                                (index == emptyIndex - 3) ||
                                (index == emptyIndex + 3)

                            if (isAdjacent) {
                                val newBoard = board.toMutableList()
                                newBoard[emptyIndex] = num
                                newBoard[index] = 8
                                board = newBoard
                                moves++

                                if (board == listOf(0, 1, 2, 3, 4, 5, 6, 7, 8) && !hasTriggeredSolved) {
                                    hasTriggeredSolved = true
                                    scope.launch {
                                        delay(300)
                                        onSolved()
                                    }
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (!isEmpty) {
                        Text(
                            text = (num + 1).toString(),
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isInCorrectSlot) onPrimaryContainerDark else onPrimaryDark
                        )
                    }
                }
            }
        }
    }
}

fun generateSolvableSlidingPuzzle(scrambleMoves: Int = 60): List<Int> {
    val current = (0..8).toMutableList()
    var emptyIndex = 8
    var lastEmptyIndex = -1
    val moves = listOf(-1, 1, -3, 3)

    repeat(scrambleMoves) {
        val validMoves = moves.filter {
            val newIndex = emptyIndex + it
            if (newIndex !in 0..8) false
            else if (newIndex == lastEmptyIndex) false
            else if (emptyIndex % 3 == 0 && it == -1) false
            else if (emptyIndex % 3 == 2 && it == 1) false
            else true
        }
        val move = validMoves.random()
        val swap = emptyIndex + move

        val temp = current[emptyIndex]
        current[emptyIndex] = current[swap]
        current[swap] = temp
        lastEmptyIndex = emptyIndex
        emptyIndex = swap
    }

    if (current == listOf(0, 1, 2, 3, 4, 5, 6, 7, 8)) {
        return generateSolvableSlidingPuzzle(scrambleMoves)
    }
    return current
}

@Composable
fun ColorTrickGame(difficulty: String = "Medium", onSolved: () -> Unit) {
    val requiredScore = when (difficulty) {
        "Easy" -> 3
        "Hard" -> 7
        else -> 5
    }
    val colorPairs = remember {
        listOf(
            "RED" to Color(0xFFE57373),
            "BLUE" to Color(0xFF64B5F6),
            "GREEN" to Color(0xFF81C784),
            "YELLOW" to Color(0xFFFFF176)
        )
    }

    var round by remember { mutableStateOf(0) }
    val roundData = remember(round) {
        val word = colorPairs.random()
        val ink = colorPairs.filter { it.first != word.first }.random()
        val options = colorPairs.shuffled()
        Triple(word, ink, options)
    }
    val targetWord = roundData.first
    val targetColor = roundData.second
    val shuffledOptions = roundData.third

    var score by remember { mutableStateOf(0) }
    var isWrongFlash by remember { mutableStateOf(false) }
    var hasTriggeredSolved by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Tap the INK COLOR, not the word", color = onSurfaceDark, fontSize = 16.sp, fontWeight = FontWeight.Medium)
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = if (isWrongFlash) "Wrong! Streak reset" else "Streak: $score / $requiredScore",
            color = if (isWrongFlash) errorDark else onSurfaceVariantDark,
            fontSize = 14.sp
        )

        Spacer(modifier = Modifier.height(24.dp))

        Card(
            modifier = Modifier.padding(12.dp),
            colors = CardDefaults.cardColors(containerColor = surfaceVariantDark)
        ) {
            Text(
                text = targetWord.first,
                color = targetColor.second,
                fontSize = 46.sp,
                fontWeight = FontWeight.Black,
                modifier = Modifier.padding(horizontal = 32.dp, vertical = 24.dp)
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.width(280.dp)
        ) {
            items(shuffledOptions.size) { index ->
                val option = shuffledOptions[index]
                Button(
                    onClick = {
                        if (hasTriggeredSolved) return@Button
                        if (option.first == targetColor.first) {
                            score++
                            isWrongFlash = false
                            if (score >= requiredScore) {
                                hasTriggeredSolved = true
                                onSolved()
                            } else {
                                round++
                            }
                        } else {
                            score = 0
                            isWrongFlash = true
                            round++
                            scope.launch {
                                delay(700)
                                isWrongFlash = false
                            }
                        }
                    },
                    modifier = Modifier.height(64.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = primaryDark),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text(option.first, color = onPrimaryDark, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
