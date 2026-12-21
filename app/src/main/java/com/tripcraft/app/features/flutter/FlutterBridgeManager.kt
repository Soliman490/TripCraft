package com.tripcraft.app.features.flutter

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.tripcraft.app.data.journal.TripCraftDatabase
import com.tripcraft.app.data.settings.UserPreferencesRepository
import kotlinx.coroutines.flow.firstOrNull
import org.json.JSONArray
import org.json.JSONObject

object FlutterBridgeManager {

    const val FLUTTER_SCHEME_URI = "tripcraft://flutter_bridge"
    private const val EXTRA_TRIPCRAFT_DATA = "tripcraft_data"

    /**
     * Creates a JSON snapshot of the selected trip and all supported trip data.
     * If no trip is selected, the earliest saved trip is used as a fallback.
     */
    suspend fun prepareFlutterSyncPayload(context: Context): String {
        val db = TripCraftDatabase.getDatabase(context.applicationContext)
        val preferences = UserPreferencesRepository(context.applicationContext)

        val trips = db.tripDao().getAllTrips().firstOrNull().orEmpty()
        val selectedTripId = preferences.selectedTripIdFlow.firstOrNull() ?: 0
        val activeTrip = trips.firstOrNull { it.id == selectedTripId }
            ?: trips.firstOrNull()

        val jsonRoot = JSONObject()
            .put("schemaVersion", 1)
            .put("hasTrip", activeTrip != null)
            .put("syncedAt", System.currentTimeMillis())

        if (activeTrip != null) {
            jsonRoot.put("tripId", activeTrip.id)
            jsonRoot.put("title", activeTrip.title)
            jsonRoot.put("destination", activeTrip.destination)
            jsonRoot.put("startDate", activeTrip.startDate)
            jsonRoot.put("endDate", activeTrip.endDate)
            jsonRoot.put("coverColor", activeTrip.coverColor)

            // Itinerary entries
            val itineraryItems = db.itineraryDao().getForTrip(activeTrip.id)
            val itineraryArray = JSONArray()
            itineraryItems.forEach { item ->
                itineraryArray.put(
                    JSONObject()
                        .put("id", item.id)
                        .put("day", item.day)
                        .put("time", item.time)
                        .put("title", item.title)
                        .put("done", item.done)
                )
            }
            jsonRoot.put("itineraryItems", itineraryArray)

            // Packing items
            val packingItems = db.packingDao().getForTrip(activeTrip.id)
            val packingArray = JSONArray()
            packingItems.forEach { item ->
                packingArray.put(
                    JSONObject()
                        .put("id", item.id)
                        .put("name", item.name)
                        .put("category", item.category)
                        .put("packed", item.packed)
                )
            }
            jsonRoot.put("packingItems", packingArray)

            // Expenses
            val expenses = db.expenseDao()
                .getExpensesForTrip(activeTrip.id)
                .firstOrNull()
                .orEmpty()
            val expensesArray = JSONArray()
            expenses.forEach { expense ->
                expensesArray.put(
                    JSONObject()
                        .put("id", expense.id)
                        .put("title", expense.title)
                        .put("amount", expense.amount)
                        .put("category", expense.category)
                        .put("date", expense.date)
                )
            }
            jsonRoot.put("expenses", expensesArray)
        } else {
            jsonRoot.put("itineraryItems", JSONArray())
            jsonRoot.put("packingItems", JSONArray())
            jsonRoot.put("expenses", JSONArray())
        }

        return jsonRoot.toString()
    }

    /** Launches the separately installed Flutter application and passes the JSON snapshot. */
    fun launchOutsideFlutterApp(context: Context, payloadJson: String? = null): Boolean {
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(FLUTTER_SCHEME_URI)).apply {
                if (!payloadJson.isNullOrBlank()) {
                    putExtra(EXTRA_TRIPCRAFT_DATA, payloadJson)
                }
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (error: ActivityNotFoundException) {
            Toast.makeText(
                context,
                "The TripCraft Flutter app is not installed or does not support $FLUTTER_SCHEME_URI.",
                Toast.LENGTH_LONG
            ).show()
            false
        } catch (error: Exception) {
            Toast.makeText(
                context,
                "Could not open the TripCraft Flutter app: ${error.localizedMessage}",
                Toast.LENGTH_LONG
            ).show()
            false
        }
    }
}
