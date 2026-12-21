package com.tripcraft.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.tripcraft.app.data.journal.TripCraftDatabase
import com.tripcraft.app.data.settings.UserPreferencesRepository
import com.tripcraft.app.features.trips.TripEntity
import com.tripcraft.app.ui.theme.TripCraftTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val Navy = Color(0xFF17243A)
private val Teal = Color(0xFF18A999)
private val PageBackground = Color(0xFFF5F7FA)
private val CardSand = Color(0xFFFFF3E4)
private val CardSage = Color(0xFFE5F4EA)
private val WarningRed = Color(0xFFE53935)

class ItineraryActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val tripId = intent.getIntExtra("ID", 0)

        setContent {
            val context = LocalContext.current
            val prefsRepo = remember { UserPreferencesRepository(context) }
            val darkModeSetting by prefsRepo.darkModeFlow.collectAsState(initial = "System")
            val isDarkTheme = when (darkModeSetting) {
                "Light" -> false
                "Dark" -> true
                else -> isSystemInDarkTheme()
            }

            TripCraftTheme(darkTheme = isDarkTheme) {
                Scaffold { pad ->
                    ItineraryScreen(
                        tripId = tripId,
                        onBack = { finish() },
                        modifier = Modifier.padding(pad)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ItineraryScreen(
    tripId: Int = 0,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var activeTripId by remember(tripId) { mutableIntStateOf(tripId) }
    var list by remember { mutableStateOf(listOf<ItineraryItem>()) }
    var day by rememberSaveable { mutableStateOf("Day 1") }
    var time by rememberSaveable { mutableStateOf("10:00 AM") }
    var activityTitle by rememberSaveable { mutableStateOf("") }
    var filterDay by rememberSaveable { mutableStateOf("All") }

    val presetDays = listOf("Day 1", "Day 2", "Day 3", "Day 4", "Day 5")
    val filterDays = listOf("All") + presetDays

    fun refreshItinerary(action: (suspend (TripCraftDatabase, Int) -> Unit)? = null) {
        scope.launch(Dispatchers.IO) {
            val db = TripCraftDatabase.getDatabase(context)
            var currentId = activeTripId
            if (currentId <= 0) {
                val existingTrips = db.tripDao().getAllTrips().firstOrNull() ?: emptyList()
                if (existingTrips.isNotEmpty()) {
                    currentId = existingTrips.first().id
                } else {
                    val now = System.currentTimeMillis()
                    val newTrip = TripEntity(
                        title = "My Trip",
                        destination = "General",
                        startDate = now,
                        endDate = now
                    )
                    currentId = db.tripDao().insertTrip(newTrip).toInt()
                }
                withContext(Dispatchers.Main) {
                    activeTripId = currentId
                }
            }

            if (currentId > 0) {
                action?.invoke(db, currentId)
                val updated = db.itineraryDao().getForTrip(currentId)
                withContext(Dispatchers.Main) {
                    list = updated
                }
            }
        }
    }

    LaunchedEffect(activeTripId) {
        refreshItinerary()
    }

    val doneCount = list.count { it.done }
    val totalCount = list.size
    val progressRatio = if (totalCount > 0) doneCount.toFloat() / totalCount.toFloat() else 0f

    val displayedItems = remember(list, filterDay) {
        if (filterDay == "All") {
            list
        } else {
            list.filter { it.day.equals(filterDay, ignoreCase = true) }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(PageBackground),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header Section matching TripCraft Theme
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Navy)
                    .padding(horizontal = 24.dp, vertical = 24.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (onBack != null) {
                        OutlinedButton(
                            onClick = onBack,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Teal),
                            modifier = Modifier.padding(end = 12.dp)
                        ) {
                            Text("Back")
                        }
                    }
                    Text(
                        text = "TripCraft",
                        color = Teal,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "Daily Itinerary",
                    color = Color.White,
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "Plan your travel schedule, activities, and daily timeline.",
                    color = Color.LightGray
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Progress Bar & Stats
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "$doneCount of $totalCount activities completed",
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "${(progressRatio * 100).toInt()}%",
                        color = Teal,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { progressRatio },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp),
                    color = Teal,
                    trackColor = Color.White.copy(alpha = 0.2f)
                )
            }
        }

        // Add Activity Form Card
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Add Activity to Itinerary",
                        fontWeight = FontWeight.Bold,
                        color = Navy,
                        style = MaterialTheme.typography.titleMedium
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = day,
                            onValueChange = { day = it },
                            label = { Text("Day") },
                            placeholder = { Text("e.g. Day 1") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        )
                        OutlinedTextField(
                            value = time,
                            onValueChange = { time = it },
                            label = { Text("Time") },
                            placeholder = { Text("e.g. 10:00 AM") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        )
                    }

                    OutlinedTextField(
                        value = activityTitle,
                        onValueChange = { activityTitle = it },
                        label = { Text("Activity Description") },
                        placeholder = { Text("e.g. Visit Museum, Dinner at Cafe") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Button(
                            onClick = {
                                if (activityTitle.isNotBlank()) {
                                    refreshItinerary { db, currentId ->
                                        db.itineraryDao().insert(
                                            ItineraryItem(
                                                tripId = currentId,
                                                day = day.trim(),
                                                time = time.trim(),
                                                title = activityTitle.trim()
                                            )
                                        )
                                    }
                                    activityTitle = ""
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Teal)
                        ) {
                            Text("+ Add Activity", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Filter Day Chips
        item {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Filter by Day",
                    fontWeight = FontWeight.Bold,
                    color = Navy,
                    style = MaterialTheme.typography.titleMedium
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    filterDays.take(4).forEach { d ->
                        FilterChip(
                            selected = filterDay == d,
                            onClick = { filterDay = d },
                            label = { Text(d) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Navy,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }
            }
        }

        // Itinerary Items List
        if (displayedItems.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 20.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("🗓", style = MaterialTheme.typography.displayMedium)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = if (list.isEmpty()) "No activities scheduled yet" else "No activities on '$filterDay'",
                            fontWeight = FontWeight.Bold,
                            color = Navy
                        )
                        Text(
                            text = "Add your planned activities above to build your trip schedule.",
                            color = Color.Gray,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        } else {
            items(displayedItems, key = { it.id }) { item ->
                val cardBgColor by animateColorAsState(
                    targetValue = if (item.done) CardSage else CardSand,
                    label = "cardBgColor"
                )
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = cardBgColor),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clickable {
                            refreshItinerary { db, _ ->
                                db.itineraryDao().update(item.copy(done = !item.done))
                            }
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = item.done,
                            onCheckedChange = { checked ->
                                refreshItinerary { db, _ ->
                                    db.itineraryDao().update(item.copy(done = checked))
                                }
                            },
                            colors = CheckboxDefaults.colors(
                                checkedColor = Teal,
                                checkmarkColor = Color.White
                            )
                        )

                        Spacer(Modifier.width(8.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                fontWeight = FontWeight.Bold,
                                color = Navy,
                                textDecoration = if (item.done) TextDecoration.LineThrough else null,
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Row(
                                modifier = Modifier.padding(top = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = Color.White.copy(alpha = 0.6f)
                                ) {
                                    Text(
                                        text = "${item.day} • ${item.time}",
                                        color = Navy,
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = {
                                refreshItinerary { db, _ ->
                                    db.itineraryDao().delete(item)
                                }
                            }
                        ) {
                            Text("🗑", color = WarningRed)
                        }
                    }
                }
            }
        }
    }
}
