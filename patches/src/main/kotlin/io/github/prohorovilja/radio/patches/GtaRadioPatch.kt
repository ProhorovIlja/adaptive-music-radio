package io.github.prohorovilja.radio.patches

import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.patch
import app.morphe.patcher.patch.resourceXml

internal val radioCompatibility = Compatibility(
        name = "YouTube Music",
        packageName = "com.google.android.apps.youtube.music",
        apkFileType = ApkFileType.APK_REQUIRED,
        appIconColor = 0xFF0000,
        targets = listOf(
            AppTarget(version = "9.50.51", minSdk = 28, isExperimental = true),
            AppTarget(version = "9.49.54", minSdk = 28, isExperimental = true),
            AppTarget(version = "9.44.56", minSdk = 26, isExperimental = true),
            AppTarget(version = "9.35.54", minSdk = 26, isExperimental = true),
            AppTarget(version = "9.15.51", minSdk = 26, isExperimental = true),
        ),
    )
internal val radioExtensionPatch = patch {
    extendWith("extensions/extension.mpe")
}

private const val RADIO_ACTIVITY = "io.github.prohorovilja.radio.gta.GtaRadioActivity"
private const val RADIO_KEY = "adaptive_gta_radio_directory"

@Suppress("unused")
val gtaRadioPatch = patch(
    name = "GTA VI Radio",
    description = "Adds an independent GTA VI station directory in YouTube Music Settings. Search stations, save playlist links and open them in the native player. Experimental.",
    default = false,
) {
    compatibleWith(radioCompatibility)
    dependsOn(radioExtensionPatch)

    // No dependency on other Morphe patch bundles, no playback or queue hooks.
    execute {
        resourceXml("AndroidManifest.xml").use { manifest ->
            val app = manifest.elements("application").single()
            check(app.children("activity").none { it.attribute("android:name") == RADIO_ACTIVITY })
            app.appendChild("activity") {
                setAttribute("android:name", RADIO_ACTIVITY)
                setAttribute("android:exported", "false")
                setAttribute("android:label", "GTA VI Radio")
                setAttribute("android:theme", "@android:style/Theme.Material.NoActionBar")
            }
        }
    }

    finalize {
        // Read the manifest after execute-stage package-name patches. If another patch changes
        // the package again in finalize, compatibility must be validated on the resulting APK.
        val targetPackage = resourceXml("AndroidManifest.xml").use {
            requireNotNull(it.root.attribute("package")).also { name -> require(name.isNotBlank()) }
        }
        resourceXml("res/xml/settings_headers.xml").use { xml ->
            val screen = xml.elements("PreferenceScreen").first()
            check(screen.children.none { it.attribute("android:key") == RADIO_KEY })
            screen.appendChild("Preference") {
                setAttribute("android:key", RADIO_KEY)
                setAttribute("android:title", "GTA VI Radio")
                setAttribute("android:summary", "Browse stations and save native YouTube Music playlists")
                appendChild("intent") {
                    setAttribute("android:targetPackage", targetPackage)
                    setAttribute("android:targetClass", RADIO_ACTIVITY)
                }
            }
        }
    }
}
