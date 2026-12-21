import 'dart:convert';

import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:tripcraft_flutter_outside/main.dart';

void main() {
  const channel = MethodChannel('com.tripcraft.app/flutter_bridge');

  const testPayload = <String, dynamic>{
    'schemaVersion': 1,
    'hasTrip': true,
    'tripId': 7,
    'title': 'Paris Trip',
    'destination': 'Paris',
    'startDate': 1767225600000,
    'endDate': 1767398400000,
    'itineraryItems': [
      {
        'id': 1,
        'day': 'Day 1',
        'time': '10:00 AM',
        'title': 'Eiffel Tower',
        'done': false,
      },
    ],
    'packingItems': [
      {
        'id': 1,
        'name': 'Passport',
        'category': 'Documents',
        'packed': true,
      },
    ],
    'expenses': [
      {
        'id': 1,
        'title': 'Dinner',
        'amount': 50.0,
        'category': 'Food',
        'date': 1767225600000,
      },
    ],
  };

  tearDown(() {
    TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger
        .setMockMethodCallHandler(channel, null);
  });

  testWidgets('receives and displays trip, itinerary, packing and expenses',
      (tester) async {
    TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger
        .setMockMethodCallHandler(channel, (call) async {
      if (call.method == 'getTripCraftData') {
        return jsonEncode(testPayload);
      }
      return null;
    });

    await tester.pumpWidget(
      const MaterialApp(home: FlutterBridgeHomeScreen()),
    );
    await tester.pumpAndSettle();

    expect(find.text('Paris Trip'), findsOneWidget);
    expect(find.text('Paris'), findsOneWidget);
    expect(find.text('Itinerary'), findsOneWidget);
    expect(find.text('Eiffel Tower'), findsOneWidget);
    expect(find.text('Packing list'), findsOneWidget);
    expect(find.text('Passport'), findsOneWidget);
    expect(find.text('Expenses'), findsOneWidget);
    expect(find.text('Dinner'), findsOneWidget);
  });
}
