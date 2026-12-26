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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Construction
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Height
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Stairs
import androidx.compose.material.icons.rounded.WaterDrop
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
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
import com.example.ui.theme.CourseIconChemical
import com.example.ui.theme.CourseIconChemicalBg
import com.example.ui.theme.CourseIconElectric
import com.example.ui.theme.CourseIconElectricBg
import com.example.ui.theme.CourseIconHeat
import com.example.ui.theme.CourseIconHeatBg
import com.example.ui.theme.NavyContainer
import com.example.ui.theme.NavyDark
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.ObraSeguraTokens
import com.example.ui.theme.SafetyOrange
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

@Composable
fun LessonVisualHeader(
    imageKey: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    val rasterRes = when (imageKey) {
        "falls", "falls_harness" -> R.drawable.img_lesson_falls
        "ladder", "ladder_three_points" -> R.drawable.img_lesson_ladder
        else -> null
    }
    if (rasterRes != null) {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = Color.White,
            border = BorderStroke(1.dp, ObraSeguraTokens.colors.subtleBorder),
        ) {
            LocalRasterImage(
                resId = rasterRes,
                contentDescription = contentDescription,
                aspectRatio = 4f / 3f,
                contentScale = ContentScale.Fit,
                modifier = Modifier.padding(8.dp),
            )
        }
    } else {
        val (startColor, endColor, icon, accentColor) = when (imageKey) {
            "falls_guardrail" -> VisualStyle(NavyPrimary, NavyDark, Icons.Rounded.Construction, SafetyOrange)
            "falls_housekeeping" -> VisualStyle(Color(0xFF1F5D6B), NavyPrimary, Icons.Rounded.CleaningServices, SafetyOrange)
            "falls_team" -> VisualStyle(NavyPrimary, Color(0xFF28527A), Icons.Rounded.Groups, SafetyOrange)
            "ladder_inspect" -> VisualStyle(Color(0xFF7D4300), Color(0xFFB35E00), Icons.Rounded.CheckCircle, Color.White)
            "heat", "heat_shade" -> VisualStyle(Color(0xFFB44C0E), Color(0xFFE07A16), Icons.Rounded.WbSunny, Color(0xFFFFF4D6))
            "heat_water" -> VisualStyle(Color(0xFF0E5C7A), Color(0xFF1B82A8), Icons.Rounded.WaterDrop, Color(0xFFE0F7FF))
            "electric", "electric_danger" -> VisualStyle(Color(0xFF1E293B), NavyDark, Icons.Rounded.Bolt, Color(0xFFFACC15))
            "chemical", "chemical_label" -> VisualStyle(Color(0xFF0C5959), Color(0xFF147D7D), Icons.Rounded.Science, Color(0xFFFFE4C4))
            else -> VisualStyle(NavyPrimary, NavyDark, Icons.Outlined.WarningAmber, SafetyOrange)
        }
        Box(
            modifier = modifier
                .fillMaxWidth()
                .aspectRatio(16f / 10f)
                .clip(RoundedCornerShape(18.dp))
                .background(Brush.linearGradient(listOf(startColor, endColor)))
                .semantics { this.contentDescription = contentDescription },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(116.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(64.dp),
                )
            }
        }
    }
}

private data class VisualStyle(
    val start: Color,
    val end: Color,
    val icon: ImageVector,
    val accent: Color,
)

data class SignatureStroke(val points: List<Offset>)

fun renderSignatureBitmap(
    strokes: List<SignatureStroke>,
    canvasWidth: Float,
    canvasHeight: Float,
    outWidth: Int = 800,
    outHeight: Int = 320,
): Bitmap {
    val bitmap = Bitmap.createBitmap(outWidth, outHeight, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bitmap)
    canvas.drawColor(android.graphics.Color.WHITE)
    val safeW = if (canvasWidth > 1f) canvasWidth else outWidth.toFloat()
    val safeH = if (canvasHeight > 1f) canvasHeight else outHeight.toFloat()
    val scaleX = outWidth / safeW
    val scaleY = outHeight / safeH
    val paint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#102030")
        style = AndroidPaint.Style.STROKE
        strokeWidth = 7f
        strokeCap = AndroidPaint.Cap.ROUND
        strokeJoin = AndroidPaint.Join.ROUND
    }
    strokes.forEach { stroke ->
        if (stroke.points.size >= 2) {
            val path = android.graphics.Path()
            path.moveTo(stroke.points.first().x * scaleX, stroke.points.first().y * scaleY)
            for (i in 1 until stroke.points.size) {
                val p = stroke.points[i]
                path.lineTo(p.x * scaleX, p.y * scaleY)
            }
            canvas.drawPath(path, paint)
        } else if (stroke.points.size == 1) {
            val p = stroke.points.first()
            canvas.drawCircle(p.x * scaleX, p.y * scaleY, 4f, paint)
        }
    }
    return bitmap
}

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
            .heightIn(min = 190.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White)
            .border(2.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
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
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = hint,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                )
            }
        }
        Canvas(modifier = Modifier.fillMaxSize()) {
            onSizeChanged(size.width, size.height)
            // Baseline guide line
            val lineY = size.height * 0.76f
            drawLine(
                color = Color(0xFFD0DAE5),
                start = Offset(32f, lineY),
                end = Offset(size.width - 32f, lineY),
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
