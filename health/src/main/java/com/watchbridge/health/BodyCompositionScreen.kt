package com.watchbridge.health

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Text
import com.watchbridge.R
import com.watchbridge.ui.components.CapsuleButton
import com.watchbridge.ui.components.Footnote
import com.watchbridge.ui.components.Platter
import com.watchbridge.ui.components.Ring
import com.watchbridge.ui.components.WatchList
import com.watchbridge.ui.components.WatchScreen
import com.watchbridge.ui.components.pressable
import com.watchbridge.ui.theme.SystemColors
import java.util.Locale
import kotlin.math.roundToInt

private enum class BodyStage {
    EDIT_PROFILE,
    READY,
    MEASURING,
    REPORT
}

@Composable
internal fun BodyCompositionFlow(
    sensors: Sensors,
    profile: Profile?,
    lastReading: Reading?,
    onSaveProfile: (Profile) -> Unit,
    onReading: (Reading) -> Unit,
    onClose: () -> Unit
) {
    var stage by remember {
        mutableStateOf(if (profile == null) BodyStage.EDIT_PROFILE else BodyStage.READY)
    }
    var measuringState by remember { mutableStateOf<Measuring?>(null) }
    var reportReading by remember { mutableStateOf<Reading?>(null) }
    var measureRun by remember { mutableIntStateOf(0) }

    if (stage == BodyStage.MEASURING && profile != null) {
        LaunchedEffect(measureRun) {
            measuringState = Measuring.Going(0f, null)
            sensors.measure(Kind.BODY, profile).collect { update ->
                measuringState = update
                if (update is Measuring.Done) {
                    onReading(update.reading)
                    reportReading = update.reading
                    stage = BodyStage.REPORT
                }
            }
        }
    }

    when (stage) {
        BodyStage.EDIT_PROFILE -> BodyProfileEditor(
            initial = profile,
            onSave = { updated ->
                onSaveProfile(updated)
                stage = BodyStage.READY
            },
            onCancel = {
                if (profile != null) stage = BodyStage.READY else onClose()
            }
        )
        BodyStage.READY -> {
            val active = profile ?: Profile(170f, 65f, true, 25)
            BodyReadyScreen(
                profile = active,
                hasLastReport = lastReading != null,
                onStart = {
                    measureRun++
                    stage = BodyStage.MEASURING
                },
                onEditProfile = { stage = BodyStage.EDIT_PROFILE },
                onViewLastReport = {
                    reportReading = lastReading
                    stage = BodyStage.REPORT
                },
                onClose = onClose
            )
        }
        BodyStage.MEASURING -> BodyMeasuringScreen(
            state = measuringState,
            onRetry = {
                measureRun++
                measuringState = Measuring.Going(0f, null)
            },
            onEditProfile = {
                measuringState = null
                stage = BodyStage.EDIT_PROFILE
            },
            onCancel = {
                measuringState = null
                stage = BodyStage.READY
            }
        )
        BodyStage.REPORT -> {
            val reading = reportReading ?: lastReading
            val summary = reading?.let { BodyComposition.analyze(it.values, profile) }
            if (summary != null) {
                BodyReportScreen(
                    summary = summary,
                    onMeasureAgain = {
                        measureRun++
                        stage = BodyStage.MEASURING
                    },
                    onDone = onClose
                )
            } else {
                stage = BodyStage.READY
            }
        }
    }
}

