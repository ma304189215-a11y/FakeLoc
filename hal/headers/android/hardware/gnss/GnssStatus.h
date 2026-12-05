#pragma once
#include <vector>
namespace aidl::android::hardware::gnss {
class GnssStatus {
public:
    GnssStatus() = default;
    std::vector<int32_t> svidWithFlagsArray;
    std::vector<double> cn0DbHzArray;
    std::vector<double> elevationArray;
    std::vector<double> azimuthArray;
    std::vector<double> carrierFrequencyArray;
    std::vector<int32_t> constellationTypeArray;
};
}  // namespace
