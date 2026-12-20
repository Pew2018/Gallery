package org.fossify.gallery.next

import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.view.WindowInsetsController
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.microsoft.fluentui.theme.FluentTheme
import com.microsoft.fluentui.theme.ThemeMode
import com.microsoft.fluentui.theme.token.AliasTokens
import com.microsoft.fluentui.theme.token.FluentAliasTokens
import com.microsoft.fluentui.theme.token.FluentIcon
import com.microsoft.fluentui.theme.token.controlTokens.AppBarSize
import com.microsoft.fluentui.theme.token.controlTokens.ButtonSize
import com.microsoft.fluentui.theme.token.controlTokens.ButtonStyle
import com.microsoft.fluentui.theme.token.controlTokens.CardType
import com.microsoft.fluentui.theme.token.controlTokens.ColorStyle
import com.microsoft.fluentui.tokenized.AppBar
import com.microsoft.fluentui.tokenized.controls.BasicCard
import com.microsoft.fluentui.tokenized.controls.BasicChip
import com.microsoft.fluentui.tokenized.controls.Button
import com.microsoft.fluentui.tokenized.controls.CheckBox
import com.microsoft.fluentui.tokenized.controls.Label
import com.microsoft.fluentui.tokenized.controls.RadioButton
import com.microsoft.fluentui.tokenized.controls.TextField
import com.microsoft.fluentui.tokenized.controls.ToggleSwitch
import com.microsoft.fluentui.tokenized.divider.Divider
import com.microsoft.fluentui.tokenized.listitem.ListItem
import com.microsoft.fluentui.tokenized.menu.Dialog
import com.microsoft.fluentui.tokenized.navigation.TabBar
import com.microsoft.fluentui.tokenized.navigation.TabData
import com.microsoft.fluentui.tokenized.progress.CircularProgressIndicator
import com.microsoft.fluentui.tokenized.progress.LinearProgressIndicator
import com.microsoft.fluentui.tokenized.segmentedcontrols.PillMetaData
import com.microsoft.fluentui.tokenized.segmentedcontrols.PillTabs

/**
 * Debug-only smoke page for Fluent UI Android 0.3.17 (Fluent UI v2, built on Compose 1.6-era
 * APIs). It renders each component family the plan depends on so the build and a real device can
 * confirm the dependency graph, token wiring and old-ABI compatibility before any product UI is
 * touched. Launch with:
 *
 * adb shell am start -n org.fossify.gallery.next.debug/org.fossify.gallery.next.FluentProbeActivity
 */
class FluentProbeActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { FluentProbe() }
    }
}

@Composable
private fun FluentProbe() {
    var dark by remember { mutableStateOf(false) }
    val aliasTokens = remember { AliasTokens() }
    val mode = if (dark) ThemeMode.Dark else ThemeMode.Light

    FluentTheme(aliasTokens = aliasTokens, themeMode = mode) {
        val background = if (dark) Color(0xFF141414) else Color(0xFFF5F5F5)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(background),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
            ) {
                ProbeContent(dark = dark, onDarkChange = { dark = it })
            }
        }
    }
}

