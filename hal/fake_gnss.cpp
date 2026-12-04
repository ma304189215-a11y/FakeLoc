// fake_gnss.cpp — L5：GNSS HAL 源头伪造【AIDL 版】
// 你的 13 Ultra 实测：/vendor/lib64/hw/android.hardware.gnss-aidl-impl-qti.so
// → AIDL 接口（android.hardware.gnss），不是 HIDL 2.2
// 入口符号：IF_Gnss_getService（编译后用 nm -D 验证，见 README）
// 字段名以你 repo 到的 aidl 头文件为准，编译报错指哪改哪

#include <android/hardware/gnss/IF_Gnss.h>
#include <android/hardware/gnss/IF_GnssCallback.h>
#include <android/hardware/gnss/GnssLocation.h>
#include <android/hardware/gnss/GnssStatus.h>
#include <android/hardware/gnss/GnssMeasurementsEvent.h>
#include <android/hardware/gnss/GnssClock.h>
#include <android/hardware/gnss/GnssMeasurement.h>
#include <android/binder_ndk/BnSerializable.h>
#include <android/binder_auto_utils.h>
#include <log/log.h>
#include <thread>
#include <chrono>
#include <cstdio>
#include <memory>
#include <string>
#include <vector>

using aidl::android::hardware::gnss::IF_Gnss;
using aidl::android::hardware::gnss::IF_GnssCallback;
using aidl::android::hardware::gnss::GnssLocation;
using aidl::android::hardware::gnss::GnssStatus;
using aidl::android::hardware::gnss::GnssMeasurementsEvent;
using aidl::android::hardware::gnss::GnssClock;
using aidl::android::hardware::gnss::GnssMeasurement;
using ndk::ScopedAStatus;

// ---------- 配置：从模块目录读 config.txt（lat lon speed bearing）----------
static double g_lat = 39.9042, g_lon = 116.4074;
static float g_speed = 0.f, g_bearing = 0.f;

static void loadConfig() {
    FILE* f = fopen("/data/adb/modules/fake_gnss_hal/config.txt", "r");
    if (!f) return;
    float lat, lon, spd, brg;
    if (fscanf(f, "%f %f %f %f", &lat, &lon, &spd, &brg) == 4) {
        g_lat = lat; g_lon = lon; g_speed = spd; g_bearing = brg;
    }
    fclose(f);
}

// ---------- 假数据 ----------
static GnssLocation fakeLocation() {
    GnssLocation loc;
    loc.gnssLocationFlags = 0xFF;  // HAS_LAT_LONG|ALTITUDE|SPEED|BEARING|各精度位
    loc.latitudeDegrees = g_lat;
    loc.longitudeDegrees = g_lon;
    loc.altitude = 0;
    loc.speed = g_speed;
    loc.bearing = g_bearing;
    loc.horizontalAccuracy = 4.0;
    loc.verticalAccuracy = 5.0;
    loc.speedAccuracy = 0.5;
    loc.bearingAccuracy = 1.0;
    loc.timestamp = 1234567890000LL;
    return loc;
}

static GnssStatus fakeStatus() {
    GnssStatus st;
    const int n = 10;
    st.svidWithFlagsArray.resize(n);
    st.cn0DbHzArray.resize(n);
    st.elevationArray.resize(n);
    st.azimuthArray.resize(n);
    st.carrierFrequencyArray.resize(n);
    st.constellationTypeArray.resize(n);
    for (int i = 0; i < n; i++) {
        int svid = (i < 6) ? (19 + i) : (i < 8 ? (80 + i - 6) : (42 + i - 8));
        st.svidWithFlagsArray[i] = svid | 0x0100 | 0x0200;   // ephemeris|almanac
        st.cn0DbHzArray[i] = 38.f + (i * 1.3f);
        st.elevationArray[i] = 15.f + (i * 6.7f);
        st.azimuthArray[i] = (i * 36.f);
        st.carrierFrequencyArray[i] = 1575.42e6;
        st.constellationTypeArray[i] = (i < 6) ? 1 : (i < 8 ? 2 : 4);  // GPS/GLONASS/北斗
    }
    return st;
}

static GnssMeasurementsEvent fakeMeasurements() {
    GnssMeasurementsEvent ev;
    ev.clock.gnssClockFlags = 0x2E;  // LEAP|FULL_BIAS|BIAS|TIME_UNCERTAINTY
    ev.clock.leapSeconds = 18;
    ev.clock.timeNanos = 1234567890000000000LL;
    ev.clock.timeUncertaintyNanos = 1e6;
    ev.clock.fullBiasNanos = -1200000000LL;
    ev.clock.biasNanos = 1200000000.0;
    ev.clock.biasUncertaintyNanos = 100000;
    ev.measurements.resize(1);
    auto& m = ev.measurements[0];
    m.constellationType = 1;  // GPS
    m.svId = 24;
    m.timeOffsetNanos = 0;
    m.state = 1;                          // TOW_DECODED
    m.receivedSvTimeInNs = 123456789000000000LL;
    m.receivedSvTimeUncertaintyInNs = 1000000;
    m.pseudorangeRateMps = 0;
    m.pseudorangeRateUncertaintyMps = 0.01;
    m.accumulatedDeltaRangeState = 0;
    m.accumulatedDeltaRangeM = 0;
    m.carrierFrequencyHz = 1575.42e6;
    m.carrierCycles = 0;
    m.carrierPhase = 0;
    m.carrierPhaseUncertainty = 0;
    m.multipathIndicator = 0;             // UNKNOWN
    m.signalToNoiseRatioDb = 42.f;
    m.agcLevelDb = 0;
    m.basebandCn0DbHz = 42.f;
    return ev;
}

