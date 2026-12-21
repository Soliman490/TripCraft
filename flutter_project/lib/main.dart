import 'dart:convert';

import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

const MethodChannel tripCraftBridgeChannel =
    MethodChannel('com.tripcraft.app/flutter_bridge');

void main() {
  runApp(const TripCraftFlutterApp());
}

class TripCraftFlutterApp extends StatelessWidget {
  const TripCraftFlutterApp({super.key});

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: 'TripCraft Flutter',
      theme: ThemeData(
        colorScheme: ColorScheme.fromSeed(seedColor: const Color(0xFF18A999)),
        useMaterial3: true,
      ),
      home: const FlutterBridgeHomeScreen(),
    );
  }
}

class FlutterBridgeHomeScreen extends StatefulWidget {
  const FlutterBridgeHomeScreen({super.key});

  @override
  State<FlutterBridgeHomeScreen> createState() =>
      _FlutterBridgeHomeScreenState();
}

class _FlutterBridgeHomeScreenState extends State<FlutterBridgeHomeScreen> {
  Map<String, dynamic>? _payload;
  String? _errorMessage;
  bool _isLoading = false;

  @override
  void initState() {
    super.initState();

    // Handles a new sync while this Flutter app is already open.
    tripCraftBridgeChannel.setMethodCallHandler((call) async {
      if (call.method == 'tripCraftDataUpdated' && call.arguments is String) {
        _applyPayload(call.arguments as String);
      }
    });

    // Handles the payload attached to the Intent that initially launched Flutter.
    _fetchTripCraftData();
  }

  @override
  void dispose() {
    tripCraftBridgeChannel.setMethodCallHandler(null);
    super.dispose();
  }

  Future<void> _fetchTripCraftData() async {
    if (mounted) {
      setState(() {
        _isLoading = true;
        _errorMessage = null;
      });
    }

    try {
      final result = await tripCraftBridgeChannel.invokeMethod<String>(
        'getTripCraftData',
      );

      if (result == null || result.trim().isEmpty) {
        throw const FormatException('The native app returned an empty payload.');
      }
      _applyPayload(result);
    } on PlatformException catch (error) {
      if (!mounted) return;
      setState(() {
        _errorMessage = error.message ?? 'Could not receive data from TripCraft.';
      });
    } on MissingPluginException {
      if (!mounted) return;
      setState(() {
        _errorMessage =
            'The native Flutter bridge is not configured. Check the Flutter Android MainActivity.';
      });
    } on FormatException catch (error) {
      if (!mounted) return;
      setState(() {
        _errorMessage = 'TripCraft sent invalid JSON: ${error.message}';
      });
    } catch (error) {
      if (!mounted) return;
      setState(() {
        _errorMessage = 'Could not load TripCraft data: $error';
      });
    } finally {
      if (mounted) {
        setState(() {
          _isLoading = false;
        });
      }
    }
  }

  void _applyPayload(String rawJson) {
    try {
      final decoded = jsonDecode(rawJson);
      if (decoded is! Map) {
        throw const FormatException('Expected a JSON object.');
      }
      final parsed = Map<String, dynamic>.from(decoded);
      if (!mounted) return;
      setState(() {
        _payload = parsed;
        _errorMessage = null;
      });
    } catch (error) {
      if (!mounted) return;
      setState(() {
        _errorMessage = 'Could not parse trip data: $error';
      });
    }
  }

  List<Map<String, dynamic>> _items(String key) {
    final value = _payload?[key];
    if (value is! List) return const [];
    return value
        .whereType<Map>()
        .map((item) => Map<String, dynamic>.from(item))
        .toList();
  }

  String _dateText(dynamic value) {
    if (value is! num) return 'Not set';
    final date = DateTime.fromMillisecondsSinceEpoch(value.toInt()).toLocal();
    final month = date.month.toString().padLeft(2, '0');
    final day = date.day.toString().padLeft(2, '0');
    return '${date.year}-$month-$day';
  }

