package io.github.vidwathnkaranth.songnotes.feature.welcome

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import io.github.vidwathnkaranth.songnotes.core.design.Dim
import io.github.vidwathnkaranth.songnotes.core.design.MainButton
import io.github.vidwathnkaranth.songnotes.core.design.Medal
import io.github.vidwathnkaranth.songnotes.core.design.ScreenTitle
import io.github.vidwathnkaranth.songnotes.core.design.Shapes
import io.github.vidwathnkaranth.songnotes.core.design.Staff
import io.github.vidwathnkaranth.songnotes.core.design.TickMark
import io.github.vidwathnkaranth.songnotes.core.design.Type
import io.github.vidwathnkaranth.songnotes.core.design.Ui
import io.github.vidwathnkaranth.songnotes.core.quiet.Need
import io.github.vidwathnkaranth.songnotes.core.quiet.rememberNeeds

/** Shown once, at the first start. Whatever is still missing later gets a small card on the library. */
@Composable
fun PermissionsScreen(onDone: () -> Unit) {
    val needs = rememberNeeds()
    Box(Modifier.fillMaxSize().safeDrawingPadding(), Alignment.TopCenter) {
        Column(Modifier.widthIn(max = Dim.contentMax).fillMaxSize()) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), Arrangement.spacedBy(Dim.m)) {
                Staff(Modifier.fillMaxWidth().height(Dim.staffHead + Dim.xl), gap = Dim.m)
                Column(Modifier.padding(horizontal = Dim.gutter).padding(bottom = Dim.m), Arrangement.spacedBy(Dim.m)) {
                    ScreenTitle("Get ready to play")
                    Text("Three permissions help on stage. You can change them at any time.", color = Ui.c.muted, style = Type.body)
                    Need.entries.forEach { need ->
                        Row(Modifier.fillMaxWidth().background(Ui.c.card, Shapes.card).padding(Dim.l), Arrangement.spacedBy(Dim.m)) {
                            Medal(need.icon)
                            Column(Modifier.weight(1f)) {
                                Text(need.title, color = Ui.c.text, style = Type.tab)
                                Text(need.why, color = Ui.c.muted, style = Type.small)
                            }
                            if (need in needs.missing) MainButton("Allow", { needs.ask(need) }, Modifier.semantics { contentDescription = "Allow ${need.title}" }, small = true)
                            else Box(Modifier.size(Dim.touch).semantics { contentDescription = "Allowed" }, Alignment.Center) { TickMark(true) }
                        }
                    }
                }
            }
            Column(Modifier.fillMaxWidth().padding(horizontal = Dim.gutter, vertical = Dim.m), horizontalAlignment = Alignment.CenterHorizontally) {
                MainButton("Continue", onDone, Modifier.fillMaxWidth())
                if (needs.missing.isNotEmpty()) TextButton(onDone) { Text("Skip for now", color = Ui.c.muted, style = Type.row) }
            }
        }
    }
}
