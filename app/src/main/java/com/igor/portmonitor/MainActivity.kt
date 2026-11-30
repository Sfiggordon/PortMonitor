package com.igor.portmonitor

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.drawable.GradientDrawable
import android.hardware.usb.UsbManager
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.TextView

class MainActivity : Activity() {

    private lateinit var statusCircle: View
    private lateinit var statusText: TextView
    private lateinit var batteryText: TextView
    private lateinit var portsText: TextView
    private lateinit var devicesText: TextView
    private lateinit var usbManager: UsbManager

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            refresh()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        statusCircle = findViewById(R.id.statusCircle)
        statusText = findViewById(R.id.statusText)
        batteryText = findViewById(R.id.batteryText)
        portsText = findViewById(R.id.portsText)
        devicesText = findViewById(R.id.devicesText)

        usbManager = getSystemService(Context.USB_SERVICE) as UsbManager
    }

    override fun onResume() {
        super.onResume()
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
            addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
            addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
        }
        // Android 13+ requires an explicit exported flag for runtime receivers.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(receiver, filter)
        }
        refresh()
    }

    override fun onPause() {
        super.onPause()
        unregisterReceiver(receiver)
    }

    private fun refresh() {
        val batteryIntent = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))

        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val plugged = batteryIntent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1) ?: -1
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val percent = if (level >= 0 && scale > 0) level * 100 / scale else -1

        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL
        val isUsbPowered = plugged == BatteryManager.BATTERY_PLUGGED_USB

        val devices = usbManager.deviceList
        val hasUsbDevices = devices.isNotEmpty()
        val hasUsbHost = packageManager.hasSystemFeature(PackageManager.FEATURE_USB_HOST)

        val chargeWord = when (status) {
            BatteryManager.BATTERY_STATUS_CHARGING -> "заряжается"
            BatteryManager.BATTERY_STATUS_DISCHARGING -> "разряжается"
            BatteryManager.BATTERY_STATUS_FULL -> "заряжено полностью"
            BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "не заряжается"
            else -> "неизвестно"
        }

        val plugWord = when (plugged) {
            BatteryManager.BATTERY_PLUGGED_USB -> "USB / Type-C"
            BatteryManager.BATTERY_PLUGGED_AC -> "сетевой адаптер"
            BatteryManager.BATTERY_PLUGGED_WIRELESS -> "беспроводная"
            else -> "нет"
        }

        batteryText.text = "Батарея: $percent%, $chargeWord"
        portsText.text = "Питание через: $plugWord\nUSB-хост (OTG): " +
                if (hasUsbHost) "поддерживается" else "не поддерживается"

        devicesText.text = if (hasUsbDevices) {
            devices.values.joinToString("\n") {
                "${it.deviceName}  (vendor ${it.vendorId}, product ${it.productId})"
            }
        } else {
            "нет"
        }

        val isConnected = isCharging || isUsbPowered || hasUsbDevices

        statusCircle.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(if (isConnected) 0xFF2E7D32.toInt() else 0xFFC62828.toInt())
        }
        statusText.text = if (isConnected) "подключено" else "нет подключения"
    }
}