  @override
  Widget build(BuildContext context) {
    final hasTrip = _payload?['hasTrip'] == true;

    return Scaffold(
      appBar: AppBar(
        title: const Text('TripCraft - Flutter Companion'),
        backgroundColor: const Color(0xFF17243A),
        foregroundColor: Colors.white,
      ),
      body: RefreshIndicator(
        onRefresh: _fetchTripCraftData,
        child: SingleChildScrollView(
          physics: const AlwaysScrollableScrollPhysics(),
          padding: const EdgeInsets.all(16),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
            Card(
              color: const Color(0xFFFFF3E4),
              child: const Padding(
                padding: EdgeInsets.all(16),
                child: Text(
                  'This is a separate Flutter application. Use Sync & Launch in the native TripCraft app to transfer the selected trip.',
                ),
              ),
            ),
            const SizedBox(height: 12),
            FilledButton.icon(
              onPressed: _isLoading ? null : _fetchTripCraftData,
              icon: const Icon(Icons.sync),
              label: Text(_isLoading ? 'Receiving data...' : 'Fetch Native TripCraft Data'),
              style: FilledButton.styleFrom(
                backgroundColor: const Color(0xFF18A999),
                foregroundColor: Colors.white,
              ),
            ),
            if (_isLoading) ...[
              const SizedBox(height: 16),
              const Center(child: CircularProgressIndicator()),
            ],
            if (_errorMessage != null) ...[
              const SizedBox(height: 16),
              Card(
                color: Theme.of(context).colorScheme.errorContainer,
                child: Padding(
                  padding: const EdgeInsets.all(12),
                  child: Text(_errorMessage!),
                ),
              ),
            ],
            if (_payload != null && !hasTrip) ...[
              const SizedBox(height: 16),
              const Card(
                child: Padding(
                  padding: EdgeInsets.all(16),
                  child: Text('No trips were found in the native TripCraft app.'),
                ),
              ),
            ],
            if (_payload != null && hasTrip) ...[
              const SizedBox(height: 16),
              _buildTripCard(),
              _buildSection(
                title: 'Itinerary',
                icon: Icons.calendar_month,
                items: _items('itineraryItems'),
                emptyMessage: 'No itinerary activities for this trip.',
                itemBuilder: (item) => ListTile(
                  contentPadding: EdgeInsets.zero,
                  leading: Icon(
                    item['done'] == true
                        ? Icons.check_circle
                        : Icons.radio_button_unchecked,
                  ),
                  title: Text(_string(item['title'], 'Untitled activity')),
                  subtitle: Text(
                    '${_string(item['day'], 'Day')} · ${_string(item['time'], 'Time not set')}',
                  ),
                ),
              ),
              _buildSection(
                title: 'Packing list',
                icon: Icons.backpack_outlined,
                items: _items('packingItems'),
                emptyMessage: 'No packing items for this trip.',
                itemBuilder: (item) => CheckboxListTile(
                  contentPadding: EdgeInsets.zero,
                  value: item['packed'] == true,
                  onChanged: null,
                  title: Text(_string(item['name'], 'Unnamed item')),
                  subtitle: Text(_string(item['category'], 'Other')),
                  controlAffinity: ListTileControlAffinity.leading,
                ),
              ),
              _buildSection(
                title: 'Expenses',
                icon: Icons.account_balance_wallet_outlined,
                items: _items('expenses'),
                emptyMessage: 'No expenses for this trip.',
                itemBuilder: (item) => ListTile(
                  contentPadding: EdgeInsets.zero,
                  title: Text(_string(item['title'], 'Untitled expense')),
                  subtitle: Text(_string(item['category'], 'Other')),
                  trailing: Text(_amount(item['amount'])),
                ),
              ),
            ],
            if (_payload == null && _errorMessage == null && !_isLoading) ...[
              const SizedBox(height: 24),
              const Center(
                child: Text(
                  'No trip data received yet. Launch this app from the native TripCraft app using Sync & Launch.',
                  textAlign: TextAlign.center,
                ),
              ),
            ],
            ],
          ),
        ),
      ),
    );
  }

  Widget _buildTripCard() {
    final title = _string(_payload?['title'], 'Trip');
    final destination = _string(_payload?['destination'], 'Destination not set');

    return Card(
      child: Padding(
        padding: const EdgeInsets.all(16),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Text(title, style: Theme.of(context).textTheme.titleLarge),
            const SizedBox(height: 6),
            Text(destination),
            const SizedBox(height: 8),
            Text(
              '${_dateText(_payload?['startDate'])}  –  ${_dateText(_payload?['endDate'])}',
              style: Theme.of(context).textTheme.bodySmall,
            ),
            Text('Trip ID: ${_payload?['tripId'] ?? '-'}'),
          ],
        ),
      ),
    );
  }

  Widget _buildSection({
    required String title,
    required IconData icon,
    required List<Map<String, dynamic>> items,
    required String emptyMessage,
    required Widget Function(Map<String, dynamic>) itemBuilder,
  }) {
    return Card(
      margin: const EdgeInsets.only(top: 12),
      child: Padding(
        padding: const EdgeInsets.fromLTRB(16, 12, 16, 8),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Row(
              children: [
                Icon(icon),
                const SizedBox(width: 8),
                Text(title, style: Theme.of(context).textTheme.titleMedium),
                const Spacer(),
                Text('${items.length}'),
              ],
            ),
            const Divider(),
            if (items.isEmpty)
              Padding(
                padding: const EdgeInsets.symmetric(vertical: 12),
                child: Text(emptyMessage),
              )
            else
              ...items.map(itemBuilder),
          ],
        ),
      ),
    );
  }

  String _string(dynamic value, String fallback) {
    if (value == null || value.toString().trim().isEmpty) return fallback;
    return value.toString();
  }

  String _amount(dynamic value) {
    if (value is num) return value.toStringAsFixed(2);
    return _string(value, '0.00');
  }
}
