package com.yg.fakeloc

import android.hardware.Sensor
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.SystemClock
import android.telephony.TelephonyManager
import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage
import java.util.concurrent.Executors

/**
 * FakeLoc Hook —— 五层伪造定位
 * L2：mock 标记抹除 + 基站(getAllCellInfo/getCellLocation) + WiFi(getScanResults)
 * L2b：抹「模拟位置」设置项（美团众包检测点）
 * L2c：隐藏 Xposed/root 管理器（美团 FingerprintManager 检测点）
 * L3：GnssStatus 卫星注入 + GnssMeasurement 测量注入 + getCurrentLocation/getLastLocation
 * L4：传感器融合伪造（和伪造轨迹自洽）
 */
class FakeLocHook : IXposedHookLoadPackage {

    companion object {
        inline fun safeHook(block: () -> Unit) {
            try { block() } catch (t: Throwable) {
                android.util.Log.i("FakeLoc", "hook skip: " + t.message)
            }
        }

        private var sharedEngine: TrajectoryEngine? = null

        fun feedFake(listener: Any, provider: String) {
            try {
                if (sharedEngine == null) {
                    sharedEngine = TrajectoryEngine(Config.mode).apply {
                        setBase(Config.lat, Config.lon)
                    }
                    de.robv.android.xposed.XposedBridge.log("FakeLoc engine init at ${Config.lat},${Config.lon} mode=${Config.mode}")
                }
                val eng = sharedEngine!!
                java.util.concurrent.Executors.newSingleThreadScheduledExecutor()
                    .scheduleAtFixedRate({
                        try {
                            val loc = Config.fakeLocation(provider, eng)
                            XposedHelpers.callMethod(listener, "onLocationChanged", loc)
                            de.robv.android.xposed.XposedBridge.log("FakeLoc feed ${loc.latitude},${loc.longitude}")
                        } catch (_: Throwable) {
                        }
                    }, 1, 2, java.util.concurrent.TimeUnit.SECONDS)
                de.robv.android.xposed.XposedBridge.log("FakeLoc feedFake registered prov=$provider")
            } catch (t: Throwable) {
                de.robv.android.xposed.XposedBridge.log("FakeLoc feedFake fail: " + t.message)
            }
        }
    }

    override fun handleLoadPackage(lpp: XC_LoadPackage.LoadPackageParam) {
        // 哨兵：hook 一旦在此 app 进程运行，写标记文件（取证用）
        try {
            de.robv.android.xposed.XposedBridge.log("FakeLoc HOOK_LOADED_IN=" + lpp.packageName)
        } catch (_: Exception) {
        }
        if (lpp.packageName == "com.yg.fakeloc") return
        Config.reloadPrefs()
        if (!Config.enabled) return

        val cl = lpp.classLoader
        val engine = TrajectoryEngine(Config.mode).apply {
            setBase(Config.lat, Config.lon)
        }

        try {
        runAllHooks(lpp, cl, engine)
        } catch (t: Throwable) {
            android.util.Log.i("FakeLoc", "TOP LEVEL FAIL: " + t.message)
        }
    }

