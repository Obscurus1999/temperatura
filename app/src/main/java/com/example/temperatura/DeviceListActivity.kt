package com.example.temperatura

import android.Manifest
import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.ListView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import android.bluetooth.BluetoothSocket
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.UUID
class DeviceListActivity : AppCompatActivity() {

    private val btAdapter: BluetoothAdapter? = BluetoothAdapter.getDefaultAdapter()
    private lateinit var listView: ListView
    private val devicesList = mutableListOf<BluetoothDevice>()
    private lateinit var adapter: ArrayAdapter<String>
    private val REQUEST_BLUETOOTH_PERMISSIONS = 1

    // Launcher para habilitar Bluetooth
    private val enableBluetoothLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            // Bluetooth activado
            scanDevices()
        } else {
            Toast.makeText(this, "Bluetooth no habilitado", Toast.LENGTH_SHORT).show()
        }
    }

    // BroadcastReceiver para discovery
    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (BluetoothDevice.ACTION_FOUND == intent.action) {
                val device: BluetoothDevice? =
                    intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                device?.let {
                    if (!devicesList.contains(it)) {
                        devicesList.add(it)
                        val deviceName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                            ActivityCompat.checkSelfPermission(
                                this@DeviceListActivity,
                                Manifest.permission.BLUETOOTH_CONNECT
                            ) != PackageManager.PERMISSION_GRANTED
                        ) "Desconocido" else it.name ?: "Desconocido"

                        adapter.add("$deviceName (${it.address})")
                    }
                }
            }
        }
    }

    private val MY_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_device_list)

        listView = findViewById(R.id.lvDevices)
        adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, mutableListOf())
        listView.adapter = adapter

        checkBluetooth()
        checkPermissionsAndScan()

        listView.setOnItemClickListener { _, _, position, _ ->
            val device = devicesList[position]

            Toast.makeText(this, "Conectando con ${device.name}...", Toast.LENGTH_SHORT).show()

            lifecycleScope.launch {
                val success = withContext(Dispatchers.IO) {
                    try {
                        val socket: BluetoothSocket =
                            device.createRfcommSocketToServiceRecord(MY_UUID)
                        socket.connect()
                        socket.close()
                        true
                    } catch (e: IOException) {
                        e.printStackTrace()
                        false
                    }
                }

                if (success) {
                    Toast.makeText(this@DeviceListActivity, "Conectado correctamente", Toast.LENGTH_SHORT).show()
                    val intent = Intent(this@DeviceListActivity, BluetoothActivity::class.java)
                    intent.putExtra("deviceAddress", device.address)
                    startActivity(intent)
                } else {
                    Toast.makeText(this@DeviceListActivity, "Error al conectar con el dispositivo", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun checkBluetooth() {
        if (btAdapter == null) {
            Toast.makeText(this, "Bluetooth no soportado", Toast.LENGTH_SHORT).show()
            finish()
        } else if (!btAdapter.isEnabled) {
            val intent = Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)
            enableBluetoothLauncher.launch(intent)
        }
    }

    private fun checkPermissionsAndScan() {
        val permissionsNeeded = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (ActivityCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED)
                permissionsNeeded.add(Manifest.permission.BLUETOOTH_CONNECT)
            if (ActivityCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_SCAN) != PackageManager.PERMISSION_GRANTED)
                permissionsNeeded.add(Manifest.permission.BLUETOOTH_SCAN)
        } else {
            if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED)
                permissionsNeeded.add(Manifest.permission.ACCESS_FINE_LOCATION)
            if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED)
                permissionsNeeded.add(Manifest.permission.ACCESS_COARSE_LOCATION)
        }

        if (permissionsNeeded.isNotEmpty()) {
            ActivityCompat.requestPermissions(this, permissionsNeeded.toTypedArray(), REQUEST_BLUETOOTH_PERMISSIONS)
        } else {
            scanDevices()
        }
    }

    private fun scanDevices() {
        adapter.clear()
        devicesList.clear()

        // Dispositivos emparejados
        try {
            val pairedDevices = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                ActivityCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
            ) null else btAdapter?.bondedDevices

            pairedDevices?.forEach { device ->
                devicesList.add(device)
                val deviceName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    ActivityCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
                ) "Desconocido" else device.name ?: "Desconocido"

                adapter.add("$deviceName (${device.address})")
            }
        } catch (e: SecurityException) {
            Toast.makeText(this, "Permiso Bluetooth no concedido", Toast.LENGTH_SHORT).show()
        }

        // Discovery de nuevos dispositivos
        val filter = IntentFilter(BluetoothDevice.ACTION_FOUND)
        registerReceiver(receiver, filter)

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                ActivityCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_SCAN) != PackageManager.PERMISSION_GRANTED
            ) return
            btAdapter?.startDiscovery()
        } catch (e: SecurityException) {
            Toast.makeText(this, "No se puede iniciar discovery: permiso denegado", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_BLUETOOTH_PERMISSIONS) {
            if (grantResults.all { it == PackageManager.PERMISSION_GRANTED }) {
                Toast.makeText(this, "Permisos concedidos ✅", Toast.LENGTH_SHORT).show()
                scanDevices()
            } else {
                Toast.makeText(this, "Permisos denegados ❌, no se puede usar Bluetooth", Toast.LENGTH_LONG).show()
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        unregisterReceiver(receiver)
    }
}
