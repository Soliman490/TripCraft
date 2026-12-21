package com.tripcraft.app

import com.tripcraft.app.features.trips.TripEntity
import com.tripcraft.app.features.trips.TripRepository
import com.tripcraft.app.features.trips.TripViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
class TripViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var repository: TripRepository
    private lateinit var viewModel: TripViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        repository = mock(TripRepository::class.java)

        val initialTrips = listOf(
            TripEntity(id = 1, title = "Paris Vacation", destination = "Paris", startDate = 1000L, endDate = 2000L),
            TripEntity(id = 2, title = "Tokyo Tour", destination = "Tokyo", startDate = 3000L, endDate = 4000L)
        )
        whenever(repository.allTrips).thenReturn(flowOf(initialTrips))

        viewModel = TripViewModel(repository)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun testAllTripsFlowEmitsCorrectData() = runTest(testDispatcher) {
        backgroundScope.launch { viewModel.allTrips.collect {} }
        val trips = viewModel.allTrips.value
        assertEquals(2, trips.size)
        assertEquals("Paris Vacation", trips[0].title)
        assertEquals("Tokyo Tour", trips[1].title)
    }

    @Test
    fun testInsertTripCallsRepository() = runTest(testDispatcher) {
        val newTrip = TripEntity(id = 3, title = "Cairo Trip", destination = "Cairo", startDate = 5000L, endDate = 6000L)
        viewModel.insertTrip(newTrip)
        verify(repository).insertTrip(newTrip)
    }

    @Test
    fun testUpdateTripCallsRepository() = runTest(testDispatcher) {
        val updatedTrip = TripEntity(id = 1, title = "Paris Updated", destination = "Paris", startDate = 1000L, endDate = 2000L)
        viewModel.updateTrip(updatedTrip)
        verify(repository).updateTrip(updatedTrip)
    }

    @Test
    fun testDeleteTripCallsRepository() = runTest(testDispatcher) {
        val tripToDelete = TripEntity(id = 2, title = "Tokyo Tour", destination = "Tokyo", startDate = 3000L, endDate = 4000L)
        viewModel.deleteTrip(tripToDelete)
        verify(repository).deleteTrip(tripToDelete)
    }
}
