#pragma once
#include <vector>
#include "GnssClock.h"
#include "GnssMeasurement.h"
namespace aidl::android::hardware::gnss {
class GnssMeasurementsEvent {
public:
    GnssMeasurementsEvent() = default;
    GnssClock clock;
    std::vector<GnssMeasurement> measurements;
};
}  // namespace