// ---------- 假 IF_Gnss 实现 ----------
class FakeGnss : public IF_Gnss {
public:
    std::shared_ptr<IF_GnssCallback> cb;
    std::thread pusher;
    bool pushing = false;

    ScopedAStatus setCallback(const std::shared_ptr<IF_GnssCallback>& c) override {
        cb = c;
        if (!pushing) {
            pushing = true;
            pusher = std::thread([this] {
                while (true) {
                    auto c = cb;
                    if (!c) break;
                    c->gnssLocationCb(fakeLocation());
                    c->gnssStatusCb(fakeStatus());
                    c->gnssMeasurementCb(fakeMeasurements());
                    std::this_thread::sleep_for(std::chrono::milliseconds(1000));
                }
            });
        }
        return ScopedAStatus::ok();
    }

    ScopedAStatus start() override { ALOGI("fake_gnss: start"); return ScopedAStatus::ok(); }
    ScopedAStatus stop() override { ALOGI("fake_gnss: stop"); return ScopedAStatus::ok(); }

    ScopedAStatus getLastLocation(GnssLocation* _aidl_return) override {
        *_aidl_return = fakeLocation();
        return ScopedAStatus::ok();
    }

    ScopedAStatus getName(std::string* _aidl_return) override {
        *_aidl_return = "fake_gnss_hal";
        return ScopedAStatus::ok();
    }

    // 其余扩展全部返回空（伪造模式不需要真硬件）
    ScopedAStatus getExtensionXtra(std::shared_ptr<aidl::android::hardware::gnss::IXtra>* _aidl_return) override { *_aidl_return = nullptr; return ScopedAStatus::ok(); }
    ScopedAStatus getExtensionAGnss(std::shared_ptr<aidl::android::hardware::gnss::IAGnss>* _aidl_return) override { *_aidl_return = nullptr; return ScopedAStatus::ok(); }
    ScopedAStatus getExtensionAGnssRil(std::shared_ptr<aidl::android::hardware::gnss::IAGnssRil>* _aidl_return) override { *_aidl_return = nullptr; return ScopedAStatus::ok(); }
    ScopedAStatus getExtensionGnssConfiguration(std::shared_ptr<aidl::android::hardware::gnss::IGnssConfiguration>* _aidl_return) override { *_aidl_return = nullptr; return ScopedAStatus::ok(); }
    ScopedAStatus getExtensionGnssMeasurement(std::shared_ptr<aidl::android::hardware::gnss::IGnssMeasurement>* _aidl_return) override { *_aidl_return = nullptr; return ScopedAStatus::ok(); }
    ScopedAStatus getExtensionGnssDebug(std::shared_ptr<aidl::android::hardware::gnss::IGnssDebug>* _aidl_return) override { *_aidl_return = nullptr; return ScopedAStatus::ok(); }
    ScopedAStatus getExtensionGnssGeofencing(std::shared_ptr<aidl::android::hardware::gnss::IGnssGeofencing>* _aidl_return) override { *_aidl_return = nullptr; return ScopedAStatus::ok(); }
    ScopedAStatus getExtensionGnssNi(std::shared_ptr<aidl::android::hardware::gnss::IGnssNi>* _aidl_return) override { *_aidl_return = nullptr; return ScopedAStatus::ok(); }
    ScopedAStatus getExtensionNavigation(std::shared_ptr<aidl::android::hardware::gnss::IGnssNavigation>* _aidl_return) override { *_aidl_return = nullptr; return ScopedAStatus::ok(); }
    ScopedAStatus getExtensionGnssVisibilityControl(std::shared_ptr<aidl::android::hardware::gnss::IGnssVisibilityControl>* _aidl_return) override { *_aidl_return = nullptr; return ScopedAStatus::ok(); }
    ScopedAStatus getExtensionGnssAntennaInfo(std::shared_ptr<aidl::android::hardware::gnss::IGnssAntennaInfo>* _aidl_return) override { *_aidl_return = nullptr; return ScopedAStatus::ok(); }
    ScopedAStatus getExtensionGnssMeasurementCorrections(std::shared_ptr<aidl::android::hardware::gnss::IGnssMeasurementCorrections>* _aidl_return) override { *_aidl_return = nullptr; return ScopedAStatus::ok(); }
};

// ---- HAL 入口：AIDL 客户端库 dlopen 后 dlsym 这个符号 ----
extern "C" std::shared_ptr<IF_Gnss> IF_Gnss_getService() {
    loadConfig();
    return std::make_shared<FakeGnss>();
}
