package com.tripcraft.app.features.packing

import android.content.Intent
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import com.tripcraft.app.PackingItem
import com.tripcraft.app.data.journal.TripCraftDatabase
import com.tripcraft.app.data.settings.UserPreferencesRepository
import com.tripcraft.app.features.trips.TripEntity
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PackingScreen(
    tripId: Int = 0,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val preferences = remember { UserPreferencesRepository(context) }
    val selectedTripId by preferences.selectedTripIdFlow.collectAsState(initial = 0)
    var itemsList by remember { mutableStateOf(listOf<PackingItem>()) }
    var itemName by rememberSaveable { mutableStateOf("") }
    var selectedCategory by rememberSaveable { mutableStateOf("Clothes") }
    var filterCategory by rememberSaveable { mutableStateOf("All") }
    var activeTripId by remember(tripId, selectedTripId) {
        mutableIntStateOf(if (tripId > 0) tripId else selectedTripId)
    }

    LaunchedEffect(tripId, selectedTripId) {
        if (tripId <= 0 && selectedTripId > 0 && activeTripId != selectedTripId) {
            activeTripId = selectedTripId
        }
    }

    val presetCategories = listOf("Clothes", "Toiletries", "Tech", "Documents", "Other")
    val filterCategories = listOf("All") + presetCategories

    fun refreshList() {
        scope.launch(Dispatchers.IO) {
            val db = TripCraftDatabase.getDatabase(context)
            var currentId = activeTripId
            if (currentId <= 0) {
                val trips = db.tripDao().getAllTrips().firstOrNull() ?: emptyList()
                if (trips.isNotEmpty()) {
                    currentId = trips.first().id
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
                preferences.updateSelectedTripId(currentId)
                withContext(Dispatchers.Main) {
                    activeTripId = currentId
                }
            } else if (selectedTripId != currentId) {
                preferences.updateSelectedTripId(currentId)
            }
            val updated = db.packingDao().getForTrip(currentId)
            withContext(Dispatchers.Main) {
                itemsList = updated
            }
        }
    }

    LaunchedEffect(activeTripId) {
        refreshList()
    }

    val packedCount = itemsList.count { it.packed }
    val totalCount = itemsList.size
    val progressRatio = if (totalCount > 0) packedCount.toFloat() / totalCount.toFloat() else 0f

    val displayedItems = remember(itemsList, filterCategory) {
        if (filterCategory == "All") {
            itemsList
        } else {
            itemsList.filter { it.category.equals(filterCategory, ignoreCase = true) }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(PageBackground),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header Section matching TripCraft Navy Theme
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
                    text = "Packing List",
                    color = Color.White,
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "Organize your essential items and track what's packed.",
                    color = Color.LightGray
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Progress Bar & Count
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "$packedCount of $totalCount items packed",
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

        // Add Item Form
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
                        text = "Add Item to Pack",
                        fontWeight = FontWeight.Bold,
                        color = Navy,
                        style = MaterialTheme.typography.titleMedium
                    )

                    OutlinedTextField(
                        value = itemName,
                        onValueChange = { itemName = it },
                        label = { Text("Item Name") },
                        placeholder = { Text("e.g. Passport, Charger, Sunglasses") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    )

                    Text(
                        text = "Category",
                        fontWeight = FontWeight.Medium,
                        color = Navy,
                        style = MaterialTheme.typography.bodySmall
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        presetCategories.forEach { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = cat },
                                label = { Text(cat) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Teal,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Button(
                            onClick = {
                                if (itemName.isNotBlank()) {
                                    val newItem = PackingItem(
                                        tripId = activeTripId,
                                        name = itemName.trim(),
                                        category = selectedCategory.trim()
                                    )
                                    scope.launch(Dispatchers.IO) {
                                        val db = TripCraftDatabase.getDatabase(context)
                                        db.packingDao().insert(newItem)
                                        refreshList()
                                    }
                                    itemName = ""
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Teal)
                        ) {
                            Text("+ Add Item", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Category Filters & Actions
        item {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Filter Category",
                        fontWeight = FontWeight.Bold,
                        color = Navy,
                        style = MaterialTheme.typography.titleMedium
                    )

                    if (itemsList.isNotEmpty()) {
                        TextButton(
                            onClick = {
                                val remaining = itemsList.filter { !it.packed }
                                val shareText = if (remaining.isEmpty()) {
                                    "🎉 All items packed for the trip!"
                                } else {
                                    "🎒 Still to pack:\n" + remaining.joinToString("\n") { item ->
                                        "- [${item.category}] ${item.name}"
                                    }
                                }
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, shareText)
                                }
                                context.startActivity(Intent.createChooser(intent, "Share Packing List"))
                            }
                        ) {
                            Text("📤 Share List", color = Teal, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    filterCategories.forEach { cat ->
                        FilterChip(
                            selected = filterCategory == cat,
                            onClick = { filterCategory = cat },
                            label = { Text(cat) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Navy,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }
            }
        }

        // Empty state or Items List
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
                        Text("🎒", style = MaterialTheme.typography.displayMedium)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = if (itemsList.isEmpty()) "No items in packing list" else "No items in '$filterCategory'",
                            fontWeight = FontWeight.Bold,
                            color = Navy
                        )
                        Text(
                            text = "Add your items above to start building your packing checklist.",
                            color = Color.Gray,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        } else {
            items(displayedItems, key = { it.id }) { item ->
                val cardBgColor by animateColorAsState(
                    targetValue = if (item.packed) CardSage else CardSand,
                    label = "cardBgColor"
                )
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = cardBgColor),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clickable {
                            scope.launch(Dispatchers.IO) {
                                val db = TripCraftDatabase.getDatabase(context)
                                db.packingDao().update(item.copy(packed = !item.packed))
                                refreshList()
                            }
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = item.packed,
                            onCheckedChange = { checked ->
                                scope.launch(Dispatchers.IO) {
                                    val db = TripCraftDatabase.getDatabase(context)
                                    db.packingDao().update(item.copy(packed = checked))
                                    refreshList()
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
                                text = item.name,
                                fontWeight = FontWeight.Bold,
                                color = Navy,
                                textDecoration = if (item.packed) TextDecoration.LineThrough else null,
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = Color.White.copy(alpha = 0.6f),
                                modifier = Modifier.padding(top = 4.dp)
                            ) {
                                Text(
                                    text = item.category,
                                    color = Navy,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                scope.launch(Dispatchers.IO) {
                                    val db = TripCraftDatabase.getDatabase(context)
                                    db.packingDao().delete(item)
                                    refreshList()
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
