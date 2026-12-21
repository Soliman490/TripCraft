package com.tripcraft.app.features.agent

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.room.withTransaction
import com.tripcraft.app.ItineraryItem
import com.tripcraft.app.PackingItem
import com.tripcraft.app.contacts.ContactItem
import com.tripcraft.app.contacts.ContactStorage
import com.tripcraft.app.contacts.ContactType
import com.tripcraft.app.data.expense.ExpenseEntity
import com.tripcraft.app.data.journal.JournalNoteEntity
import com.tripcraft.app.data.journal.TripCraftDatabase
import com.tripcraft.app.data.settings.UserPreferencesRepository
import com.tripcraft.app.features.export.TripExporter
import com.tripcraft.app.features.flutter.FlutterBridgeManager
import com.tripcraft.app.features.trips.TripEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Result returned by a local TripCraft tool. A successful result is only created after
 * the corresponding database/preferences/Android operation has actually completed. */
data class AgentToolExecution(
    val result: JSONObject,
    val action: AgentAction? = null
)

/**
 * The only component allowed to mutate TripCraft data on behalf of the model.
 * Gemini receives declarations, never direct database access. All arguments are validated
 * here before Room, DataStore, SharedPreferences, or Android intents are touched.
 */
class AgentTools(
    context: Context,
    private val onNavigateToTab: ((Int) -> Unit)? = null
) {
    private val appContext = context.applicationContext
    private val uiContext = context
    private val db by lazy { TripCraftDatabase.getDatabase(appContext) }
    private val prefs by lazy { UserPreferencesRepository(appContext) }
    private val contactStorage by lazy { ContactStorage(appContext) }

    /** Keep the public tool catalog compact; each feature has one CRUD tool. */
    fun declarations(): JSONArray = JSONArray().apply {
        put(tool("manage_trips", "Manage trips. operation=list returns all trips; create requires title, destination, start_date and end_date; update requires trip_id and accepts changed fields; delete requires trip_id and is destructive (ask for confirmation first).", listOf("operation"),
            "operation" to enumField("Operation", listOf("list", "create", "update", "delete")),
            "trip_id" to intField("Trip ID for update/delete"), "title" to stringField("Trip title"),
            "destination" to stringField("Destination"), "start_date" to stringField("YYYY-MM-DD"),
            "end_date" to stringField("YYYY-MM-DD")))

        put(tool("manage_expenses", "Manage expenses. operation=list optionally accepts trip_id; add requires title, amount, category and trip_id when several trips exist; update/delete require expense_id. Delete requires confirmation.", listOf("operation"),
            "operation" to enumField("Operation", listOf("list", "add", "update", "delete")),
            "trip_id" to intField("Optional trip ID"), "expense_id" to intField("Expense ID for update/delete"),
            "title" to stringField("Expense title"), "amount" to numberField("Positive amount"),
            "category" to stringField("Food, Transport, Accommodation, Entertainment, Shopping, or Other")))

        put(tool("manage_packing", "Manage a trip's packing list. operation=list/add/update/delete. add requires name; update/delete require item_id; update may set packed. Delete requires confirmation.", listOf("operation"),
            "operation" to enumField("Operation", listOf("list", "add", "update", "delete")),
            "trip_id" to intField("Optional trip ID"), "item_id" to intField("Packing item ID"),
            "name" to stringField("Item name"), "category" to stringField("Clothes, Toiletries, Tech, Documents, or Other"),
            "packed" to booleanField("Whether this item is packed")))

        put(tool("manage_itinerary", "Manage a trip itinerary. operation=list/add/update/delete. add requires title, day and time; update/delete require item_id; update may set done. Delete requires confirmation.", listOf("operation"),
            "operation" to enumField("Operation", listOf("list", "add", "update", "delete")),
            "trip_id" to intField("Optional trip ID"), "item_id" to intField("Itinerary item ID"),
            "title" to stringField("Activity title"), "day" to stringField("Day label, e.g. Day 1"),
            "time" to stringField("Time, e.g. 10:00 AM"), "done" to booleanField("Whether the activity is completed")))

        put(tool("manage_journal", "Manage travel journal notes. operation=list optionally accepts query; add requires title, description and location; update/delete require note_id. Delete requires confirmation.", listOf("operation"),
            "operation" to enumField("Operation", listOf("list", "add", "update", "delete")),
            "query" to stringField("Words to search in title, description or location"), "note_id" to intField("Journal note ID"),
            "title" to stringField("Note title"), "description" to stringField("Note content"),
            "location" to stringField("Location"), "rating" to numberField("Rating from 0 to 5")))

        put(tool("manage_contacts", "Manage saved travel and emergency contacts. operation=list/add/update/delete. add requires name, phone and type; update/delete require contact_id. Delete requires confirmation.", listOf("operation"),
            "operation" to enumField("Operation", listOf("list", "add", "update", "delete")),
            "contact_id" to intField("Contact ID"), "name" to stringField("Contact name"),
            "phone" to stringField("Phone number"), "type" to enumField("Contact type", listOf("EMERGENCY", "HOTEL"))))

        put(tool("manage_settings", "Read or update app preferences. operation=get returns currency, global budget, theme and sort order; operation=update accepts currency, budget, theme and sort_order. Never access or change the API key.", listOf("operation"),
            "operation" to enumField("Operation", listOf("get", "update")), "currency" to enumField("Currency", listOf("EGP", "$", "€", "£", "¥")),
            "budget" to numberField("Positive global budget"), "theme" to enumField("Theme", listOf("System", "Light", "Dark")),
            "sort_order" to enumField("Sort option", listOf("Newest First", "Title A-Z", "Highest Rating"))))

        put(tool("tripcraft_actions", "Run an app-level action. export_trip_report shares a trip report; sync_flutter_project launches the linked Flutter app; navigate_to_tab opens a main tab; open_trip_itinerary opens a trip's itinerary; open_destination_in_maps opens a destination in Google Maps.", listOf("action"),
            "action" to enumField("Action", listOf("export_trip_report", "sync_flutter_project", "navigate_to_tab", "open_trip_itinerary", "open_destination_in_maps")),
            "trip_id" to intField("Optional trip ID for export, itinerary or Maps"),
            "destination" to stringField("Destination text for Maps when no trip_id is supplied"),
            "tab" to enumField("Screen", listOf("trips", "expenses", "packing", "journal", "contacts", "agent", "settings"))))
    }

    suspend fun execute(name: String, args: JSONObject): AgentToolExecution {
        return try {
            when (name) {
                "manage_trips" -> when (args.optString("operation").lowercase(Locale.ROOT)) {
                    "list" -> listTrips()
                    "create" -> createTrip(args)
                    "update" -> updateTrip(args)
                    "delete" -> deleteTrip(args)
                    else -> failure("Trip operation must be list, create, update, or delete.")
                }
                "manage_expenses" -> when (args.optString("operation").lowercase(Locale.ROOT)) {
                    "list" -> listExpenses(args)
                    "add" -> addExpense(args)
                    "update" -> updateExpense(args)
                    "delete" -> deleteExpense(args)
                    else -> failure("Expense operation must be list, add, update, or delete.")
                }
                "manage_packing" -> when (args.optString("operation").lowercase(Locale.ROOT)) {
                    "list" -> listPackingItems(args)
                    "add" -> addPackingItem(args)
                    "update" -> updatePackingItem(args)
                    "delete" -> deletePackingItem(args)
                    else -> failure("Packing operation must be list, add, update, or delete.")
                }
                "manage_itinerary" -> when (args.optString("operation").lowercase(Locale.ROOT)) {
                    "list" -> listItinerary(args)
                    "add" -> addItineraryItem(args)
                    "update" -> updateItineraryItem(args)
                    "delete" -> deleteItineraryItem(args)
                    else -> failure("Itinerary operation must be list, add, update, or delete.")
                }
                "manage_journal" -> when (args.optString("operation").lowercase(Locale.ROOT)) {
                    "list" -> listJournalNotes(args)
                    "add" -> addJournalNote(args)
                    "update" -> updateJournalNote(args)
                    "delete" -> deleteJournalNote(args)
                    else -> failure("Journal operation must be list, add, update, or delete.")
                }
                "manage_contacts" -> when (args.optString("operation").lowercase(Locale.ROOT)) {
                    "list" -> listContacts()
                    "add" -> addContact(args)
                    "update" -> updateContact(args)
                    "delete" -> deleteContact(args)
                    else -> failure("Contact operation must be list, add, update, or delete.")
                }
                "manage_settings" -> when (args.optString("operation").lowercase(Locale.ROOT)) {
                    "get" -> getSettings()
                    "update" -> updateSettings(args)
                    else -> failure("Settings operation must be get or update.")
                }
                "tripcraft_actions" -> when (args.optString("action").lowercase(Locale.ROOT)) {
                    "export_trip_report" -> exportTripReport(args)
                    "sync_flutter_project" -> syncFlutterProject()
                    "navigate_to_tab" -> navigateToTab(args)
                    "open_trip_itinerary" -> openTripItinerary(args)
                    "open_destination_in_maps" -> openDestinationInMaps(args)
                    else -> failure("Unknown TripCraft action.")
                }
                "list_trips" -> listTrips()
                "create_trip" -> createTrip(args)
                "update_trip" -> updateTrip(args)
                "delete_trip" -> deleteTrip(args)
                "list_expenses" -> listExpenses(args)
                "add_expense" -> addExpense(args)
                "update_expense" -> updateExpense(args)
                "delete_expense" -> deleteExpense(args)
                "list_packing_items" -> listPackingItems(args)
                "add_packing_item" -> addPackingItem(args)
                "update_packing_item" -> updatePackingItem(args)
                "delete_packing_item" -> deletePackingItem(args)
                "list_itinerary" -> listItinerary(args)
                "add_itinerary_item" -> addItineraryItem(args)
                "update_itinerary_item" -> updateItineraryItem(args)
                "delete_itinerary_item" -> deleteItineraryItem(args)
                "list_journal_notes" -> listJournalNotes(args)
                "add_journal_note" -> addJournalNote(args)
                "update_journal_note" -> updateJournalNote(args)
                "delete_journal_note" -> deleteJournalNote(args)
                "list_contacts" -> listContacts()
                "add_contact" -> addContact(args)
                "update_contact" -> updateContact(args)
                "delete_contact" -> deleteContact(args)
                "get_settings" -> getSettings()
                "update_settings" -> updateSettings(args)
                "export_trip_report" -> exportTripReport(args)
                "sync_flutter_project" -> syncFlutterProject()
                "navigate_to_tab" -> navigateToTab(args)
                else -> failure("Unknown tool: $name")
            }
        } catch (e: Exception) {
            failure("${e.localizedMessage ?: e.javaClass.simpleName}. No success was reported.")
        }
    }

    private suspend fun listTrips(): AgentToolExecution {
        val trips = db.tripDao().getAllTrips().firstOrNull().orEmpty()
        val data = JSONArray()
        trips.forEach { data.put(it.toJson()) }
        return success("list_trips", "Found ${trips.size} trip(s).", JSONObject().put("trips", data))
    }

    private suspend fun createTrip(a: JSONObject): AgentToolExecution {
        val title = requiredText(a, "title") ?: return failure("Trip title is required.")
        val destination = requiredText(a, "destination") ?: return failure("Trip destination is required.")
        val start = parseDate(a.optString("start_date")) ?: return failure("start_date must be YYYY-MM-DD.")
        val end = parseDate(a.optString("end_date")) ?: return failure("end_date must be YYYY-MM-DD.")
        if (end < start) return failure("Trip end date cannot be before its start date.")
        val id = db.tripDao().insertTrip(TripEntity(title = title, destination = destination, startDate = start, endDate = end)).toInt()
        val trip = db.tripDao().getTripById(id) ?: return failure("Trip insert returned ID $id, but the trip could not be read back.")
        prefs.updateSelectedTripId(trip.id)
        return success("create_trip", "Created trip '${trip.title}' to ${trip.destination}.", JSONObject().put("trip", trip.toJson()))
    }

    private suspend fun updateTrip(a: JSONObject): AgentToolExecution {
        val id = positiveId(a, "trip_id") ?: return failure("A valid trip_id is required.")
        val old = db.tripDao().getTripById(id) ?: return failure("Trip $id was not found.")
        val start = if (a.has("start_date")) parseDate(a.optString("start_date")) ?: return failure("start_date must be YYYY-MM-DD.") else old.startDate
        val end = if (a.has("end_date")) parseDate(a.optString("end_date")) ?: return failure("end_date must be YYYY-MM-DD.") else old.endDate
        if (end < start) return failure("Trip end date cannot be before its start date.")
        val updated = old.copy(
            title = optionalText(a, "title") ?: old.title,
            destination = optionalText(a, "destination") ?: old.destination,
            startDate = start,
            endDate = end
        )
        db.tripDao().updateTrip(updated)
        prefs.updateSelectedTripId(updated.id)
        return success("update_trip", "Updated trip '${updated.title}'.", JSONObject().put("trip", updated.toJson()))
    }

    private suspend fun deleteTrip(a: JSONObject): AgentToolExecution {
        val id = positiveId(a, "trip_id") ?: return failure("A valid trip_id is required.")
        val trip = db.tripDao().getTripById(id) ?: return failure("Trip $id was not found.")
        db.withTransaction {
            db.packingDao().deleteForTrip(id)
            db.itineraryDao().deleteForTrip(id)
            db.expenseDao().deleteForTrip(id)
            db.tripDao().deleteTrip(trip)
        }
        if ((prefs.selectedTripIdFlow.firstOrNull() ?: 0) == id) {
            val nextTripId = db.tripDao().getAllTrips().firstOrNull().orEmpty().firstOrNull()?.id ?: 0
            prefs.updateSelectedTripId(nextTripId)
        }
        return success("delete_trip", "Deleted trip '${trip.title}' and its itinerary, packing items and expenses.")
    }

    private suspend fun listExpenses(a: JSONObject): AgentToolExecution {
        val rows = if (positiveId(a, "trip_id") != null) {
            val trip = db.tripDao().getTripById(a.optInt("trip_id")) ?: return failure("Trip ${a.optInt("trip_id")} was not found.")
            prefs.updateSelectedTripId(trip.id)
            db.expenseDao().getExpensesForTrip(trip.id).firstOrNull().orEmpty()
        } else db.expenseDao().getAllExpenses().firstOrNull().orEmpty()
        val array = JSONArray()
        rows.forEach { array.put(it.toJson()) }
        return success("list_expenses", "Found ${rows.size} expense(s), total ${rows.sumOf { it.amount }}.", JSONObject().put("expenses", array).put("total", rows.sumOf { it.amount }))
    }

    private suspend fun addExpense(a: JSONObject): AgentToolExecution {
        val title = requiredText(a, "title") ?: return failure("Expense title is required.")
        val amount = a.optDouble("amount", Double.NaN)
        if (!amount.isFinite() || amount <= 0.0) return failure("Expense amount must be a positive number.")
        val trip = resolveTrip(a) ?: return failure(lastTripResolutionError)
        val category = optionalText(a, "category") ?: "Other"
        val entity = ExpenseEntity(tripId = trip.id, title = title, amount = amount, category = category)
        val id = db.expenseDao().insertExpense(entity).toInt()
        val saved = db.expenseDao().getExpensesForTrip(trip.id).firstOrNull().orEmpty().firstOrNull { it.id == id }
            ?: return failure("Expense insert returned ID $id, but it could not be read back.")
        return success("add_expense", "Added ${saved.title} (${saved.amount}) to '${trip.title}'.", JSONObject().put("expense", saved.toJson()))
    }

    private suspend fun updateExpense(a: JSONObject): AgentToolExecution {
        val id = positiveId(a, "expense_id") ?: return failure("A valid expense_id is required.")
        val old = db.expenseDao().getAllExpenses().firstOrNull().orEmpty().firstOrNull { it.id == id }
            ?: return failure("Expense $id was not found.")
        val amount = if (a.has("amount")) a.optDouble("amount", Double.NaN) else old.amount
        if (!amount.isFinite() || amount <= 0.0) return failure("Expense amount must be a positive number.")
        val updated = old.copy(
            title = optionalText(a, "title") ?: old.title,
            amount = amount,
            category = optionalText(a, "category") ?: old.category
        )
        db.expenseDao().updateExpense(updated)
        return success("update_expense", "Updated expense '${updated.title}'.", JSONObject().put("expense", updated.toJson()))
    }

    private suspend fun deleteExpense(a: JSONObject): AgentToolExecution {
        val id = positiveId(a, "expense_id") ?: return failure("A valid expense_id is required.")
        val old = db.expenseDao().getAllExpenses().firstOrNull().orEmpty().firstOrNull { it.id == id }
            ?: return failure("Expense $id was not found.")
        db.expenseDao().deleteExpense(old)
        return success("delete_expense", "Deleted expense '${old.title}'.")
    }

    private suspend fun listPackingItems(a: JSONObject): AgentToolExecution {
        val trip = resolveTrip(a) ?: return failure(lastTripResolutionError)
        val items = db.packingDao().getForTrip(trip.id)
        val array = JSONArray()
        items.forEach { array.put(it.toJson()) }
        return success("list_packing_items", "Found ${items.size} packing item(s) for '${trip.title}'.", JSONObject().put("items", array).put("trip", trip.toJson()))
    }

    private suspend fun addPackingItem(a: JSONObject): AgentToolExecution {
        val name = requiredText(a, "name") ?: return failure("Packing item name is required.")
        val trip = resolveTrip(a) ?: return failure(lastTripResolutionError)
        val category = optionalText(a, "category") ?: inferPackingCategory(name)
        val itemId = db.packingDao().insert(
            PackingItem(tripId = trip.id, name = name, category = category)
        ).toInt()
        val saved = db.packingDao().getForTrip(trip.id).firstOrNull { it.id == itemId }
            ?: return failure("Packing insert returned ID $itemId, but the item could not be read back.")
        return success("add_packing_item", "Added '$name' to '${trip.title}' packing list.", JSONObject().put("item", saved.toJson()))
    }

    private suspend fun updatePackingItem(a: JSONObject): AgentToolExecution {
        val id = positiveId(a, "item_id") ?: return failure("A valid item_id is required.")
        val trip = resolveTrip(a) ?: return failure(lastTripResolutionError)
        val old = db.packingDao().getForTrip(trip.id).firstOrNull { it.id == id }
            ?: return failure("Packing item $id was not found in trip '${trip.title}'.")
        val updated = old.copy(
            name = optionalText(a, "name") ?: old.name,
            category = optionalText(a, "category") ?: old.category,
            packed = if (a.has("packed")) a.optBoolean("packed") else old.packed
        )
        db.packingDao().update(updated)
        return success("update_packing_item", "Updated packing item '${updated.name}'.", JSONObject().put("item", updated.toJson()))
    }

    private suspend fun deletePackingItem(a: JSONObject): AgentToolExecution {
        val id = positiveId(a, "item_id") ?: return failure("A valid item_id is required.")
        val trip = resolveTrip(a) ?: return failure(lastTripResolutionError)
        val old = db.packingDao().getForTrip(trip.id).firstOrNull { it.id == id }
            ?: return failure("Packing item $id was not found in trip '${trip.title}'.")
        db.packingDao().delete(old)
        return success("delete_packing_item", "Removed '${old.name}' from the packing list.")
    }

    private suspend fun listItinerary(a: JSONObject): AgentToolExecution {
        val trip = resolveTrip(a) ?: return failure(lastTripResolutionError)
        val rows = db.itineraryDao().getForTrip(trip.id)
        val array = JSONArray()
        rows.forEach { array.put(it.toJson()) }
        return success("list_itinerary", "Found ${rows.size} itinerary item(s) for '${trip.title}'.", JSONObject().put("items", array).put("trip", trip.toJson()))
    }

    private suspend fun addItineraryItem(a: JSONObject): AgentToolExecution {
        val title = requiredText(a, "title") ?: return failure("Activity title is required.")
        val day = requiredText(a, "day") ?: return failure("Activity day is required.")
        val time = requiredText(a, "time") ?: return failure("Activity time is required.")
        val trip = resolveTrip(a) ?: return failure(lastTripResolutionError)
        val itemId = db.itineraryDao().insert(
            ItineraryItem(tripId = trip.id, day = day, time = time, title = title)
        ).toInt()
        val saved = db.itineraryDao().getForTrip(trip.id).firstOrNull { it.id == itemId }
            ?: return failure("Itinerary insert returned ID $itemId, but the activity could not be read back.")
        return success("add_itinerary_item", "Scheduled '$title' for ${saved.day} at ${saved.time}.", JSONObject().put("item", saved.toJson()))
    }

    private suspend fun updateItineraryItem(a: JSONObject): AgentToolExecution {
        val id = positiveId(a, "item_id") ?: return failure("A valid item_id is required.")
        val trip = resolveTrip(a) ?: return failure(lastTripResolutionError)
        val old = db.itineraryDao().getForTrip(trip.id).firstOrNull { it.id == id }
            ?: return failure("Itinerary item $id was not found in trip '${trip.title}'.")
        val updated = old.copy(
            title = optionalText(a, "title") ?: old.title,
            day = optionalText(a, "day") ?: old.day,
            time = optionalText(a, "time") ?: old.time,
            done = if (a.has("done")) a.optBoolean("done") else old.done
        )
        db.itineraryDao().update(updated)
        return success("update_itinerary_item", "Updated itinerary activity '${updated.title}'.", JSONObject().put("item", updated.toJson()))
    }

    private suspend fun deleteItineraryItem(a: JSONObject): AgentToolExecution {
        val id = positiveId(a, "item_id") ?: return failure("A valid item_id is required.")
        val trip = resolveTrip(a) ?: return failure(lastTripResolutionError)
        val old = db.itineraryDao().getForTrip(trip.id).firstOrNull { it.id == id }
            ?: return failure("Itinerary item $id was not found in trip '${trip.title}'.")
        db.itineraryDao().delete(old)
        return success("delete_itinerary_item", "Removed '${old.title}' from the itinerary.")
    }

    private suspend fun listJournalNotes(a: JSONObject): AgentToolExecution {
        val query = optionalText(a, "query")
        val all = db.journalNoteDao().getAllNotes().firstOrNull().orEmpty()
        val rows = if (query.isNullOrBlank()) all else all.filter {
            it.title.contains(query, true) || it.description.contains(query, true) || it.location.contains(query, true)
        }
        val array = JSONArray()
        rows.forEach { array.put(it.toJson()) }
        return success("list_journal_notes", "Found ${rows.size} journal note(s).", JSONObject().put("notes", array))
    }

    private suspend fun addJournalNote(a: JSONObject): AgentToolExecution {
        val title = requiredText(a, "title") ?: return failure("Journal note title is required.")
        val description = requiredText(a, "description") ?: return failure("Journal note content is required.")
        val location = requiredText(a, "location") ?: return failure("Journal note location is required.")
        val rating = if (a.has("rating")) a.optDouble("rating", 5.0).toFloat() else 5.0f
        if (rating !in 0.0f..5.0f) return failure("Journal rating must be between 0 and 5.")
        val id = db.journalNoteDao().insertNote(JournalNoteEntity(title = title, description = description, location = location, rating = rating)).toInt()
        val saved = db.journalNoteDao().getNoteById(id) ?: return failure("Journal note insert returned ID $id, but it could not be read back.")
        return success("add_journal_note", "Created journal note '${saved.title}'.", JSONObject().put("note", saved.toJson()))
    }

    private suspend fun updateJournalNote(a: JSONObject): AgentToolExecution {
        val id = positiveId(a, "note_id") ?: return failure("A valid note_id is required.")
        val old = db.journalNoteDao().getNoteById(id) ?: return failure("Journal note $id was not found.")
        val rating = if (a.has("rating")) a.optDouble("rating", old.rating.toDouble()).toFloat() else old.rating
        if (rating !in 0.0f..5.0f) return failure("Journal rating must be between 0 and 5.")
        val updated = old.copy(
            title = optionalText(a, "title") ?: old.title,
            description = optionalText(a, "description") ?: old.description,
            location = optionalText(a, "location") ?: old.location,
            rating = rating
        )
        db.journalNoteDao().updateNote(updated)
        return success("update_journal_note", "Updated journal note '${updated.title}'.", JSONObject().put("note", updated.toJson()))
    }

    private suspend fun deleteJournalNote(a: JSONObject): AgentToolExecution {
        val id = positiveId(a, "note_id") ?: return failure("A valid note_id is required.")
        val old = db.journalNoteDao().getNoteById(id) ?: return failure("Journal note $id was not found.")
        db.journalNoteDao().deleteNote(old)
        return success("delete_journal_note", "Deleted journal note '${old.title}'.")
    }

    private fun listContacts(): AgentToolExecution {
        val contacts = contactStorage.loadContacts()
        val array = JSONArray()
        contacts.forEach { array.put(it.toJson()) }
        return success("list_contacts", "Found ${contacts.size} saved contact(s).", JSONObject().put("contacts", array))
    }

    private fun addContact(a: JSONObject): AgentToolExecution {
        val name = requiredText(a, "name") ?: return failure("Contact name is required.")
        val phone = requiredText(a, "phone") ?: return failure("Phone number is required.")
        val type = parseContactType(a.optString("type")) ?: return failure("Contact type must be EMERGENCY or HOTEL.")
        val rows = contactStorage.loadContacts().toMutableList()
        val id = (rows.maxOfOrNull { it.id } ?: 0) + 1
        val contact = ContactItem(id = id, name = name, phone = phone, type = type)
        rows.add(contact)
        contactStorage.saveContacts(rows)
        return success("add_contact", "Saved contact '${contact.name}'.", JSONObject().put("contact", contact.toJson()))
    }

    private fun updateContact(a: JSONObject): AgentToolExecution {
        val id = positiveId(a, "contact_id") ?: return failure("A valid contact_id is required.")
        val rows = contactStorage.loadContacts().toMutableList()
        val index = rows.indexOfFirst { it.id == id }
        if (index < 0) return failure("Contact $id was not found.")
        val old = rows[index]
        val type = if (a.has("type")) parseContactType(a.optString("type")) ?: return failure("Contact type must be EMERGENCY or HOTEL.") else old.type
        val updated = old.copy(
            name = optionalText(a, "name") ?: old.name,
            phone = optionalText(a, "phone") ?: old.phone,
            type = type
        )
        rows[index] = updated
        contactStorage.saveContacts(rows)
        return success("update_contact", "Updated contact '${updated.name}'.", JSONObject().put("contact", updated.toJson()))
    }

    private fun deleteContact(a: JSONObject): AgentToolExecution {
        val id = positiveId(a, "contact_id") ?: return failure("A valid contact_id is required.")
        val rows = contactStorage.loadContacts().toMutableList()
        val old = rows.firstOrNull { it.id == id } ?: return failure("Contact $id was not found.")
        rows.removeAll { it.id == id }
        contactStorage.saveContacts(rows)
        return success("delete_contact", "Deleted contact '${old.name}'.")
    }

    private suspend fun getSettings(): AgentToolExecution {
        val data = JSONObject()
            .put("currency", prefs.currencyFlow.firstOrNull() ?: "EGP")
            .put("budget", prefs.budgetFlow.firstOrNull() ?: 1000.0)
            .put("theme", prefs.darkModeFlow.firstOrNull() ?: "System")
            .put("sort_order", prefs.sortOrderFlow.firstOrNull() ?: "Newest First")
        return success("get_settings", "Read TripCraft settings.", data)
    }

    private suspend fun updateSettings(a: JSONObject): AgentToolExecution {
        val currency = if (a.has("currency")) a.optString("currency").trim().takeIf {
            it in setOf("EGP", "$", "€", "£", "¥")
        } ?: return failure("Currency must be EGP, $, €, £, or ¥.") else null

        val budget = if (a.has("budget")) a.optDouble("budget", Double.NaN).takeIf {
            it.isFinite() && it > 0.0
        } ?: return failure("Budget must be a positive number.") else null

        val theme = if (a.has("theme")) a.optString("theme").trim().replaceFirstChar {
            it.uppercase(Locale.ROOT)
        }.takeIf { it in setOf("System", "Light", "Dark") }
            ?: return failure("Theme must be System, Light, or Dark.") else null

        val order = if (a.has("sort_order")) a.optString("sort_order").trim().takeIf {
            it in setOf("Newest First", "Title A-Z", "Highest Rating")
        } ?: return failure("Unsupported sort order.") else null

        if (currency == null && budget == null && theme == null && order == null) {
            return failure("No supported settings were supplied to update.")
        }

        currency?.let { prefs.updateCurrency(it) }
        budget?.let { prefs.updateBudget(it) }
        theme?.let { prefs.updateDarkMode(it) }
        order?.let { prefs.updateSortOrder(it) }
        return getSettingsWithAction()
    }

    private suspend fun getSettingsWithAction(): AgentToolExecution {
        val read = getSettings()
        return AgentToolExecution(read.result, AgentAction("update_settings", "Updated TripCraft preferences.", true))
    }

    private suspend fun exportTripReport(a: JSONObject): AgentToolExecution {
        val trip = resolveTrip(a) ?: return failure(lastTripResolutionError)
        val itinerary = db.itineraryDao().getForTrip(trip.id)
        val expenses = db.expenseDao().getExpensesForTrip(trip.id).firstOrNull().orEmpty()
        val packing = db.packingDao().getForTrip(trip.id)
        val notes = db.journalNoteDao().getAllNotes().firstOrNull().orEmpty()
        val currency = prefs.currencyFlow.firstOrNull() ?: "EGP"
        withContext(Dispatchers.Main) {
            TripExporter.exportTripReport(uiContext, trip, itinerary, expenses, packing, notes, currency)
        }
        return success("export_trip_report", "Opened Android sharing options for '${trip.title}' report.")
    }

    private suspend fun syncFlutterProject(): AgentToolExecution {
        val payload = FlutterBridgeManager.prepareFlutterSyncPayload(appContext)
        val launched = withContext(Dispatchers.Main) {
            FlutterBridgeManager.launchOutsideFlutterApp(appContext, payload)
        }
        if (!launched) {
            return failure("No installed app can handle the TripCraft Flutter deep link. The sync payload was prepared, but no app was launched.")
        }
        return success("sync_flutter_project", "Prepared TripCraft data and launched the linked Flutter app.")
    }

    private suspend fun openTripItinerary(a: JSONObject): AgentToolExecution {
        val trip = resolveTrip(a) ?: return failure(lastTripResolutionError)
        val launched = withContext(Dispatchers.Main) {
            try {
                uiContext.startActivity(Intent(uiContext, com.tripcraft.app.ItineraryActivity::class.java).apply {
                    putExtra("ID", trip.id)
                })
                true
            } catch (e: Exception) {
                false
            }
        }
        return if (launched) {
            success("open_trip_itinerary", "Opened the itinerary for '${trip.title}'.", JSONObject().put("trip_id", trip.id))
        } else failure("Could not open the itinerary screen. Check that ItineraryActivity is registered in AndroidManifest.xml.")
    }

    private suspend fun openDestinationInMaps(a: JSONObject): AgentToolExecution {
        val destination = if (positiveId(a, "trip_id") != null) {
            val trip = resolveTrip(a) ?: return failure(lastTripResolutionError)
            "${trip.destination}"
        } else {
            requiredText(a, "destination") ?: return failure("Provide a destination or trip_id to open in Maps.")
        }
        val launched = withContext(Dispatchers.Main) {
            try {
                val uri = Uri.parse("https://www.google.com/maps/search/?api=1&query=${Uri.encode(destination)}")
                uiContext.startActivity(Intent(Intent.ACTION_VIEW, uri))
                true
            } catch (e: Exception) {
                false
            }
        }
        return if (launched) success("open_destination_in_maps", "Opened Maps search for '$destination'.")
        else failure("No app is available to open this Maps link.")
    }

    private suspend fun navigateToTab(a: JSONObject): AgentToolExecution {
        val tab = requiredText(a, "tab")?.lowercase(Locale.ROOT) ?: return failure("A tab name is required.")
        val index = when (tab) {
            "trips" -> 0
            "expenses" -> 1
            "packing", "packing list" -> 2
            "journal", "travel journal" -> 3
            "contacts" -> 4
            "agent", "ai agent" -> 5
            "settings" -> 6
            else -> return failure("Unknown screen '$tab'.")
        }
        if (onNavigateToTab == null) return failure("Navigation is not connected to the main TripCraft screen.")
        withContext(Dispatchers.Main) { onNavigateToTab.invoke(index) }
        return success("navigate_to_tab", "Navigated to the $tab screen.")
    }

    private var lastTripResolutionError: String = "No trip could be selected."

    private suspend fun resolveTrip(a: JSONObject): TripEntity? {
        val explicitId = positiveId(a, "trip_id")
        if (explicitId != null) {
            val found = db.tripDao().getTripById(explicitId)
            lastTripResolutionError = if (found == null) "Trip $explicitId was not found." else ""
            if (found != null) prefs.updateSelectedTripId(found.id)
            return found
        }
        val trips = db.tripDao().getAllTrips().firstOrNull().orEmpty()
        return when (trips.size) {
            0 -> {
                lastTripResolutionError = "There are no trips yet. Create a trip first, then retry."
                null
            }
            1 -> trips.first().also {
                lastTripResolutionError = ""
                prefs.updateSelectedTripId(it.id)
            }
            else -> {
                lastTripResolutionError = "There are ${trips.size} trips. List trips and ask the user which trip to use, then retry with its trip_id."
                null
            }
        }
    }

    private fun success(tool: String, description: String, data: JSONObject = JSONObject()): AgentToolExecution {
        val result = JSONObject().put("success", true).put("message", description).put("data", data)
        return AgentToolExecution(result, AgentAction(tool, description, true))
    }

    private fun failure(message: String): AgentToolExecution = AgentToolExecution(
        JSONObject().put("success", false).put("error", message)
    )

    private fun parseDate(value: String): Long? = try {
        val format = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
        format.parse(value.trim())?.time
    } catch (_: Exception) { null }

    private fun requiredText(a: JSONObject, key: String): String? = optionalText(a, key)?.takeIf { it.isNotBlank() }
    private fun optionalText(a: JSONObject, key: String): String? = if (a.has(key) && !a.isNull(key)) a.optString(key).trim().takeIf { it.isNotEmpty() } else null
    private fun positiveId(a: JSONObject, key: String): Int? = a.optInt(key, 0).takeIf { it > 0 }
    private fun parseContactType(value: String): ContactType? = when (value.trim().uppercase(Locale.ROOT)) {
        "EMERGENCY" -> ContactType.EMERGENCY
        "HOTEL" -> ContactType.HOTEL
        else -> null
    }

    private fun inferPackingCategory(name: String): String {
        val text = name.lowercase(Locale.ROOT)
        return when {
            listOf("shirt", "jacket", "shoes", "jeans", "socks", "clothes").any { text.contains(it) } -> "Clothes"
            listOf("toothbrush", "soap", "shampoo", "toiletries").any { text.contains(it) } -> "Toiletries"
            listOf("charger", "phone", "camera", "laptop", "adapter").any { text.contains(it) } -> "Tech"
            listOf("passport", "ticket", "visa", "document").any { text.contains(it) } -> "Documents"
            else -> "Other"
        }
    }

    private fun TripEntity.toJson() = JSONObject()
        .put("id", id).put("title", title).put("destination", destination)
        .put("start_date", dateString(startDate)).put("end_date", dateString(endDate))

    private fun ExpenseEntity.toJson() = JSONObject()
        .put("id", id).put("trip_id", tripId).put("title", title)
        .put("amount", amount).put("category", category).put("date", dateString(date))

    private fun PackingItem.toJson() = JSONObject()
        .put("id", id).put("trip_id", tripId).put("name", name).put("category", category).put("packed", packed)

    private fun ItineraryItem.toJson() = JSONObject()
        .put("id", id).put("trip_id", tripId).put("day", day).put("time", time).put("title", title).put("done", done)

    private fun JournalNoteEntity.toJson() = JSONObject()
        .put("id", id).put("title", title).put("description", description).put("location", location)
        .put("rating", rating).put("created_at", dateString(createdAt))

    private fun ContactItem.toJson() = JSONObject()
        .put("id", id).put("name", name).put("phone", phone).put("type", type.name)

    private fun dateString(time: Long): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(time))

    private fun tool(
        name: String,
        description: String,
        required: List<String> = emptyList(),
        vararg fields: Pair<String, JSONObject>
    ): JSONObject {
        val properties = JSONObject()
        fields.forEach { (key, value) -> properties.put(key, value) }
        val schema = JSONObject().put("type", "object").put("properties", properties)
        if (required.isNotEmpty()) schema.put("required", JSONArray(required))
        return JSONObject()
            .put("type", "function")
            .put("name", name)
            .put("description", description)
            .put("parameters", schema)
    }

    private fun stringField(description: String) = JSONObject().put("type", "string").put("description", description)
    private fun enumField(description: String, values: List<String>) = JSONObject()
        .put("type", "string").put("description", description).put("enum", JSONArray(values))
    private fun intField(description: String) = JSONObject().put("type", "integer").put("description", description)
    private fun numberField(description: String) = JSONObject().put("type", "number").put("description", description)
    private fun booleanField(description: String) = JSONObject().put("type", "boolean").put("description", description)
}
