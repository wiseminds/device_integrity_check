package io.github.wiseminds.device_integrity_check.emulator

import io.github.wiseminds.device_integrity_check.emulator.EmulatorDetector.BuildInfo
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EmulatorDetectorTest {

    private val noProps: (String) -> String = { "" }

    private fun props(vararg pairs: Pair<String, String>): (String) -> String {
        val map = mapOf(*pairs)
        return { map[it].orEmpty() }
    }

    private fun build(
        fingerprint: String = "",
        model: String = "",
        product: String = "",
        device: String = "",
        manufacturer: String = "",
        brand: String = "",
        hardware: String = "",
    ) = BuildInfo(fingerprint, model, product, device, manufacturer, brand, hardware)

    // --- Emulators -----------------------------------------------------------

    private val currentAvd = build(
        fingerprint = "google/sdk_gphone16k_arm64/emu64a16k:16/BP22.250124.009/" +
            "13024389:userdebug/dev-keys",
        model = "sdk_gphone16k_arm64",
        product = "sdk_gphone16k_arm64",
        device = "emu64a16k",
        manufacturer = "Google",
        brand = "google",
        hardware = "ranchu",
    )

    @Test
    fun `current AVD is detected from build identifiers alone`() {
        assertTrue(EmulatorDetector.isEmulator(noProps, currentAvd))
    }

    @Test
    fun `qemu property alone is sufficient`() {
        assertTrue(EmulatorDetector.isEmulator(props("ro.kernel.qemu" to "1"), build()))
        assertTrue(EmulatorDetector.isEmulator(props("ro.boot.qemu" to "1"), build()))
        assertTrue(
            EmulatorDetector.isEmulator(
                props("ro.build.characteristics" to "emulator"),
                build(),
            ),
        )
        assertTrue(
            EmulatorDetector.isEmulator(
                props("ro.hardware.virtual_device" to "1"),
                build(),
            ),
        )
    }

    @Test
    fun `goldfish and ranchu hardware are detected`() {
        assertTrue(EmulatorDetector.isEmulator(noProps, build(hardware = "goldfish")))
        assertTrue(EmulatorDetector.isEmulator(noProps, build(hardware = "ranchu")))
    }

    @Test
    fun `genymotion is detected`() {
        val genymotion = build(
            manufacturer = "Genymotion",
            product = "vbox86p",
            device = "vbox86p",
            hardware = "vbox86",
            brand = "Android",
            model = "Google Pixel 3",
        )
        assertTrue(EmulatorDetector.isEmulator(noProps, genymotion))
        // Each identifier is sufficient on its own.
        assertTrue(EmulatorDetector.isEmulator(noProps, build(manufacturer = "Genymotion")))
        assertTrue(EmulatorDetector.isEmulator(noProps, build(product = "vbox86p")))
    }

    @Test
    fun `nox is detected`() {
        assertTrue(EmulatorDetector.isEmulator(noProps, build(manufacturer = "Nox")))
        assertTrue(EmulatorDetector.isEmulator(noProps, build(product = "nox", device = "nox")))
    }

    @Test
    fun `bluestacks is detected`() {
        assertTrue(EmulatorDetector.isEmulator(noProps, build(manufacturer = "BlueStacks")))
        assertTrue(EmulatorDetector.isEmulator(noProps, build(device = "bluestacks_x86")))
    }

    @Test
    fun `generic AOSP build is detected only when brand and device agree`() {
        assertTrue(
            EmulatorDetector.isEmulator(noProps, build(brand = "generic", device = "generic_x86")),
        )
        assertFalse(
            EmulatorDetector.isEmulator(noProps, build(brand = "generic", device = "lowcostphone")),
        )
    }

    // --- Real hardware -------------------------------------------------------

    @Test
    fun `pixel is not an emulator`() {
        val pixel = build(
            fingerprint = "google/husky/husky:15/AP4A.250205.002/12821496:user/release-keys",
            model = "Pixel 8 Pro",
            product = "husky",
            device = "husky",
            manufacturer = "Google",
            brand = "google",
            hardware = "husky",
        )
        assertFalse(EmulatorDetector.isEmulator(noProps, pixel))
    }

    @Test
    fun `samsung is not an emulator`() {
        val galaxy = build(
            fingerprint = "samsung/dm3qxxx/dm3q:14/UP1A.231005.007/S918BXXS3BWK5:user/release-keys",
            model = "SM-S918B",
            product = "dm3qxxx",
            device = "dm3q",
            manufacturer = "samsung",
            brand = "samsung",
            hardware = "qcom",
        )
        assertFalse(EmulatorDetector.isEmulator(noProps, galaxy))
    }

    @Test
    fun `chromebook is real hardware`() {
        val chromebook = build(
            fingerprint = "google/brya/brya_cheets:13/R120-15662.76.0/11281452:user/release-keys",
            model = "Chromebook",
            product = "brya",
            device = "brya_cheets",
            manufacturer = "Google",
            brand = "google",
            hardware = "cheets",
        )
        assertFalse(EmulatorDetector.isEmulator(noProps, chromebook))
    }

    @Test
    fun `fragments inside a real device's identifiers do not match`() {
        // 1.0.0 searched a joined string for "nox", "vbox" and "emulator", so
        // any of these fragments anywhere in any field flagged the device.
        val device = build(
            fingerprint = "acme/equinox/equinox:14/UNOX1.240101.001/1:user/release-keys",
            model = "Equinox Pro",
            product = "equinox",
            device = "equinox",
            manufacturer = "Acme",
            brand = "acme",
            hardware = "mt6789",
        )
        assertFalse(EmulatorDetector.isEmulator(noProps, device))

        val vboxInModel = build(model = "Skyvbox 5", manufacturer = "Sky", brand = "sky")
        assertFalse(EmulatorDetector.isEmulator(noProps, vboxInModel))

        val emulatorInModel = build(model = "Retro Emulator Edition", manufacturer = "Anbernic")
        assertFalse(EmulatorDetector.isEmulator(noProps, emulatorInModel))
    }
}