@Composable
private fun BodyProfileEditor(
    initial: Profile?,
    onSave: (Profile) -> Unit,
    onCancel: () -> Unit
) {
    var height by remember { mutableFloatStateOf((initial?.height ?: 170f).coerceIn(100f, 230f)) }
    var weight by remember { mutableFloatStateOf((initial?.weight ?: 65f).coerceIn(25f, 200f)) }
    var male by remember { mutableStateOf(initial?.male ?: true) }
    var age by remember { mutableIntStateOf((initial?.age ?: 25).coerceIn(10, 99)) }

    WatchList(stringResource(R.string.body_profile_title)) {
        if (initial == null) {
            item { Footnote(stringResource(R.string.body_profile_setup_hint)) }
        }
        item {
            StepperPlatter(
                label = stringResource(R.string.body_height_label),
                valueText = "${height.roundToInt()} cm",
                coarseStepLabel = "5",
                onCoarseMinus = { height = (height - 5f).coerceIn(100f, 230f) },
                onFineMinus = { height = (height - 1f).coerceIn(100f, 230f) },
                onFinePlus = { height = (height + 1f).coerceIn(100f, 230f) },
                onCoarsePlus = { height = (height + 5f).coerceIn(100f, 230f) }
            )
        }
        item {
            StepperPlatter(
                label = stringResource(R.string.body_weight_label),
                valueText = String.format(Locale.US, "%.1f kg", weight),
                coarseStepLabel = "5",
                onCoarseMinus = { weight = (((weight - 5f) * 2f).roundToInt() / 2f).coerceIn(25f, 200f) },
                onFineMinus = { weight = (((weight - 0.5f) * 2f).roundToInt() / 2f).coerceIn(25f, 200f) },
                onFinePlus = { weight = (((weight + 0.5f) * 2f).roundToInt() / 2f).coerceIn(25f, 200f) },
                onCoarsePlus = { weight = (((weight + 5f) * 2f).roundToInt() / 2f).coerceIn(25f, 200f) }
            )
        }
        item {
            Platter(padding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)) {
                Text(
                    stringResource(R.string.body_sex_label),
                    style = MaterialTheme.typography.caption3,
                    color = MaterialTheme.colors.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SexPill(
                        label = stringResource(R.string.body_sex_male),
                        selected = male,
                        modifier = Modifier.weight(1f)
                    ) { male = true }
                    SexPill(
                        label = stringResource(R.string.body_sex_female),
                        selected = !male,
                        modifier = Modifier.weight(1f)
                    ) { male = false }
                }
            }
        }
        item {
            StepperPlatter(
                label = stringResource(R.string.body_age_label),
                valueText = "$age",
                coarseStepLabel = "5",
                onCoarseMinus = { age = (age - 5).coerceIn(10, 99) },
                onFineMinus = { age = (age - 1).coerceIn(10, 99) },
                onFinePlus = { age = (age + 1).coerceIn(10, 99) },
                onCoarsePlus = { age = (age + 5).coerceIn(10, 99) }
            )
        }
        item {
            CapsuleButton(stringResource(R.string.body_save_measure), SystemColors.Green) {
                onSave(Profile(height = height.roundToInt().toFloat(), weight = (weight * 10f).roundToInt() / 10f, male = male, age = age))
            }
        }
        item {
            CapsuleButton(stringResource(R.string.measure_cancel), null, onClick = onCancel)
        }
    }
}

@Composable
private fun StepperPlatter(
    label: String,
    valueText: String,
    coarseStepLabel: String,
    onCoarseMinus: () -> Unit,
    onFineMinus: () -> Unit,
    onFinePlus: () -> Unit,
    onCoarsePlus: () -> Unit
) {
    Platter(padding = PaddingValues(horizontal = 10.dp, vertical = 9.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = MaterialTheme.typography.caption3, color = MaterialTheme.colors.onSurfaceVariant)
            Text(valueText, style = MaterialTheme.typography.body1, fontWeight = FontWeight.Bold, color = SystemColors.Green)
        }
        Spacer(Modifier.height(6.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            StepButton("-$coarseStepLabel", onClick = onCoarseMinus)
            StepButton("−", onClick = onFineMinus)
            StepButton("+", onClick = onFinePlus)
            StepButton("+$coarseStepLabel", onClick = onCoarsePlus)
        }
    }
}

@Composable
private fun StepButton(text: String, onClick: () -> Unit) {
    Box(
        Modifier
            .pressable(onClick = onClick)
            .background(Color(0xFF2C2C2E), RoundedCornerShape(14.dp))
            .padding(horizontal = 9.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, style = MaterialTheme.typography.caption2, fontWeight = FontWeight.SemiBold, color = Color.White)
    }
}

@Composable
private fun SexPill(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .pressable(onClick = onClick)
            .background(if (selected) SystemColors.Green else Color(0xFF2C2C2E), RoundedCornerShape(16.dp))
            .padding(vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            style = MaterialTheme.typography.caption2,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) Color.Black else Color.White
        )
    }
}

@Composable
private fun BodyReadyScreen(
    profile: Profile,
    hasLastReport: Boolean,
    onStart: () -> Unit,
    onEditProfile: () -> Unit,
    onViewLastReport: () -> Unit,
    onClose: () -> Unit
) {
    val sexLabel = stringResource(if (profile.male) R.string.body_sex_male else R.string.body_sex_female)
    WatchList(Kind.BODY.title) {
        item {
            Platter(onClick = onEditProfile, padding = PaddingValues(horizontal = 12.dp, vertical = 9.dp)) {
                Text(
                    stringResource(R.string.body_profile_title),
                    style = MaterialTheme.typography.caption3,
                    color = MaterialTheme.colors.onSurfaceVariant
                )
                Text(
                    stringResource(R.string.body_profile_fmt, profile.height, profile.weight, sexLabel, profile.age),
                    style = MaterialTheme.typography.caption1,
                    fontWeight = FontWeight.SemiBold,
                    color = SystemColors.Green
                )
            }
        }
        item { Footnote(stringResource(R.string.body_hint_start)) }
        item { CapsuleButton(stringResource(R.string.measure_start), SystemColors.Green, onClick = onStart) }
        item { CapsuleButton(stringResource(R.string.body_edit_profile), null, onClick = onEditProfile) }
        if (hasLastReport) {
            item { CapsuleButton(stringResource(R.string.body_last_report), null, onClick = onViewLastReport) }
        }
        item { CapsuleButton(stringResource(R.string.measure_cancel), null, onClick = onClose) }
    }
}

