package org.fossify.gallery.next.ui

import androidx.compose.ui.unit.dp
import com.microsoft.fluentui.theme.token.controlTokens.ButtonStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Guards the mapping logic and measurements behind the Fluent control wrappers: button kinds
 * must hit Fluent's three ButtonTokens styles, connected controls must round only outer
 * corners, TextField copy resolution must collapse the assistive/error lines correctly, and
 * the shared measurements must stay on Fluent's control metrics.
 */
class FluentWrappersTest {

    @Test
    fun buttonKindsMapToFluentButtonStyles() {
        assertEquals(ButtonStyle.Button, fluentButtonStyle(FluentButtonKind.Filled))
        assertEquals(ButtonStyle.Button, fluentButtonStyle(FluentButtonKind.Tonal))
        assertEquals(ButtonStyle.OutlinedButton, fluentButtonStyle(FluentButtonKind.Outlined))
        assertEquals(ButtonStyle.TextButton, fluentButtonStyle(FluentButtonKind.Text))
    }

    @Test
    fun connectedCornersRoundOuterCornersOnly() {
        assertEquals(
            FluentCornerRadii(4.dp, 4.dp, 4.dp, 4.dp),
            fluentConnectedCorners(ConnectedButtonPosition.Single),
        )
        assertEquals(
            FluentCornerRadii(4.dp, 0.dp, 4.dp, 0.dp),
            fluentConnectedCorners(ConnectedButtonPosition.Leading),
        )
        assertEquals(
            FluentCornerRadii(0.dp, 4.dp, 0.dp, 4.dp),
            fluentConnectedCorners(ConnectedButtonPosition.Trailing),
        )
        assertEquals(
            FluentCornerRadii(0.dp, 0.dp, 0.dp, 0.dp),
            fluentConnectedCorners(ConnectedButtonPosition.Middle),
        )
        assertEquals(
            FluentCornerRadii(8.dp, 0.dp, 8.dp, 0.dp),
            fluentConnectedCorners(ConnectedButtonPosition.Leading, corner = 8.dp),
        )
    }

    @Test
    fun fieldCopyMapsLabelHintAndAssistiveOutsideErrors() {
        val copy = resolveFluentFieldCopy(
            fluentLabel = "Name",
            fluentPlaceholder = "Type here",
            fluentSupportingText = "Shown below",
            fluentErrorText = "Invalid",
            isError = false,
        )
        assertEquals("Name", copy.label)
        assertEquals("Type here", copy.hint)
        assertEquals("Shown below", copy.assistive)
        assertNull(copy.error)
        assertEquals("Name", copy.contentDescription)
    }

    @Test
    fun fieldCopyShowsErrorInsteadOfAssistiveAndFallsBackToSupporting() {
        val explicit = resolveFluentFieldCopy(
            fluentLabel = "Name",
            fluentPlaceholder = null,
            fluentSupportingText = "Supporting",
            fluentErrorText = "Required",
            isError = true,
        )
        assertEquals("Required", explicit.error)
        assertNull(explicit.assistive)
        assertEquals("Name", explicit.contentDescription)

        // Existing directory messages live in the supporting slot; an error shows that text.
        val fallback = resolveFluentFieldCopy(
            fluentLabel = "Folder",
            fluentPlaceholder = null,
            fluentSupportingText = "Name already exists",
            fluentErrorText = null,
            isError = true,
        )
        assertEquals("Name already exists", fallback.error)
        assertNull(fallback.assistive)

        // A non-error field with no supporting copy has no extra line.
        val minimal = resolveFluentFieldCopy(null, null, null, null, isError = false)
        assertNull(minimal.label)
        assertNull(minimal.hint)
        assertNull(minimal.assistive)
        assertNull(minimal.error)
        assertNull(minimal.contentDescription)
    }

    @Test
    fun fieldCopyIgnoresBlankTextAndFallsBackToHintForAccessibility() {
        val copy = resolveFluentFieldCopy(
            fluentLabel = " ",
            fluentPlaceholder = "Search",
            fluentSupportingText = " ",
            fluentErrorText = " ",
            isError = true,
        )
        assertNull(copy.label)
        assertEquals("Search", copy.hint)
        assertNull(copy.assistive)
        assertNull(copy.error)
        assertEquals("Search", copy.contentDescription)
    }

    @Test
    fun wrapperMetricsFollowFluentControlMetrics() {
        assertEquals(4.dp, FluentTokens.Corner)
        assertEquals(8.dp, FluentTokens.CardCorner)
        assertEquals(36.dp, FluentTokens.ButtonHeight)
        assertEquals(48.dp, FluentTokens.TouchTarget)
        assertEquals(40.dp, FluentTokens.IconActionCompact)
        assertEquals(0.38f, FluentTokens.DisabledEmphasis)
        assertEquals(0.14f, FluentTokens.SoftShadowAlpha, 0f)
        assertEquals(36.dp, FluentTokens.IconWell)
        assertEquals(8.dp, FluentTokens.IconWellCorner)
        assertEquals(20.dp, FluentTokens.SettingsIconSize)
        assertEquals(20.dp, FluentTokens.ChoiceSize)
        assertEquals(40.dp, FluentTokens.ChoiceSlot)
        assertEquals(56.dp, FluentTokens.SettingsRowMinHeight)
        assertEquals(68.dp, FluentTokens.SettingsRowDualMinHeight)
        assertEquals(56.dp, FluentTokens.settingsRowMinHeight(hasDescription = false))
        assertEquals(68.dp, FluentTokens.settingsRowMinHeight(hasDescription = true))
        assertEquals(12.dp, FluentTokens.SettingsRowPaddingVertical)
        assertEquals(8.dp, FluentTokens.SettingsCardMarginVertical)
        assertEquals(20.dp, FluentTokens.SectionTopSpacing)
        assertEquals(8.dp, FluentTokens.SectionHeaderBottom)
        assertEquals(56.dp, FluentTokens.RadioRowMinHeight)
        assertEquals(52.dp, FluentTokens.DialogOptionMinHeight)
        assertEquals(24.dp, FluentTokens.DialogPadding)
        assertEquals(280.dp, FluentTokens.DialogMinWidth)
        assertEquals(560.dp, FluentTokens.DialogMaxWidth)
        assertEquals(8.dp, FluentTokens.SnackbarCorner)
        assertEquals(56.dp, FluentTokens.TopBarHeight)
        assertEquals(16.dp, FluentTokens.TopBarTextStart)
        assertEquals(8.dp, FluentTokens.SheetCorner)
        assertEquals(32.dp, FluentTokens.SheetHandleWidth)
        assertEquals(4.dp, FluentTokens.SheetHandleHeight)
        assertEquals(6.dp, FluentTokens.FloatingBarElevation)
        assertEquals(32.dp, FluentTokens.ChipHeight)
        assertEquals(8.dp, FluentTokens.ChipCorner)
        assertEquals(1.3f, FluentTokens.LargeFontScale, 0f)
        assertEquals(1.5f, FluentTokens.StackedFontScale, 0f)
    }

    @Test
    fun favoritesTabsShowIconsOnlyWithRoomAndNormalType() {
        assertTrue(favoritesTabShowsIcons(320.dp, 1f))
        assertTrue(favoritesTabShowsIcons(260.dp, 1.2f))
        assertFalse(favoritesTabShowsIcons(259.dp, 1f))
        assertFalse(favoritesTabShowsIcons(360.dp, 1.3f))
        assertFalse(favoritesTabShowsIcons(360.dp, 1.5f))
    }
}
