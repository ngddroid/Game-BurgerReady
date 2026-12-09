package com.ngstudio.burgerready.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ngstudio.burgerready.ui.kit.GameButton
import com.ngstudio.burgerready.ui.kit.Panel
import com.ngstudio.burgerready.ui.theme.BV
import com.ngstudio.burgerready.ui.theme.Type
import com.ngstudio.burgerready.update.InAppUpdateManager

/**
 * Bottom banner shown once a flexible in-app update has finished downloading. Reads the manager's
 * Compose state directly, so it appears/disappears as the download state changes.
 */
@Composable
fun UpdatePrompt(manager: InAppUpdateManager) {
    if (!manager.updateDownloaded || manager.promptDismissed) return
    Box(Modifier.fillMaxSize().padding(16.dp).navigationBarsPadding(), contentAlignment = Alignment.BottomCenter) {
        Panel(Modifier.fillMaxWidth()) {
            Text("Update ready!", style = Type.Heading)
            Spacer(Modifier.height(4.dp))
            Text("A new version has downloaded. Restart to install it.", style = Type.Small)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GameButton("LATER", Modifier.weight(1f), color = BV.Cream, dark = BV.CreamDark, height = 46.dp, textSize = 16.sp) { manager.dismissPrompt() }
                GameButton("RESTART", Modifier.weight(1f), color = BV.Mint, dark = BV.MintDark, height = 46.dp, textSize = 16.sp) { manager.completeUpdate() }
            }
        }
    }
}
