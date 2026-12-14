package io.github.prohorovilja.radio.patches

import app.morphe.patcher.patch.patch
import app.morphe.patcher.patch.resourceXml

private const val ADAPTIVE_ACTIVITY = "io.github.prohorovilja.radio.gta.AdaptiveRadioActivity"
private const val ADAPTIVE_KEY = "adaptive_music_radio_builder"

@Suppress("unused")
val adaptiveMusicRadioPatch = patch(
    name = "Adaptive Music Radio",
    description = "Experimental radio builder: reranks native YouTube Music radio and optional Last.fm matches, with local explicit preference feedback. Opens individual songs in the native player.",
    default = false,
) {
    compatibleWith(radioCompatibility)
    dependsOn(radioExtensionPatch)

    execute {
        resourceXml("AndroidManifest.xml").use { manifest ->
            val app = manifest.elements("application").single()
            check(app.children("activity").none { it.attribute("android:name") == ADAPTIVE_ACTIVITY })
            app.appendChild("activity") {
                setAttribute("android:name", ADAPTIVE_ACTIVITY)
                setAttribute("android:exported", "false")
                setAttribute("android:label", "Adaptive Music Radio")
                setAttribute("android:theme", "@android:style/Theme.Material.NoActionBar")
            }
            val shareActivity = "io.github.prohorovilja.radio.gta.RadioShareActivity"
            check(app.children("activity").none { it.attribute("android:name") == shareActivity })
            app.appendChild("activity") {
                setAttribute("android:name", shareActivity)
                setAttribute("android:exported", "true")
                setAttribute("android:label", "Adaptive Music Radio")
                setAttribute("android:theme", "@android:style/Theme.Material.Dialog.NoActionBar")
                appendChild("intent-filter") {
                    appendChild("action") { setAttribute("android:name", "android.intent.action.SEND") }
                    appendChild("category") { setAttribute("android:name", "android.intent.category.DEFAULT") }
                    appendChild("data") { setAttribute("android:mimeType", "text/plain") }
                }
            }
        }
    }

    finalize {
        val targetPackage = resourceXml("AndroidManifest.xml").use {
            requireNotNull(it.root.attribute("package")).also { name -> require(name.isNotBlank()) }
        }
        resourceXml("res/xml/settings_headers.xml").use { xml ->
            val screen = xml.elements("PreferenceScreen").first()
            check(screen.children.none { it.attribute("android:key") == ADAPTIVE_KEY })
            screen.appendChild("Preference") {
                setAttribute("android:key", ADAPTIVE_KEY)
                setAttribute("android:title", "Adaptive Music Radio")
                setAttribute("android:summary", "Build personalized native song queues")
                appendChild("intent") {
                    setAttribute("android:targetPackage", targetPackage)
                    setAttribute("android:targetClass", ADAPTIVE_ACTIVITY)
                }
            }
        }
    }
}
