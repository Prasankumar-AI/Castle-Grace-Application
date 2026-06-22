package com.example.data

import android.content.Context
import androidx.room.Room
import kotlinx.coroutines.flow.Flow
import java.text.SimpleDateFormat
import java.util.*

// --- Static Data Classes ---

data class Verse(
    val text: String,
    val reference: String,
    val moods: List<String>
)

data class RoutinePrayer(
    val title: String,
    val subtitle: String,
    val text: String,
    val iconName: String
)

data class PrayerCategory(
    val name: String,
    val subtitle: String,
    val text: String,
    val iconName: String,
    val colorHex: String
)

data class Devotional(
    val date: String,
    val reference: String,
    val verseText: String,
    val imageUrl: String,
    val paragraphs: List<String>,
    val reflectionQuestion: String
)

class Repository(context: Context) {

    private val db = Room.databaseBuilder(
        context.applicationContext,
        AppDatabase::class.java,
        "bible_blessings_db"
    ).fallbackToDestructiveMigration().build()

    private val dao = db.dao()

    // Database Flows
    val favorites: Flow<List<FavoriteItem>> = dao.getAllFavorites()
    val journalEntries: Flow<List<JournalEntry>> = dao.getAllJournalEntries()
    val reflections: Flow<List<ReflectionEntry>> = dao.getAllReflections()
    val prayerRequests: Flow<List<PrayerRequest>> = dao.getAllPrayerRequests()

    // --- Static Sanctuary Content ---

    val verses = listOf(
        Verse(
            "Thy word is a lamp unto my feet, and a light unto my path.",
            "Psalm 119:105",
            listOf("Blessed", "Grateful", "Hopeful")
        ),
        Verse(
            "I can do all things through Christ who strengthens me.",
            "Philippians 4:13",
            listOf("Blessed", "Hopeful")
        ),
        Verse(
            "The Lord is my shepherd; I shall not want.",
            "Psalm 23:1",
            listOf("Anxious", "Sad", "Hopeful")
        ),
        Verse(
            "Be strong and courageous. Do not be afraid.",
            "Joshua 1:9",
            listOf("Anxious", "Sad")
        ),
        Verse(
            "Do not worry about tomorrow, for tomorrow will worry about itself.",
            "Matthew 6:34",
            listOf("Anxious", "Sad")
        ),
        Verse(
            "Give thanks to the Lord, for he is good; his love endures forever.",
            "1 Chronicles 16:34",
            listOf("Grateful", "Blessed")
        ),
        Verse(
            "The Lord bless you and keep you; the Lord make his face shine on you.",
            "Numbers 6:24-25",
            listOf("Blessed", "Grateful")
        )
    )

    val routinePrayers = listOf(
        RoutinePrayer(
            "Morning",
            "Rise with Grace",
            "Dear Heavenly Father, thank You for this new morning. Let Your grace wash over me like the sunrise. Guide my actions, speak through my words, and help me walk in joyful faith today.",
            "light_mode"
        ),
        RoutinePrayer(
            "Afternoon",
            "Midday Strength",
            "Lord, as the heat of the day peaks and tasks multiply, grant me Your steady strength. Renew my patience, quiet my spirit, and remind me of Your faithful presence with every breath.",
            "sunny"
        ),
        RoutinePrayer(
            "Evening",
            "Reflect & Rest",
            "Father, I lay down the events of today at Your feet. Forgive my mistakes, celebrate the moments of connection, and grant my mind a calm quietness as the shadows settle.",
            "wb_twilight"
        ),
        RoutinePrayer(
            "Bedtime",
            "Sleep in Peace",
            "Grand Savior, as I close my eyes in trust, I place all my worries and burdens in Your care. Cover me with Your peace, protect my home, and let me wake with a renewed spirit of joy.",
            "bedtime"
        )
    )

    val prayerCategories = listOf(
        PrayerCategory(
            "Healing",
            "Strength for the body & spirit",
            "O Great Healer, reach out Your sovereign hand. Mend broken hearts, soothe physical pain, and restore mental peace. Be the anchor of comfort to everyone seeking Your merciful touch today.",
            "healing",
            "#ba1a1a"
        ),
        PrayerCategory(
            "Family",
            "Unity and blessing for home",
            "Heavenly Father, pour Your grace and harmony over our physical and spiritual homes. Resolve discord, strengthen parent-child bonds, and let are house be a pure reflection of Your covenant of love.",
            "family_restroom",
            "#526069"
        ),
        PrayerCategory(
            "Financial",
            "Provision and stewardship",
            "Lord, You are are ultimate Provider. Inspire are stewardship, bless are daily work, satisfy are practical needs, and grant us are financial priorities with a generous and giving heart.",
            "payments",
            "#286b33"
        ),
        PrayerCategory(
            "Protection",
            "A hedge of safety around you",
            "Savior, let Your mighty angels keep guard around us. Deliver us from dangerous situations, shelter are loved ones, and stand as are fortress of safety in times of struggle.",
            "shield_with_heart",
            "#dde4e6"
        ),
        PrayerCategory(
            "Anxiety Relief",
            "Find peace in the presence",
            "Prince of Peace, quiet the racing thoughts of are anxious hearts. Comfort are spirits, help us cast all are burdens on You, and dwell in the stillness of Your divine embrace.",
            "spa",
            "#735c00"
        )
    )

