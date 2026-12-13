package io.github.wiseminds.device_integrity_check.emulator

import android.os.Build
import io.github.wiseminds.device_integrity_check.util.SystemProperties

/**
 * Detects whether the app is running on an emulator.
 *
 * The 0.x implementation was twelve OR'd clauses built around fingerprints
 * from around 2019. Measured against a current Android Studio AVD, eleven of
 * the twelve were false: the fingerprint tests required `sdk_gphone_` with a
 * trailing underscore and `:user/release-keys`, while a current image reports
 * `sdk_gphone16k_arm64` and `dev-keys`.
 *
 * 1.0.0 fixed that but went too far the other way: it joined seven `Build`
 * fields into one string and searched it for short fragments such as `nox`,
 * `vbox` and `emulator`. A real device whose codename or build ID happened to
 * contain one of those was reported as an emulator. Each hint is now matched
 * against the field it actually appears in, and only as strictly as needed.
 *
 * Chromebooks (`ro.hardware=cheets`, ARC++) are real hardware run by a real
 * user and are no longer reported as emulators.
 */
object EmulatorDetector {

    /** The `Build` fields this detector reads, so tests can supply them. */
    internal data class BuildInfo(
        val fingerprint: String,
        val model: String,
        val product: String,
        val device: String,
        val manufacturer: String,
        val brand: String,
        val hardware: String,
    )

    /** `ro.hardware` / `Build.HARDWARE` prefixes used by emulator kernels. */
    private val EMULATOR_HARDWARE = listOf(
        "goldfish",   // original QEMU-based emulator
        "ranchu",     // current Android emulator
        "vbox86",     // Genymotion / VirtualBox
    )

    /**
     * Substrings of `FINGERPRINT`, `PRODUCT` or `MODEL` that only Google's
     * emulator images use. Long and specific enough to match anywhere.
     */
    private val GOOGLE_EMULATOR_HINTS = listOf(
        "sdk_gphone",  // sdk_gphone_x86, sdk_gphone64_arm64, sdk_gphone16k_arm64
        "google_sdk",
        "sdk_google",
        "android sdk built for",
    )

    /** `Build.MANUFACTURER` values of third-party emulators, matched exactly. */
    private val EMULATOR_MANUFACTURERS = setOf(
        "genymotion",
        "bluestacks",
        "nox",
        "droid4x",
    )

    /**
     * `PRODUCT` / `DEVICE` prefixes of third-party emulators. Matched as a
     * prefix only, never as a substring.
     */
    private val EMULATOR_PRODUCT_PREFIXES = listOf(
        "nox",
        "vbox86p",
        "droid4x",
        "bluestacks",
    )

    fun isEmulator(): Boolean = isEmulator(
        props = SystemProperties::get,
        build = BuildInfo(
            fingerprint = Build.FINGERPRINT.orEmpty(),
            model = Build.MODEL.orEmpty(),
            product = Build.PRODUCT.orEmpty(),
            device = Build.DEVICE.orEmpty(),
            manufacturer = Build.MANUFACTURER.orEmpty(),
            brand = Build.BRAND.orEmpty(),
            hardware = Build.HARDWARE.orEmpty(),
        ),
    )

    /**
     * The decision itself, free of Android statics.
     *
     * [props] reads a system property and returns `""` when it is unset.
     */
    internal fun isEmulator(props: (String) -> String, build: BuildInfo): Boolean =
        hasEmulatorProperty(props) ||
            hasEmulatorHardware(build) ||
            hasEmulatorBuildIdentifier(build)

    /**
     * Properties the emulator sets explicitly. Checked first: they are the
     * strongest signals and the cheapest to read.
     */
    private fun hasEmulatorProperty(props: (String) -> String): Boolean =
        props("ro.kernel.qemu") == "1" ||
            props("ro.boot.qemu") == "1" ||
            props("ro.build.characteristics").contains("emulator") ||
            props("ro.hardware.virtual_device").isNotEmpty()

    private fun hasEmulatorHardware(build: BuildInfo): Boolean {
        val hardware = build.hardware.lowercase()
        return EMULATOR_HARDWARE.any { hardware.startsWith(it) }
    }

    private fun hasEmulatorBuildIdentifier(build: BuildInfo): Boolean {
        val googleFields = listOf(build.fingerprint, build.product, build.model)
            .map { it.lowercase() }
        if (googleFields.any { field -> GOOGLE_EMULATOR_HINTS.any { it in field } }) {
            return true
        }

        if (build.manufacturer.lowercase() in EMULATOR_MANUFACTURERS) return true

        val productFields = listOf(build.product, build.device).map { it.lowercase() }
        if (productFields.any { field ->
                EMULATOR_PRODUCT_PREFIXES.any { field.startsWith(it) }
            }
        ) {
            return true
        }

        // Generic AOSP builds: only conclusive when brand *and* device agree,
        // since "generic" alone appears on some real low-cost hardware.
        return build.brand.startsWith("generic", ignoreCase = true) &&
            build.device.startsWith("generic", ignoreCase = true)
    }
}
