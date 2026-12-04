Magisk 模块说明
================

【目录要求】
Magisk 模块要求 vendor/ 目录结构完整。安装前需要：
  1. 先在手机上建好目录：
     adb shell mkdir -p /data/adb/modules/fake_gnss_hal/vendor
  2. 把编译好的 fake_gnss.so 放进去，改名为 HAL 库名：
     adb push fake_gnss.so /data/adb/modules/fake_gnss_hal/vendor/android.hardware.gnss@2.2.so
     （库名以第一步 adb ls 查到的为准，AIDL 版是 android.hardware.gnss.so）

【config.txt 格式】
纬度 经度 速度(m/s) 朝向(度)
39.9042 116.4074 0 0

【安装】
Magisk → 模块 → 从本地存储安装 → 选 fake_gnss_hal 文件夹 → 启用 → 重启

【恢复真 GPS】
Magisk 里禁用/卸载本模块 → 重启

【注意】
- HAL 层一开真 GPS 就死，纯伪造模式
- 换坐标：改 config.txt → 重启
- 你的 13 Ultra 实测是 AIDL 版（android.hardware.gnss-aidl-impl-qti.so），
  fake_gnss.cpp 已是 AIDL 写法（IF_Gnss_getService 入口）
- 编译后验证：nm -D fake_gnss.so | grep -i getservice
