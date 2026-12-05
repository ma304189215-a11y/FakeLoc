package com.yg.fakeloc

import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.Switch
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import java.io.File

/**
 * 配置界面：用标准 SharedPreferences 写配置（不依赖 Xposed 类，
 * 模块自己的进程里没有 XposedBridge，直接用系统 API）
 * 文件位置不变：/data/data/com.yg.fakeloc/shared_prefs/fake_loc.xml
 * Hook 那边用 XSharedPreferences 跨进程读同一个文件
 */
class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val etLat = findViewById<EditText>(R.id.etLat)
        val etLon = findViewById<EditText>(R.id.etLon)
        val etCi = findViewById<EditText>(R.id.etCi)
        val etTac = findViewById<EditText>(R.id.etTac)
        val etMode = findViewById<EditText>(R.id.etMode)
        val sw = findViewById<Switch>(R.id.sw)

        findViewById<Button>(R.id.btnSave).setOnClickListener {
            val sp = getSharedPreferences("fake_loc", MODE_PRIVATE)
            sp.edit().apply {
                putBoolean("enabled", sw.isChecked)
                putString("lat", etLat.text.toString().ifBlank { Config.lat.toString() })
                putString("lon", etLon.text.toString().ifBlank { Config.lon.toString() })
                putString("mode", etMode.text.toString().ifBlank { "static" })
                putInt("ci", etCi.text.toString().toIntOrNull() ?: Config.ci)
                putInt("tac", etTac.text.toString().toIntOrNull() ?: Config.tac)
                putString("mcc", "460")
                putString("mnc", "00")
                putInt("wifiCount", 3)
            }.commit()

            // 让其他进程（LSPosed hook）能读到
            File("/data/data/$packageName/shared_prefs/fake_loc.xml")
                .setReadable(true, false)

            Toast.makeText(this, "已保存，强制停止美团众包后生效", Toast.LENGTH_LONG).show()
        }
    }
}
