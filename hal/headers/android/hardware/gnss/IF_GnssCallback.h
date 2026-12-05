#pragma once
#include <android/binder_auto_utils.h>
#include "GnssLocation.h"
#include "GnssStatus.h"
#include "GnssMeasurementsEvent.h"
#include <memory>
namespace aidl::android::hardware::gnss {
class IF_GnssCallback {
public:
    virtual ~IF_GnssCallback() = default;
    virtual ndk::ScopedAStatus gnssLocationCb(const GnssLocation& location) = 0;
    virtual ndk::ScopedAStatus gnssStatusCb(const GnssStatus& status) = 0;
    virtual ndk::ScopedAStatus gnssMeasurementCb(const GnssMeasurementsEvent& event) = 0;
};
}  // namespace
