package com.example.myapplication


import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.sqrt

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(Modifier.fillMaxSize()) {
                    GyroBallGame()
                }
            }
        }
    }
}

data class Obstacle(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) // all in 0–1 normalized coordinates

@Composable
fun GyroBallGame() {
    val context = LocalContext.current
    val sensorManager = remember {
        context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    }

    // ball position in normalized coordinates (0–1)
    var ballX by remember { mutableStateOf(0.1f) }
    var ballY by remember { mutableStateOf(0.1f) }
    val radiusNorm = 0.04f          // radius as fraction of min(width,height)

    // simple maze obstacles (normalized coords)
    val obstacles = remember {
        listOf(
            Obstacle(0.2f, 0.2f, 0.8f, 0.25f),
            Obstacle(0.2f, 0.45f, 0.8f, 0.5f),
            Obstacle(0.2f, 0.7f, 0.8f, 0.75f),
            Obstacle(0.2f, 0.25f, 0.25f, 0.7f),
            Obstacle(0.75f, 0.25f, 0.8f, 0.7f)
        )
    }

    // register gyroscope
    DisposableEffect(Unit) {
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                if (event.sensor.type != Sensor.TYPE_GYROSCOPE) return

                val tiltX = event.values[0]  // rotation around X (pitch)
                val tiltY = event.values[1]  // rotation around Y (roll)

                val speed = 0.015f

                val oldX = ballX
                val oldY = ballY

                // move opposite so tilting right moves ball right, etc.
                var newX = ballX - tiltY * speed
                var newY = ballY + tiltX * speed

                // keep inside 0–1 (walls)
                newX = newX.coerceIn(0f + radiusNorm, 1f - radiusNorm)
                newY = newY.coerceIn(0f + radiusNorm, 1f - radiusNorm)

                if (!collides(newX, newY, radiusNorm, obstacles)) {
                    ballX = newX
                    ballY = newY
                } else {
                    // if collision, stay at old position
                    ballX = oldX
                    ballY = oldY
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }

        val gyro = sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
        if (gyro != null) {
            sensorManager.registerListener(
                listener,
                gyro,
                SensorManager.SENSOR_DELAY_GAME
            )
        }

        onDispose {
            sensorManager.unregisterListener(listener)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Gyroscope Ball Maze",
            fontSize = 24.sp,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val r = radiusNorm * minOf(w, h)

                // background
                drawRect(
                    color = Color(0xFF10151F),
                    size = size
                )

                // goal area (bottom-right corner)
                val goalRect = Rect(
                    left = 0.85f * w,
                    top = 0.85f * h,
                    right = 0.98f * w,
                    bottom = 0.98f * h
                )
                drawRect(
                    color = Color(0xFF2E7D32),
                    topLeft = goalRect.topLeft,
                    size = goalRect.size
                )

                // obstacles
                obstacles.forEach { o ->
                    drawRect(
                        color = Color(0xFF455A64),
                        topLeft = Offset(o.left * w, o.top * h),
                        size = androidx.compose.ui.geometry.Size(
                            (o.right - o.left) * w,
                            (o.bottom - o.top) * h
                        )
                    )
                }

                // ball
                val cx = ballX * w
                val cy = ballY * h
                drawCircle(
                    color = Color(0xFFFFC107),
                    radius = r,
                    center = Offset(cx, cy)
                )
            }
        }
    }
}

private fun collides(
    ballX: Float,
    ballY: Float,
    radius: Float,
    obstacles: List<Obstacle>
): Boolean {
    obstacles.forEach { o ->
        // circle vs rect collision in normalized space
        val closestX = ballX.coerceIn(o.left, o.right)
        val closestY = ballY.coerceIn(o.top, o.bottom)
        val dx = ballX - closestX
        val dy = ballY - closestY
        if (dx * dx + dy * dy < radius * radius) return true
    }
    return false
}