@Composable
private fun ProbeContent(dark: Boolean, onDarkChange: (Boolean) -> Unit) {
    var text by remember { mutableStateOf("") }
    var switchChecked by remember { mutableStateOf(true) }
    var checkboxChecked by remember { mutableStateOf(true) }
    var radioSelected by remember { mutableStateOf(true) }
    var chipSelected by remember { mutableStateOf(true) }
    var selectedTab by remember { mutableStateOf(0) }
    var selectedPill by remember { mutableStateOf(0) }
    var dialogOpen by remember { mutableStateOf(false) }
    var actionClicks by remember { mutableStateOf(0) }

    AppBar(
        title = "Fluent probe",
        appBarSize = AppBarSize.Small,
        subTitle = "0.3.17 · " + if (dark) "dark" else "light",
        navigationIcon = FluentIcon(
            light = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = "Back",
            onClick = {},
        ),
        rightAccessoryView = {
            Button(
                onClick = { actionClicks++ },
                style = ButtonStyle.TextButton,
                size = ButtonSize.Small,
                icon = Icons.Default.Add,
                text = "Add",
            )
        },
    )

    Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Label(
            text = "$actionClicks clicks",
            textStyle = FluentAliasTokens.TypographyTokens.Body1Strong,
            colorStyle = ColorStyle.Primary,
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { actionClicks++ }, text = "Filled")
            Button(
                onClick = { actionClicks++ },
                style = ButtonStyle.OutlinedButton,
                size = ButtonSize.Small,
                text = "Outlined",
            )
            Button(
                onClick = { actionClicks++ },
                style = ButtonStyle.TextButton,
                size = ButtonSize.Small,
                text = "Text",
            )
            Button(onClick = { actionClicks++ }, enabled = false, text = "Disabled")
        }

        BasicCard(cardType = CardType.Elevated, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Label(
                    text = "Card title",
                    textStyle = FluentAliasTokens.TypographyTokens.Title3,
                    colorStyle = ColorStyle.Primary,
                )
                Spacer(Modifier.height(4.dp))
                Label(
                    text = "Elevated card body text",
                    textStyle = FluentAliasTokens.TypographyTokens.Body1,
                    colorStyle = ColorStyle.Secondary,
                )
            }
        }

        BasicCard(cardType = CardType.Outlined, modifier = Modifier.fillMaxWidth()) {
            Label(
                text = "Outlined card",
                textStyle = FluentAliasTokens.TypographyTokens.Body1,
                modifier = Modifier.padding(16.dp),
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BasicChip(
                label = "Selected",
                selected = chipSelected,
                onClick = { chipSelected = !chipSelected },
            )
            BasicChip(
                label = "Unselected",
                selected = !chipSelected,
                onClick = { chipSelected = !chipSelected },
            )
            BasicChip(
                label = "Disabled",
                enabled = false,
                selected = true,
                onClick = {},
            )
        }

        TextField(
            value = text,
            onValueChange = { text = it },
            label = "Label",
            hintText = "Type something",
            assistiveText = "Assistive text",
            modifier = Modifier.fillMaxWidth(),
        )

        Row(verticalAlignment = Alignment.CenterVertically) {
            Label(
                text = "Toggle",
                textStyle = FluentAliasTokens.TypographyTokens.Body1,
                modifier = Modifier.padding(end = 12.dp),
            )
            ToggleSwitch(
                onValueChange = { switchChecked = it },
                checkedState = switchChecked,
            )
            Label(
                text = " Checkbox",
                textStyle = FluentAliasTokens.TypographyTokens.Body1,
                modifier = Modifier.padding(start = 12.dp),
            )
            CheckBox(
                onCheckedChanged = { checkboxChecked = it },
                checked = checkboxChecked,
            )
            RadioButton(
                onClick = { radioSelected = !radioSelected },
                selected = radioSelected,
            )
        }

        ListItem.Item(
            text = "List row",
            subText = "Subtitle of the list row",
            leadingAccessoryContent = {
                BasicChip(label = "Icon", selected = false, onClick = null)
            },
            trailingAccessoryContent = {
                ToggleSwitch(
                    onValueChange = onDarkChange,
                    checkedState = dark,
                )
            },
            onClick = { actionClicks++ },
        )
        Divider()

        Button(
            onClick = { dialogOpen = true },
            style = ButtonStyle.OutlinedButton,
            text = "Open dialog",
        )

        val tabs = remember(selectedTab) {
            listOf(
                TabData(
                    title = "Home",
                    icon = Icons.Default.Home,
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                ),
                TabData(
                    title = "Search",
                    icon = Icons.Default.Search,
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                ),
                TabData(
                    title = "Settings",
                    icon = Icons.Default.Settings,
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                ),
            )
        }
        TabBar(tabDataList = tabs, selectedIndex = selectedTab)

        val pills = remember(selectedPill) {
            mutableListOf(
                PillMetaData(text = "One", selected = selectedPill == 0, onClick = { selectedPill = 0 }),
                PillMetaData(text = "Two", selected = selectedPill == 1, onClick = { selectedPill = 1 }),
                PillMetaData(text = "Three", selected = selectedPill == 2, onClick = { selectedPill = 2 }),
            )
        }
        PillTabs(metadataList = pills, selectedIndex = selectedPill, scrollable = true)

        LinearProgressIndicator(progress = 0.6f, modifier = Modifier.fillMaxWidth())
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(progress = 0.4f)
        }

        Spacer(Modifier.height(16.dp))
    }

    if (dialogOpen) {
        Dialog(onDismiss = { dialogOpen = false }) {
            BasicCard(cardType = CardType.Elevated, modifier = Modifier.padding(24.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Label(
                        text = "Fluent dialog",
                        textStyle = FluentAliasTokens.TypographyTokens.Title3,
                        colorStyle = ColorStyle.Primary,
                    )
                    Spacer(Modifier.height(8.dp))
                    Label(
                        text = "Dialog body with token-driven surface.",
                        textStyle = FluentAliasTokens.TypographyTokens.Body1,
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { dialogOpen = false },
                            style = ButtonStyle.OutlinedButton,
                            size = ButtonSize.Small,
                            text = "Cancel",
                        )
                        Button(
                            onClick = {
                                actionClicks++
                                dialogOpen = false
                            },
                            size = ButtonSize.Small,
                            icon = Icons.Default.Check,
                            text = "OK",
                        )
                    }
                }
            }
        }
    }
}
