package com.tripcraft.app.features.trips

import kotlinx.coroutines.flow.Flow

open class TripRepository(private val tripDao: TripDao) {

    open val allTrips: Flow<List<TripEntity>> get() = tripDao.getAllTrips()

    open suspend fun insertTrip(trip: TripEntity) {
        tripDao.insertTrip(trip)
    }

    open suspend fun updateTrip(trip: TripEntity) {
        tripDao.updateTrip(trip)
    }

    open suspend fun deleteTrip(trip: TripEntity) {
        tripDao.deleteTrip(trip)
    }

    open suspend fun getTripById(tripId: Int): TripEntity? {
        return tripDao.getTripById(tripId)
    }
}
