package it.polimi.webeep.navigation

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.compose.composable
import androidx.navigation.createGraph
import androidx.navigation.navDeepLink
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

/** The activity is exported: whatever another app puts in its intent must not choose the screen. */
@RunWith(RobolectricTestRunner::class)
class NavGraphDeepLinkTest {

    /**
     * The controller of an activity started with [intent], as `rememberNavController` builds it: setting the graph is when
     * Navigation looks for a deep link in the intent. Not a `TestNavHostController`, which never sees the activity.
     */
    private fun controllerFor(
        intent: Intent,
        callingPackage: String? = null,
        builder: NavGraphBuilder.(NavHostController) -> Unit = { appDestinations(AppNavigator(it)) }
    ): NavHostController {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java, intent).setup().get()
        shadowOf(activity).setCallingPackage(callingPackage)
        val controller = NavHostController(activity)
        controller.navigatorProvider.addNavigator(ComposeNavigator())
        controller.graph = controller.createGraph(startDestination = Login) { builder(controller) }
        return controller
    }

    /** The `android-app://androidx.navigation/...` address of every destination, with its arguments filled in. */
    private fun implicitLinks(): List<Uri> = controllerFor(Intent()).graph.map { destination ->
        val route = destination.route!!.replace(Regex("\\{[^}]*\\}"), "1")
        Uri.parse("android-app://androidx.navigation/$route")
    }

    @Test
    fun `no destination declares a deep link`() {
        val graph = controllerFor(Intent()).graph
        val links = implicitLinks()

        assertEquals(9, links.size)
        links.forEach { assertFalse("$it", graph.hasDeepLink(it)) }
    }

    @Test
    fun `an intent with the address of a destination opens nothing`() {
        implicitLinks().forEach { link ->
            val controller = controllerFor(Intent(Intent.ACTION_VIEW, link))

            assertTrue("$link", controller.currentDestination!!.hasRoute<Login>())
        }
    }

    private fun intentForIds(graph: NavGraph, destination: NavDestination) =
        Intent().putExtra("android-support-nav:controller:deepLinkIds", intArrayOf(graph.id, destination.id))

    @Test
    fun `destination ids sent by another app are not followed`() {
        val graph = controllerFor(Intent()).graph

        graph.forEach { destination ->
            listOf(null, "com.example.other").forEach { caller ->
                val controller = controllerFor(intentForIds(graph, destination), callingPackage = caller)

                assertTrue("${destination.route}", controller.currentDestination!!.hasRoute<Login>())
            }
        }
    }

    @Test
    fun `the same ids from the app itself are followed`() {
        val graph = controllerFor(Intent()).graph
        val settings = graph.first { it.hasRoute<Settings>() }
        val ownPackage = ApplicationProvider.getApplicationContext<Context>().packageName

        val controller = controllerFor(intentForIds(graph, settings), callingPackage = ownPackage)

        assertTrue("The check above would pass whoever sends the ids", controller.currentDestination!!.hasRoute<Settings>())
    }

    @Test
    fun `the same intent would open a destination that declared a link`() {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("test://settings"))

        val controller = controllerFor(intent) {
            composable<Login> {}
            composable<Settings>(deepLinks = listOf(navDeepLink { uriPattern = "test://settings" })) {}
        }

        assertTrue("The checks above would pass whatever the graph declares", controller.currentDestination!!.hasRoute<Settings>())
    }
}
