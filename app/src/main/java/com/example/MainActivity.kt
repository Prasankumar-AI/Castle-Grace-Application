package com.example

import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.example.data.*
import com.example.utils.ImageShareHelper
import com.example.ui.theme.MyApplicationTheme
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

enum class AppTab {
    Home, Verse, Prayer, Read, Favs
}

class MainActivity : ComponentActivity(), TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = null
    private var isTtsInitialized = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Initialize Text To Speech natively
        tts = TextToSpeech(this, this)

        setContent {
            var darkThemeEnabled by remember { mutableStateOf(false) }

            MyApplicationTheme(darkTheme = darkThemeEnabled) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    SanctuaryApp(
                        darkTheme = darkThemeEnabled,
                        onThemeToggle = { darkThemeEnabled = !darkThemeEnabled },
                        onVoiceSpeaker = { text -> speakVerse(text) }
                    )
                }
            }
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts?.language = Locale.US
            isTtsInitialized = true
        }
    }

    private fun speakVerse(text: String) {
        if (isTtsInitialized) {
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "verse_speech_id")
            Toast.makeText(this, "Playing Audio Scripture... 🔊", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(this, "Audio speech system initializing. Please wait.", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}

// --- Main Composable Sanctuary App ---

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SanctuaryApp(
    darkTheme: Boolean,
    onThemeToggle: () -> Unit,
    onVoiceSpeaker: (String) -> Unit
) {
    val context = LocalContext.current
    val repository = remember { Repository(context) }
    val scope = rememberCoroutineScope()

    // Database reactive streams
    val favoritesList by repository.favorites.collectAsStateWithLifecycle(initialValue = emptyList())
    val journalEntries by repository.journalEntries.collectAsStateWithLifecycle(initialValue = emptyList())
    val reflections by repository.reflections.collectAsStateWithLifecycle(initialValue = emptyList())
    val prayerRequests by repository.prayerRequests.collectAsStateWithLifecycle(initialValue = emptyList())

    // App Navigation & progress state
    var currentTab by remember { mutableStateOf(AppTab.Home) }
    var userProgress by remember { mutableStateOf<UserProgress?>(null) }
    var activeMood by remember { mutableStateOf("Blessed") }

    // Dialog modals toggle state
    var activePrayerText by remember { mutableStateOf<Pair<String, String>?>(null) } // Title -> Text
    var showJournalWriter by remember { mutableStateOf(false) }
    var chatOpen by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }

    // Init user statistics and streak on launch
    LaunchedEffect(Unit) {
        userProgress = repository.getOrCreateProgress()
    }

    // Dynamic core verse generated based on selected mood chip
    val currentMoodVerse = remember(activeMood) {
        repository.verses.firstOrNull { it.moods.contains(activeMood) } ?: repository.verses.first()
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = "Spiritual sparkles",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = when (currentTab) {
                                AppTab.Home -> "Daily Bible Blessings"
                                AppTab.Verse -> "Daily Verse"
                                AppTab.Prayer -> "Prayers"
                                AppTab.Read -> "Today's Devotional"
                                AppTab.Favs -> "My Favorites"
                            },
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = FontFamily.Serif,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onThemeToggle,
                        modifier = Modifier.testTag("theme_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (darkTheme) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                            contentDescription = "Theme switcher",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showAboutDialog = true },
                        modifier = Modifier.testTag("app_about_icon_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = "About Castle Grace",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Box(
                        modifier = Modifier
                            .padding(end = 16.dp)
                            .background(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(16.dp)
                            )
                            .clickable {
                                Toast
                                    .makeText(
                                        context,
                                        "Blessed are you! You have logged ${userProgress?.currentStreak ?: 7} days consecutively.",
                                        Toast.LENGTH_SHORT
                                    )
                                    .show()
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${userProgress?.currentStreak ?: 7}🔥",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        )
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                tonalElevation = 8.dp,
                windowInsets = WindowInsets.navigationBars
            ) {
                val tabs = listOf(
                    Triple(AppTab.Home, Icons.Default.Home, "Home"),
                    Triple(AppTab.Verse, Icons.Default.MenuBook, "Verse"),
                    Triple(AppTab.Prayer, Icons.Default.AutoStories, "Prayer"),
                    Triple(AppTab.Read, Icons.Default.ImportContacts, "Read"),
                    Triple(AppTab.Favs, Icons.Default.Bookmark, "Favs")
                )

                tabs.forEach { (tab, icon, label) ->
                    val isSelected = currentTab == tab
                    NavigationBarItem(
                        selected = isSelected,
                        onClick = { currentTab = tab },
                        icon = {
                            Icon(
                                imageVector = icon,
                                contentDescription = label,
                                tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
                            )
                        },
                        label = {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                )
                            )
                        },
                        modifier = Modifier.testTag("nav_tab_${label.lowercase()}")
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Background watermark brand ornament styling
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(if (darkTheme) 0.02f else 0.04f)
                    .pointerInput(Unit) {},
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier.size(280.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            // Central animations tab presenter
            AnimatedContent(
                targetState = currentTab,
                transitionSpec = {
                    fadeIn(animationSpec = tween(durationMillis = 350, easing = EaseInOut)) togetherWith
                            fadeOut(animationSpec = tween(durationMillis = 250, easing = EaseInOut))
                },
                label = "SanctuaryTabs"
            ) { targetTab ->
                when (targetTab) {
                    AppTab.Home -> HomeScreen(
                        mood = activeMood,
                        onMoodSelect = { activeMood = it },
                        verseText = currentMoodVerse.text,
                        verseRef = currentMoodVerse.reference,
                        onVerseCardClick = { currentTab = AppTab.Verse },
                        onQuickActionClick = { action ->
                            when (action) {
                                "random" -> {
                                    val randomV = repository.verses.random()
                                    activeMood = randomV.moods.firstOrNull() ?: "Blessed"
                                    currentTab = AppTab.Verse
                                }
                                "journal" -> showJournalWriter = true
                                "plans" -> {
                                    Toast.makeText(context, "Navigating to Bible Reading Plans!", Toast.LENGTH_SHORT).show()
                                    currentTab = AppTab.Read
                                }
                            }
                        },
                        userProgress = userProgress,
                        journalEntries = journalEntries,
                        onAddGratitude = { title, body ->
                            scope.launch {
                                repository.addJournalEntry(title, body)
                            }
                        }
                    )
                    AppTab.Verse -> VerseScreen(
                        verseText = currentMoodVerse.text,
                        verseRef = currentMoodVerse.reference,
                        onVoicePlay = onVoiceSpeaker,
                        onFavoriteToggle = {
                            scope.launch {
                                repository.addFavorite("verse", currentMoodVerse.reference, currentMoodVerse.text)
                                Toast.makeText(context, "Saved scripture to Favorites! ❤️", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onSaveReflection = { question, answer ->
                            scope.launch {
                                repository.saveReflection(question, answer)
                                repository.recordReadingStateAction(isVerse = true)
                                userProgress = repository.getOrCreateProgress()
                                Toast.makeText(context, "Takeaway saved to reflection journal! 🙏", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onContinueToPrayers = { currentTab = AppTab.Prayer }
                    )
                     AppTab.Prayer -> PrayerScreen(
                        routinePrayers = repository.routinePrayers,
                        prayerCategories = repository.prayerCategories,
                        prayerRequests = prayerRequests,
                        onAddPrayerRequest = { text ->
                            scope.launch {
                                repository.addPrayerRequest(text)
                            }
                        },
                        onTogglePrayerRequest = { request ->
                            scope.launch {
                                repository.updatePrayerRequest(request.copy(isCompleted = !request.isCompleted))
                            }
                        },
                        onDeletePrayerRequest = { request ->
                            scope.launch {
                                repository.deletePrayerRequest(request)
                            }
                        },
                        onRoutineClick = { title, text -> activePrayerText = Pair(title, text) },
                        onCategoryClick = { title, text -> activePrayerText = Pair(title, text) },
                        onOpenJournal = { showJournalWriter = true },
                        onBeginDevotional = { currentTab = AppTab.Read }
                    )
                    AppTab.Read -> DevotionalScreen(
                        devotional = repository.devotional,
                        favorites = favoritesList,
                        onToggleHighlight = { text, customRef ->
                            scope.launch {
                                val existing = favoritesList.find { it.type == "highlight" && it.content == text }
                                if (existing != null) {
                                    repository.removeFavoriteItem(existing)
                                    Toast.makeText(context, "Highlight removed", Toast.LENGTH_SHORT).show()
                                } else {
                                    repository.addFavorite("highlight", customRef, text)
                                }
                            }
                        },
                        onToggleFavorite = { type, ref, text ->
                            scope.launch {
                                val existing = favoritesList.find { it.type == type && it.reference == ref }
                                if (existing != null) {
                                    repository.removeFavoriteItem(existing)
                                    Toast.makeText(context, "Removed from Favorites 🌟", Toast.LENGTH_SHORT).show()
                                } else {
                                    repository.addFavorite(type, ref, text)
                                    Toast.makeText(context, "Saved to Favorites! ❤️", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        onSaveReflection = { question, answer ->
                            scope.launch {
                                repository.saveReflection(question, answer)
                                Toast.makeText(context, "Takeaway saved successfully!", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onMarkAsRead = {
                            scope.launch {
                                repository.recordReadingStateAction(isVerse = false)
                                userProgress = repository.getOrCreateProgress()
                                Toast.makeText(context, "Glory to God! Lesson marked as completed. 🔥", Toast.LENGTH_LONG).show()
                            }
                        },
                        onViewFavorites = { currentTab = AppTab.Favs }
                    )
                    AppTab.Favs -> FavoritesScreen(
                        favorites = favoritesList,
                        journalEntries = journalEntries,
                        reflections = reflections,
                        onDeleteFav = { item ->
                            scope.launch { repository.removeFavoriteItem(item) }
                        },
                        onDeleteJournal = { entry ->
                            scope.launch { repository.deleteJournalEntry(entry) }
                        },
                        onViewJournal = { showJournalWriter = true },
                        onAboutClick = { showAboutDialog = true }
                    )
                }
            }

            // Persistent Floating action assistant triggers AI Dialog companion with a simple 'Grace Assistance' chat icon
            FloatingActionButton(
                onClick = { chatOpen = true },
                shape = CircleShape,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
                    .size(56.dp)
                    .testTag("spiritual_guidance_fab")
            ) {
                Icon(
                    imageVector = Icons.Default.Chat,
                    contentDescription = "Grace Assistance",
                    modifier = Modifier.size(24.dp)
                )
            }

            // Modal: Detailed Prayer modal popup
            activePrayerText?.let { (title, body) ->
                Dialog(onDismissRequest = { activePrayerText = null }) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier
                                .padding(24.dp)
                                .verticalScroll(rememberScrollState()),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.primary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = body,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                                fontStyle = FontStyle.Italic,
                                lineHeight = 28.sp
                            )
                            Spacer(modifier = Modifier.height(24.dp))
                            Button(
                                onClick = {
                                    scope.launch {
                                        repository.addFavorite("prayer", title, body)
                                        Toast.makeText(context, "Saved prayer log to Favorites!", Toast.LENGTH_SHORT).show()
                                        activePrayerText = null
                                    }
                                },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(imageVector = Icons.Default.Bookmark, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Save Prayer")
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            TextButton(onClick = { activePrayerText = null }) {
                                Text("Close")
                            }
                        }
                    }
                }
            }

            // Modal: New Journal dialog editor
            if (showJournalWriter) {
                JournalWriterDialog(
                    onDismiss = { showJournalWriter = false },
                    onSave = { title, content ->
                        scope.launch {
                            repository.addJournalEntry(title, content)
                            showJournalWriter = false
                            Toast.makeText(context, "Saved to Prayer Journal! 📝", Toast.LENGTH_SHORT).show()
                        }
                    }
                )
            }

            // Modal: Full overlay Gemini Assistant Chat dialogue
            if (chatOpen) {
                SpiritualChatDialog(onDismiss = { chatOpen = false })
            }

            // Modal: Full overlay About & Feedback Form
            if (showAboutDialog) {
                AboutDialog(
                    onDismiss = { showAboutDialog = false },
                    onSubmitFeedback = { rating, comment ->
                        showAboutDialog = false
                        val emailBody = "Application: Castle Grace Application\nVersion: 1.0.1\nDeveloper: Prasanna Kumar Nariboina\n\nRating: $rating / 5 Stars\n\nFeedback Message:\n$comment"
                        
                        val intent = Intent(Intent.ACTION_SENDTO).apply {
                            data = Uri.parse("mailto:")
                            putExtra(Intent.EXTRA_EMAIL, arrayOf("Prasanna.nariboina@gmail.com"))
                            putExtra(Intent.EXTRA_SUBJECT, "Feedback for Castle Grace Application")
                            putExtra(Intent.EXTRA_TEXT, emailBody)
                        }
                        try {
                            context.startActivity(Intent.createChooser(intent, "Send Feedback Via..."))
                            Toast.makeText(context, "Redirecting to email client...", Toast.LENGTH_SHORT).show()
                        } catch (e: Exception) {
                            Toast.makeText(context, "No email client found to send feedback.", Toast.LENGTH_LONG).show()
                        }
                    }
                )
            }
        }
    }
}

// --- Screen Composable 1: HomeScreen ---

@Composable
fun HomeScreen(
    mood: String,
    onMoodSelect: (String) -> Unit,
    verseText: String,
    verseRef: String,
    onVerseCardClick: () -> Unit,
    onQuickActionClick: (String) -> Unit,
    userProgress: UserProgress?,
    journalEntries: List<JournalEntry>,
    onAddGratitude: (String, String) -> Unit
) {
    val moodsList = listOf("Blessed", "Anxious", "Grateful", "Sad", "Hopeful")
    val context = LocalContext.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp)
            .testTag("home_screen"),
        verticalArrangement = Arrangement.spacedBy(24.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 32.dp)
    ) {
        // Aesthetic personalized Greeting
        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Welcome, Pilgrim of Grace.",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Your spiritual sanctuary awaits you today.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Mood Select Chip Segment
        item {
            Column {
                Text(
                    text = "How are you feeling today?",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    moodsList.forEach { item ->
                        val isSelected = mood == item
                        FilterChip(
                            selected = isSelected,
                            onClick = { onMoodSelect(item) },
                            label = { Text(text = item) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        )
                    }
                }
            }
        }

        // Morning Gratitude prompt section
        item {
            val gratitudeQuestions = remember {
                listOf(
                    "What is a small, unexpected event from yesterday that made you smile?",
                    "Who is a person in your life that you appreciate deeply, and why?",
                    "What comfort, luxury, or convenience of modern life are you most grateful for today?",
                    "Recall a challenge you overcame. What are you grateful to have learned from it?",
                    "What piece of art, music, or literature are you thankful exists, and how has it inspired you?",
                    "What loved place in nature or outdoors are you most grateful to experience today?",
                    "What is a personal quality, talent, or spiritual gift of yours that you are thankful for?",
                    "What answered prayer or moment of grace has recently warmed your heart with thanksgiving?"
                )
            }

            // Consistent question of the day using standard Calendar day of the year index
            val dayOfYear = remember { Calendar.getInstance().get(Calendar.DAY_OF_YEAR) }
            val questionOfTheDay = remember(dayOfYear) { gratitudeQuestions[dayOfYear % gratitudeQuestions.size] }

            // Check if user answered today's gratitude prompt
            val alreadyAnsweredToday = remember(journalEntries) {
                journalEntries.any { entry ->
                    entry.title.startsWith("Morning Gratitude:") && (
                        run {
                            val cal1 = Calendar.getInstance()
                            val cal2 = Calendar.getInstance().apply { timeInMillis = entry.timestamp }
                            cal1.get(Calendar.YEAR) == cal2.get(Calendar.YEAR) &&
                            cal1.get(Calendar.DAY_OF_YEAR) == cal2.get(Calendar.DAY_OF_YEAR)
                        }
                    )
                }
            }

            var gratitudeAnswer by remember { mutableStateOf("") }

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("morning_gratitude_prompt_card"),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.15f))
            ) {
                Column(
                    modifier = Modifier.padding(18.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .background(MaterialTheme.colorScheme.primary, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Brightness5,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Morning Gratitude Prompt",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Start your day with thanksgiving",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    if (alreadyAnsweredToday) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "Completed",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Gratitude Saved!",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Your thanksgiving has been stored in your journal. 'O give thanks unto the Lord; for he is good.'",
                                    style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        Column {
                            Text(
                                text = questionOfTheDay,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontStyle = FontStyle.Italic,
                                    fontWeight = FontWeight.Medium,
                                    lineHeight = 22.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(bottom = 12.dp)
                            )

                            OutlinedTextField(
                                value = gratitudeAnswer,
                                onValueChange = { gratitudeAnswer = it },
                                placeholder = {
                                    Text(
                                        "My heart is thankful for...",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(100.dp)
                                    .testTag("gratitude_prompt_input"),
                                shape = RoundedCornerShape(12.dp),
                                textStyle = MaterialTheme.typography.bodyMedium,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                                    unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                                )
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            Button(
                                onClick = {
                                    if (gratitudeAnswer.isNotBlank()) {
                                        onAddGratitude(
                                            "Morning Gratitude: ${questionOfTheDay.take(30)}...",
                                            "Prompt: $questionOfTheDay\n\nReflection: ${gratitudeAnswer.trim()}"
                                        )
                                        gratitudeAnswer = ""
                                        Toast.makeText(context, "Gratitude journal saved! 🕊️", Toast.LENGTH_SHORT).show()
                                    } else {
                                        Toast.makeText(context, "Please write a short reflection first.", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(42.dp)
                                    .testTag("save_gratitude_button"),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Favorite,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Record Today's Gratitude",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Highlight visual card of the Day
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp)
                    .clickable { onVerseCardClick() },
                shape = RoundedCornerShape(20.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    AsyncImage(
                        model = "https://lh3.googleusercontent.com/aida-public/AB6AXuA21dg0KPlkChG4GSh7MEbdQ-YAyUETqeBz2EQLVMjLY5evtVoQlOg1FQyrHwnRyVSwbai7s8J_RVLJixCKHC3nrhiTJ5fpGW5pdBynGnBKWxYLMVKXELb3RW70SR_NkxaD1FRFG_-kz86sbiwT942bkRi6Nd0Fzq35k9H4DR5zqT6mGJPxcwpODjoNxktpjp1zZW5HDswHFnrZXXiV3xMRgWEj_WzRce9EPN6-Thmq_9RL5YIEfgA5096YvnT42sokX68yzwc10cKC",
                        contentDescription = "Spiritual morning light forest mist scene",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    // High graphic horizontal/vertical contrast shadow layout
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f))
                                )
                            )
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.Bottom
                    ) {
                        Text(
                            text = "SUGGESTED VERSE",
                            style = MaterialTheme.typography.labelSmall.copy(
                                letterSpacing = 2.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primaryContainer
                            )
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "\"$verseText\"",
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontStyle = FontStyle.Italic,
                                fontSize = 21.sp,
                                lineHeight = 28.sp,
                                color = Color.White
                            ),
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = verseRef,
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                    }
                }
            }
        }

        // Quick Actions Bento list
        item {
            Column {
                Text(
                    text = "Quick Actions",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    Card(
                        modifier = Modifier
                            .weight(1f)
                            .height(110.dp)
                            .clickable { onQuickActionClick("random") },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(16.dp),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Shuffle,
                                contentDescription = "Shuffle scripture icon",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Random Verse",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(16.dp))
                    Card(
                        modifier = Modifier
                            .weight(1f)
                            .height(110.dp)
                            .clickable { onQuickActionClick("journal") },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(16.dp),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.EditNote,
                                contentDescription = "Book icon write journal",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Prayer Journal",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(72.dp)
                        .clickable { onQuickActionClick("plans") },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Reading Plans",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = "3 active plans this week",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = "Open plans details",
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
            }
        }

        // Progress Streak indicator bar
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Column {
                            Text(
                                text = "Daily Progress",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "You've logged ${userProgress?.currentStreak ?: 7} consecutive days!",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "${userProgress?.currentStreak ?: 7}/30",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    val progressRatio = remember(userProgress) {
                        val current = userProgress?.currentStreak ?: 7
                        (current.toFloat() / 30f).coerceIn(0f, 1f)
                    }
                    LinearProgressIndicator(
                        progress = { progressRatio },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(CircleShape),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Streak: ${userProgress?.currentStreak ?: 7} Days",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Goal: 30 Days",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Interactive "Start Guided Journey" path button
        item {
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = onVerseCardClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("home_journey_button"),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Text(
                    text = "Begin Daily Devotional Journey",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                )
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.Default.ArrowForward,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

// --- Screen Composable 2: VerseScreen ---

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun VerseScreen(
    verseText: String,
    verseRef: String,
    onVoicePlay: (String) -> Unit,
    onFavoriteToggle: () -> Unit,
    onSaveReflection: (String, String) -> Unit,
    onContinueToPrayers: () -> Unit
) {
    var takeawayText by remember { mutableStateOf("") }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    // Highly curated royalty-free stunning Unsplash scenic/nature photo categories
    val morningImages = remember {
        listOf(
            "https://images.unsplash.com/photo-1470071459604-3b5ec3a7fe05?w=1080&q=80",
            "https://images.unsplash.com/photo-1475924156734-496f6cac6ec1?w=1080&q=80",
            "https://images.unsplash.com/photo-1518495973542-4542c06a5843?w=1080&q=80",
            "https://images.unsplash.com/photo-1454496522488-7a8e488e8606?w=1080&q=80"
        )
    }

    val mountainImages = remember {
        listOf(
            "https://images.unsplash.com/photo-1506744038136-46273834b3fb?w=1080&q=80",
            "https://images.unsplash.com/photo-1469474968028-56623f02e42e?w=1080&q=80",
            "https://images.unsplash.com/photo-1501854140801-50d01698950b?w=1080&q=80",
            "https://images.unsplash.com/photo-1464822759023-fed622ff2c3b?w=1080&q=80"
        )
    }

    val oceanImages = remember {
        listOf(
            "https://images.unsplash.com/photo-1433832597046-4f10e10ac764?w=1080&q=80",
            "https://images.unsplash.com/photo-1507525428034-b723cf961d3e?w=1080&q=80",
            "https://images.unsplash.com/photo-1519046904884-53103b34b206?w=1080&q=80",
            "https://images.unsplash.com/photo-1505118380757-91f5f5632de0?w=1080&q=80"
        )
    }

    val calmImages = remember {
        listOf(
            "https://images.unsplash.com/photo-1513836279014-a89f7a76ae86?w=1080&q=80",
            "https://images.unsplash.com/photo-1447752875215-b2761acb3c5d?w=1080&q=80",
            "https://images.unsplash.com/photo-1465146344425-f00d5f5c8f07?w=1080&q=80",
            "https://images.unsplash.com/photo-1502082553048-f009c37129b9?w=1080&q=80"
        )
    }

    var currentCategory by remember { mutableStateOf("Morning") }
    var currentImageByCat by remember {
        mutableStateOf(
            mapOf(
                "Morning" to morningImages[0],
                "Mountains" to mountainImages[0],
                "Ocean" to oceanImages[0],
                "Calm" to calmImages[0]
            )
        )
    }

    var showShareDialog by remember { mutableStateOf(false) }
    var isGeneratingImage by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
            .testTag("verse_screen"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(24.dp))

        Box(
            modifier = Modifier
                .background(
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                    shape = RoundedCornerShape(20.dp)
                )
                .padding(horizontal = 16.dp, vertical = 6.dp)
        ) {
            Text(
                text = "DAILY FOCUS",
                style = MaterialTheme.typography.labelLarge.copy(
                    letterSpacing = 2.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.primary
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Scenic Verse Card with dynamic background and dark high-contrast scrim overlay to guarantee readability
        val currentImg = currentImageByCat[currentCategory] ?: morningImages[0]

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp)
                .testTag("verse_image_card"),
            shape = RoundedCornerShape(24.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(350.dp)
            ) {
                // Real Scenic Background
                AsyncImage(
                    model = currentImg,
                    contentDescription = "Scenic religious backdrop",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )

                // High readability dark gradient scrim overlay
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.5f),
                                    Color.Black.copy(alpha = 0.65f),
                                    Color.Black.copy(alpha = 0.82f)
                                )
                            )
                        )
                )

                // Artistic large quote ornament
                Text(
                    text = "“",
                    fontFamily = FontFamily.Serif,
                    fontSize = 110.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFE9C349).copy(alpha = 0.22f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 24.dp, top = 10.dp)
                )

                // Actual scripture overlay with crisp legible contrast
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 28.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = verseText,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.Medium,
                            fontStyle = FontStyle.Italic,
                            fontSize = 22.sp,
                            lineHeight = 34.sp
                        ),
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(bottom = 14.dp)
                    )

                    Text(
                        text = verseRef,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFE9C349)
                        ),
                        textAlign = TextAlign.Center
                    )
                }

                // Randomize / Cycle image in current category icon action button
                IconButton(
                    onClick = {
                        val activeImages = when (currentCategory) {
                            "Morning" -> morningImages
                            "Mountains" -> mountainImages
                            "Ocean" -> oceanImages
                            else -> calmImages
                        }
                        val nextImg = activeImages.filter { it != currentImg }.random()
                        currentImageByCat = currentImageByCat.toMutableMap().apply {
                            put(currentCategory, nextImg)
                        }
                        Toast.makeText(context, "Scenic morning wallpaper changed! 🍃", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                        .background(Color.Black.copy(alpha = 0.45f), CircleShape)
                        .size(38.dp)
                        .testTag("randomize_verse_background")
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Change background to random image",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Backdrop Categories selectors row
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.Start
        ) {
            Text(
                text = "Backdrop Theme Locations:",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                modifier = Modifier.padding(bottom = 8.dp)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val backdropCategories = listOf(
                    Triple("Morning", "🌅 Morning", morningImages),
                    Triple("Mountains", "⛰️ Hills", mountainImages),
                    Triple("Ocean", "🌊 Ocean", oceanImages),
                    Triple("Calm", "🌳 Calm", calmImages)
                )

                backdropCategories.forEach { (catKey, label, imageList) ->
                    val isSelected = currentCategory == catKey
                    Box(
                        modifier = Modifier
                            .background(
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                shape = RoundedCornerShape(12.dp)
                            )
                            .border(
                                width = 1.dp,
                                color = if (isSelected) Color.Transparent else MaterialTheme.colorScheme.outline.copy(alpha = 0.15f),
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable {
                                currentCategory = catKey
                                if (!currentImageByCat.containsKey(catKey)) {
                                    currentImageByCat = currentImageByCat.toMutableMap().apply {
                                        put(catKey, imageList.first())
                                    }
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag("backdrop_category_$catKey"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Active Buttons Row (Share, Copy, Bookmark Fav, Voice play)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            // Native Shares option trigger
            ActionButton(label = "Share", icon = "share") {
                showShareDialog = true
            }
            // Clipboard Copy trigger
            ActionButton(label = "Copy", icon = "copy") {
                clipboardManager.setText(AnnotatedString("“$verseText” — $verseRef"))
                Toast.makeText(context, "Scripture copied to clipboard! 📜", Toast.LENGTH_SHORT).show()
            }
            ActionButton(label = "Favorite", icon = "bookmark") {
                onFavoriteToggle()
            }
            ActionButton(label = "Audio", icon = "volume_up") {
                onVoicePlay("$verseText . $verseRef")
            }
        }

        Spacer(modifier = Modifier.height(40.dp))

        // Reflection Card Box with horizontal progress indicator state
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f)),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Lightbulb,
                        contentDescription = "Lightbulb focus decal",
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Reflect & Record",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Reflecting upon scriptures guides your path. How can you embody the message of '$verseRef' in your relationships and challenges today?",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 28.sp
                )
                Spacer(modifier = Modifier.height(16.dp))

                // Text field Area input response journal list
                OutlinedTextField(
                    value = takeawayText,
                    onValueChange = { takeawayText = it },
                    placeholder = { Text("Write your thoughts or personal prayer takeaway here...") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = {
                        focusManager.clearFocus()
                        keyboardController?.hide()
                    })
                )

                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = {
                        if (takeawayText.trim().isNotEmpty()) {
                            onSaveReflection("Reflection on $verseRef", takeawayText)
                            takeawayText = ""
                            focusManager.clearFocus()
                            keyboardController?.hide()
                        }
                    },
                    modifier = Modifier.align(Alignment.End),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Save Takeaway")
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Dawn atmosphere landscape illustration
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                AsyncImage(
                    model = "https://lh3.googleusercontent.com/aida-public/AB6AXuCLop8M-CwhWHX1hLLT3c5DKhbwUW7VlwzDOe7pFtLiZwRmFMmqfxf1SgU5oXi5JeKh5ouPK4eQ-98yPAsSCJcbaZQML5rRn7auXV-u-udruRytqVhJUzCXFYM7bwvhdG36WJqwrq1z1xxrZJBBLmvXei_1Ct4f2jsTTxa7UeOX5ZPs_g_v46UzHQ2ApndrwgKTcQ0Y22d6DKF29xBLP8VNSk58qqkuqM_EFX3k-Ay_bhkAnxiDkFEGbVlTLYRiJ9rB6t3JrBfWRg0k",
                    contentDescription = "Calming mountain dawn view",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.6f))))
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(16.dp)
                ) {
                    Text(
                        text = "ATMOSPHERE",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            color = Color.White.copy(alpha = 0.8f)
                        )
                    )
                    Text(
                        text = "Ethereal Whispers",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Guided Journey Button
        Button(
            onClick = onContinueToPrayers,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("verse_to_prayer_button"),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            shape = RoundedCornerShape(16.dp)
        ) {
            Text("Ready to pray? Continue to Prayers", style = MaterialTheme.typography.labelLarge, color = Color.White)
            Spacer(modifier = Modifier.width(8.dp))
            Icon(imageVector = Icons.Default.ArrowForward, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
        }

        Spacer(modifier = Modifier.height(32.dp))
    }

    if (showShareDialog) {
        AlertDialog(
            onDismissRequest = { showShareDialog = false },
            title = {
                Text(
                    "Share Sacred Word",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
            },
            text = {
                Text(
                    "Select how you would like to share today’s blessing with family, friends, or social media.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        isGeneratingImage = true
                        showShareDialog = false
                        scope.launch {
                            val activeImg = currentImageByCat[currentCategory] ?: morningImages[0]
                            val imageUri = ImageShareHelper.getShareableImageUri(
                                context,
                                verseText,
                                verseRef,
                                activeImg
                            )
                            isGeneratingImage = false
                            if (imageUri != null) {
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "image/png"
                                    putExtra(Intent.EXTRA_STREAM, imageUri)
                                    putExtra(Intent.EXTRA_SUBJECT, "Daily Scripture Blessing")
                                    putExtra(Intent.EXTRA_TEXT, "“$verseText” — $verseRef")
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "Share Photo Scripture"))
                            } else {
                                Toast.makeText(context, "Fallback to text sharing.", Toast.LENGTH_SHORT).show()
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, "“$verseText” — $verseRef")
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "Share Scripture"))
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(imageVector = Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Share Beautiful Photo Card", style = MaterialTheme.typography.labelLarge)
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = {
                        showShareDialog = false
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "Daily Scripture Blessing")
                            putExtra(Intent.EXTRA_TEXT, "“$verseText” — $verseRef")
                        }
                        context.startActivity(Intent.createChooser(intent, "Share Scripture"))
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(imageVector = Icons.Default.TextFormat, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Share as Normal Text", style = MaterialTheme.typography.labelLarge)
                }
            }
        )
    }

    if (isGeneratingImage) {
        Dialog(onDismissRequest = {}) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                modifier = Modifier.padding(24.dp)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Preparing beautiful card...",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Painting scenic background & sacred verses",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

// --- Peaceful Prayer Intentions Checklist Component ---

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrayerIntentionsChecklist(
    prayerRequests: List<PrayerRequest>,
    onAddPrayerRequest: (String) -> Unit,
    onTogglePrayerRequest: (PrayerRequest) -> Unit,
    onDeletePrayerRequest: (PrayerRequest) -> Unit,
    modifier: Modifier = Modifier
) {
    var newIntentionText by remember { mutableStateOf("") }
    
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
    ) {
        Column(
            modifier = Modifier.padding(18.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.PlaylistAddCheck,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Intentions of the Week",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Add, manage, and mark off your prayers",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Text input row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = newIntentionText,
                    onValueChange = { newIntentionText = it },
                    placeholder = { 
                        Text(
                            "Add a prayer request...",
                            style = MaterialTheme.typography.bodyMedium
                        ) 
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("prayer_intention_input"),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = {
                        if (newIntentionText.isNotBlank()) {
                            onAddPrayerRequest(newIntentionText.trim())
                            newIntentionText = ""
                        }
                    }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                    )
                )

                Spacer(modifier = Modifier.width(8.dp))

                IconButton(
                    onClick = {
                        if (newIntentionText.isNotBlank()) {
                            onAddPrayerRequest(newIntentionText.trim())
                            newIntentionText = ""
                        }
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp))
                        .testTag("prayer_intention_add_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Add Intention",
                        tint = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (prayerRequests.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Your checklist is empty. Add your first prayer intention above! ✨",
                        style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            } else {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    prayerRequests.forEach { request ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    color = if (request.isCompleted) {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.15f)
                                    } else {
                                        MaterialTheme.colorScheme.surface
                                    },
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (request.isCompleted) Color.Transparent else MaterialTheme.colorScheme.outline.copy(alpha = 0.08f),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("prayer_intention_item_${request.id}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = request.isCompleted,
                                onCheckedChange = { onTogglePrayerRequest(request) },
                                modifier = Modifier
                                    .testTag("prayer_intention_checkbox_${request.id}")
                                    .padding(end = 4.dp),
                                colors = CheckboxDefaults.colors(
                                    checkedColor = MaterialTheme.colorScheme.primary,
                                    uncheckedColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                )
                            )

                            Text(
                                text = request.text,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    textDecoration = if (request.isCompleted) androidx.compose.ui.text.style.TextDecoration.LineThrough else null,
                                    fontWeight = if (request.isCompleted) FontWeight.Normal else FontWeight.Medium
                                ),
                                color = if (request.isCompleted) {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 4.dp)
                            )

                            IconButton(
                                onClick = { onDeletePrayerRequest(request) },
                                modifier = Modifier
                                    .size(40.dp)
                                    .testTag("prayer_intention_delete_${request.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Delete Request",
                                    tint = MaterialTheme.colorScheme.error.copy(alpha = 0.8f),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// --- Screen Composable 3: PrayerScreen ---

@Composable
fun PrayerScreen(
    routinePrayers: List<RoutinePrayer>,
    prayerCategories: List<PrayerCategory>,
    prayerRequests: List<PrayerRequest>,
    onAddPrayerRequest: (String) -> Unit,
    onTogglePrayerRequest: (PrayerRequest) -> Unit,
    onDeletePrayerRequest: (PrayerRequest) -> Unit,
    onRoutineClick: (String, String) -> Unit,
    onCategoryClick: (String, String) -> Unit,
    onOpenJournal: () -> Unit,
    onBeginDevotional: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp)
            .testTag("prayer_screen"),
        verticalArrangement = Arrangement.spacedBy(24.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 32.dp)
    ) {
        // Daily Routine Bento grid triggers
        item {
            Column {
                Text(
                    text = "Daily Routine",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.weight(1f)) {
                        RoutineCard(routinePrayers[0]) {
                            onRoutineClick(routinePrayers[0].title, routinePrayers[0].text)
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        RoutineCard(routinePrayers[2]) {
                            onRoutineClick(routinePrayers[2].title, routinePrayers[2].text)
                        }
                    }
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        RoutineCard(routinePrayers[1]) {
                            onRoutineClick(routinePrayers[1].title, routinePrayers[1].text)
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        RoutineCard(routinePrayers[3]) {
                            onRoutineClick(routinePrayers[3].title, routinePrayers[3].text)
                        }
                    }
                }
            }
        }

        // Mid-card garden visual focal anchor
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp),
                shape = RoundedCornerShape(20.dp)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    AsyncImage(
                        model = "https://lh3.googleusercontent.com/aida-public/AB6AXuCqwLNeMg0AQzDfZo2yDLFTXVSId6_NB-_BZIiAVrIWSy7U2v_flblb1h5DEdg-_mIBQtKLe9OLdIQWJrMw9R24dx70GDFZRDUvS3KbruVg3W0GxhP-VXtUeWZWDCu0piKSApISlNtqcfaSXe90viJ5xAh1lBMiv6Yost08LI61AqOLh3vhE7gmXr-LNn6vSvmmNlJzYjoUW2yho5d4zqxyMWj6gW3GDLoB_QDH_ncEQhSIwuI1ag7MhW8P2xPPqHyvJL3ZUl_2dq6c",
                        contentDescription = "Peaceful prayer misty garden dawn lake",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Brush.verticalGradient(colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.6f))))
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(20.dp)
                    ) {
                        Text(
                            text = "TODAY'S SPECIAL REFRAIN",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = Color.White.copy(alpha = 0.8f)
                            )
                        )
                        Text(
                            text = "\"He restores my soul.\"",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontStyle = FontStyle.Italic,
                                color = Color.White
                            )
                        )
                    }
                }
            }
        }

        // Focus Intentions Checklist Component of the Week
        item {
            PrayerIntentionsChecklist(
                prayerRequests = prayerRequests,
                onAddPrayerRequest = onAddPrayerRequest,
                onTogglePrayerRequest = onTogglePrayerRequest,
                onDeletePrayerRequest = onDeletePrayerRequest
            )
        }

        // Peaceful Meditation & Prayer Countdown Timer
        item {
            MeditationTimerSection()
        }

        // Library categories list
        item {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Prayer Categories",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Curated",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    prayerCategories.forEach { category ->
                        CategoryPrayerRow(category) {
                            onCategoryClick(category.name, category.text)
                        }
                    }
                }
            }
        }

        // Large physical button prayer journal
        item {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Button(
                    onClick = onOpenJournal,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("prayer_journal_trigger"),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(imageVector = Icons.Default.EditNote, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("PRAYER JOURNAL")
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "\"Commit your way to the Lord; trust in Him.\"",
                    fontStyle = FontStyle.Italic,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Guided Journey Pathway button
        item {
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = onBeginDevotional,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("prayer_to_read_button"),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(
                    text = "Begin Daily Devotional",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                )
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.Default.ArrowForward,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

// --- Peaceful Meditation & Prayer Countdown Timer Composable ---

@Composable
fun PresetChip(
    text: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .background(
                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
            color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun MeditationTimerSection() {
    var totalSeconds by remember { mutableStateOf(300) } // Default 5 mins
    var secondsRemaining by remember { mutableStateOf(300) }
    var isRunning by remember { mutableStateOf(false) }
    var hasFinished by remember { mutableStateOf(false) }

    // Peaceful Countdown Coroutine
    LaunchedEffect(isRunning) {
        if (isRunning) {
            while (secondsRemaining > 0) {
                kotlinx.coroutines.delay(1000L)
                secondsRemaining--
            }
            if (secondsRemaining == 0) {
                isRunning = false
                hasFinished = true
            }
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("meditation_timer_card"),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.15f)
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.15f))
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Header Info
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.HourglassEmpty,
                    contentDescription = "Meditation Hourglass Icon",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "Peaceful Reflection Timer",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Set a duration to calm your mind in quiet prayer",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Presets Selection
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(
                    Pair("1m", 60),
                    Pair("3m", 180),
                    Pair("5m", 300),
                    Pair("10m", 600),
                    Pair("15m", 900)
                ).forEach { preset ->
                    PresetChip(
                        text = preset.first,
                        isSelected = totalSeconds == preset.second,
                        onClick = {
                            if (!isRunning) {
                                totalSeconds = preset.second
                                secondsRemaining = preset.second
                                hasFinished = false
                            }
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Beautiful Circular Progress Visualizer
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(160.dp)
            ) {
                val progress = if (totalSeconds > 0) secondsRemaining.toFloat() / totalSeconds.toFloat() else 1f

                // Inset Track Shadow/Glow Background
                CircularProgressIndicator(
                    progress = 1.0f,
                    modifier = Modifier.size(140.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                    strokeWidth = 6.dp
                )

                // Foreground active indicator
                CircularProgressIndicator(
                    progress = progress,
                    modifier = Modifier.size(140.dp),
                    color = if (hasFinished) Color(0xFFE9C349) else MaterialTheme.colorScheme.primary,
                    strokeWidth = 6.dp
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val minutes = secondsRemaining / 60
                    val seconds = secondsRemaining % 60
                    val timeStr = String.format("%02d:%02d", minutes, seconds)

                    Text(
                        text = timeStr,
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontStyle = FontStyle.Normal,
                            fontFamily = FontFamily.Monospace
                        ),
                        color = if (hasFinished) Color(0xFFE2B72E) else MaterialTheme.colorScheme.onSurface
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = when {
                            hasFinished -> "Amen"
                            isRunning -> "Be Still..."
                            else -> "Quiet Reflection"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = if (hasFinished) Color(0xFFE2B72E) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Controller Actions (Reset, Play/Pause, Add 1m)
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Reset Button
                IconButton(
                    onClick = {
                        isRunning = false
                        secondsRemaining = totalSeconds
                        hasFinished = false
                    },
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("timer_reset_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Reset timer",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.width(20.dp))

                // Play / Pause main floating action trigger
                IconButton(
                    onClick = {
                        if (hasFinished) {
                            hasFinished = false
                            secondsRemaining = totalSeconds
                        }
                        isRunning = !isRunning
                    },
                    modifier = Modifier
                        .size(56.dp)
                        .background(
                            color = if (isRunning) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.2f) else MaterialTheme.colorScheme.primary,
                            shape = CircleShape
                        )
                        .testTag("timer_play_pause_btn")
                ) {
                    Icon(
                        imageVector = if (isRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (isRunning) "Pause timer" else "Start timer",
                        tint = if (isRunning) MaterialTheme.colorScheme.error else Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Spacer(modifier = Modifier.width(20.dp))

                // Plus 1 Minute Quick Edit Button
                IconButton(
                    onClick = {
                        totalSeconds += 60
                        secondsRemaining += 60
                        hasFinished = false
                    },
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("timer_plus_one_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Add one minute",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Peaceful visual scripture text completion banner
            AnimatedVisibility(
                visible = hasFinished,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(top = 16.dp)
                ) {
                    Text(
                        text = "\"Be still, and know that I am God.\" — Psalm 46:10",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontStyle = FontStyle.Italic,
                            fontWeight = FontWeight.Medium
                        ),
                        color = Color(0xFFC0A43C),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Quiet reflection complete. Go in peace.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

// --- Peaceful Highlightable Text Block Composable ---

@Composable
fun HighlightableText(
    text: String,
    reference: String,
    favorites: List<FavoriteItem>,
    onToggleHighlight: (String, String) -> Unit,
    modifier: Modifier = Modifier,
    style: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.bodyLarge,
    fontStyle: FontStyle? = null,
    color: Color = MaterialTheme.colorScheme.onSurface,
    lineHeight: androidx.compose.ui.unit.TextUnit = 28.sp
) {
    // Find if this text is already highlighted
    val activeHighlight = remember(favorites, text) {
        favorites.find { it.type == "highlight" && it.content == text }
    }

    // Determine background color based on custom color-encoded reference
    val highlightBgColor = when {
        activeHighlight == null -> Color.Transparent
        activeHighlight.reference.contains("(Gold)") -> Color(0xFFFFF2AF).copy(alpha = 0.45f)
        activeHighlight.reference.contains("(Rose)") -> Color(0xFFFFC5C5).copy(alpha = 0.45f)
        activeHighlight.reference.contains("(Mint)") -> Color(0xFFC7F3D6).copy(alpha = 0.45f)
        activeHighlight.reference.contains("(Azure)") -> Color(0xFFC3E0FA).copy(alpha = 0.45f)
        else -> Color(0xFFFFF2AF).copy(alpha = 0.45f) // Default warm gold glow
    }

    var showColorMenu by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(color = highlightBgColor, shape = RoundedCornerShape(12.dp))
                .clickable { showColorMenu = !showColorMenu }
                .padding(vertical = 10.dp, horizontal = 12.dp)
        ) {
            Text(
                text = text,
                style = style,
                fontStyle = fontStyle,
                color = color,
                lineHeight = lineHeight
            )
        }

        AnimatedVisibility(
            visible = showColorMenu,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 8.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                    .padding(vertical = 6.dp, horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Highlight color:",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 4.dp)
                )

                // Gold Palette Button
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .background(Color(0xFFFEDC56), CircleShape)
                        .border(
                            width = if (activeHighlight?.reference?.contains("(Gold)") == true || (activeHighlight != null && !activeHighlight.reference.contains("("))) 2.dp else 0.dp,
                            color = MaterialTheme.colorScheme.primary,
                            shape = CircleShape
                        )
                        .clickable {
                            onToggleHighlight(text, "$reference (Gold)")
                            showColorMenu = false
                        }
                )

                // Rose Palette Button
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .background(Color(0xFFFF9B9B), CircleShape)
                        .border(
                            width = if (activeHighlight?.reference?.contains("(Rose)") == true) 2.dp else 0.dp,
                            color = MaterialTheme.colorScheme.primary,
                            shape = CircleShape
                        )
                        .clickable {
                            onToggleHighlight(text, "$reference (Rose)")
                            showColorMenu = false
                        }
                )

                // Mint Palette Button
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .background(Color(0xFF8DEFA7), CircleShape)
                        .border(
                            width = if (activeHighlight?.reference?.contains("(Mint)") == true) 2.dp else 0.dp,
                            color = MaterialTheme.colorScheme.primary,
                            shape = CircleShape
                        )
                        .clickable {
                            onToggleHighlight(text, "$reference (Mint)")
                            showColorMenu = false
                        }
                )

                // Azure Palette Button
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .background(Color(0xFF86CEFA), CircleShape)
                        .border(
                            width = if (activeHighlight?.reference?.contains("(Azure)") == true) 2.dp else 0.dp,
                            color = MaterialTheme.colorScheme.primary,
                            shape = CircleShape
                        )
                        .clickable {
                            onToggleHighlight(text, "$reference (Azure)")
                            showColorMenu = false
                        }
                )

                Spacer(modifier = Modifier.weight(1f))

                if (activeHighlight != null) {
                    IconButton(
                        onClick = {
                            onToggleHighlight(text, "") // Remove highlight
                            showColorMenu = false
                        },
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Clear Highlight",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

// --- Screen Composable 4: DevotionalScreen ---

@OptIn(ExperimentalComposeUiApi::class, ExperimentalMaterial3Api::class)
@Composable
fun DevotionalScreen(
    devotional: Devotional,
    favorites: List<FavoriteItem>,
    onToggleHighlight: (String, String) -> Unit,
    onToggleFavorite: (String, String, String) -> Unit,
    onSaveReflection: (String, String) -> Unit,
    onMarkAsRead: () -> Unit,
    onViewFavorites: () -> Unit
) {
    var activeSubTab by remember { mutableStateOf(0) } // 0: Daily Devotional, 1: Holy Scriptures (Offline)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("devotional_screen"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(8.dp))

        // Premium Segmented Tab Selector to toggle Daily Devotional or Offline Holy Bible
        TabRow(
            selectedTabIndex = activeSubTab,
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 8.dp)
        ) {
            Tab(
                selected = activeSubTab == 0,
                onClick = { activeSubTab = 0 },
                text = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(imageVector = Icons.Default.MenuBook, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Daily Devotional", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    }
                },
                modifier = Modifier.testTag("devotional_sub_tab")
            )
            Tab(
                selected = activeSubTab == 1,
                onClick = { activeSubTab = 1 },
                text = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(imageVector = Icons.Default.AutoStories, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Offline Holy Bible", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    }
                },
                modifier = Modifier.testTag("offline_bible_sub_tab")
            )
        }

        if (activeSubTab == 0) {
            var reflectionAnswer by remember { mutableStateOf("") }
            var isCompleted by remember { mutableStateOf(false) }

            val focusManager = LocalFocusManager.current
            val keyboardController = LocalSoftwareKeyboardController.current

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(16.dp))

                // Session read percentage progress tracker
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        text = devotional.date.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = if (isCompleted) "Completed" else "3 min read session",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { if (isCompleted) 1f else 0.35f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(CircleShape),
                    color = if (isCompleted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                    trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)
                )

                Spacer(modifier = Modifier.height(24.dp))

                // Tip instructing users that they can highlight the sacred texts
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Highlight mode: Tap any text passage below to color-code it.",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Focal reading reference block card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.25f))
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text(
                            text = devotional.reference,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        HighlightableText(
                            text = devotional.verseText,
                            reference = devotional.reference,
                            favorites = favorites,
                            onToggleHighlight = onToggleHighlight,
                            style = MaterialTheme.typography.bodyLarge,
                            fontStyle = FontStyle.Italic,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 28.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Landscape Lake Devotional Image
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    AsyncImage(
                        model = devotional.imageUrl,
                        contentDescription = "Lake at sunset",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Content commentary
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    devotional.paragraphs.forEachIndexed { index, text ->
                        HighlightableText(
                            text = text,
                            reference = "${devotional.reference} (Para ${index + 1})",
                            favorites = favorites,
                            onToggleHighlight = onToggleHighlight,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            lineHeight = 28.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(32.dp))

                // Reflect Question Box
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text(
                            text = "REFLECTION QUESTION",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = devotional.reflectionQuestion,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(16.dp))

                        OutlinedTextField(
                            value = reflectionAnswer,
                            onValueChange = { reflectionAnswer = it },
                            placeholder = { Text("Write your heart's takeaway answers here...") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(120.dp),
                            shape = RoundedCornerShape(12.dp),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = {
                                focusManager.clearFocus()
                                keyboardController?.hide()
                            })
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Button(
                            onClick = {
                                if (reflectionAnswer.trim().isNotEmpty()) {
                                    onSaveReflection(devotional.reflectionQuestion, reflectionAnswer)
                                    reflectionAnswer = ""
                                    focusManager.clearFocus()
                                    keyboardController?.hide()
                                }
                            },
                            modifier = Modifier.align(Alignment.End),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Save Takeaway")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(32.dp))

                // Completing Reading Action buttons
                Button(
                    onClick = {
                        isCompleted = true
                        onMarkAsRead()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("mark_as_read_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isCompleted) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
                    ),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text(
                        text = if (isCompleted) "Completed ✓" else "MARK AS READ",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 2.sp
                        )
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Guided Journey Pathway button
                Button(
                    onClick = onViewFavorites,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("devotional_to_favs_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text(
                        text = "View Saved Favorites & Journal",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.Default.ArrowForward,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Spacer(modifier = Modifier.height(48.dp))
            }
        } else {
            OfflineBibleReader(
                favorites = favorites,
                onToggleFavorite = onToggleFavorite,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

// --- Composable 4b: OfflineBibleReader Sub-Component ---

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OfflineBibleReader(
    favorites: List<FavoriteItem>,
    onToggleFavorite: (String, String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedTestament by remember { mutableStateOf("All") } // "All", "Old Testament", "New Testament"
    var selectedBookIndex by remember { mutableStateOf(0) }
    var selectedChapterNum by remember { mutableStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }

    val morningImages = remember {
        listOf(
            "https://images.unsplash.com/photo-1470071459604-3b5ec3a7fe05?w=1080&q=80",
            "https://images.unsplash.com/photo-1475924156734-496f6cac6ec1?w=1080&q=80",
            "https://images.unsplash.com/photo-1518495973542-4542c06a5843?w=1080&q=80",
            "https://images.unsplash.com/photo-1454496522488-7a8e488e8606?w=1080&q=80"
        )
    }
    val mountainImages = remember {
        listOf(
            "https://images.unsplash.com/photo-1506744038136-46273834b3fb?w=1080&q=80",
            "https://images.unsplash.com/photo-1469474968028-56623f02e42e?w=1080&q=80",
            "https://images.unsplash.com/photo-1501854140801-50d01698950b?w=1080&q=80",
            "https://images.unsplash.com/photo-1464822759023-fed622ff2c3b?w=1080&q=80"
        )
    }
    val oceanImages = remember {
        listOf(
            "https://images.unsplash.com/photo-1433832597046-4f10e10ac764?w=1080&q=80",
            "https://images.unsplash.com/photo-1507525428034-b723cf961d3e?w=1080&q=80",
            "https://images.unsplash.com/photo-1519046904884-53103b34b206?w=1080&q=80",
            "https://images.unsplash.com/photo-1505118380757-91f5f5632de0?w=1080&q=80"
        )
    }
    val calmImages = remember {
        listOf(
            "https://images.unsplash.com/photo-1513836279014-a89f7a76ae86?w=1080&q=80",
            "https://images.unsplash.com/photo-1447752875215-b2761acb3c5d?w=1080&q=80",
            "https://images.unsplash.com/photo-1465146344425-f00d5f5c8f07?w=1080&q=80",
            "https://images.unsplash.com/photo-1502082553048-f009c37129b9?w=1080&q=80"
        )
    }

    var sharingVerseText by remember { mutableStateOf<String?>(null) }
    var sharingVerseRef by remember { mutableStateOf<String?>(null) }
    var showSharePostcardDialog by remember { mutableStateOf(false) }
    var shareCategory by remember { mutableStateOf("Morning") }
    var shareImageByCat by remember {
        mutableStateOf(
            mapOf(
                "Morning" to morningImages[0],
                "Mountains" to mountainImages[0],
                "Ocean" to oceanImages[0],
                "Calm" to calmImages[0]
            )
        )
    }
    var isPreparingPostcard by remember { mutableStateOf(false) }

    val filteredBooks = remember(selectedTestament) {
        OfflineBible.books.filter {
            selectedTestament == "All" || it.category.equals(selectedTestament, ignoreCase = true)
        }
    }

    val currentBook = remember(filteredBooks, selectedBookIndex) {
        if (selectedBookIndex in filteredBooks.indices) filteredBooks[selectedBookIndex] else filteredBooks.firstOrNull() ?: OfflineBible.books.first()
    }

    val currentChapter = remember(currentBook, selectedChapterNum) {
        currentBook.chapters.find { it.chapterNumber == selectedChapterNum }
            ?: currentBook.chapters.firstOrNull()
            ?: BibleChapter(0, emptyList())
    }

    LaunchedEffect(selectedTestament) {
        selectedBookIndex = 0
        val defaultBook = filteredBooks.firstOrNull() ?: OfflineBible.books.first()
        selectedChapterNum = defaultBook.chapters.firstOrNull()?.chapterNumber ?: 0
    }

    LaunchedEffect(currentBook) {
        selectedChapterNum = currentBook.chapters.firstOrNull()?.chapterNumber ?: 0
    }

    Column(
        modifier = modifier
            .padding(horizontal = 24.dp)
            .testTag("offline_bible_reader")
    ) {
        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            prefix = {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "Search",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.size(18.dp)
                )
            },
            placeholder = {
                Text(
                    "Search keywords (e.g. Shepherd, Grace, Beginning)...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("bible_search_input"),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
            ),
            singleLine = true
        )

        Spacer(modifier = Modifier.height(14.dp))

        if (searchQuery.trim().isNotEmpty()) {
            val queryText = searchQuery.trim().lowercase()
            val matches = remember(searchQuery) {
                val results = mutableListOf<Triple<String, String, String>>()
                OfflineBible.books.forEach { bk ->
                    bk.chapters.forEach { ch ->
                        ch.verses.forEach { vr ->
                            if (vr.text.lowercase().contains(queryText)) {
                                results.add(Triple(bk.name, "${bk.name} ${ch.chapterNumber}:${vr.verseNumber}", vr.text))
                            }
                        }
                    }
                }
                results
            }

            Text(
                text = "${matches.size} verses found matching \"$searchQuery\"",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(bottom = 8.dp)
            )

            if (matches.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.AutoStories,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f),
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            "No matching verses found.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(matches) { (book, ref, text) ->
                        val isFav = favorites.any { it.type == "verse" && it.reference == ref }
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.1f)),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = ref,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(
                                        onClick = {
                                            onToggleFavorite("verse", ref, text)
                                        },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isFav) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                            contentDescription = "Favorite",
                                            tint = if (isFav) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    IconButton(
                                        onClick = {
                                            val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                            val clip = android.content.ClipData.newPlainText("Bible Verse", "“$text” — $ref")
                                            clipboard.setPrimaryClip(clip)
                                            Toast.makeText(context, "Copied to clipboard! 📋", Toast.LENGTH_SHORT).show()
                                        },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ContentCopy,
                                            contentDescription = "Copy",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    IconButton(
                                        onClick = {
                                            sharingVerseText = text
                                            sharingVerseRef = ref
                                            showSharePostcardDialog = true
                                        },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Share,
                                            contentDescription = "Share Postcard",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("All", "Old Testament", "New Testament").forEach { label ->
                    val isSelected = selectedTestament == label
                    Box(
                        modifier = Modifier
                            .background(
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable {
                                selectedTestament = label
                            }
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                            .testTag("testament_$label"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                            color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Text(
                text = "Books:",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                modifier = Modifier.padding(bottom = 6.dp)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                filteredBooks.forEachIndexed { idx, book ->
                    val isSelected = selectedBookIndex == idx
                    Box(
                        modifier = Modifier
                            .background(
                                color = if (isSelected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.15f),
                                shape = RoundedCornerShape(12.dp)
                            )
                            .border(
                                width = 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.3f) else Color.Transparent,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable {
                                selectedBookIndex = idx
                            }
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                            .testTag("bible_book_${book.name}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = book.name,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.12f)),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = currentBook.description,
                        style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Chapters: ",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            currentBook.chapters.forEach { chpt ->
                                val isSelected = selectedChapterNum == chpt.chapterNumber
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .background(
                                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        .clickable {
                                            selectedChapterNum = chpt.chapterNumber
                                        }
                                        .testTag("chapter_btn_${currentBook.name}_${chpt.chapterNumber}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = chpt.chapterNumber.toString(),
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "${currentBook.name} Chapter ${currentChapter.chapterNumber}",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(bottom = 10.dp)
            )

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(currentChapter.verses) { verse ->
                    val verseRefStr = "${currentBook.name} ${currentChapter.chapterNumber}:${verse.verseNumber}"
                    val isFav = favorites.any { it.type == "verse" && it.reference == verseRefStr }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(10.dp))
                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.05f), RoundedCornerShape(10.dp))
                            .padding(14.dp)
                    ) {
                        Row(verticalAlignment = Alignment.Top) {
                            Text(
                                text = verse.verseNumber.toString(),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(end = 10.dp, top = 2.dp)
                            )
                            Text(
                                text = verse.text,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                lineHeight = 24.sp,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = {
                                    onToggleFavorite("verse", verseRefStr, verse.text)
                                },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = if (isFav) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                    contentDescription = "Favorite",
                                    tint = if (isFav) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            IconButton(
                                onClick = {
                                    val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                    val clip = android.content.ClipData.newPlainText("Bible Verse", "“${verse.text}” — $verseRefStr")
                                    clipboard.setPrimaryClip(clip)
                                    Toast.makeText(context, "Copied to clipboard! 📋", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ContentCopy,
                                    contentDescription = "Copy",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            IconButton(
                                onClick = {
                                    sharingVerseText = verse.text
                                    sharingVerseRef = verseRefStr
                                    showSharePostcardDialog = true
                                },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Share,
                                    contentDescription = "Share Postcard",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSharePostcardDialog && sharingVerseText != null && sharingVerseRef != null) {
        val currentImg = shareImageByCat[shareCategory] ?: morningImages[0]

        AlertDialog(
            onDismissRequest = { showSharePostcardDialog = false },
            title = {
                Text(
                    "Creative Share Card",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
            },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Customize beautiful postcard with nature scenery and share to other social apps.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            AsyncImage(
                                model = currentImg,
                                contentDescription = "Preview",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(
                                                Color.Black.copy(alpha = 0.5f),
                                                Color.Black.copy(alpha = 0.8f)
                                            )
                                        )
                                    )
                            )
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = sharingVerseText ?: "",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontStyle = FontStyle.Italic,
                                        fontSize = 11.sp,
                                        lineHeight = 16.sp
                                    ),
                                    color = Color.White,
                                    textAlign = TextAlign.Center,
                                    maxLines = 4,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = sharingVerseRef ?: "",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFE9C349)
                                    ),
                                    textAlign = TextAlign.Center
                                )
                            }

                            IconButton(
                                onClick = {
                                    val activeImages = when (shareCategory) {
                                        "Morning" -> morningImages
                                        "Mountains" -> mountainImages
                                        "Ocean" -> oceanImages
                                        else -> calmImages
                                    }
                                    val nextImg = activeImages.filter { it != currentImg }.random()
                                    shareImageByCat = shareImageByCat.toMutableMap().apply {
                                        put(shareCategory, nextImg)
                                    }
                                },
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(8.dp)
                                    .background(Color.Black.copy(alpha = 0.5f), CircleShape)
                                    .size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "Randomize image",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = "Scenery Theme Category:",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "Morning" to "🌅 Morning",
                            "Mountains" to "⛰️ Hills",
                            "Ocean" to "🌊 Ocean",
                            "Calm" to "🌳 Calm"
                        ).forEach { (catKey, label) ->
                            val isSelected = shareCategory == catKey
                            Box(
                                modifier = Modifier
                                    .background(
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    .clickable {
                                        shareCategory = catKey
                                        if (!shareImageByCat.containsKey(catKey)) {
                                            shareImageByCat = shareImageByCat.toMutableMap().apply {
                                                val list = when (catKey) {
                                                    "Morning" -> morningImages
                                                    "Mountains" -> mountainImages
                                                    "Ocean" -> oceanImages
                                                    else -> calmImages
                                                }
                                                put(catKey, list.first())
                                            }
                                        }
                                    }
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp
                                    ),
                                    color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        isPreparingPostcard = true
                        showSharePostcardDialog = false
                        scope.launch {
                            val activeImg = shareImageByCat[shareCategory] ?: morningImages[0]
                            val imageUri = ImageShareHelper.getShareableImageUri(
                                context,
                                sharingVerseText ?: "",
                                sharingVerseRef ?: "",
                                activeImg
                            )
                            isPreparingPostcard = false
                            if (imageUri != null) {
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "image/png"
                                    putExtra(Intent.EXTRA_STREAM, imageUri)
                                    putExtra(Intent.EXTRA_SUBJECT, "Holy Bible Scripture Share")
                                    putExtra(Intent.EXTRA_TEXT, "“${sharingVerseText}” — ${sharingVerseRef}")
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "Share Holy Scripture"))
                            } else {
                                Toast.makeText(context, "Fallback to text share.", Toast.LENGTH_SHORT).show()
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, "“${sharingVerseText}” — ${sharingVerseRef}")
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "Share Scripture"))
                            }
                        }
                    },
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(imageVector = Icons.Default.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Share Image Postcard")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = {
                        showSharePostcardDialog = false
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, "“${sharingVerseText}” — ${sharingVerseRef}")
                        }
                        context.startActivity(Intent.createChooser(shareIntent, "Share Scripture Text"))
                    },
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Share Text Only")
                }
            }
        )
    }

    if (isPreparingPostcard) {
        Dialog(onDismissRequest = {}) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Painting scenic card...",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

// --- Screen Composable 5: FavoritesScreen ---

@Composable
fun FavoritesScreen(
    favorites: List<FavoriteItem>,
    journalEntries: List<JournalEntry>,
    reflections: List<ReflectionEntry>,
    onDeleteFav: (FavoriteItem) -> Unit,
    onDeleteJournal: (JournalEntry) -> Unit,
    onViewJournal: () -> Unit,
    onAboutClick: () -> Unit
) {
    var selectedTabState by remember { mutableStateOf(0) } // 0: Verses, 1: Prayers, 2: Highlights, 3: Deep reflections
    var searchText by remember { mutableStateOf("") }

    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("sanctuary_reminders_prefs", android.content.Context.MODE_PRIVATE) }
    var remindersEnabled by remember { mutableStateOf(prefs.getBoolean("reminders_enabled", false)) }
    var reminderHour by remember { mutableStateOf(prefs.getInt("reminder_hour", 8)) }
    var reminderMinute by remember { mutableStateOf(prefs.getInt("reminder_minute", 0)) }

    val hasPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    } else {
        true
    }

    var permissionGranted by remember { mutableStateOf(hasPermission) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        permissionGranted = isGranted
        if (isGranted) {
            remindersEnabled = true
            SpiritualReminderReceiver.scheduleDailyReminder(context, reminderHour, reminderMinute)
            Toast.makeText(context, "Daily reminders scheduled! 🌅", Toast.LENGTH_SHORT).show()
        } else {
            remindersEnabled = false
            Toast.makeText(context, "Permission is required to receive daily reminders.", Toast.LENGTH_LONG).show()
        }
    }

    val filteredFavs = remember(favorites, searchText, selectedTabState) {
        val baseList = favorites.filter {
            when (selectedTabState) {
                0 -> it.type == "verse"
                1 -> it.type == "prayer"
                2 -> it.type == "highlight"
                else -> false
            }
        }
        if (searchText.trim().isEmpty()) {
            baseList
        } else {
            baseList.filter {
                it.reference.contains(searchText, ignoreCase = true) ||
                        it.content.contains(searchText, ignoreCase = true)
            }
        }
    }

    val filteredReflections = remember(reflections, searchText) {
        if (searchText.trim().isEmpty()) {
            reflections
        } else {
            reflections.filter {
                it.question.contains(searchText, ignoreCase = true) ||
                        it.answer.contains(searchText, ignoreCase = true)
            }
        }
    }

    val filteredJournals = remember(journalEntries) {
        journalEntries
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp)
            .testTag("favorites_screen"),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 32.dp)
    ) {
        // Aesthetic search
        item {
            OutlinedTextField(
                value = searchText,
                onValueChange = { searchText = it },
                placeholder = { Text("Search your saved blessings...") },
                leadingIcon = { Icon(imageVector = Icons.Default.Search, contentDescription = null) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("favorites_search"),
                shape = RoundedCornerShape(16.dp)
            )
        }

        // Daily Notification Reminder Settings Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("daily_reminders_card"),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.15f))
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.NotificationsActive,
                                contentDescription = "Daily reminders icon",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Daily Sanctuary Reminders",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Receive daily scripture reminders to nourish your spirit",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        
                        Switch(
                            checked = remindersEnabled,
                            onCheckedChange = { isChecked ->
                                if (isChecked) {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && 
                                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        remindersEnabled = true
                                        SpiritualReminderReceiver.scheduleDailyReminder(context, reminderHour, reminderMinute)
                                        Toast.makeText(context, "Sanctuary Reminders configured successfully! 🌅", Toast.LENGTH_SHORT).show()
                                    }
                                } else {
                                    remindersEnabled = false
                                    SpiritualReminderReceiver.cancelReminder(context)
                                    Toast.makeText(context, "Daily Reminders paused.", Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier.testTag("reminder_switch")
                        )
                    }
                    
                    if (remindersEnabled) {
                        Spacer(modifier = Modifier.height(14.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f), thickness = 1.dp)
                        Spacer(modifier = Modifier.height(14.dp))
                        
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Reminder Time:",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                IconButton(
                                    onClick = {
                                        val nextHour = if (reminderHour == 0) 23 else reminderHour - 1
                                        reminderHour = nextHour
                                        SpiritualReminderReceiver.scheduleDailyReminder(context, nextHour, reminderMinute)
                                    },
                                    colors = IconButtonDefaults.iconButtonColors(
                                        containerColor = MaterialTheme.colorScheme.surface,
                                        contentColor = MaterialTheme.colorScheme.primary
                                    ),
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(imageVector = Icons.Default.Remove, contentDescription = "Decrease Hour", modifier = Modifier.size(16.dp))
                                }
                                
                                val formattedTime = String.format("%02d:%02d", reminderHour, reminderMinute)
                                Text(
                                    text = formattedTime,
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace
                                    ),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 4.dp)
                                )
                                
                                IconButton(
                                    onClick = {
                                        val nextHour = (reminderHour + 1) % 24
                                        reminderHour = nextHour
                                        SpiritualReminderReceiver.scheduleDailyReminder(context, nextHour, reminderMinute)
                                    },
                                    colors = IconButtonDefaults.iconButtonColors(
                                        containerColor = MaterialTheme.colorScheme.surface,
                                        contentColor = MaterialTheme.colorScheme.primary
                                    ),
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(imageVector = Icons.Default.Add, contentDescription = "Increase Hour", modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                        
                        Spacer(modifier = Modifier.height(12.dp))
                        
                        Button(
                            onClick = {
                                SpiritualReminderReceiver.triggerTestNotification(context)
                                Toast.makeText(context, "Grace Reminder dispatched instantly! 🌟", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(40.dp)
                                .testTag("test_reminder_notification_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                contentColor = MaterialTheme.colorScheme.primary
                            )
                        ) {
                            Icon(imageVector = Icons.Default.Notifications, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Send Test Grace Reminder", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                        }
                    }
                }
            }
        }

        // About Developer Section right at the top of Favorites Screen
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("on_screen_about_card"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.15f)),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.15f))
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Castle Grace App Info",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Version 1.0.1 • Developer: Prasanna Kumar Nariboina",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = onAboutClick,
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.height(32.dp).testTag("on_screen_about_button")
                    ) {
                        Text("Info & Feedback", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        // Search Category Tabs Selection Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val labels = listOf("Verses", "Prayers", "Highlights", "Journaling")
                labels.forEachIndexed { index, label ->
                    val isSelected = selectedTabState == index
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clickable { selectedTabState = index }
                            .padding(vertical = 8.dp)
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
                        )
                        if (isSelected) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Box(
                                modifier = Modifier
                                    .width(32.dp)
                                    .height(3.dp)
                                    .background(color = MaterialTheme.colorScheme.primary, shape = CircleShape)
                            )
                        }
                    }
                }
            }
        }

        // List elements conditional displaying
        if (selectedTabState == 0 || selectedTabState == 1 || selectedTabState == 2) {
            if (filteredFavs.isEmpty()) {
                item {
                    FavoritesEmptyState()
                }
            } else {
                items(filteredFavs) { item ->
                    val isHighlight = item.type == "highlight"
                    val highlightColor = when {
                        !isHighlight -> Color.Transparent
                        item.reference.contains("(Gold)") -> Color(0xFFFFF2AF).copy(alpha = 0.45f)
                        item.reference.contains("(Rose)") -> Color(0xFFFFC5C5).copy(alpha = 0.45f)
                        item.reference.contains("(Mint)") -> Color(0xFFC7F3D6).copy(alpha = 0.45f)
                        item.reference.contains("(Azure)") -> Color(0xFFC3E0FA).copy(alpha = 0.45f)
                        else -> Color(0xFFFFF2AF).copy(alpha = 0.45f)
                    }
                    val cleanRef = item.reference
                        .replace(" (Gold)", "")
                        .replace(" (Rose)", "")
                        .replace(" (Mint)", "")
                        .replace(" (Azure)", "")

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("fav_item_${item.id}"),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isHighlight) highlightColor else MaterialTheme.colorScheme.surface
                        ),
                        border = if (isHighlight) BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)) else null,
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (isHighlight) {
                                        Icon(
                                            imageVector = Icons.Default.Edit,
                                            contentDescription = "Highlight",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                    }
                                    Box(
                                        modifier = Modifier
                                            .background(
                                                color = if (isHighlight) MaterialTheme.colorScheme.surface.copy(alpha = 0.8f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                                                shape = RoundedCornerShape(8.dp)
                                            )
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = cleanRef,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                IconButton(onClick = { onDeleteFav(item) }) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Remove favorite",
                                        tint = MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = if (isHighlight) item.content else "\"${item.content}\"",
                                style = MaterialTheme.typography.bodyLarge,
                                fontStyle = FontStyle.Italic,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        } else {
            // Render reflections + personal journals mixed
            if (filteredReflections.isEmpty() && filteredJournals.isEmpty()) {
                item {
                    FavoritesEmptyState()
                }
            } else {
                // Reflections
                if (filteredReflections.isNotEmpty()) {
                    item {
                        Text(
                            text = "Daily Takeaways",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    items(filteredReflections) { reflection ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(0.15f))
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = reflection.question,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = reflection.answer,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontStyle = FontStyle.Italic
                                )
                            }
                        }
                    }
                }

                // Personal Journals
                if (filteredJournals.isNotEmpty()) {
                    item {
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "My Personal Prayers",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    items(filteredJournals) { entry ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = entry.title,
                                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 18.sp),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Bold
                                    )
                                    IconButton(onClick = { onDeleteJournal(entry) }) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "Delete entry",
                                            tint = MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = entry.body,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Asymmetrical Reflection Highlight
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f))
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "Reflect Today",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Your saved scriptures and takeaways represent milestones of your spiritual path.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.clickable { onViewJournal() },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Add Practice Entry",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Default.ArrowForward,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FavoritesEmptyState() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.MenuBook,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
            modifier = Modifier.size(80.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Your Sanctuary Awaits",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Save your favorite scriptures and prayers from other tabs to see them here.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 24.dp)
        )
    }
}

// --- Auxiliary Dialog Class 1: JournalWriterDialog ---

@Composable
fun JournalWriterDialog(
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier
                    .padding(24.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "New Journal Entry",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(16.dp))

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Topic / Title") },
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(16.dp))

                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text("Your prayer reflection thoughts...") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                )

                Spacer(modifier = Modifier.height(24.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (title.isNotEmpty() && content.isNotEmpty()) {
                                onSave(title, content)
                            }
                        },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Save Entry")
                    }
                }
            }
        }
    }
}

// --- Auxiliary Dialog Class 2: SpiritualChatDialog (Gemini-Powered Chat) ---

// Chat message model to store messages in SharedPreferences persistence
data class GraceChatMessage(
    val id: String,
    val text: String,
    val isUser: Boolean,
    val timestamp: Long,
    val isBookmarked: Boolean = false
)

// Helper methods to load and save Grace chat history offline using built-in Android JSON SDK
fun loadGraceChatHistory(context: android.content.Context): List<GraceChatMessage> {
    val prefs = context.getSharedPreferences("grace_chat_prefs", android.content.Context.MODE_PRIVATE)
    val jsonStr = prefs.getString("history_v3", null)
    if (jsonStr.isNullOrEmpty()) {
        return listOf(
            GraceChatMessage(
                id = "welcome",
                text = "**Devotional: Deep Peace**\nWelcome to Grace Assistant, your sanctuary for spiritual reflection and comfort. What scriptures, questions, or prayers are on your heart today?\n\n**Verse:**\n\"Peace I leave with you, my peace I give unto you: not as the world giveth, give I unto you. Let not your heart be troubled, neither let it be afraid.\" — John 14:27",
                isUser = false,
                timestamp = System.currentTimeMillis()
            )
        )
    }
    return try {
        val array = org.json.JSONArray(jsonStr)
        val list = mutableListOf<GraceChatMessage>()
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            list.add(
                GraceChatMessage(
                    id = obj.getString("id"),
                    text = obj.getString("text"),
                    isUser = obj.getBoolean("isUser"),
                    timestamp = obj.getLong("timestamp"),
                    isBookmarked = obj.optBoolean("isBookmarked", false)
                )
            )
        }
        list
    } catch (e: Exception) {
        listOf(
            GraceChatMessage(
                id = "welcome",
                text = "**Devotional: Deep Peace**\nWelcome to Grace Assistant, your sanctuary for spiritual reflection and comfort. What scriptures, questions, or prayers are on your heart today?\n\n**Verse:**\n\"Peace I leave with you, my peace I give unto you: not as the world giveth, give I unto you. Let not your heart be troubled, neither let it be afraid.\" — John 14:27",
                isUser = false,
                timestamp = System.currentTimeMillis()
            )
        )
    }
}

fun saveGraceChatHistory(context: android.content.Context, history: List<GraceChatMessage>) {
    val prefs = context.getSharedPreferences("grace_chat_prefs", android.content.Context.MODE_PRIVATE)
    try {
        val array = org.json.JSONArray()
        for (msg in history) {
            val obj = org.json.JSONObject()
            obj.put("id", msg.id)
            obj.put("text", msg.text)
            obj.put("isUser", msg.isUser)
            obj.put("timestamp", msg.timestamp)
            obj.put("isBookmarked", msg.isBookmarked)
            array.put(obj)
        }
        prefs.edit().putString("history_v3", array.toString()).apply()
    } catch (e: Exception) {
        e.printStackTrace()
    }
}

// Chat Content blocks to power rich Material 3 rendering in the conversation columns
sealed class ChatMessageBlock {
    data class NormalText(val text: String) : ChatMessageBlock()
    data class BibleVerse(val verse: String, val reference: String) : ChatMessageBlock()
    data class PrayerText(val title: String, val body: String) : ChatMessageBlock()
    data class DevotionalText(val title: String, val body: String) : ChatMessageBlock()
}

// Highly robust markdown-style text parser to separate spiritual block templates
fun parseChatMessage(text: String): List<ChatMessageBlock> {
    val blocks = mutableListOf<ChatMessageBlock>()
    val paragraphs = text.split("\n\n")
    
    for (p in paragraphs) {
        val trimmed = p.trim()
        if (trimmed.isEmpty()) continue
        
        when {
            // Devotional formatting blocks
            trimmed.startsWith("**Devotional:**", ignoreCase = true) ||
            trimmed.startsWith("**Devotional**", ignoreCase = true) ||
            trimmed.startsWith("**Reflection:**", ignoreCase = true) -> {
                val lines = trimmed.split("\n")
                val header = lines.firstOrNull()?.replace("**", "")?.replace(":", "")?.trim() ?: "Daily Devotional"
                val body = lines.drop(1).joinToString("\n").replace("**", "").trim()
                blocks.add(ChatMessageBlock.DevotionalText(header, body))
            }
            
            // Sermon/Bible Verses block
            trimmed.startsWith("**Verse:**", ignoreCase = true) ||
            trimmed.startsWith("**Verse**", ignoreCase = true) ||
            trimmed.startsWith("**Scripture:**", ignoreCase = true) ||
            trimmed.startsWith("**Scripture**", ignoreCase = true) ||
            trimmed.startsWith("**Bible Verse:**", ignoreCase = true) -> {
                val lines = trimmed.split("\n")
                val content = lines.drop(1).joinToString("\n").replace("**", "").trim()
                if (content.contains("—") || content.contains("-")) {
                    val parts = content.split(Regex("[—\\-](?!.*[—\\- ]([0-9]|Psalm|Genesis|John|Proverbs))"))
                    val verseText = parts.getOrNull(0)?.trim()?.removeSurrounding("\"")?.removeSurrounding("“")?.removeSurrounding("”") ?: content
                    val refText = parts.getOrNull(1)?.trim() ?: ""
                    blocks.add(ChatMessageBlock.BibleVerse(verseText, refText))
                } else {
                    blocks.add(ChatMessageBlock.BibleVerse(content, "Sacred Scriptures"))
                }
            }
            
            // Prayers custom layout formatting
            trimmed.startsWith("**Prayer:**", ignoreCase = true) ||
            trimmed.startsWith("**Prayer**", ignoreCase = true) ||
            trimmed.startsWith("**A Prayer", ignoreCase = true) -> {
                val lines = trimmed.split("\n")
                val title = lines.firstOrNull()?.replace("**", "")?.replace(":", "")?.trim() ?: "Spiritual Prayer"
                val body = lines.drop(1).joinToString("\n").replace("**", "").trim()
                blocks.add(ChatMessageBlock.PrayerText(title, body))
            }
            
            // Fallback inline verification for quoted bible snippets with dashes
            trimmed.startsWith(">") -> {
                val cleaned = trimmed.removePrefix(">").trim()
                if (cleaned.contains("—") || cleaned.contains("-")) {
                    val parts = cleaned.split("—")
                    val vVal = parts.getOrNull(0)?.trim()?.removeSurrounding("\"")?.removeSurrounding("“")?.removeSurrounding("”") ?: cleaned
                    val rVal = parts.getOrNull(1)?.trim() ?: ""
                    blocks.add(ChatMessageBlock.BibleVerse(vVal, rVal))
                } else {
                    blocks.add(ChatMessageBlock.NormalText(cleaned))
                }
            }
            
            trimmed.startsWith("\"") || trimmed.startsWith("“") -> {
                val pattern = Regex("[\"“](.+)[\"”引用]*\\s*[—\\-]+\\s*(.+)")
                val match = pattern.find(trimmed)
                if (match != null) {
                    val verse = match.groupValues[1].trim()
                    val ref = match.groupValues[2].trim()
                    blocks.add(ChatMessageBlock.BibleVerse(verse, ref))
                } else {
                    // Standard markdown highlights formatting
                    val cleaned = trimmed.replace("**", "")
                    blocks.add(ChatMessageBlock.NormalText(cleaned))
                }
            }
            
            else -> {
                val cleaned = trimmed.replace("**", "")
                blocks.add(ChatMessageBlock.NormalText(cleaned))
            }
        }
    }
    
    if (blocks.isEmpty() && text.isNotEmpty()) {
        blocks.add(ChatMessageBlock.NormalText(text))
    }
    return blocks
}

@Composable
fun TypingIndicator(modifier: Modifier = Modifier) {
    val infiniteTransition = rememberInfiniteTransition(label = "typing")
    val dotScales = (0..2).map { index ->
        infiniteTransition.animateFloat(
            initialValue = 0.2f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 600, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
                initialStartOffset = StartOffset(offsetMillis = index * 200)
            ),
            label = "typing_dot_$index"
        )
    }

    Row(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Grace is writing guidance",
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium, fontStyle = FontStyle.Italic),
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            dotScales.forEach { scaleState ->
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .graphicsLayer {
                            scaleX = scaleState.value
                            scaleY = scaleState.value
                        }
                        .background(MaterialTheme.colorScheme.primary, CircleShape)
                )
            }
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun SpiritualChatDialog(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val clipboardManager = LocalClipboardManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    var inputMessage by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var chatHistoryState by remember { mutableStateOf(loadGraceChatHistory(context)) }

    // Lazy load state to support performance-optimized infinite conversation threads
    val lazyListState = rememberLazyListState()

    // Setup native SpeechToText Dictation activity launcher
    val speechIntent = remember {
        android.content.Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, java.util.Locale.getDefault())
            putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT, "Speak your prayer request or spiritual question...")
        }
    }
    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK && result.data != null) {
            val results = result.data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)
            if (!results.isNullOrEmpty()) {
                inputMessage += (if (inputMessage.isNotEmpty() && !inputMessage.endsWith(" ")) " " else "") + results[0]
            }
        }
    }

    // Scroll to newest messages upon size changes
    LaunchedEffect(chatHistoryState.size, isLoading) {
        if (chatHistoryState.isNotEmpty()) {
            lazyListState.animateScrollToItem(chatHistoryState.size - 1)
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.9f)
                .padding(horizontal = 2.dp, vertical = 10.dp)
                .testTag("grace_chat_dialog_card"),
            shape = RoundedCornerShape(26.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 18.dp, vertical = 16.dp)
            ) {
                // premium Grace Assistant App Bar Header details (soft blue/gold cross accents)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .background(
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f), 
                                    shape = CircleShape
                                )
                                .border(1.5.dp, Color(0xFFD4AF37).copy(alpha = 0.6f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Chat,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Grace Assistant",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontSize = 18.sp, 
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.25.sp
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Uplifting Spiritual Guidance for Daily Life",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.82f)
                            )
                        }
                    }

                    Row {
                        // Quick Reset conversation history trigger
                        IconButton(
                            onClick = {
                                val welcomeMessage = listOf(
                                    GraceChatMessage(
                                        id = "welcome",
                                        text = "**Devotional: Deep Peace**\nWelcome to Grace Assistant, your sanctuary for spiritual reflection and comfort. What scriptures, questions, or prayers are on your heart today?\n\n**Verse:**\n\"Peace I leave with you, my peace I give unto you: not as the world giveth, give I unto you. Let not your heart be troubled, neither let it be afraid.\" — John 14:27",
                                        isUser = false,
                                        timestamp = System.currentTimeMillis()
                                    )
                                )
                                chatHistoryState = welcomeMessage
                                saveGraceChatHistory(context, welcomeMessage)
                                Toast.makeText(context, "Conversation timeline restarted. 🕊️", Toast.LENGTH_SHORT).show()
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh, 
                                contentDescription = "Restart Chat history",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        IconButton(onClick = onDismiss) {
                            Icon(
                                imageVector = Icons.Default.Close, 
                                contentDescription = "Minimize chat Dialogue space",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.15f))
                Spacer(modifier = Modifier.height(10.dp))

                // Scroll item dialogues using high-performance Compose list adapter
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    LazyColumn(
                        state = lazyListState,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 2.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(chatHistoryState) { message ->
                            ChatBubble(
                                message = message,
                                onCopyClick = {
                                    clipboardManager.setText(AnnotatedString(message.text))
                                    Toast.makeText(context, "Guidance text copied to clipboard! 📋", Toast.LENGTH_SHORT).show()
                                },
                                onShareClick = {
                                    val shareIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(android.content.Intent.EXTRA_SUBJECT, "Grace Assistant Spiritual Reflection")
                                        putExtra(android.content.Intent.EXTRA_TEXT, "“${message.text}” — Shared from Castle Grace Guidance Assistant")
                                    }
                                    context.startActivity(android.content.Intent.createChooser(shareIntent, "Share Guidance via..."))
                                },
                                onBookmarkToggle = {
                                    val updatedList = chatHistoryState.map {
                                        if (it.id == message.id) it.copy(isBookmarked = !it.isBookmarked) else it
                                    }
                                    chatHistoryState = updatedList
                                    saveGraceChatHistory(context, updatedList)
                                    val status = if (!message.isBookmarked) "Saved to Saved Chats! 🌟" else "Removed from Bookmarked."
                                    Toast.makeText(context, status, Toast.LENGTH_SHORT).show()
                                }
                            )
                        }

                        if (isLoading) {
                            item {
                                TypingIndicator(modifier = Modifier.padding(start = 12.dp, top = 4.dp))
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // premium suggestion and template helper scrolls (Bible query shortcuts)
                val suggestionShortcuts = listOf(
                    "Comfort Verse" to "Find comforting Bible verses about overcoming fear and anxiety.",
                    "Write Prayer" to "Help me write an uplifting prayer for deep family protection.",
                    "Sermon Reflection" to "Give me a serene morning devotional reflection for spiritual focus.",
                    "Faith & Peace" to "What does the Bible teach us about patience and ultimate trust?"
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    suggestionShortcuts.forEach { (label, prompt) ->
                        Box(
                            modifier = Modifier
                                .background(
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .border(
                                    width = 1.dp,
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable(enabled = !isLoading) {
                                    inputMessage = prompt
                                }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = when(label) {
                                        "Comfort Verse" -> Icons.Default.MenuBook
                                        "Write Prayer" -> Icons.Default.Favorite
                                        "Sermon Reflection" -> Icons.Default.AutoStories
                                        else -> Icons.Default.Stars
                                    },
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.15f))
                Spacer(modifier = Modifier.height(8.dp))

                // Expandable multi-line sending control bar row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        OutlinedTextField(
                            value = inputMessage,
                            onValueChange = { 
                                if (it.length <= 1000) {
                                    inputMessage = it 
                                }
                            },
                            placeholder = { 
                                Text(
                                    text = "Ask, reflect, or request a prayer...", 
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                                ) 
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("chat_input"),
                            shape = RoundedCornerShape(18.dp),
                            minLines = 1,
                            maxLines = 5,
                            singleLine = false,
                            trailingIcon = {
                                if (inputMessage.isNotEmpty()) {
                                    Text(
                                        text = "${inputMessage.length}/1000",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                        modifier = Modifier.padding(end = 8.dp)
                                    )
                                } else {
                                    // dictation capability shortcut trigger
                                    IconButton(
                                        onClick = {
                                            try {
                                                speechLauncher.launch(speechIntent)
                                            } catch (e: Exception) {
                                                Toast.makeText(context, "Voice dictation not available on this device", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Mic,
                                            contentDescription = "Voice Dictation Input",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                                focusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.1f)
                            )
                        )
                    }
                    
                    Spacer(modifier = Modifier.width(10.dp))
                    
                    // Circular illuminated prompt sender action
                    IconButton(
                        onClick = {
                            if (inputMessage.trim().isNotEmpty() && !isLoading) {
                                val userPrompt = inputMessage.trim()
                                inputMessage = ""
                                keyboardController?.hide()

                                val userMsg = GraceChatMessage(
                                    id = java.util.UUID.randomUUID().toString(),
                                    text = userPrompt,
                                    isUser = true,
                                    timestamp = System.currentTimeMillis()
                                )

                                val currentHistory = chatHistoryState.toMutableList()
                                currentHistory.add(userMsg)
                                chatHistoryState = currentHistory
                                saveGraceChatHistory(context, currentHistory)

                                isLoading = true
                                coroutineScope.launch {
                                    val promptHistoryPairList = currentHistory.map { Pair(it.text, it.isUser) }
                                    val aiResponseText = GeminiService.getSpiritualGuidance(promptHistoryPairList)

                                    val botMsg = GraceChatMessage(
                                        id = java.util.UUID.randomUUID().toString(),
                                        text = aiResponseText,
                                        isUser = false,
                                        timestamp = System.currentTimeMillis()
                                    )

                                    val finalHistory = chatHistoryState.toMutableList()
                                    finalHistory.add(botMsg)
                                    chatHistoryState = finalHistory
                                    saveGraceChatHistory(context, finalHistory)
                                    isLoading = false
                                }
                            }
                        },
                        enabled = inputMessage.trim().isNotEmpty() && !isLoading,
                        modifier = Modifier
                            .background(
                                color = if (inputMessage.trim().isNotEmpty() && !isLoading) 
                                    MaterialTheme.colorScheme.primary 
                                else 
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.2f), 
                                shape = CircleShape
                            )
                            .size(50.dp)
                            .testTag("chat_send_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Send,
                            contentDescription = "Send spiritual prompt request message",
                            tint = if (inputMessage.trim().isNotEmpty() && !isLoading) 
                                MaterialTheme.colorScheme.onPrimary 
                            else 
                                MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.5f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ChatBubble(
    message: GraceChatMessage,
    onCopyClick: () -> Unit,
    onShareClick: () -> Unit,
    onBookmarkToggle: () -> Unit
) {
    val formatter = remember { java.text.SimpleDateFormat("h:mm a", java.util.Locale.getDefault()) }
    val timeLabel = remember(message.timestamp) { formatter.format(java.util.Date(message.timestamp)) }
    
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        contentAlignment = if (message.isUser) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(0.92f),
            horizontalAlignment = if (message.isUser) Alignment.End else Alignment.Start
        ) {
            if (message.isUser) {
                // User message formatting (sleek dark blue)
                Card(
                    modifier = Modifier
                        .wrapContentSize()
                        .testTag("user_message"),
                    shape = RoundedCornerShape(
                        topStart = 18.dp,
                        topEnd = 18.dp,
                        bottomStart = 18.dp,
                        bottomEnd = 4.dp
                    ),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                        Text(
                            text = message.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimary,
                            lineHeight = 22.sp
                        )
                    }
                }
                
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = timeLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                )
            } else {
                // Parse AI text block to present visual spiritual elements (Bible Quotes cards & prayers)
                val textBlocks = remember(message.text) { parseChatMessage(message.text) }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.Start,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Avatar profile description label area
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(start = 2.dp, bottom = 2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Stars,
                            contentDescription = null,
                            tint = Color(0xFFD4AF37),
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Grace Assistant",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "• $timeLabel",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        )
                    }

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_message"),
                        shape = RoundedCornerShape(
                            topStart = 4.dp,
                            topEnd = 18.dp,
                            bottomStart = 18.dp,
                            bottomEnd = 18.dp
                        ),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.1f))
                    ) {
                        Column(
                            modifier = Modifier
                                .padding(14.dp)
                                .fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            textBlocks.forEach { block ->
                                when (block) {
                                    is ChatMessageBlock.NormalText -> {
                                        Text(
                                            text = block.text,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            lineHeight = 23.sp
                                        )
                                    }
                                    is ChatMessageBlock.BibleVerse -> {
                                        Card(
                                            modifier = Modifier.fillMaxWidth(),
                                            colors = CardDefaults.cardColors(
                                                containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f)
                                            ),
                                            border = BorderStroke(1.dp, Color(0xFFD4AF37).copy(alpha = 0.3f)),
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(14.dp),
                                                verticalAlignment = Alignment.Top
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.MenuBook,
                                                    contentDescription = "Scriptures verse icon",
                                                    tint = Color(0xFFD4AF37),
                                                    modifier = Modifier.size(24.dp)
                                                )
                                                Spacer(modifier = Modifier.width(12.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = block.reference.uppercase(),
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            fontWeight = FontWeight.Bold,
                                                            letterSpacing = 1.sp
                                                        ),
                                                        color = MaterialTheme.colorScheme.tertiary
                                                    )
                                                    Spacer(modifier = Modifier.height(4.dp))
                                                    Text(
                                                        text = "“${block.verse}”",
                                                        style = MaterialTheme.typography.bodyMedium.copy(
                                                            fontStyle = FontStyle.Italic,
                                                            lineHeight = 21.sp,
                                                            fontWeight = FontWeight.Medium
                                                        ),
                                                        color = MaterialTheme.colorScheme.onTertiaryContainer
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    is ChatMessageBlock.PrayerText -> {
                                        Card(
                                            modifier = Modifier.fillMaxWidth(),
                                            colors = CardDefaults.cardColors(
                                                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                                            ),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)),
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(14.dp),
                                                verticalAlignment = Alignment.Top
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Favorite,
                                                    contentDescription = "Prayer sanctuary card icon",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(22.dp)
                                                )
                                                Spacer(modifier = Modifier.width(12.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = block.title.uppercase(),
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            fontWeight = FontWeight.Bold,
                                                            color = MaterialTheme.colorScheme.primary,
                                                            letterSpacing = 0.5.sp
                                                        )
                                                    )
                                                    Spacer(modifier = Modifier.height(4.dp))
                                                    Text(
                                                        text = block.body,
                                                        style = MaterialTheme.typography.bodyMedium.copy(
                                                            lineHeight = 22.sp
                                                        ),
                                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    is ChatMessageBlock.DevotionalText -> {
                                        Card(
                                            modifier = Modifier.fillMaxWidth(),
                                            colors = CardDefaults.cardColors(
                                                containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.2f)
                                            ),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f)),
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(14.dp),
                                                verticalAlignment = Alignment.Top
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.AutoStories,
                                                    contentDescription = "Sermon devotional reflection",
                                                    tint = MaterialTheme.colorScheme.secondary,
                                                    modifier = Modifier.size(22.dp)
                                                )
                                                Spacer(modifier = Modifier.width(12.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = block.title.uppercase(),
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            fontWeight = FontWeight.Bold,
                                                            color = MaterialTheme.colorScheme.secondary,
                                                            letterSpacing = 0.5.sp
                                                        )
                                                    )
                                                    Spacer(modifier = Modifier.height(4.dp))
                                                    Text(
                                                        text = block.body,
                                                        style = MaterialTheme.typography.bodyMedium.copy(
                                                            lineHeight = 22.sp
                                                        ),
                                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Bottom utility action icons bar under assistant bubbles
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 2.dp),
                        horizontalArrangement = Arrangement.Start,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onBookmarkToggle,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = if (message.isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                contentDescription = "Bookmark guidance message",
                                tint = if (message.isBookmarked) Color(0xFFD4AF37) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        
                        Spacer(modifier = Modifier.width(4.dp))
                        
                        IconButton(
                            onClick = onCopyClick,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = "Copy message response text",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(4.dp))

                        IconButton(
                            onClick = onShareClick,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = "Quick Share response text",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

// --- Reusable Layout Components ---

@Composable
fun ActionButton(label: String, icon: String, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable { onClick() }
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .background(color = MaterialTheme.colorScheme.surface, shape = CircleShape)
                .border(width = 1.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f), shape = CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = when (icon) {
                    "share" -> Icons.Default.Share
                    "bookmark" -> Icons.Default.BookmarkBorder
                    "copy" -> Icons.Default.ContentCopy
                    else -> Icons.Default.VolumeUp
                },
                contentDescription = label,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp)
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.secondary
        )
    }
}

@Composable
fun RoutineCard(prayer: RoutinePrayer, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Box(
                modifier = Modifier
                    .background(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f), shape = RoundedCornerShape(8.dp))
                    .padding(8.dp)
            ) {
                Icon(
                    imageVector = when (prayer.iconName) {
                        "light_mode" -> Icons.Default.LightMode
                        "sunny" -> Icons.Default.WbSunny
                        "wb_twilight" -> Icons.Default.WbTwilight
                        else -> Icons.Default.Bedtime
                    },
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = prayer.title,
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 18.sp),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = prayer.subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun CategoryPrayerRow(category: PrayerCategory, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.2f), shape = CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = when (category.iconName) {
                            "healing" -> Icons.Default.Healing
                            "family_restroom" -> Icons.Default.FamilyRestroom
                            "payments" -> Icons.Default.Payments
                            "shield_with_heart" -> Icons.Default.VerifiedUser
                            else -> Icons.Default.Spa
                        },
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column {
                    Text(
                        text = category.name,
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 16.sp),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = category.subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Icon(
                imageVector = Icons.Default.BookmarkBorder,
                contentDescription = "Save prayer",
                tint = MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f)
            )
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AboutDialog(
    onDismiss: () -> Unit,
    onSubmitFeedback: (rating: Int, comment: String) -> Unit
) {
    var rating by remember { mutableStateOf(5) }
    var comment by remember { mutableStateOf("") }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .testTag("about_dialog"),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(24.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Main Header icon
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .background(color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f), shape = CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = "About Castle Grace",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(32.dp)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Castle Grace Application",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "Version 1.0.1",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(12.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "Developer Name:",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                Text(
                    text = "Prasanna Kumar Nariboina",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Feedback Form Container Card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Rate Castle Grace",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        
                        // 5 Star Rating system using opacity on Icons.Default.Star for safety
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            for (i in 1..5) {
                                val isSelected = i <= rating
                                Icon(
                                    imageVector = Icons.Default.Star,
                                    contentDescription = "Star $i",
                                    tint = if (isSelected) Color(0xFFFFB300) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.2f),
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clickable { rating = i }
                                        .testTag("feedback_star_$i")
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        OutlinedTextField(
                            value = comment,
                            onValueChange = { comment = it },
                            label = { Text("Your Feedback & Ideas") },
                            placeholder = { Text("What did you enjoy? What could be improved?") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(100.dp)
                                .testTag("feedback_comment_field"),
                            shape = RoundedCornerShape(12.dp),
                            textStyle = MaterialTheme.typography.bodyMedium
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Not Now")
                    }

                    Button(
                        onClick = {
                            focusManager.clearFocus()
                            keyboardController?.hide()
                            onSubmitFeedback(rating, comment)
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        modifier = Modifier.testTag("submit_feedback_button")
                    ) {
                        Icon(imageVector = Icons.Default.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Send Email")
                    }
                }
            }
        }
    }
}

