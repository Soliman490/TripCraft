# TripCraft - Outside Flutter Project Integration

This directory contains the outside Flutter application configured to communicate with the native **TripCraft** Android app.

## Communication Architecture

1. **MethodChannel**: Named `com.tripcraft.app/flutter_bridge` for bidirectional data synchronization between Kotlin and Dart.
2. **Deep Link Intent Scheme**: `tripcraft://flutter_bridge` allows TripCraft Native Android to launch the outside Flutter app with serialized JSON payload (`tripcraft_data`).
3. **Data Schemas**:
   - `tripId`, `title`, `destination`, `startDate`, `endDate`
   - `packingItems` array
   - `expenses` array

## Running the Outside Flutter Project

```bash
cd flutter_project
flutter pub get
flutter run
```
