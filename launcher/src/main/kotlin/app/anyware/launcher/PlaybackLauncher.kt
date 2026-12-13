package app.anyware.launcher

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import app.anyware.core.services.DeepLinkCandidate

sealed interface LaunchResult {
    data class Started(val description: String) : LaunchResult
    data class Failed(val reason: String) : LaunchResult
}

/** Opens streaming apps. */
class PlaybackLauncher(private val context: Context) {

    fun launch(pkg: String, candidate: DeepLinkCandidate, titleId: String?): LaunchResult {
        val intent = buildIntent(pkg, candidate, titleId) ?: return LaunchResult.Failed(
            if (candidate.uriTemplate != null && titleId == null) "No title id for this service" else "App has no launch screen",
        )
        return try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            LaunchResult.Started(describe(intent))
        } catch (e: ActivityNotFoundException) {
            LaunchResult.Failed("No activity in $pkg handles ${intent.data ?: "the launch intent"}")
        } catch (e: SecurityException) {
            LaunchResult.Failed("Not allowed: ${e.message}")
        }
    }

    fun buildIntent(pkg: String, candidate: DeepLinkCandidate, titleId: String?): Intent? {
        val template = candidate.uriTemplate
            ?: return context.packageManager.getLeanbackLaunchIntentForPackage(pkg)
                ?: context.packageManager.getLaunchIntentForPackage(pkg)
        if (titleId.isNullOrBlank()) return null
        return Intent(Intent.ACTION_VIEW, Uri.parse(template.replace("{id}", Uri.encode(titleId))))
            .setPackage(pkg)
            .apply { candidate.extras.forEach { (k, v) -> putExtra(k, v) } }
    }

    /** Opens a link in an app. */
    fun launchUri(pkg: String, uri: String): LaunchResult {
        val intent = try {
            if (uri.startsWith("intent:")) {
                Intent.parseUri(uri, Intent.URI_INTENT_SCHEME).apply {
                    component = null
                    selector = null
                    addCategory(Intent.CATEGORY_BROWSABLE)
                }
            } else {
                Intent(Intent.ACTION_VIEW, Uri.parse(uri))
            }
        } catch (e: Exception) {
            return LaunchResult.Failed("Bad link: ${e.message}")
        }
        intent.setPackage(pkg)
        return try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            LaunchResult.Started(describe(intent))
        } catch (e: ActivityNotFoundException) {
            LaunchResult.Failed("No activity in $pkg handles ${intent.data}")
        } catch (e: SecurityException) {
            LaunchResult.Failed("Not allowed: ${e.message}")
        }
    }

    /** Opens a URL. */
    fun openInBrowser(url: String): LaunchResult = try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        LaunchResult.Started(describe(intent))
    } catch (e: ActivityNotFoundException) {
        LaunchResult.Failed("No browser is installed")
    }

    /** Opens the app's Play Store page. */
    fun openStorePage(pkg: String): LaunchResult = try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        LaunchResult.Started("Play Store: $pkg")
    } catch (e: ActivityNotFoundException) {
        openInBrowser("https://play.google.com/store/apps/details?id=$pkg")
    }

    private fun describe(i: Intent): String =
        listOfNotNull(i.data?.toString() ?: "launch", i.`package`, i.extras?.keySet()?.joinToString { "$it=${i.getStringExtra(it)}" }?.ifBlank { null })
            .joinToString("  ·  ")
}
