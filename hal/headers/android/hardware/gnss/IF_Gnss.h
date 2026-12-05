// AIDL 生成接口头（按 android.hardware.gnss AIDL codegen 规范手写）
#pragma once
#include <android/binder_auto_utils.h>
#include <android/hardware/gnss/GnssLocation.h>
#include <android/hardware/gnss/IF_GnssCallback.h>
#include <memory>
#include <string>
#include <vector>

namespace aidl::android::hardware::gnss {

class IF_Gnss {
public:
    virtual ~IF_Gnss() = default;
    virtual ndk::ScopedAStatus setCallback(const std::shared_ptr<IF_GnssCallback>& callback) = 0;
    virtual ndk::ScopedAStatus start() = 0;
    virtual ndk::ScopedAStatus stop() = 0;
    virtual ndk::ScopedAStatus getLastLocation(GnssLocation* _aidl_return) = 0;
    virtual ndk::ScopedAStatus getName(std::string* _aidl_return) = 0;
    virtual ndk::ScopedAStatus getExtensionXtra(std::shared_ptr<IXtra>* _aidl_return) = 0;
    virtual ndk::ScopedAStatus getExtensionAGnss(std::shared_ptr<IAGnss>* _aidl_return) = 0;
    virtual ndk::ScopedAStatus getExtensionAGnssRil(std::shared_ptr<IAGnssRil>* _aidl_return) = 0;
    virtual ndk::ScopedAStatus getExtensionGnssConfiguration(std::shared_ptr<IGnssConfiguration>* _aidl_return) = 0;
    virtual ndk::ScopedAStatus getExtensionGnssMeasurement(std::shared_ptr<IGnssMeasurement>* _aidl_return) = 0;
    virtual ndk::ScopedAStatus getExtensionGnssDebug(std::shared_ptr<IGnssDebug>* _aidl_return) = 0;
    virtual ndk::ScopedAStatus getExtensionGnssGeofencing(std::shared_ptr<IGnssGeofencing>* _aidl_return) = 0;
    virtual ndk::ScopedAStatus getExtensionGnssNi(std::shared_ptr<IGnssNi>* _aidl_return) = 0;
    virtual ndk::ScopedAStatus getExtensionNavigation(std::shared_ptr<IGnssNavigation>* _aidl_return) = 0;
    virtual ndk::ScopedAStatus getExtensionGnssVisibilityControl(std::shared_ptr<IGnssVisibilityControl>* _aidl_return) = 0;
    virtual ndk::ScopedAStatus getExtensionGnssAntennaInfo(std::shared_ptr<IGnssAntennaInfo>* _aidl_return) = 0;
    virtual ndk::ScopedAStatus getExtensionGnssMeasurementCorrections(std::shared_ptr<IGnssMeasurementCorrections>* _aidl_return) = 0;
};

class BnGnss : public ndk::BnInterface<IF_Gnss> {
public:
    BnGnss() = default;
    ndk::ScopedAStatus setCallback(const std::shared_ptr<IF_GnssCallback>& callback) override {
        return IF_Gnss::setCallback(callback);
    }
    ndk::ScopedAStatus start() override { return IF_Gnss::start(); }
    ndk::ScopedAStatus stop() override { return IF_Gnss::stop(); }
    ndk::ScopedAStatus getLastLocation(GnssLocation* _aidl_return) override { return IF_Gnss::getLastLocation(_aidl_return); }
    ndk::ScopedAStatus getName(std::string* _aidl_return) override { return IF_Gnss::getName(_aidl_return); }
    ndk::ScopedAStatus getExtensionXtra(std::shared_ptr<IXtra>* _aidl_return) override { return IF_Gnss::getExtensionXtra(_aidl_return); }
    ndk::ScopedAStatus getExtensionAGnss(std::shared_ptr<IAGnss>* _aidl_return) override { return IF_Gnss::getExtensionAGnss(_aidl_return); }
    ndk::ScopedAStatus getExtensionAGnssRil(std::shared_ptr<IAGnssRil>* _aidl_return) override { return IF_Gnss::getExtensionAGnssRil(_aidl_return); }
    ndk::ScopedAStatus getExtensionGnssConfiguration(std::shared_ptr<IGnssConfiguration>* _aidl_return) override { return IF_Gnss::getExtensionGnssConfiguration(_aidl_return); }
    ndk::ScopedAStatus getExtensionGnssMeasurement(std::shared_ptr<IGnssMeasurement>* _aidl_return) override { return IF_Gnss::getExtensionGnssMeasurement(_aidl_return); }
    ndk::ScopedAStatus getExtensionGnssDebug(std::shared_ptr<IGnssDebug>* _aidl_return) override { return IF_Gnss::getExtensionGnssDebug(_aidl_return); }
    ndk::ScopedAStatus getExtensionGnssGeofencing(std::shared_ptr<IGnssGeofencing>* _aidl_return) override { return IF_Gnss::getExtensionGnssGeofencing(_aidl_return); }
    ndk::ScopedAStatus getExtensionGnssNi(std::shared_ptr<IGnssNi>* _aidl_return) override { return IF_Gnss::getExtensionGnssNi(_aidl_return); }
    ndk::ScopedAStatus getExtensionNavigation(std::shared_ptr<IGnssNavigation>* _aidl_return) override { return IF_Gnss::getExtensionNavigation(_aidl_return); }
    ndk::ScopedAStatus getExtensionGnssVisibilityControl(std::shared_ptr<IGnssVisibilityControl>* _aidl_return) override { return IF_Gnss::getExtensionGnssVisibilityControl(_aidl_return); }
    ndk::ScopedAStatus getExtensionGnssAntennaInfo(std::shared_ptr<IGnssAntennaInfo>* _aidl_return) override { return IF_Gnss::getExtensionGnssAntennaInfo(_aidl_return); }
    ndk::ScopedAStatus getExtensionGnssMeasurementCorrections(std::shared_ptr<IGnssMeasurementCorrections>* _aidl_return) override { return IF_Gnss::getExtensionGnssMeasurementCorrections(_aidl_return); }
};

}  // namespace aidl::android::hardware::gnss
