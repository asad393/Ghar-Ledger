package com.gharledger.app.sync

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** The three public identifiers needed to connect to a Firebase project. Not passwords. */
data class FirebaseConfig(val apiKey: String, val appId: String, val projectId: String) {
    val isValid: Boolean
        get() = apiKey.isNotBlank() && appId.isNotBlank() && projectId.isNotBlank() && appId.contains(":")
}

object FirebaseConfigParser {
    /**
     * Reads the google-services.json file downloaded from the Firebase console.
     * Picks the Android client matching [packageName], otherwise the first client.
     */
    fun parseGoogleServicesJson(text: String, packageName: String): FirebaseConfig? {
        return try {
            val root = Json.parseToJsonElement(text) as? JsonObject ?: return null
            val projectId = (root["project_info"] as? JsonObject)?.str("project_id") ?: return null
            val clients = (root["client"] as? JsonArray)?.mapNotNull { it as? JsonObject } ?: return null
            val client = clients.firstOrNull { c ->
                val info = c["client_info"] as? JsonObject
                val android = info?.get("android_client_info") as? JsonObject
                android?.str("package_name") == packageName
            } ?: clients.firstOrNull() ?: return null
            val appId = (client["client_info"] as? JsonObject)?.str("mobilesdk_app_id") ?: return null
            val apiKey = ((client["api_key"] as? JsonArray)?.firstOrNull() as? JsonObject)?.str("current_key") ?: return null
            FirebaseConfig(apiKey.trim(), appId.trim(), projectId.trim()).takeIf { it.isValid }
        } catch (e: Exception) {
            null
        }
    }

    /** Package name inside google-services.json, to warn if it doesn't match the app. */
    fun packageNames(text: String): List<String> = try {
        val root = Json.parseToJsonElement(text) as? JsonObject
        (root?.get("client") as? JsonArray)?.mapNotNull { c ->
            (((c as? JsonObject)?.get("client_info") as? JsonObject)?.get("android_client_info") as? JsonObject)
                ?.str("package_name")
        } ?: emptyList()
    } catch (e: Exception) {
        emptyList()
    }

    private fun JsonObject.str(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull
}
