package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class CourierSemanticColors(
    val income: Color,
    val incomeContainer: Color,
    val onIncomeContainer: Color,
    val expense: Color,
    val expenseContainer: Color,
    val onExpenseContainer: Color,
    val fuel: Color,
    val fuelContainer: Color,
    val onFuelContainer: Color,
    val maintenance: Color,
    val maintenanceContainer: Color,
    val onMaintenanceContainer: Color,
)

private val LightSemanticColors = CourierSemanticColors(
    income = Emerald600,
    incomeContainer = Emerald100,
    onIncomeContainer = Emerald900,
    expense = Crimson600,
    expenseContainer = Crimson100,
    onExpenseContainer = Crimson900,
    fuel = Amber600,
    fuelContainer = Amber100,
    onFuelContainer = Amber900,
    maintenance = Indigo600,
    maintenanceContainer = Indigo100,
    onMaintenanceContainer = Indigo900,
)

private val DarkSemanticColors = CourierSemanticColors(
    income = Emerald400,
    incomeContainer = Emerald900.copy(alpha = 0.65f),
    onIncomeContainer = Emerald100,
    expense = Coral400,
    expenseContainer = Crimson900.copy(alpha = 0.65f),
    onExpenseContainer = Crimson100,
    fuel = Amber400,
    fuelContainer = Amber900.copy(alpha = 0.65f),
    onFuelContainer = Amber100,
    maintenance = Indigo300,
    maintenanceContainer = Indigo900.copy(alpha = 0.65f),
    onMaintenanceContainer = Indigo100,
)

val LocalCourierColors = staticCompositionLocalOf { LightSemanticColors }

private val LightColorScheme = lightColorScheme(
    primary = Slate900,
    onPrimary = Color.White,
    primaryContainer = Slate200,
    onPrimaryContainer = Slate900,
    secondary = Emerald600,
    onSecondary = Color.White,
    secondaryContainer = Emerald100,
    onSecondaryContainer = Emerald900,
    tertiary = Amber600,
    onTertiary = Color.White,
    tertiaryContainer = Amber100,
    onTertiaryContainer = Amber900,
    background = Alabaster50,
    onBackground = Slate900,
    surface = Color.White,
    onSurface = Slate900,
    surfaceVariant = Slate100,
    onSurfaceVariant = Slate700,
    surfaceContainerLow = Color.White,
    surfaceContainer = Slate100,
    surfaceContainerHigh = Slate200,
    outline = Slate200,
    outlineVariant = Slate200,
    error = Crimson600,
    onError = Color.White,
    errorContainer = Crimson100,
    onErrorContainer = Crimson900,
)

private val DarkColorScheme = darkColorScheme(
    primary = Emerald400,
    onPrimary = Emerald900,
    primaryContainer = Emerald900,
    onPrimaryContainer = Emerald100,
    secondary = Amber400,
    onSecondary = Amber900,
    secondaryContainer = Amber900,
    onSecondaryContainer = Amber100,
    tertiary = Indigo300,
    onTertiary = Indigo900,
    tertiaryContainer = Indigo900,
    onTertiaryContainer = Indigo100,
    background = Slate950,
    onBackground = Slate100,
    surface = Slate900,
    onSurface = Slate100,
    surfaceVariant = Slate800,
    onSurfaceVariant = Slate400,
    surfaceContainerLow = Slate900,
    surfaceContainer = Slate800,
    surfaceContainerHigh = Slate700,
    outline = Slate700,
    outlineVariant = Slate800,
    error = Coral400,
    onError = Crimson900,
    errorContainer = Crimson900,
    onErrorContainer = Crimson100,
)

val CourierShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

@Composable
fun KuryeDefteriTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors

    CompositionLocalProvider(LocalCourierColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = CourierTypography,
            shapes = CourierShapes,
            content = content,
        )
    }
}
