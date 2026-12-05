#pragma once
namespace aidl::android::hardware::gnss {
class GnssClock {
public:
    GnssClock() = default;
    int32_t gnssClockFlags;
    int32_t leapSeconds;
    int64_t timeNanos;
    double timeUncertaintyNanos;
    int64_t fullBiasNanos;
    double biasNanos;
    double biasUncertaintyNanos;
    double driftNanos;
    double driftUncertaintyNanos;
};
}  // namespace
