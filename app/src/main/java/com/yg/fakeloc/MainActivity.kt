package com.yg.fakeloc

import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.Switch
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import de.robv.android.xposed.XSharedPreferences
import java.io.File

/**
 * 配置界面：写完 XSharedPreferences 并开放跨进程读权限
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
            val p = XSharedPreferences(this.packageName, "fake_loc")
            p.edit().apply {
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

            // XSharedPreferences 跨进程读需要文件可读
            File("/data/data/$packageName/shared_prefs/fake_loc.xml")
                .setReadable(true, false)

            Toast.makeText(this, "已保存，强制停止目标 app 后生效", Toast.LENGTH_LONG).show()
        }
    }
}
