package com.yg.fakeloc

import kotlin.math.*

/**
 * 轨迹引擎：生成物理自洽的假轨迹
 * 模式：static 静止微抖 / random 随机游走 / route 路线插值 / circle 绕圈
 * 返回：{lat, lon, speed(m/s), bearing(度), altitude}
 */
class TrajectoryEngine(private val mode: String) {

    private var baseLat = 39.9042
    private var baseLon = 116.4074
    private var heading = 0.0
    private var speed = 0.0
    private var route: List<DoubleArray> = emptyList()
    private var routeIdx = 0
    private var lastBearing = 0.0

    fun setBase(lat: Double, lon: Double) {
        baseLat = lat
        baseLon = lon
    }

    fun setRoute(points: List<DoubleArray>) {
        route = points
        routeIdx = 0
    }

    /** 当前朝向（度），传感器伪造用 */
    fun currentHeading(): Double = heading

    /** 自上次调用以来的朝向变化量（度），传感器伪造用 */
    fun lastHeadingDelta(): Double = heading - lastBearing.also { lastBearing = heading }

    fun step(dtSec: Double): DoubleArray = when (mode) {
        "random" -> randomStep(dtSec)
        "route" -> routeStep(dtSec)
        "circle" -> circleStep(dtSec)
        else -> staticStep()
    }

    private fun metersPerDegreeLat() = 111_320.0

    private fun metersPerDegreeLon(lat: Double) =
        111_320.0 * cos(lat * PI / 180.0)

    // ---- 静止：±1m 微抖动，模拟 GPS 接收噪声 ----
    private fun staticStep(): DoubleArray {
        val jitterLat = (Math.random() - 0.5) * 0.00002
        val jitterLon = (Math.random() - 0.5) * 0.00002
        return doubleArrayOf(baseLat + jitterLat, baseLon + jitterLon, 0.0, heading, 0.0)
    }

    // ---- 随机游走：朝向缓慢漂移，速度有惯性（步行特征）----
    private fun randomStep(dt: Double): DoubleArray {
        heading = (heading + (Math.random() - 0.5) * 30 + 360) % 360
        val targetSpeed = 0.5 + Math.random() * 2.5
        speed += (targetSpeed - speed) * 0.3
        val dLat = speed * cos(heading * PI / 180) * dt / metersPerDegreeLat()
        val dLon = speed * sin(heading * PI / 180) * dt / metersPerDegreeLon(baseLat)
        baseLat += dLat
        baseLon += dLon
        return doubleArrayOf(baseLat, baseLon, speed, heading, 0.0)
    }

    // ---- 路线：路点间插值，速度按段长算 ----
    private fun routeStep(dt: Double): DoubleArray {
        if (routeIdx >= route.size - 1) return staticStep()
        val a = route[routeIdx]
        val b = route[routeIdx + 1]
        val dLatM = (b[0] - a[0]) * metersPerDegreeLat()
        val dLonM = (b[1] - a[1]) * metersPerDegreeLon(a[0])
        val segLen = hypot(dLatM, dLonM)
        if (segLen < 1e-6) {
            routeIdx++
            return routeStep(dt)
        }
        speed = segLen / 60.0
        heading = atan2(dLonM, dLatM) * 180 / PI
        val t = ((System.currentTimeMillis() % 60_000) / 1000.0 * speed / segLen).coerceIn(0.0, 1.0)
        val lat = a[0] + (b[0] - a[0]) * t
        val lon = a[1] + (b[1] - a[1]) * t
        if (t >= 1.0) routeIdx++
        return doubleArrayOf(lat, lon, speed, heading, 0.0)
    }

    // ---- 绕圈：半径 50m，120s 一圈 ----
    private fun circleStep(dt: Double): DoubleArray {
        val radiusM = 50.0
        val angSpeed = 2 * PI / 120
        heading = (heading + angSpeed * dt * 180 / PI + 360) % 360
        val dLat = radiusM * cos(heading * PI / 180) / metersPerDegreeLat()
        val dLon = radiusM * sin(heading * PI / 180) / metersPerDegreeLon(baseLat)
        return doubleArrayOf(baseLat + dLat, baseLon + dLon, radiusM * angSpeed, heading, 0.0)
    }
}
