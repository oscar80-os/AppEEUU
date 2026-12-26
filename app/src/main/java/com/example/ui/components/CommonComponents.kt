package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Paint as AndroidPaint
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Height
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Stairs
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.ParticipantStatus
import com.example.ui.theme.CourseIconChemical
import com.example.ui.theme.CourseIconChemicalBg
import com.example.ui.theme.CourseIconElectric
import com.example.ui.theme.CourseIconElectricBg
import com.example.ui.theme.CourseIconHeat
import com.example.ui.theme.CourseIconHeatBg
import com.example.ui.theme.NavyContainer
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.ObraSeguraTokens
import com.example.ui.theme.SafetyOrangeContainer
import com.example.ui.theme.WarningAmber

@Composable
fun PrimaryOrangeButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    testTag: String = "",
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.secondary,
            contentColor = MaterialTheme.colorScheme.onSecondary,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun PrimaryNavyButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    testTag: String = "",
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun SecondaryOutlinedButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    testTag: String = "",
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = MaterialTheme.colorScheme.primary,
        ),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun OfflineBadge(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = ObraSeguraTokens.colors.successContainer,
        border = BorderStroke(1.dp, ObraSeguraTokens.colors.success.copy(alpha = 0.25f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.CloudOff,
                contentDescription = null,
                tint = ObraSeguraTokens.colors.onSuccessContainer,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = stringResource(R.string.label_offline_badge),
                style = MaterialTheme.typography.labelMedium,
                color = ObraSeguraTokens.colors.onSuccessContainer,
            )
        }
    }
}

@Composable
fun DraftNoticeBanner(
    text: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = ObraSeguraTokens.colors.warningContainer,
        border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.35f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.EditNote,
                contentDescription = null,
                tint = ObraSeguraTokens.colors.onWarningContainer,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                color = ObraSeguraTokens.colors.onWarningContainer,
            )
        }
    }
}

@Composable
fun Emergency911Banner(
    note: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        border = BorderStroke(1.8.dp, MaterialTheme.colorScheme.error),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Call,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(24.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.emergency_911_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
                Text(
                    text = note,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        }
    }
}

