package org.wireka

import android.app.*
import android.content.*
import android.location.Location
import android.location.LocationManager
import android.net.wifi.WifiManager
import android.os.*
import android.bluetooth.BluetoothAdapter
import android.bluetooth.le.*
import android.content.pm.ServiceInfo

class SurveyService: Service() {
    private val handler=Handler(Looper.getMainLooper()); private lateinit var wifi:WifiManager; private var ble:BluetoothLeScanner?=null; private var callback:ScanCallback?=null
    private val receiver=object:BroadcastReceiver(){ override fun onReceive(c:Context?,i:Intent?){ val loc=location()?:return; @Suppress("DEPRECATION") val list=wifi.scanResults; list.forEach { if(it.BSSID!=null) Store(this@SurveyService).add("wifi",it.BSSID.lowercase(),it.SSID.ifBlank{"Hidden network"},loc.latitude,loc.longitude,loc.accuracy,it.level,System.currentTimeMillis()) } } }
    override fun onCreate(){super.onCreate(); wifi=applicationContext.getSystemService(WIFI_SERVICE) as WifiManager; val channel=NotificationChannel("survey","Survey",NotificationManager.IMPORTANCE_LOW); getSystemService(NotificationManager::class.java).createNotificationChannel(channel); val n=Notification.Builder(this,"survey").setSmallIcon(android.R.drawable.ic_menu_mylocation).setContentTitle("Wireka is surveying").setContentText("Recording nearby radio observations with location").build(); if(Build.VERSION.SDK_INT>=34) startForeground(7,n,ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION or ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE) else startForeground(7,n)
        registerReceiver(receiver,IntentFilter(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION),RECEIVER_NOT_EXPORTED)
        try { ble=BluetoothAdapter.getDefaultAdapter()?.bluetoothLeScanner; callback=object:ScanCallback(){override fun onScanResult(type:Int,r:ScanResult){val l=location()?:return; val device=r.device; val id=try{device.address.lowercase()}catch(_:SecurityException){return}; val name=try{device.name?:r.scanRecord?.deviceName?:"Bluetooth device"}catch(_:SecurityException){r.scanRecord?.deviceName?:"Bluetooth device"}; Store(this@SurveyService).add("bluetooth",id,name,l.latitude,l.longitude,l.accuracy,r.rssi,System.currentTimeMillis())}}; ble?.startScan(callback) }catch(_:Exception){}
        handler.post(object:Runnable{override fun run(){try{wifi.startScan()}catch(_:Exception){};handler.postDelayed(this,15000)}})
    }
    private fun location():Location?=try { val lm=getSystemService(LOCATION_SERVICE) as LocationManager; (lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)?:lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)) }catch(_:SecurityException){null}
    override fun onDestroy(){handler.removeCallbacksAndMessages(null);try{unregisterReceiver(receiver);callback?.let{ble?.stopScan(it)}}catch(_:Exception){};super.onDestroy()}
    override fun onBind(i:Intent?)=null
}
