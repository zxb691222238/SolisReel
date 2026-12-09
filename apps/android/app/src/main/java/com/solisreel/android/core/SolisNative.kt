package com.solisreel.android.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

object SolisNative {
    init {
        System.loadLibrary("solis_android_jni")
    }

    external fun nativeInit(storePath: String): String

    external fun nativeCall(method: String, payloadJson: String): String

    external fun nativeStartNodeBridge(scriptPath: String, port: Int, dataDir: String): Boolean

    suspend fun initCore(storePath: String) = withContext(Dispatchers.IO) {
        val raw = nativeInit(storePath)
        val json = JSONObject(raw)
        if (!json.optBoolean("ok", false)) {
            val error = json.optString("error", "Failed to initialize Solis core")
            throw IllegalStateException(error)
        }
    }

    suspend fun call(method: String, payload: JSONObject = JSONObject()): Any? =
        withContext(Dispatchers.IO) {
            val raw = nativeCall(method, payload.toString())
            val json = JSONObject(raw)
            if (!json.optBoolean("ok", false)) {
                val error = json.optString("error", "Native call failed: $method")
                throw IllegalStateException(error)
            }
            if (json.has("data") && !json.isNull("data")) {
                json.get("data")
            } else {
                null
            }
        }
}
