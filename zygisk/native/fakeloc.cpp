// FakeLoc Zygisk 模块 —— 独立注入，不依赖 LSPosed
// 阶段一：验证注入链路（匹配美团众包进程 + 读配置 + 日志）
// 阶段二：接 ART hook 引擎（pine/LSPlant）hook 定位 API

#include <cstring>
#include <cstdarg>
#include <cstdio>
#include <cstdlib>
#include <unistd.h>
#include <fcntl.h>
#include <android/log.h>

#include "zygisk.hpp"

#define TAG "FakeLocZ"
#define LOG_FILE "/data/local/tmp/fakelocz.log"
static void fileLog(const char *fmt, ...) {
    FILE *f = fopen(LOG_FILE, "a");
    if (!f) return;
    va_list ap; va_start(ap, fmt);
    vfprintf(f, fmt, ap);
    va_end(ap);
    fputc('\n', f);
    fclose(f);
}
#define LOGI(...) do { __android_log_print(ANDROID_LOG_INFO, TAG, __VA_ARGS__); fileLog(__VA_ARGS__); } while(0)

static const char *TARGET_PKG = "com.sankuai.meituan.dispatch.crowdsource";
static const char *CONFIG_PATH = "/data/adb/modules/fakelocz/config.txt";

struct FakeConfig {
    double lat = 22.8430;
    double lon = 108.3280;
    char mode[16] = "random";
};

static FakeConfig g_cfg;

static void loadConfig() {
    FILE *f = fopen(CONFIG_PATH, "r");
    if (!f) { LOGI("config not found, use default"); return; }
    fscanf(f, "%lf %lf %15s", &g_cfg.lat, &g_cfg.lon, g_cfg.mode);
    fclose(f);
    LOGI("config: lat=%.6f lon=%.6f mode=%s", g_cfg.lat, g_cfg.lon, g_cfg.mode);
}

class FakeLocModule : public zygisk::ModuleBase {
public:
    void onLoad(zygisk::Api *api, JNIEnv *env) override {
        this->api = api;
        this->env = env;
    }

    void preAppSpecialize(zygisk::AppSpecializeArgs *args) override {
        const char *process = env->GetStringUTFChars(args->nice_name, nullptr);
        bool target = (process != nullptr && strcmp(process, TARGET_PKG) == 0);
        LOGI("preAppSpecialize process=%s target=%d", process ? process : "?", target ? 1 : 0);
        env->ReleaseStringUTFChars(args->nice_name, process);
        if (!target) {
            // 非目标进程，让 Zygisk 尽快卸载本模块
            api->setOption(zygisk::Option::DLCLOSE_MODULE_LIBRARY);
            return;
        }
    }

    void postAppSpecialize(const zygisk::AppSpecializeArgs *args) override {
        LOGI("postAppSpecialize: in target process, loading config");
        loadConfig();
        // 阶段二接 hook 引擎
        LOGI("FakeLoc injected OK, pos=%.6f,%.6f mode=%s", g_cfg.lat, g_cfg.lon, g_cfg.mode);
    }

private:
    zygisk::Api *api;
    JNIEnv *env;
};

REGISTER_ZYGISK_MODULE(FakeLocModule)
