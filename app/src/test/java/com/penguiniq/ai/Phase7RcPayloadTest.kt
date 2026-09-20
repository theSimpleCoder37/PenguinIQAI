package com.penguiniq.ai

import com.penguiniq.ai.net.AssetTextReader
import com.penguiniq.ai.net.WirePayload
import com.penguiniq.ai.net.bundledPayload
import com.penguiniq.ai.net.containsSecretMaterial
import com.penguiniq.ai.net.remoteJson
import com.penguiniq.ai.net.validateWirePayload
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File

/**
 * Phase 7 §9-B — Firebase console payload self-check.
 *
 * Builds the exact `penguiniq_config_v1` value from the bundled assets
 * (byte-identical prompts + sha256, default providers/flags) with
 * configVersion "rc-v1", validates it, secret-scans it, and prints the
 * exact JSON the user must paste into the console (captured from test
 * stdout between RC_PAYLOAD_JSON_BEGIN/END).
 */
class Phase7RcPayloadTest {
    @Test
    fun rc_payload_valid_and_printed() {
        val reader = AssetTextReader { path ->
            File("src/main/assets/$path").takeIf { it.exists() }?.readText()
        }
        val rc: WirePayload = bundledPayload(reader).copy(
            configVersion = "rc-v1",
            minAppVersionCode = 1,
            fetchedAtMs = 0L,
        )
        assertNull(validateWirePayload(rc))
        assertFalse(rc.containsSecretMaterial())
        println("RC_PAYLOAD_JSON_BEGIN")
        println(remoteJson.encodeToString(rc))
        println("RC_PAYLOAD_JSON_END")
    }
}