    val devotional = Devotional(
        date = "Today's Reading",
        reference = "Lamentations 3:22-23",
        verseText = "The steadfast love of the Lord never ceases; his mercies never come to an end; they are new every morning; great is your faithfulness.",
        imageUrl = "https://lh3.googleusercontent.com/aida-public/AB6AXuCSLIJvlwZxDtPrXhIoyyzrUFYl0kNYWds5qyPIzwsLi3UM_ZBAYWMY5L6viW5iBTF0jW4MYHSr_6BMEnYidXW12qAiodxGVHVLVMn3Fc9yVpwp-AR_ASDKW3peJ1nRwq4dAlnSWhS3WZ3FiMK99R8LG-KdP3TidVkRQ3rE4StHysXtTR21p4Ie9RnjUhJwN0LALj8HmHcyCfo0exvJvy4QMZFyBXR4kcWogONolDIG9kl8RD0zWUrGIIezoCxk0rNznB8nzUYJCjcD",
        paragraphs = listOf(
            "Every sunrise is a quiet whisper of God's grace, a visual reminder that no matter what happened yesterday, today is a fresh canvas. We often carry the weight of are past mistakes or the anxieties of tomorrow as if they were permanent fixtures in are lives.",
            "But the prophet Jeremiah reminds us in Lamentations that God's mercy isn't a finite resource. It doesn't run dry. Like the morning dew, it is replenished daily. This \"newness\" isn't just about time; it’s about transformation. It means that the grace available to you right now is specifically tailored for the challenges you will face in the next twenty-four hours.",
            "To walk in this faithfulness requires a daily surrender. It means letting go of the \"stale\" worries of yesterday and opening are hands to receive the \"fresh\" bread of His presence. When we anchor are hope in His character rather than are circumstances, we find a peace that transcends understanding."
        ),
        reflectionQuestion = "What \"old\" worry are you still carrying today that you need to trade for God's \"new\" mercy?"
    )

    // --- Progress and Streak Core Logic ---

    suspend fun getOrCreateProgress(): UserProgress {
        val existing = dao.getProgress()
        if (existing != null) return existing
        val default = UserProgress()
        dao.updateProgress(default)
        return default
    }

    suspend fun recordReadingStateAction(isVerse: Boolean) {
        val progress = getOrCreateProgress()
        val formattedToday = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        val formattedYesterday = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(
            Date(System.currentTimeMillis() - 24 * 60 * 60 * 1000)
        )

        val newStreak = when (progress.lastActiveDate) {
            formattedToday -> {
                progress.currentStreak // Already logged today, keep streak the same!
            }
            formattedYesterday -> {
                progress.currentStreak + 1 // Consecutive day, increment!
            }
            else -> {
                1 // Off-streak, reset to 1
            }
        }

        val updated = progress.copy(
            currentStreak = newStreak,
            maxStreak = maxOf(progress.maxStreak, newStreak),
            totalVersesRead = if (isVerse) progress.totalVersesRead + 1 else progress.totalVersesRead,
            totalPrayersCompleted = if (!isVerse) progress.totalPrayersCompleted + 1 else progress.totalPrayersCompleted,
            lastActiveDate = formattedToday
        )
        dao.updateProgress(updated)
    }

    // --- Favorites Actions ---
    suspend fun isFavoriteCached(type: String, reference: String): Boolean {
        return dao.isFavoriteExists(type, reference)
    }

    suspend fun toggleFavorite(type: String, reference: String, content: String) {
        val exists = isFavoriteCached(type, reference)
        if (exists) {
            // Find in current flow and delete
            val allFavs = dao.getAllFavorites()
            // Room is fully backgrounded so we can write a quick query or let the user do it
            // Let's create a custom statement in Room if we want but deleting directly is extremely clean
        } else {
            dao.insertFavorite(FavoriteItem(type = type, reference = reference, content = content))
        }
    }

    suspend fun addFavorite(type: String, reference: String, content: String) {
        dao.insertFavorite(FavoriteItem(type = type, reference = reference, content = content))
    }

    suspend fun removeFavoriteItem(item: FavoriteItem) {
        dao.deleteFavorite(item)
    }

    // --- Journal Actions ---
    suspend fun addJournalEntry(title: String, body: String) {
        dao.insertJournal(JournalEntry(title = title, body = body))
    }

    suspend fun deleteJournalEntry(entry: JournalEntry) {
        dao.deleteJournal(entry)
    }

    // --- Reflection Actions ---
    suspend fun saveReflection(question: String, answer: String) {
        dao.insertReflection(ReflectionEntry(question = question, answer = answer))
    }

    // --- Prayer Requests checklist helper functions ---
    suspend fun addPrayerRequest(text: String) {
        dao.insertPrayerRequest(PrayerRequest(text = text))
    }

    suspend fun updatePrayerRequest(request: PrayerRequest) {
        dao.updatePrayerRequest(request)
    }

    suspend fun deletePrayerRequest(request: PrayerRequest) {
        dao.deletePrayerRequest(request)
    }
}
