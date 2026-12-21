package dev.pause.app.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

// Brand names only change the hint. ROMs vary even on the same model.
internal fun backgroundHint(manufacturer: String, brand: String): String {
    val names = setOf(manufacturer.trim().lowercase(), brand.trim().lowercase())
    return when {
        "samsung" in names -> "Check Battery → Background usage limits for Pause in Sleeping or Deep sleeping apps."
        names.any { it in setOf("xiaomi", "redmi", "poco") } ->
            "Check Battery saver for Pause and search Settings for Background autostart."
        "huawei" in names || "honor" in names ->
            "Search Settings for App launch and check Run in background for Pause."
        "vivo" in names || "iqoo" in names ->
            "Check Battery for Background power consumption and review Pause."
        names.any { it in setOf("oppo", "realme", "oneplus") } ->
            "Check App battery management for Pause and review background activity."
        else -> "Open Pause app info and check battery and background activity restrictions."
    }
}

private fun Context.openSettings(screen: Intent, help: String) {
    // Some phones omit or restrict individual settings screens.
    if (runCatching { startActivity(screen) }.isSuccess) return
    runCatching { startActivity(Intent(Settings.ACTION_SETTINGS)) }
    Toast.makeText(this, help, Toast.LENGTH_LONG).show()
}

internal fun Context.openAccessibility() = openSettings(
    Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS), "Search Settings for Accessibility, then find Pause."
)

@Composable
internal fun CountingHelp(dismiss: () -> Unit) {
    val context = LocalContext.current
    Sheet("Counting help", dismiss) {
        Text("Check that Pause is on in Accessibility and that Counting is on in Pause. Test a full-screen clip in a selected app.", style = Body)
        Link("Android Accessibility settings") { context.openAccessibility() }
        if (Build.VERSION.SDK_INT >= 33) {
            Text("If Android restricts access after installation, review the warning in Pause app info. Only allow restricted settings if you trust this app.", style = Small, color = Subtle)
        }
        Gap()
        Text("Counting stops in the background", style = Heading)
        Gap(8)
        Text(backgroundHint(Build.MANUFACTURER, Build.BRAND), style = Body)
        Gap(8)
        Text("Menu names vary. Allowing more background activity can use more battery.", style = Small, color = Subtle)
        Link("Pause app info") {
            context.openSettings(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", context.packageName, null)), "Open Settings → Apps → Pause.")
        }
        Text("If your phone or app version doesn’t expose clip details, use Adjust on Today to count manually.", style = Small, color = Subtle)
    }
}