    private fun runAllHooks(lpp: XC_LoadPackage.LoadPackageParam, cl: ClassLoader, engine: TrajectoryEngine) {
        // 探针：美团每次调 LocationManager 任何方法都打日志（定位路径取证）
        safeHook {
            val lmCl = Class.forName("android.location.LocationManager", false, cl)
            for (m in lmCl.declaredMethods) {
                if (m.name.startsWith("get") || m.name.startsWith("request")
                    || m.name == "isProviderEnabled" || m.name == "getProviders") {
                    try {
                        XposedHelpers.findAndHookMethod(lmCl, m.name, *m.parameterTypes,
                            object : XC_MethodHook() {
                                override fun beforeHookedMethod(p: XC_MethodHook.MethodHookParam) {
                                    de.robv.android.xposed.XposedBridge.log("FakeLoc LM_CALL: " + p.method?.name + " args=" + p.args?.map { it?.javaClass?.simpleName })
                                }
                            })
                    } catch (_: Throwable) {
                    }
                }
            }
        }
        // ================= L2：mock 标记抹除 =================
        XposedHelpers.findAndHookMethod("android.location.Location", cl, "isFromMockProvider",
            object : XC_MethodHook() {
                override fun beforeHookedMethod(p: XC_MethodHook.MethodHookParam) {
                    p.result = false
                }
            })

        // ================= L2b：抹「模拟位置」设置项 =================
        // 美团众包读 Settings.Secure 的 mock_location / mock_location_app，
        // 检测到就弹「模拟位置已开启，请关闭」拦截框
        XposedHelpers.findAndHookMethod("android.provider.Settings\$Secure", cl,
            "getString", android.content.ContentResolver::class.java, String::class.java,
            object : XC_MethodHook() {
                override fun beforeHookedMethod(p: XC_MethodHook.MethodHookParam) {
                    val key = p.args[1] as? String
                    if (key == "mock_location" || key == "mock_location_app") p.result = null
                }
            })
        XposedHelpers.findAndHookMethod("android.provider.Settings\$Secure", cl,
            "getInt", android.content.ContentResolver::class.java, String::class.java,
            object : XC_MethodHook() {
                override fun beforeHookedMethod(p: XC_MethodHook.MethodHookParam) {
                    val key = p.args[1] as? String
                    if (key == "mock_location") p.result = 0
                }
            })

        // ================= L2c：隐藏 Xposed/root 管理器 =================
        // 美团 FingerprintManager 检测 de.robv.android.xposed.installer 包名
        val HIDDEN = setOf(
            "de.robv.android.xposed.installer",
            "org.lsposed.manager",
            "com.topjohnwu.magisk"
        )
        XposedHelpers.findAndHookMethod("android.app.ApplicationPackageManager", cl,
            "getInstalledPackages", Int::class.java,
            object : XC_MethodHook() {
                override fun afterHookedMethod(p: XC_MethodHook.MethodHookParam) {
                    val list = p.result as? List<*> ?: return
                    val filtered = mutableListOf<Any>()
                    for (item in list) {
                        val it = item ?: continue
                        try {
                            val pkg = it.javaClass.getDeclaredField("packageName").get(it) as? String
                            if (pkg !in HIDDEN) filtered.add(it)
                        } catch (_: Exception) {
                            filtered.add(it)
                        }
                    }
                    p.result = filtered
                }
            })
        XposedHelpers.findAndHookMethod("android.app.ApplicationPackageManager", cl,
            "getInstalledApplications", Int::class.java,
            object : XC_MethodHook() {
                override fun afterHookedMethod(p: XC_MethodHook.MethodHookParam) {
                    val list = p.result as? List<*> ?: return
                    val filtered = mutableListOf<Any>()
                    for (item in list) {
                        val it = item ?: continue
                        try {
                            val pkg = it.javaClass.getDeclaredField("packageName").get(it) as? String
                            if (pkg !in HIDDEN) filtered.add(it)
                        } catch (_: Exception) {
                            filtered.add(it)
                        }
                    }
                    p.result = filtered
                }
            })
        XposedHelpers.findAndHookMethod("android.app.ApplicationPackageManager", cl,
            "getPackageInfo", String::class.java, Int::class.java,
            object : XC_MethodHook() {
                override fun beforeHookedMethod(p: XC_MethodHook.MethodHookParam) {
                    val pkg = p.args[0] as? String
                    if (pkg != null && pkg in HIDDEN) {
                        throw android.content.pm.PackageManager.NameNotFoundException("not found")
                    }
                }
            })

        // ================= L2：伪造基站/WiFi（开关控制，默认关） =================
        // 人在南宁时用真实基站最安全；只有不在南宁、或拿到真 CI/TAC 时才开
        if (Config.fakeCell) {
            safeHook {
                XposedHelpers.findAndHookMethod(TelephonyManager::class.java, "getAllCellInfo",
                    object : XC_MethodHook() {
                        override fun beforeHookedMethod(p: XC_MethodHook.MethodHookParam) {
                            p.result = Config.fakeCellList()
                            de.robv.android.xposed.XposedBridge.log("FakeLoc cell hit ci=${Config.ci} tac=${Config.tac}")
                        }
                    })
            }
            safeHook {
                XposedHelpers.findAndHookMethod(TelephonyManager::class.java, "getCellLocation",
                    object : XC_MethodHook() {
                        override fun beforeHookedMethod(p: XC_MethodHook.MethodHookParam) {
                            val cls = Class.forName("android.telephony.GsmCellLocation")
                            val loc = cls.getDeclaredConstructor().newInstance()
                            cls.getMethod("setLac", Int::class.java).invoke(loc, Config.tac)
                            cls.getMethod("setCid", Int::class.java).invoke(loc, Config.ci)
                            p.result = loc
                        }
                    })
            }
            safeHook {
                XposedHelpers.findAndHookMethod(TelephonyManager::class.java, "getNeighboringCellInfo",
                    object : XC_MethodHook() {
                        override fun beforeHookedMethod(p: XC_MethodHook.MethodHookParam) {
                            p.result = emptyList<Any>()
                        }
                    })
            }
            safeHook {
                XposedHelpers.findAndHookMethod(WifiManager::class.java, "getScanResults",
                    object : XC_MethodHook() {
                        override fun beforeHookedMethod(p: XC_MethodHook.MethodHookParam) {
                            p.result = Config.fakeWifiList()
                        }
                    })
            }
            safeHook {
                XposedHelpers.findAndHookMethod(WifiInfo::class.java, "getBSSID",
                    object : XC_MethodHook() {
                        override fun beforeHookedMethod(p: XC_MethodHook.MethodHookParam) {
                            p.result = "AA:BB:CC:DD:EE:01"
                        }
                    })
            }
            safeHook {
                XposedHelpers.findAndHookMethod(WifiInfo::class.java, "getSSID",
                    object : XC_MethodHook() {
                        override fun beforeHookedMethod(p: XC_MethodHook.MethodHookParam) {
                            p.result = "\"HomeWiFi-5G\""
                        }
                    })
            }
        }

        // ================= L3a：GnssStatus 卫星注入 =================
        safeHook {
        XposedHelpers.findAndHookMethod("android.location.LocationManager", cl,
            "registerGnssStatusCallback",
            "android.location.GnssStatus\$Callback",
            java.util.concurrent.Executor::class.java,
            Array<Any>::class.java,
            object : XC_MethodHook() {
                override fun beforeHookedMethod(p: XC_MethodHook.MethodHookParam) {
                    val cb = p.args[0] as android.location.GnssStatus.Callback
                    Executors.newSingleThreadScheduledExecutor().scheduleAtFixedRate({
                        try {
                            val method = cb.javaClass.methods.first {
                                it.name.contains("GnssStatus") && it.parameterCount == 1
                            }
                            method.invoke(cb, FakeData.buildGnssStatus(cl))
                        } catch (_: Exception) {
                        }
                    }, 0, 1, java.util.concurrent.TimeUnit.SECONDS)
                    p.result = true
                }
            })
        }

        // ================= L3b：GNSS 原始测量注入 =================
        safeHook {
        XposedHelpers.findAndHookMethod("android.location.LocationManager", cl,
            "registerGnssMeasurementsCallback",
            "android.location.GnssMeasurementsEvent\$Callback",
            java.util.concurrent.Executor::class.java,
            Array<Any>::class.java,
            object : XC_MethodHook() {
                override fun beforeHookedMethod(p: XC_MethodHook.MethodHookParam) {
                    val cb = p.args[0] as android.location.GnssMeasurementsEvent.Callback
                    Executors.newSingleThreadScheduledExecutor().scheduleAtFixedRate({
                        try {
                            cb.onGnssMeasurementsReceived(
                                FakeData.buildMeasurementsEvent(cl)
                                    as android.location.GnssMeasurementsEvent
                            )
                        } catch (_: Exception) {
                        }
                    }, 0, 1, java.util.concurrent.TimeUnit.SECONDS)
                    p.result = true
                }
            })
        }

        // ================= L3c：getCurrentLocation / getLastLocation 直接伪造 =================
        safeHook {
        XposedHelpers.findAndHookMethod("android.location.LocationManager", cl,
            "getCurrentLocation", String::class.java,
            java.util.concurrent.Executor::class.java,
            Array<Any>::class.java,
            object : XC_MethodHook() {
                override fun beforeHookedMethod(p: XC_MethodHook.MethodHookParam) {
                    p.result = Config.fakeLocation(p.args[0] as String, engine)
                }
            })
        }

        safeHook {
        XposedHelpers.findAndHookMethod("android.location.LocationManager", cl,
            "getLastLocation", String::class.java,
            object : XC_MethodHook() {
                override fun beforeHookedMethod(p: XC_MethodHook.MethodHookParam) {
                    p.result = Config.fakeLocation(p.args[0] as String, engine)
                }
            })
        }

        // ================= L3d：requestLocationUpdates 持续定位（关键！）=================
        // 美团/高德定位 SDK 靠这个持续拿位置，不是 getLastLocation
        val locListenerCls = "android.location.LocationListener"
        val ll = try { Class.forName(locListenerCls, false, cl) } catch (_: Exception) { null }
        if (ll != null) {
            // 注册照常走完，afterHookedMethod 里拿到 listener，定时喂假坐标
            safeHook {
                XposedHelpers.findAndHookMethod("android.location.LocationManager", cl,
                    "requestLocationUpdates", String::class.java,
                    java.lang.Long::class.java, java.lang.Float::class.java, locListenerCls,
                    object : XC_MethodHook() {
                        override fun afterHookedMethod(p: XC_MethodHook.MethodHookParam) {
                            val listener = p.args[3]
                            val prov = p.args[0] as? String ?: "gps"
                            feedFake(listener, prov)
                        }
                    })
            }
            safeHook {
                XposedHelpers.findAndHookMethod("android.location.LocationManager", cl,
                    "requestLocationUpdates", String::class.java,
                    java.lang.Long::class.java, java.lang.Float::class.java, locListenerCls,
                    android.os.Looper::class.java,
                    object : XC_MethodHook() {
                        override fun afterHookedMethod(p: XC_MethodHook.MethodHookParam) {
                            val listener = p.args[3]
                            val prov = p.args[0] as? String ?: "gps"
                            feedFake(listener, prov)
                        }
                    })
            }
            safeHook {
                XposedHelpers.findAndHookMethod("android.location.LocationManager", cl,
                    "requestLocationUpdates", String::class.java,
                    java.lang.Long::class.java, java.lang.Float::class.java,
                    java.util.concurrent.Executor::class.java, locListenerCls,
                    object : XC_MethodHook() {
                        override fun afterHookedMethod(p: XC_MethodHook.MethodHookParam) {
                            val listener = p.args[4]
                            val prov = p.args[0] as? String ?: "gps"
                            feedFake(listener, prov)
                        }
                    })
            }
        }

        // ================= L4：传感器融合伪造 =================
        XposedHelpers.findAndHookMethod("android.hardware.SystemSensorManager", cl,
            "registerListener",
            "android.hardware.SensorEventListener", Sensor::class.java,
            Int::class.java, Int::class.java,
            java.util.concurrent.Executor::class.java,
            object : XC_MethodHook() {
                override fun beforeHookedMethod(p: XC_MethodHook.MethodHookParam) {
                    val listener = p.args[0] as android.hardware.SensorEventListener
                    val sensor = p.args[1] as Sensor
                    // 只伪造运动相关传感器，其他放行原注册
                    val types = setOf(1, 4, 9, 15, 16)
                    if (sensor.type !in types) return
                    val rateMs = (p.args[2] as Int / 1000).coerceIn(5, 200).toLong()
                    Executors.newSingleThreadScheduledExecutor().scheduleAtFixedRate({
                        try {
                            listener.onSensorChanged(FakeData.buildSensorEvent(sensor, engine))
                        } catch (_: Exception) {
                        }
                    }, 0, rateMs, java.util.concurrent.TimeUnit.MILLISECONDS)
                    p.result = true
                }
            })
        }
    }

