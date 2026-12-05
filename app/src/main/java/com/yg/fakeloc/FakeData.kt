package com.yg.fakeloc

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorManager
import android.os.SystemClock
import kotlin.math.*

/**
 * 假数据生成器（全部反射构造，规避类可见性问题）：
 *  - buildGnssStatus：卫星星座（6 GPS + 2 GLONASS + 2 北斗）
 *  - buildMeasurementsEvent：GNSS 原始测量（深度检测防线）
 *  - buildSensorEvent：传感器数据，和伪造轨迹严格自洽
 */
object FakeData {

    private fun setField(target: Any, name: String, value: Any?) {
        try {
            target.javaClass.getDeclaredField(name).apply {
                isAccessible = true
                set(target, value)
            }
        } catch (_: Exception) {
        }
    }

    private fun newInstance(className: String): Any {
        val cl = Any::class.java.classLoader
        return Class.forName(className, true, cl).getDeclaredConstructor().newInstance()
    }

    // ================= 卫星星座 =================
    fun buildGnssStatus(cl: ClassLoader): Any {
        val sats = listOf(
            Triple(24, 1, 1), Triple(25, 1, 1), Triple(30, 1, 1), Triple(31, 1, 1),
            Triple(19, 1, 1), Triple(22, 1, 1),          // GPS x6
            Triple(80, 2, 1), Triple(82, 2, 1),          // GLONASS x2
            Triple(42, 4, 1), Triple(45, 4, 1)           // 北斗 x2
        )
        val n = sats.size
        val svFlags = IntArray(n)
        val cn0 = FloatArray(n)
        val elev = FloatArray(n)
        val azim = FloatArray(n)
        val constel = IntArray(n)
        // 固定种子：卫星位置连续，不会每次随机跳变
        val rnd = java.util.Random(42)
        for (i in 0 until n) {
            val (svid, c, _) = sats[i]
            svFlags[i] = svid or 0x0100 or 0x0200   // ephemeris | almanac
            cn0[i] = 38f + rnd.nextFloat() * 12f     // 38~50 dB-Hz
            elev[i] = 15f + rnd.nextFloat() * 70f    // 仰角 15~85
            azim[i] = rnd.nextFloat() * 360f
            constel[i] = c
        }
        // API 31+ 六参构造，旧版五参，反射兜底
        return try {
            Class.forName("android.location.GnssStatus", true, cl).getConstructor(
                Int::class.java, IntArray::class.java, FloatArray::class.java,
                FloatArray::class.java, FloatArray::class.java, IntArray::class.java
            ).newInstance(n, svFlags, cn0, elev, azim, constel)
        } catch (_: Exception) {
            Class.forName("android.location.GnssStatus", true, cl).getConstructor(
                Int::class.java, IntArray::class.java, FloatArray::class.java,
                FloatArray::class.java, FloatArray::class.java
            ).newInstance(n, svFlags, cn0, elev, azim)
        }
    }

    // ================= GNSS 原始测量 =================
    fun buildMeasurementsEvent(cl: ClassLoader): Any {
        val nowNs = SystemClock.elapsedRealtimeNanos()
        val m = newInstance("android.hardware.location.GnssMeasurement")
        setField(m, "mSvid", 24)
        setField(m, "mTimeOffsetNanos", 0.0)
        setField(m, "mState", 1)                                  // TOW 已解码
        setField(m, "mReceivedSvTimeNanos", nowNs - 0.07e9)       // 伪距 ~0.07 光程
        setField(m, "mReceivedSvTimeUncertaintyNanos", 1000000L)
        setField(m, "mPseudorangeRateMetersPerSecond", 0.0)
        setField(m, "mPseudorangeRateUncertaintyMetersPerSecond", 0.01)
        setField(m, "mAccumulatedDeltaRangeState", 0)
        setField(m, "mAccumulatedDeltaRangeMeters", 0.0)
        setField(m, "mCarrierFrequencyHz", 1575.42e6)
        setField(m, "mMultipathIndicator", 0)
        setField(m, "mSnr", (38f + Math.random() * 10f).toFloat())
        setField(m, "mConstellationType", 1)
        setField(m, "mCarrierToNoiseDbHz", 42f)
        setField(m, "mBasebandCn0DbHz", 42f)

        val clock = newInstance("android.hardware.location.GnssClock")
        setField(clock, "mLeapSecond", 18)
        setField(clock, "mTimeNs", nowNs)
        setField(clock, "mFullBiasNs", -1200000000L)
        setField(clock, "mBiasNs", 1200000000.0)

        val eventClass = Class.forName("android.location.GnssMeasurementsEvent", true, cl)
        val ctor = eventClass.getConstructor(
            Class.forName("android.hardware.location.GnssClock", true, cl),
            Array<Any>::class.java
        )
        return ctor.newInstance(clock, arrayOf(m))
    }

    // ================= 传感器数据 =================
    // 手机姿态假设：竖握微前倾（走路常见姿态）
    private val gravityDevice = floatArrayOf(1.2f, -0.8f, 9.75f)

    fun buildSensorEvent(sensor: Sensor, engine: TrajectoryEngine): SensorEvent {
        val ev = Class.forName("android.hardware.SensorEvent", true, Any::class.java.classLoader)
            .getDeclaredConstructor().newInstance() as SensorEvent
        setField(ev, "accuracy", SensorManager.SENSOR_STATUS_ACCURACY_HIGH)
        setField(ev, "sensor", sensor)
        setField(ev, "timestamp", SystemClock.elapsedRealtimeNanos())
        when (sensor.type) {
            Sensor.TYPE_ACCELEROMETER -> {
                // 行走步频分量 2Hz ±0.4 + 轨迹噪声
                val t = SystemClock.elapsedRealtimeNanos() / 1e9
                val step = 0.4f * sin(2 * PI * t * 2).toFloat()
                setField(ev, "values", floatArrayOf(
                    (gravityDevice[0] + step + (Math.random() - 0.5) * 0.15).toFloat(),
                    (gravityDevice[1] + (Math.random() - 0.5) * 0.15).toFloat(),
                    (gravityDevice[2] + step * 0.3 + (Math.random() - 0.5) * 0.15).toFloat()
                ))
            }
            Sensor.TYPE_GYROSCOPE -> {
                val dh = engine.lastHeadingDelta() * PI / 180
                setField(ev, "values", floatArrayOf(
                    ((Math.random() - 0.5) * 0.02).toFloat(),
                    ((Math.random() - 0.5) * 0.02).toFloat(),
                    (dh + (Math.random() - 0.5) * 0.02).toFloat()
                ))
            }
            Sensor.TYPE_ROTATION_VECTOR, Sensor.TYPE_GAME_ROTATION_VECTOR -> {
                // 航向角 → 四元数（绕 Z 轴旋转）
                val h = engine.currentHeading() * PI / 180
                setField(ev, "values", floatArrayOf(cos(h / 2).toFloat(), 0f, 0f, sin(h / 2).toFloat()))
            }
            Sensor.TYPE_LINEAR_ACCELERATION -> {
                setField(ev, "values", floatArrayOf(
                    ((Math.random() - 0.5) * 0.2).toFloat(),
                    ((Math.random() - 0.5) * 0.2).toFloat(),
                    ((Math.random() - 0.5) * 0.2).toFloat()
                ))
            }
            Sensor.TYPE_GRAVITY -> setField(ev, "values", gravityDevice.clone())
        }
        return ev
    }
}
