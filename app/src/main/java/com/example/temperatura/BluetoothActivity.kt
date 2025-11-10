package com.example.temperatura

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import androidx.appcompat.app.AppCompatActivity
import android.os.Bundle
import android.widget.*
import java.io.IOException
import java.util.*

class BluetoothActivity : AppCompatActivity() {

    private val btAdapter: BluetoothAdapter? = BluetoothAdapter.getDefaultAdapter()
    private var btSocket: BluetoothSocket? = null
    private lateinit var tvTemp: TextView
    private lateinit var btnLed: Button
    private lateinit var btnBuzzer: Button

    private var ledState = false
    private var buzzerState = false

    // UUID estándar SPP para HC-05
    private val btUUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_bluetooth)

        tvTemp = findViewById(R.id.tvTemp)
        btnLed = findViewById(R.id.btnLed)
        btnBuzzer = findViewById(R.id.btnBuzzer)

        val deviceAddress = intent.getStringExtra("deviceAddress")
        if (deviceAddress == null) {
            Toast.makeText(this, "No se recibió dirección del dispositivo", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        connectBluetooth(deviceAddress)

        btnLed.setOnClickListener {
            ledState = !ledState
            sendCommand(if (ledState) "L" else "!L") // L para encender/apagar
        }

        btnBuzzer.setOnClickListener {
            buzzerState = !buzzerState
            sendCommand(if (buzzerState) "B" else "!B") // B para encender/apagar
        }
    }

    private fun connectBluetooth(deviceAddress: String) {
        if (btAdapter == null) {
            Toast.makeText(this, "Bluetooth no soportado", Toast.LENGTH_SHORT).show()
            return
        }

        if (!btAdapter.isEnabled) {
            Toast.makeText(this, "Activa el Bluetooth primero", Toast.LENGTH_SHORT).show()
            return
        }

        val device: BluetoothDevice = btAdapter!!.getRemoteDevice(deviceAddress)

        try {
            btSocket = device.createRfcommSocketToServiceRecord(btUUID)
            btSocket?.connect()
            Toast.makeText(this, "Conectado al HC-05", Toast.LENGTH_SHORT).show()
        } catch (e: IOException) {
            e.printStackTrace()
            Toast.makeText(this, "Error conectando: ${e.message}", Toast.LENGTH_LONG).show()
        }

        // Opcional: leer datos en un hilo separado
        Thread {
            val buffer = ByteArray(1024)
            while (true) {
                try {
                    val bytes = btSocket?.inputStream?.read(buffer)
                    if (bytes != null && bytes > 0) {
                        val temp = String(buffer, 0, bytes)
                        runOnUiThread { tvTemp.text = "Temperatura: $temp °C" }
                    }
                } catch (e: IOException) {
                    break
                }
            }
        }.start()
    }

    private fun sendCommand(command: String) {
        try {
            btSocket?.outputStream?.write(command.toByteArray())
        } catch (e: IOException) {
            Toast.makeText(this, "Error enviando comando", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        try {
            btSocket?.close()
        } catch (e: IOException) {
            e.printStackTrace()
        }
    }
}