@Composable
fun LegalDisclaimerCard(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = ObraSeguraTokens.colors.navySoft,
        border = BorderStroke(1.dp, ObraSeguraTokens.colors.subtleBorder),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(22.dp),
            )
            Text(
                text = stringResource(R.string.legal_disclaimer),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
fun StatusBadge(
    status: ParticipantStatus,
    modifier: Modifier = Modifier,
) {
    val (labelRes, bg, fg) = when (status) {
        ParticipantStatus.PASSED -> Triple(
            R.string.status_passed,
            ObraSeguraTokens.colors.successContainer,
            ObraSeguraTokens.colors.onSuccessContainer,
        )
        ParticipantStatus.FAILED -> Triple(
            R.string.status_failed,
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
        )
        ParticipantStatus.ATTENDED_ONLY -> Triple(
            R.string.status_attended_only,
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = bg,
    ) {
        Text(
            text = stringResource(labelRes),
            style = MaterialTheme.typography.labelMedium,
            color = fg,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

fun courseIconFor(iconKey: String): ImageVector = when (iconKey) {
    "height" -> Icons.Rounded.Height
    "stairs" -> Icons.Rounded.Stairs
    "heat" -> Icons.Rounded.WbSunny
    "electric" -> Icons.Rounded.Bolt
    "chemical" -> Icons.Rounded.Science
    else -> Icons.Rounded.Shield
}

@Composable
fun CourseIconBadge(
    iconKey: String,
    modifier: Modifier = Modifier,
) {
    val (bg, tint) = when (iconKey) {
        "height" -> NavyContainer to NavyPrimary
        "stairs" -> SafetyOrangeContainer to WarningAmber
        "heat" -> CourseIconHeatBg to CourseIconHeat
        "electric" -> CourseIconElectricBg to CourseIconElectric
        "chemical" -> CourseIconChemicalBg to CourseIconChemical
        else -> NavyContainer to NavyPrimary
    }
    Box(
        modifier = modifier
            .size(56.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(bg),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = courseIconFor(iconKey),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(30.dp),
        )
    }
}

@Composable
fun LocalRasterImage(
    resId: Int,
    contentDescription: String,
    modifier: Modifier = Modifier,
    aspectRatio: Float = 16f / 9f,
    contentScale: ContentScale = ContentScale.Crop,
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(resId)
    } else {
        null
    }
    AsyncImage(
        model = resId,
        contentDescription = contentDescription,
        placeholder = previewPainter,
        error = previewPainter,
        contentScale = contentScale,
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(aspectRatio),
    )
}

/**
 * Static mapping keeps all 30 custom compressed WebP illustrations safe under R8 shrinkResources.
 */
fun drawableForIllustration(imageKey: String): Int = when (imageKey) {
    "ill_fall_1_look" -> R.drawable.ill_fall_1_look
    "ill_fall_2_guardrail" -> R.drawable.ill_fall_2_guardrail
    "ill_fall_3_harness" -> R.drawable.ill_fall_3_harness
    "ill_fall_4_anchor" -> R.drawable.ill_fall_4_anchor
    "ill_fall_5_clean_floor" -> R.drawable.ill_fall_5_clean_floor
    "ill_fall_6_weather_stop" -> R.drawable.ill_fall_6_weather_stop
    "ill_ladder_1_inspect" -> R.drawable.ill_ladder_1_inspect
    "ill_ladder_2_level_ground" -> R.drawable.ill_ladder_2_level_ground
    "ill_ladder_3_three_points" -> R.drawable.ill_ladder_3_three_points
    "ill_ladder_4_centered" -> R.drawable.ill_ladder_4_centered
    "ill_ladder_5_hands_free" -> R.drawable.ill_ladder_5_hands_free
    "ill_ladder_6_doors_wires" -> R.drawable.ill_ladder_6_doors_wires
    "ill_heat_1_water" -> R.drawable.ill_heat_1_water
    "ill_heat_2_shade" -> R.drawable.ill_heat_2_shade
    "ill_heat_3_acclimate" -> R.drawable.ill_heat_3_acclimate
    "ill_heat_4_clothing" -> R.drawable.ill_heat_4_clothing
    "ill_heat_5_signs" -> R.drawable.ill_heat_5_signs
    "ill_heat_6_help_team" -> R.drawable.ill_heat_6_help_team
    "ill_elec_1_cords" -> R.drawable.ill_elec_1_cords
    "ill_elec_2_water_danger" -> R.drawable.ill_elec_2_water_danger
    "ill_elec_3_overload" -> R.drawable.ill_elec_3_overload
    "ill_elec_4_lines" -> R.drawable.ill_elec_4_lines
    "ill_elec_5_unplug" -> R.drawable.ill_elec_5_unplug
    "ill_elec_6_panels_downed" -> R.drawable.ill_elec_6_panels_downed
    "ill_chem_1_label" -> R.drawable.ill_chem_1_label
    "ill_chem_2_no_mix" -> R.drawable.ill_chem_2_no_mix
    "ill_chem_3_container" -> R.drawable.ill_chem_3_container
    "ill_chem_4_ppe_vent" -> R.drawable.ill_chem_4_ppe_vent
    "ill_chem_5_wash" -> R.drawable.ill_chem_5_wash
    "ill_chem_6_storage" -> R.drawable.ill_chem_6_storage
    else -> R.drawable.img_lesson_falls
}

@Composable
fun LessonVisualHeader(
    imageKey: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = Color.White,
        border = BorderStroke(1.dp, ObraSeguraTokens.colors.subtleBorder),
    ) {
        LocalRasterImage(
            resId = drawableForIllustration(imageKey),
            contentDescription = contentDescription,
            aspectRatio = 16f / 10f,
            contentScale = ContentScale.Crop,
        )
    }
}

data class SignatureStroke(val points: List<Offset>)

/**
 * Renders captured finger strokes into a white-background PNG Bitmap while preserving aspect ratio.
 */
fun renderSignatureBitmap(
    strokes: List<SignatureStroke>,
    canvasWidth: Float,
    canvasHeight: Float,
    outWidth: Int = 800,
): Bitmap {
    val safeW = if (canvasWidth > 1f) canvasWidth else 800f
    val safeH = if (canvasHeight > 1f) canvasHeight else 400f
    val aspect = (safeH / safeW).coerceIn(0.25f, 1.0f)
    val outHeight = (outWidth * aspect).toInt().coerceAtLeast(180)
    val bitmap = Bitmap.createBitmap(outWidth, outHeight, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bitmap)
    canvas.drawColor(android.graphics.Color.WHITE)

    val scale = minOf(outWidth / safeW, outHeight / safeH)
    val offsetX = (outWidth - safeW * scale) / 2f
    val offsetY = (outHeight - safeH * scale) / 2f

    val paint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#102030")
        style = AndroidPaint.Style.STROKE
        strokeWidth = 6.5f
        strokeCap = AndroidPaint.Cap.ROUND
        strokeJoin = AndroidPaint.Join.ROUND
    }
    strokes.forEach { stroke ->
        if (stroke.points.size >= 2) {
            val path = android.graphics.Path()
            path.moveTo(
                stroke.points.first().x * scale + offsetX,
                stroke.points.first().y * scale + offsetY,
            )
            for (i in 1 until stroke.points.size) {
                val p = stroke.points[i]
                path.lineTo(p.x * scale + offsetX, p.y * scale + offsetY)
            }
            canvas.drawPath(path, paint)
        } else if (stroke.points.size == 1) {
            val p = stroke.points.first()
            canvas.drawCircle(p.x * scale + offsetX, p.y * scale + offsetY, 4f, paint)
        }
    }
    return bitmap
}

/**
 * Fixed 200.dp height inside scrollable containers so Canvas never collapses to 0px.
 */
@Composable
fun SignaturePad(
    strokes: List<SignatureStroke>,
    onStrokeStart: (Offset) -> Unit,
    onStrokeMove: (Offset) -> Unit,
    onSizeChanged: (Float, Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cd = stringResource(R.string.attendance_signature_cd)
    val hint = stringResource(R.string.attendance_signature_hint)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(200.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White)
            .border(2.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
            .onSizeChanged { size ->
                if (size.width > 0 && size.height > 0) {
                    onSizeChanged(size.width.toFloat(), size.height.toFloat())
                }
            }
            .semantics { contentDescription = cd }
            .testTag("signature_canvas")
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { offset -> onStrokeStart(offset) },
                    onDrag = { change, _ ->
                        change.consume()
                        onStrokeMove(change.position)
                    },
                )
            },
    ) {
        if (strokes.isEmpty()) {
            Text(
                text = hint,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(16.dp),
            )
        }
        Canvas(modifier = Modifier.fillMaxSize()) {
            val lineY = size.height * 0.78f
            drawLine(
                color = Color(0xFFD0DAE5),
                start = Offset(28f, lineY),
                end = Offset(size.width - 28f, lineY),
                strokeWidth = 3f,
            )
            strokes.forEach { stroke ->
                if (stroke.points.size >= 2) {
                    val path = Path().apply {
                        moveTo(stroke.points.first().x, stroke.points.first().y)
                        for (i in 1 until stroke.points.size) {
                            lineTo(stroke.points[i].x, stroke.points[i].y)
                        }
                    }
                    drawPath(
                        path = path,
                        color = Color(0xFF102030),
                        style = Stroke(
                            width = 7f,
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                        ),
                    )
                }
            }
        }
    }
}
