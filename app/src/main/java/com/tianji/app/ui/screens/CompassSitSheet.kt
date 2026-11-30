package com.tianji.app.ui.screens

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tianji.app.engine.FengshuiEngine
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * 罗盘测坐山 BottomSheet：手机磁力计（旋转矢量传感器）实时方位 → 二十四山自动判定。
 * 用户站在房屋中心、手机顶边指向大门朝外方向，读数即为「向」，坐山自动取其反面（+180°）。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompassSitSheet(
    onPick: (mountain: String, degrees: Double) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var heading by remember { mutableDoubleStateOf(0.0) }
    var hasReading by remember { mutableStateOf(false) }
    var sensorAvailable by remember { mutableStateOf(true) }
    var sensorAccuracy by remember { mutableStateOf(SensorManager.SENSOR_STATUS_UNRELIABLE) }
    var waitExpired by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        delay(6_000)
        waitExpired = !hasReading && sensorAvailable
    }

    DisposableEffect(Unit) {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val rv = sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        sensorAvailable = rv != null
        val listener = object : SensorEventListener {
            val rotation = FloatArray(9)
            val orientation = FloatArray(3)
            override fun onSensorChanged(event: SensorEvent) {
                if (event.sensor.type != Sensor.TYPE_ROTATION_VECTOR) return
                rotation.fill(Float.NaN)
                SensorManager.getRotationMatrixFromVector(rotation, event.values)
                if (rotation.any { !it.isFinite() }) return
                SensorManager.getOrientation(rotation, orientation)
                var deg = Math.toDegrees(orientation[0].toDouble())
                deg = (deg % 360.0 + 360.0) % 360.0
                heading = deg
                hasReading = true
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
                if (sensor?.type == Sensor.TYPE_ROTATION_VECTOR) sensorAccuracy = accuracy
            }
        }
        if (rv != null) sm.registerListener(listener, rv, SensorManager.SENSOR_DELAY_GAME)
        onDispose { sm.unregisterListener(listener) }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState()) {
        Column(Modifier.padding(horizontal = 16.dp)) {
            Text("罗盘测坐山", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(
                "站在房屋中心，手机顶边指向大门外的方向——读数是「向」，坐山自动取反面。转两圈校准磁力计更准。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(14.dp))
            val readingUsable = hasReading && sensorAccuracy != SensorManager.SENSOR_STATUS_UNRELIABLE
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                CompassDial(heading)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (hasReading) {
                        val (m, _) = FengshuiEngine.degToMountain(heading)
                        val dir = FengshuiEngine.PALACE_DIR[FengshuiEngine.mountainPalace(m)] ?: ""
                        Text(
                            "${m}（$dir） · ${"%.0f".format(heading)}°",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        val sitDeg = (heading + 180.0) % 360.0
                        val (sit, _) = FengshuiEngine.degToMountain(sitDeg)
                        Text(
                            "对应坐山：$sit（${"%.0f".format(sitDeg)}°）",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (readingUsable) {
                            Text(
                                if (sensorAccuracy >= SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM) "方向读数稳定" else "方向读数一般，可转动手机校准",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            Text(
                                "方向读数不稳定，请远离金属并转动手机校准，或手动选择坐山。",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    } else if (!sensorAvailable) {
                        Text(
                            "此设备没有可用的方向传感器，请手动选择坐山。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    } else {
                        Text(
                            if (waitExpired) "暂未收到方向数据，请确认设备支持并远离金属。" else "等待传感器读数…",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text("暂不测量，手动选择坐山")
            }
            Button(
                onClick = {
                    val sitDeg = (heading + 180.0) % 360.0
                    val (sit, _) = FengshuiEngine.degToMountain(sitDeg)
                    onPick(sit, sitDeg)
                },
                enabled = readingUsable,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("采用当前读数") }
            Spacer(Modifier.height(28.dp))
        }
    }
}

/** 二十四山罗盘刻度盘：外圈刻度 + 二十四山名 + 顶部指针，随方位旋转。 */
@Composable
private fun CompassDial(heading: Double) {
    val line = MaterialTheme.colorScheme.outline
    val text = MaterialTheme.colorScheme.onSurfaceVariant
    val accent = MaterialTheme.colorScheme.primary
    Box(Modifier.size(250.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxWidth().height(250.dp)) {
            val r = min(size.width, size.height) / 2f - 6.dp.toPx()
            val c = center
            // 外圈
            drawCircle(color = line, radius = r, center = c, style = Stroke(width = 1.5.dp.toPx()))
            // 15° 刻度
            for (deg in 0 until 360 step 15) {
                val a = Math.toRadians((deg - heading).toDouble())
                val inner = r - (if (deg % 45 == 0) 14.dp.toPx() else 7.dp.toPx())
                drawLine(
                    color = line,
                    start = Offset(c.x + inner * sin(a).toFloat(), c.y - inner * cos(a).toFloat()),
                    end = Offset(c.x + r * sin(a).toFloat(), c.y - r * cos(a).toFloat()),
                    strokeWidth = if (deg % 45 == 0) 1.5.dp.toPx() else 0.8.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
            // 二十四山名
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.argb(255, (text.red * 255).toInt(), (text.green * 255).toInt(), (text.blue * 255).toInt())
                textSize = 11.sp.toPx()
                textAlign = android.graphics.Paint.Align.CENTER
            }
            val accentPaint = android.graphics.Paint(paint).apply {
                color = android.graphics.Color.argb(255, (accent.red * 255).toInt(), (accent.green * 255).toInt(), (accent.blue * 255).toInt())
                textSize = 13.sp.toPx()
                isFakeBoldText = true
            }
            FengshuiEngine.MOUNTAINS.forEachIndexed { i, ch ->
                val centerDeg = 345.0 + 15.0 * i   // 与 degToMountain 同一口径：壬=337.5±7.5，中心 (345+15i)
                val a = Math.toRadians(centerDeg - heading)
                val lr = r - 22.dp.toPx()
                val x = c.x + lr * sin(a).toFloat()
                val y = c.y - lr * cos(a).toFloat()
                val facing = ((centerDeg - heading) % 360.0 + 360.0) % 360.0
                val isTop = facing < 7.5 || facing > 352.5
                drawIntoCanvas { cv ->
                    cv.nativeCanvas.drawText(ch.toString(), x, y + paint.textSize / 3, if (isTop) accentPaint else paint)
                }
            }
            // 指针（固定朝上）
            drawLine(
                color = accent,
                start = Offset(c.x, c.y + 18.dp.toPx()),
                end = Offset(c.x, c.y - 26.dp.toPx()),
                strokeWidth = 2.5.dp.toPx(),
                cap = StrokeCap.Round,
            )
            drawCircle(color = accent, radius = 4.dp.toPx(), center = c)
        }
        // 中间留白给读数文字（外层 Column 叠加）
    }
}
