package com.example.tripcraft_flutter_outside

import android.content.Intent
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.MethodChannel

class MainActivity : FlutterActivity() {

    private var bridgeChannel: MethodChannel? = null
    private var latestTripCraftPayload: String? = null

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)

        latestTripCraftPayload = intent?.getStringExtra(EXTRA_TRIPCRAFT_DATA)

        bridgeChannel = MethodChannel(
            flutterEngine.dartExecutor.binaryMessenger,
            CHANNEL_NAME
        ).also { channel ->
            channel.setMethodCallHandler { call, result ->
                when (call.method) {
                    "getTripCraftData" -> {
                        val payload = latestTripCraftPayload
                            ?: intent?.getStringExtra(EXTRA_TRIPCRAFT_DATA)

                        if (payload.isNullOrBlank()) {
                            result.error(
                                "NO_TRIP_DATA",
                                "No trip data was received. Open this Flutter app using Sync from the native TripCraft app.",
                                null
                            )
                        } else {
                            result.success(payload)
                        }
                    }

                    else -> result.notImplemented()
                }
            }
        }
    }

    /** Receives another sync while the Flutter application is already running. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)

        val payload = intent.getStringExtra(EXTRA_TRIPCRAFT_DATA)
        if (!payload.isNullOrBlank()) {
            latestTripCraftPayload = payload
            bridgeChannel?.invokeMethod("tripCraftDataUpdated", payload)
        }
    }

    companion object {
        private const val CHANNEL_NAME = "com.tripcraft.app/flutter_bridge"
        private const val EXTRA_TRIPCRAFT_DATA = "tripcraft_data"
    }
}
