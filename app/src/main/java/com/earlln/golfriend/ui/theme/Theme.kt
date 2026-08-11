package com.earlln.golfriend.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

// A single fixed dark-green scheme is used regardless of system theme:
// outdoor round-tracking favors consistent, high-contrast readability
// over adapting to ambient light/dark preference.
private val GolFriendColorScheme = darkColorScheme(
    primary = ScoreYellow,
    onPrimary = FairwayDark,
    secondary = FairwayGreenLight,
    onSecondary = SkyWhite,
    background = FairwayDark,
    onBackground = SkyWhite,
    surface = TeeCard,
    onSurface = SkyWhite,
    surfaceVariant = FairwayGreen,
    onSurfaceVariant = MutedGreenText,
    error = PinRed,
    onError = SkyWhite
)

@Composable
fun GolFriendTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = GolFriendColorScheme,
        typography = GolFriendTypography,
        content = content
    )
}
