#pragma once
#include <android/binder_auto_utils.h>
namespace aidl::android::hardware::gnss {
class IIGnssMeasurement {
public:
    virtual ~IIGnssMeasurement() = default;
};
}  // namespace
