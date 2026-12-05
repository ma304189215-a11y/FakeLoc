#pragma once
namespace aidl::android::hardware::gnss {
class GnssMeasurement {
public:
    GnssMeasurement() = default;
    int32_t constellationType;
    int32_t svId;
    double timeOffsetNanos;
    int32_t state;
    int64_t receivedSvTimeInNs;
    int64_t receivedSvTimeUncertaintyInNs;
    double pseudorangeRateMps;
    double pseudorangeRateUncertaintyMps;
    int32_t accumulatedDeltaRangeState;
    double accumulatedDeltaRangeM;
    double carrierFrequencyHz;
    int64_t carrierCycles;
    double carrierPhase;
    double carrierPhaseUncertainty;
    int32_t multipathIndicator;
    double signalToNoiseRatioDb;
    double agcLevelDb;
    double basebandCn0DbHz;
};
}  // namespace
