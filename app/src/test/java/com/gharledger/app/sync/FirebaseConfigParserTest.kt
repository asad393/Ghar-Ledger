package com.gharledger.app.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FirebaseConfigParserTest {
    // Shape of a real google-services.json with made-up values.
    private val json = """
        {
          "project_info": { "project_number": "123", "project_id": "ghar-ledger-test", "storage_bucket": "x" },
          "client": [
            {
              "client_info": {
                "mobilesdk_app_id": "1:111:android:other",
                "android_client_info": { "package_name": "com.other.app" }
              },
              "api_key": [ { "current_key": "KEY-OTHER" } ]
            },
            {
              "client_info": {
                "mobilesdk_app_id": "1:123:android:abc",
                "android_client_info": { "package_name": "com.gharledger.app" }
              },
              "oauth_client": [],
              "api_key": [ { "current_key": "AIzaTestKey" } ]
            }
          ],
          "configuration_version": "1"
        }
    """.trimIndent()

    @Test fun picksMatchingPackage() {
        val cfg = FirebaseConfigParser.parseGoogleServicesJson(json, "com.gharledger.app")
        assertEquals(FirebaseConfig("AIzaTestKey", "1:123:android:abc", "ghar-ledger-test"), cfg)
        assertTrue(cfg!!.isValid)
    }

    @Test fun listsPackageNames() {
        assertEquals(listOf("com.other.app", "com.gharledger.app"), FirebaseConfigParser.packageNames(json))
    }

    @Test fun rejectsGarbage() {
        assertNull(FirebaseConfigParser.parseGoogleServicesJson("not json", "com.gharledger.app"))
        assertNull(FirebaseConfigParser.parseGoogleServicesJson("{}", "com.gharledger.app"))
    }

    @Test fun validation() {
        assertFalse(FirebaseConfig("", "1:2:android:3", "p").isValid)
        assertFalse(FirebaseConfig("k", "noColon", "p").isValid)
        assertTrue(FirebaseConfig("k", "1:2:android:3", "p").isValid)
    }
}
