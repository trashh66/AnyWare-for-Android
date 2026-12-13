package app.anyware

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import app.anyware.ui.LocalIsTv
import app.anyware.ui.AnyWareTheme
import app.anyware.ui.AppRoot

class MainActivity : ComponentActivity() {

    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val vpnPermission = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
                vm.onPermissionResult(it.resultCode == RESULT_OK)
            }
            LaunchedEffect(vm.permissionRequest) { vm.permissionRequest?.let { vpnPermission.launch(it) } }
            BackHandler(enabled = vm.launchSeq != null || vm.screen != Screen.Home) {
                if (vm.launchSeq != null) vm.cancelLaunch() else vm.back()
            }
            val isTv = remember { Device.isTv(this) }
            val cfg = androidx.compose.ui.platform.LocalConfiguration.current
            val d = androidx.compose.ui.platform.LocalDensity.current
            val portrait = cfg.screenHeightDp > cfg.screenWidthDp
            val scale = if (portrait) minOf(1f, cfg.screenWidthDp / 540f) else minOf(1f, cfg.screenWidthDp / 960f, cfg.screenHeightDp / 540f)
            val density = androidx.compose.ui.unit.Density(d.density * scale, d.fontScale)
            CompositionLocalProvider(LocalIsTv provides isTv, app.anyware.ui.LocalPortrait provides portrait, androidx.compose.ui.platform.LocalDensity provides density) { AnyWareTheme { AppRoot(vm) } }
        }
    }

    override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean {
        when (event.keyCode) {
            android.view.KeyEvent.KEYCODE_SEARCH, android.view.KeyEvent.KEYCODE_VOICE_ASSIST, android.view.KeyEvent.KEYCODE_ASSIST -> {
                if (event.action == android.view.KeyEvent.ACTION_DOWN && event.repeatCount == 0) vm.onVoiceKey()
                return true
            }
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onPause() {
        super.onPause()
        vm.onActivityPaused()
    }

    override fun onResume() {
        super.onResume()
        vm.refreshInstalled()
        vm.onActivityResumed()
    }
}