@Composable
private fun BodyMeasuringScreen(
    state: Measuring?,
    onRetry: () -> Unit,
    onEditProfile: () -> Unit,
    onCancel: () -> Unit
) {
    WatchScreen(SystemColors.Green) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(Kind.BODY.title, style = MaterialTheme.typography.title3, textAlign = TextAlign.Center)
            when (val now = state) {
                is Measuring.Failed -> {
                    Text(now.message, style = MaterialTheme.typography.caption2, textAlign = TextAlign.Center)
                    CapsuleButton(stringResource(R.string.measure_try_again), SystemColors.Green, onClick = onRetry)
                    CapsuleButton(stringResource(R.string.body_edit_profile), null, onClick = onEditProfile)
                }
                else -> {
                    val progress = (now as? Measuring.Going)?.progress ?: 0f
                    val hint = (now as? Measuring.Going)?.hint ?: stringResource(R.string.body_hint_start)
                    Ring(progress, SystemColors.Green, Modifier.size(68.dp), width = 7.dp) {
                        Text("${(progress * 100).toInt()}%", style = MaterialTheme.typography.caption1, fontWeight = FontWeight.Bold)
                    }
                    Text(hint, style = MaterialTheme.typography.caption2, textAlign = TextAlign.Center)
                    CapsuleButton(stringResource(R.string.measure_cancel), null, onClick = onCancel)
                }
            }
        }
    }
}

@Composable
private fun BodyReportScreen(
    summary: BodySummary,
    onMeasureAgain: () -> Unit,
    onDone: () -> Unit
) {
    val bodyTypeLabel = when (summary.bodyType) {
        BodyType.D_SHAPE -> stringResource(R.string.body_type_d)
        BodyType.I_SHAPE -> stringResource(R.string.body_type_i)
        BodyType.C_SHAPE -> stringResource(R.string.body_type_c)
    }
    val bodyTypeColor = when (summary.bodyType) {
        BodyType.D_SHAPE -> SystemColors.Teal
        BodyType.I_SHAPE -> SystemColors.Green
        BodyType.C_SHAPE -> SystemColors.Orange
    }

    WatchList(stringResource(R.string.body_report_title)) {
        // Hero card
        item {
            Platter(padding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)) {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        String.format(Locale.US, "%.1f%%", summary.fatPct),
                        style = MaterialTheme.typography.title1,
                        fontWeight = FontWeight.Bold,
                        color = summary.fatZone.color()
                    )
                    Text(
                        stringResource(R.string.body_metric_fat),
                        style = MaterialTheme.typography.caption3,
                        color = MaterialTheme.colors.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    Box(
                        Modifier
                            .background(bodyTypeColor.copy(alpha = 0.22f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            bodyTypeLabel,
                            style = MaterialTheme.typography.caption3,
                            fontWeight = FontWeight.SemiBold,
                            color = bodyTypeColor
                        )
                    }
                }
            }
        }

        // Weight & BMI
        item {
            val primary = String.format(Locale.US, "%.1f kg", summary.weightKg)
            val secondary = summary.bmi?.let { String.format(Locale.US, "BMI %.1f", it) }
            MetricCard(
                title = stringResource(R.string.body_metric_weight_bmi),
                primary = primary,
                secondary = secondary,
                zone = summary.bmiZone,
                position = summary.bmi?.let { BodyComposition.BMI_RANGE.barPosition(it) }
            )
        }

        // Skeletal Muscle
        if (summary.muscleKg != null || summary.musclePct != null) {
            item {
                val primary = summary.muscleKg?.let { String.format(Locale.US, "%.1f kg", it) }
                    ?: String.format(Locale.US, "%.1f%%", summary.musclePct ?: 0f)
                val secondary = if (summary.muscleKg != null && summary.musclePct != null) {
                    String.format(Locale.US, "%.1f%%", summary.musclePct)
                } else null
                MetricCard(
                    title = stringResource(R.string.body_metric_muscle),
                    primary = primary,
                    secondary = secondary,
                    zone = summary.muscleZone,
                    position = summary.musclePct?.let { BodyComposition.muscleRange(summary.male).barPosition(it) }
                )
            }
        }

        // Body Fat Mass & %
        item {
            val primary = summary.fatMassKg?.let { String.format(Locale.US, "%.1f kg", it) }
                ?: String.format(Locale.US, "%.1f%%", summary.fatPct)
            val secondary = String.format(Locale.US, "%.1f%%", summary.fatPct)
            MetricCard(
                title = stringResource(R.string.body_metric_fat),
                primary = primary,
                secondary = secondary,
                zone = summary.fatZone,
                position = BodyComposition.fatRange(summary.male).barPosition(summary.fatPct)
            )
        }

        // Body Water
        if (summary.waterKg != null) {
            item {
                MetricCard(
                    title = stringResource(R.string.body_metric_water),
                    primary = String.format(Locale.US, "%.1f kg", summary.waterKg),
                    secondary = summary.waterPct?.let { String.format(Locale.US, "%.1f%%", it) },
                    zone = summary.waterZone,
                    position = summary.waterPct?.let { BodyComposition.waterRange(summary.male).barPosition(it) }
                )
            }
        }

        // Fat-Free Mass
        if (summary.leanKg != null) {
            item {
                MetricCard(
                    title = stringResource(R.string.body_metric_lean),
                    primary = String.format(Locale.US, "%.1f kg", summary.leanKg),
                    secondary = summary.leanPct?.let { String.format(Locale.US, "%.1f%%", it) },
                    zone = null,
                    position = null
                )
            }
        }

        // BMR
        if (summary.bmrKcal != null) {
            item {
                MetricCard(
                    title = stringResource(R.string.body_metric_bmr),
                    primary = "${summary.bmrKcal} kcal",
                    secondary = null,
                    zone = null,
                    position = null
                )
            }
        }

        // Bioimpedance (if reported by Watch sensor)
        if (summary.impedanceOhm != null) {
            item {
                val secondary = summary.phaseAngleDeg?.let { String.format(Locale.US, "Phase %.1f°", it) }
                MetricCard(
                    title = stringResource(R.string.body_metric_impedance),
                    primary = String.format(Locale.US, "%.1f Ω", summary.impedanceOhm),
                    secondary = secondary,
                    zone = null,
                    position = null
                )
            }
        }

        item { Footnote(stringResource(R.string.body_synced_detail)) }
        item { CapsuleButton(stringResource(R.string.body_measure_again), null, onClick = onMeasureAgain) }
        item { CapsuleButton(stringResource(R.string.measure_done), SystemColors.Green, onClick = onDone) }
    }
}

