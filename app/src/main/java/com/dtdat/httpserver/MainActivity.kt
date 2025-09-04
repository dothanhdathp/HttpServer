package com.dtdat.httpserver

import android.app.AlertDialog
import android.content.BroadcastReceiver
import android.content.Context
import android.content.DialogInterface
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.wifi.WifiManager
import android.os.Bundle
import android.os.Environment
import android.util.Log
import android.view.KeyEvent
import android.view.KeyEvent.*
import android.view.View
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.android.material.snackbar.Snackbar
import java.io.File

/**
 * Created by Mikhael LOPEZ on 14/12/2015.
 */
class MainActivity : AppCompatActivity() {
    // INSTANCE OF ANDROID WEB SERVER
    private var androidWebServer: AndroidWebServer? = null
    private var broadcastReceiverNetworkState: BroadcastReceiver? = null

    // VIEW
    private var coordinatorLayout: ConstraintLayout? = null
    private var editTextPort: EditText? = null
    private var floatingActionButtonOnOff: FloatingActionButton? = null
    private var textViewMessage: View? = null
    private var textViewIpAccess: TextView? = null
    private val STORAGE_PERMISSION_CODE = 101

    private fun checkPermissionAndStartServer() {
        if (ContextCompat.checkSelfPermission(this, android.Manifest.permission.READ_EXTERNAL_STORAGE)
            != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                arrayOf(android.Manifest.permission.READ_EXTERNAL_STORAGE), STORAGE_PERMISSION_CODE)
        }
    }

    protected override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        checkPermissionAndStartServer()
        // INIT VIEW
        coordinatorLayout = findViewById<ConstraintLayout>(R.id.coordinatorLayout)
        editTextPort = findViewById<EditText>(R.id.editTextPort)
        textViewMessage = findViewById<TextView>(R.id.textViewMessage)
        textViewIpAccess = findViewById<TextView>(R.id.textViewIpAccess)
        setIpAccess()
        floatingActionButtonOnOff = findViewById<FloatingActionButton>(R.id.floatingActionButtonOnOff)
        floatingActionButtonOnOff?.setOnClickListener(object : View.OnClickListener {
            override fun onClick(v: View?) {
                if (isConnectedInWifi()) {
                    if (!isStarted && startAndroidWebServer()) {
                        isStarted = true
                        textViewMessage!!.setVisibility(View.VISIBLE)
                        floatingActionButtonOnOff?.setBackgroundTintList(
                            ContextCompat.getColorStateList(
                                this@MainActivity,
                                R.color.green
                            )
                        )
                        editTextPort!!.setEnabled(false)
                    } else if (stopAndroidWebServer()) {
                        isStarted = false
                        textViewMessage!!.setVisibility(View.INVISIBLE)
                        floatingActionButtonOnOff?.setBackgroundTintList(
                            ContextCompat.getColorStateList(
                                this@MainActivity,
                                R.color.red
                            )
                        )
                        editTextPort!!.setEnabled(true)
                    }
                } else {
                    Snackbar.make(
                        coordinatorLayout!!,
                        getString(R.string.wifi_message),
                        Snackbar.LENGTH_LONG
                    ).show()
                }
            }
        })

        // INIT BROADCAST RECEIVER TO LISTEN NETWORK STATE CHANGED
        initBroadcastReceiverNetworkStateChanged()
    }

    //region Start And Stop AndroidWebServer
    private fun startAndroidWebServer(): Boolean {
        if (!isStarted) {
            val port = this.portFromEditText
            val rootDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
//            val rootDir = File("/data/local/tmp/")
            Log.d("com.dtdat.httpserver", "Serving directory: ${rootDir.absolutePath}")
            //region Private utils Method
            if (rootDir.exists()) {
                val files = rootDir.listFiles()
                if (files == null)
                    Log.d("FileServerDebug", "Files not exist!")
                if (files != null && files.isNotEmpty()) {
                    Log.d("FileServerDebug", "Found ${files.size} files/directories:")
                    for (file in files) {
                        Log.d("FileServerDebug", "  -> ${file.name} (is dir: ${file.isDirectory})")
                    }
                } else {
                    Log.d("FileServerDebug", "Directory is empty or inaccessible.")
                }
            } else {
                Log.d("FileServerDebug", "Directory does not exist.")
            }
            try {
                if (port == 0) {
                    throw Exception()
                }
                androidWebServer = AndroidWebServer(rootDir)
                androidWebServer?.start()
                return true
            } catch (e: Exception) {
                e.printStackTrace()
                Snackbar.make(
                    coordinatorLayout!!,
                    "The PORT " + port + " doesn't work, please change it between 1000 and 9999.",
                    Snackbar.LENGTH_LONG
                ).show()
            }
        }
        return false
    }

    private fun stopAndroidWebServer(): Boolean {
        if (isStarted && androidWebServer != null) {
            androidWebServer?.stop()
            return true
        }
        return false
    }

    //endregion
    //region Private utils Method
    private fun setIpAccess() {
        textViewIpAccess!!.setText(this.ipAccess)
    }

    private fun initBroadcastReceiverNetworkStateChanged() {
        val filters = IntentFilter()
        filters.addAction("android.net.wifi.WIFI_STATE_CHANGED")
        filters.addAction("android.net.wifi.STATE_CHANGE")
        broadcastReceiverNetworkState = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                setIpAccess()
            }
        }
        super.registerReceiver(broadcastReceiverNetworkState, filters)
    }

    private val ipAccess: String
        get() {
            val wifiManager = getSystemService(WIFI_SERVICE) as WifiManager
            val ipAddress = wifiManager.getConnectionInfo().getIpAddress()
            val formatedIpAddress = String.format(
                "%d.%d.%d.%d",
                (ipAddress and 0xff),
                (ipAddress shr 8 and 0xff),
                (ipAddress shr 16 and 0xff),
                (ipAddress shr 24 and 0xff)
            )
            return "http://" + formatedIpAddress + ":"
        }

    private val portFromEditText: Int
        get() {
            val valueEditText = editTextPort!!.getText().toString()
            return if (valueEditText.length > 0) valueEditText.toInt() else DEFAULT_PORT
        }

    fun isConnectedInWifi(): Boolean {
        val wifiManager = getSystemService(WIFI_SERVICE) as WifiManager
        val networkInfo =
            (getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager).getActiveNetworkInfo()
        if (networkInfo != null && networkInfo.isAvailable() && networkInfo.isConnected()
            && wifiManager.isWifiEnabled() && networkInfo.getTypeName() == "WIFI"
        ) {
            return true
        }
        return false
    }
    //endregion

    override fun onKeyDown(keyCode: Int, evt: KeyEvent?): Boolean {
        if (keyCode == KEYCODE_BACK) {
            if (isStarted) {
                AlertDialog.Builder(this)
                    .setTitle(R.string.warning)
                    .setMessage(R.string.dialog_exit_message)
                    .setPositiveButton(
                        getResources().getString(android.R.string.ok),
                        object : DialogInterface.OnClickListener {
                            override fun onClick(dialog: DialogInterface?, id: Int) {
                                finish()
                            }
                        })
                    .setNegativeButton(getResources().getString(android.R.string.cancel), null)
                    .show()
            } else {
                finish()
            }
            return true
        }
        return false
    }

    protected override fun onDestroy() {
        super.onDestroy()
        stopAndroidWebServer()
        isStarted = false
        if (broadcastReceiverNetworkState != null) {
            unregisterReceiver(broadcastReceiverNetworkState)
        }
    }

    companion object {
        private const val DEFAULT_PORT = 8080
        private var isStarted = false
    }
}
