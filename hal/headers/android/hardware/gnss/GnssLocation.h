#pragma once
#include <android/binder_auto_utils.h>
namespace aidl::android::hardware::gnss {
class GnssLocation {
public:
    GnssLocation() = default;
    int32_t gnssLocationFlags;
    double latitudeDegrees;
    double longitudeDegrees;
    double altitude;
    float speed;
    float bearing;
    double horizontalAccuracy;
    double verticalAccuracy;
    float speedAccuracy;
    float bearingAccuracy;
    int64_t timestamp;
};
}  // namespace