@Composable
private fun MetricCard(
    title: String,
    primary: String,
    secondary: String?,
    zone: RangeZone?,
    position: Float?
) {
    Platter(padding = PaddingValues(horizontal = 12.dp, vertical = 9.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, style = MaterialTheme.typography.caption3, color = MaterialTheme.colors.onSurfaceVariant)
            if (zone != null) {
                Text(
                    zone.label(),
                    style = MaterialTheme.typography.caption3,
                    fontWeight = FontWeight.SemiBold,
                    color = zone.color()
                )
            }
        }
        Spacer(Modifier.height(3.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Text(primary, style = MaterialTheme.typography.body1, fontWeight = FontWeight.Bold, color = Color.White)
            if (secondary != null) {
                Text(secondary, style = MaterialTheme.typography.caption2, color = Color(0xFFB0B8C4))
            }
        }
        if (position != null) {
            Spacer(Modifier.height(6.dp))
            RangeGaugeBar(position = position)
        }
    }
}

@Composable
private fun RangeGaugeBar(position: Float) {
    Canvas(Modifier.fillMaxWidth().height(10.dp)) {
        val w = size.width
        val barH = 4.dp.toPx()
        val y = (size.height - barH) / 2f
        val gap = 3.dp.toPx()
        val segW = (w - gap * 2f) / 3f
        val radius = CornerRadius(barH / 2f, barH / 2f)

        // Low | Standard | High segments
        drawRoundRect(Color(0xFF38BDF8), Offset(0f, y), Size(segW, barH), radius)
        drawRoundRect(SystemColors.Green, Offset(segW + gap, y), Size(segW, barH), radius)
        drawRoundRect(SystemColors.Orange, Offset((segW + gap) * 2f, y), Size(segW, barH), radius)

        // Marker dot
        val cx = (position.coerceIn(0.03f, 0.97f) * w)
        drawCircle(Color.White, radius = 4.5.dp.toPx(), center = Offset(cx, size.height / 2f))
    }
}

@Composable
private fun RangeZone.label(): String = when (this) {
    RangeZone.LOW -> stringResource(R.string.body_zone_low)
    RangeZone.NORMAL -> stringResource(R.string.body_zone_normal)
    RangeZone.HIGH -> stringResource(R.string.body_zone_high)
}

private fun RangeZone.color(): Color = when (this) {
    RangeZone.LOW -> Color(0xFF38BDF8)
    RangeZone.NORMAL -> SystemColors.Green
    RangeZone.HIGH -> SystemColors.Orange
}
