package app.anyware.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.tv.material3.Text
import app.anyware.MainViewModel
import app.anyware.R
import app.anyware.Screen

@Composable
fun AppRoot(vm: MainViewModel) {
    Box(Modifier.fillMaxSize()) {
        MovingBackdrop()
        AnimatedContent(vm.screen, transitionSpec = { fadeIn(tween(300)) togetherWith fadeOut(tween(200)) }, label = "screen") { screen ->
            when (screen) {
                Screen.Home -> Box(Modifier.fillMaxSize().padding(horizontal = if (LocalPortrait.current) 20.dp else 48.dp, vertical = 28.dp)) { HomeScreen(vm) }
                Screen.Detail -> DetailScreen(vm)
                else -> Column(Modifier.fillMaxSize().padding(horizontal = if (LocalPortrait.current) 20.dp else 48.dp, vertical = 28.dp)) {
                    Header(screen.title)
                    Box(Modifier.weight(1f).fillMaxWidth().padding(top = 20.dp)) {
                        when (screen) {
                            Screen.Settings -> SettingsScreen(vm)
                            Screen.PhoneSetup -> PhoneSetupScreen(vm)
                            Screen.VpnLab -> VpnLabScreen(vm)
                            Screen.DeepLinkLab -> DeepLinkLabScreen(vm)
                            Screen.DataLab -> DataLabScreen(vm)
                            Screen.InstalledApps -> InstalledAppsScreen(vm)
                            Screen.Report -> ReportScreen(vm)
                            else -> {}
                        }
                    }
                }
            }
        }
        vm.launchSeq?.let { LaunchOverlay(vm, it) }
    }
    if (vm.showVerdict && vm.pendingVerdict?.lab == "deeplink") VerdictDialog(vm)
}

@Composable
private fun Header(title: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Image(painterResource(R.drawable.logo_mark), contentDescription = null, modifier = Modifier.size(44.dp))
        Wordmark(26)
        Text("/  $title", color = Palette.muted, fontSize = 22.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun VerdictDialog(vm: MainViewModel) {
    val v = vm.pendingVerdict ?: return
    val first = remember { FocusRequester() }
    Dialog(onDismissRequest = { vm.answerVerdict(null) }) {
        Panel(Modifier.widthIn(max = 560.dp)) {
            SectionTitle(v.question)
            v.options.forEachIndexed { i, o ->
                GlowButton(o, { vm.answerVerdict(o) }, Modifier.fillMaxWidth().let { if (i == 0) it.focusRequester(first) else it })
            }
            GlowButton("Skip", { vm.answerVerdict(null) }, Modifier.fillMaxWidth())
        }
    }
    LaunchedEffect(Unit) { runCatching { first.requestFocus() } }
}
