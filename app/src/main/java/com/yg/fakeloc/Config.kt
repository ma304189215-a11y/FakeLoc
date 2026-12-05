package com.yg.fakeloc

import android.location.Location
import android.net.wifi.ScanResult
import android.os.SystemClock
import de.robv.android.xposed.XSharedPreferences

object Config {

    // ---- 配置项（UI 里改，写进 XSharedPreferences）----
    var enabled = false
    var lat = 39.9042          // 纬度
    var lon = 116.4074         // 经度
    var mode = "static"        // static / random / route / circle
    var mcc = "460"           // 运营商 MCC
    var mnc = "00"            // 运营商 MNC
    var ci = 12345            // 基站 CI
    var pci = 1               // PCI
    var tac = 43210           // TAC/LAC
    var earfcn = 3500         // EARFCN
    var nci = 123456789L      // 5G NR 时用
    var wifiCount = 3         // 伪造 WiFi 数量
    var fakeCell = false        // 是否伪造基站/WiFi（默认关）

    // ---- 读取 UI 写入的配置 ----
    fun reloadPrefs() {
        val p = XSharedPreferences("com.yg.fakeloc", "fake_loc")
        p.reload()
        enabled = p.getBoolean("enabled", false)
        lat = p.getString("lat", lat.toString())!!.toDouble()
        lon = p.getString("lon", lon.toString())!!.toDouble()
        mode = p.getString("mode", mode)!!
        mcc = p.getString("mcc", mcc)!!
        mnc = p.getString("mnc", mnc)!!
        ci = p.getInt("ci", ci)
        pci = p.getInt("pci", pci)
        tac = p.getInt("tac", tac)
        earfcn = p.getInt("earfcn", earfcn)
        nci = p.getLong("nci", nci)
        wifiCount = p.getInt("wifiCount", wifiCount)
        fakeCell = p.getBoolean("fakeCell", fakeCell)
    }

    // ---- 伪造定位（供 getCurrentLocation / getLastLocation 用）----
    fun fakeLocation(provider: String, engine: TrajectoryEngine): Location {
        val s = engine.step(1.0)
        return Location(provider).apply {
            latitude = s[0]
            longitude = s[1]
            // GPS 卫星级精度，基站级粗精度——和真实 provider 特征一致
            accuracy = if (provider == "gps") 4f else 80f
            speed = s[2].toFloat()
            bearing = s[3].toFloat()
            time = System.currentTimeMillis()
            elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
        }
    }

    // ---- 伪造 LTE 基站（mcc/mnc/ci/pci/tac 按目标城市真实值填）----
    fun fakeCellList(): List<Any> {
        val cl = Any::class.java.classLoader
        val cellInfo = newInstance(cl, "android.telephony.CellInfoLte")
        val identity = newInstance(cl, "android.telephony.CellIdentityLte")
        setField(identity, "mMccStr", mcc)
        setField(identity, "mMncStr", mnc)
        setField(identity, "mCi", ci)
        setField(identity, "mPci", pci)
        setField(identity, "mTac", tac)
        setField(identity, "mEarfcn", earfcn)
        setField(identity, "mNci", nci)
        setField(cellInfo, "cellIdentityLte", identity)
        // 信号强度：-85dBm 典型值
        val signal = newInstance(cl, "android.telephony.CellSignalStrengthLte")
        setField(signal, "mRsrp", -85)
        setField(signal, "mRsrq", -10)
        setField(signal, "mRssrp", -85)
        setField(cellInfo, "cellSignalStrength", signal)
        return listOf(cellInfo)
    }

    // ---- 伪造 WiFi 扫描结果（BSSID 的 OUI 前缀查厂商，别乱编）----
    fun fakeWifiList(): List<ScanResult> {
        val list = mutableListOf<ScanResult>()
        repeat(wifiCount.coerceIn(1, 8)) { i ->
            val r = ScanResult()
            setField(r, "SSID", "WiFi-$i")
            setField(r, "BSSID", "AA:BB:CC:DD:EE:${i.toString(16).padStart(2, '0').uppercase()}")
            setField(r, "caps", "[WPA2-PSK-CCMP][ESS]")
            setField(r, "level", (-40 - i * 5))
            setField(r, "frequency", 5180 + i * 5)
            setField(r, "timestamp", System.currentTimeMillis())
            list.add(r)
        }
        return list
    }

    private fun newInstance(cl: ClassLoader, className: String): Any {
        return Class.forName(className, true, cl)
            .getDeclaredConstructor().newInstance()
    }

    private fun setField(target: Any, name: String, value: Any?) {
        try {
            target.javaClass.getDeclaredField(name).apply {
                isAccessible = true
                set(target, value)
            }
        } catch (_: Exception) {
        }
    }
}
