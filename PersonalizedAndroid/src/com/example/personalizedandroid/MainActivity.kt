package com.example.personalizedandroid

import android.app.Activity
import android.app.ActivityManager
import android.app.IActivityManager
import android.os.Bundle
import android.text.TextUtils
import android.util.Log
import android.view.View
import android.widget.*
import android.content.pm.UserInfo
import android.os.UserHandle
import android.os.UserManager
import androidx.annotation.RequiresPermission
import java.lang.reflect.Method
import android.view.Window
import android.view.WindowManager
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

class MainActivity : Activity() {
    private lateinit var userManager: UserManager
    private lateinit var activityManager: IActivityManager

    private lateinit var driverListTextView: TextView
    private lateinit var passengerListTextView: TextView
    private lateinit var driverNameInput: EditText
    private lateinit var passengerNameInput: EditText
    private lateinit var driverSpinner: Spinner
    private lateinit var driverSelectForPassenger: Spinner
    private lateinit var passengerSpinner: Spinner

    private lateinit var driverAdapter: ArrayAdapter<String>
    private lateinit var passengerAdapter: ArrayAdapter<String>

    private var isDriverSpinnerInitialized = false
    private var isPassengerSpinnerInitialized = false

    companion object {
        private const val TAG = "PersonalizedAndroid"
        private const val RESTRICTION_DRIVER_ID = "driver_id"
        private const val PASSENGER_FLAG = "passenger"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.hide(WindowInsetsCompat.Type.systemBars())
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        window.setFlags(
            WindowManager.LayoutParams.FLAG_FULLSCREEN,
            WindowManager.LayoutParams.FLAG_FULLSCREEN
        )
        setContentView(R.layout.activity_main)

        // Initialize views (with !! to resolve type mismatches)
        driverListTextView = findViewById<TextView>(R.id.driver_list)!!
        passengerListTextView = findViewById<TextView>(R.id.passenger_list)!!
        driverNameInput = findViewById<EditText>(R.id.driver_name_input)!!
        passengerNameInput = findViewById<EditText>(R.id.passenger_name_input)!!
        driverSpinner = findViewById<Spinner>(R.id.driver_spinner)!!
        driverSelectForPassenger = findViewById<Spinner>(R.id.driver_select_for_passenger)!!
        passengerSpinner = findViewById<Spinner>(R.id.passenger_spinner)!!

        val createDriverButton: Button = findViewById<Button>(R.id.create_driver_button)!!
        val deleteDriverButton: Button = findViewById<Button>(R.id.delete_driver_button)!!
        val createPassengerButton: Button = findViewById<Button>(R.id.create_passenger_button)!!
        val deletePassengerButton: Button = findViewById<Button>(R.id.delete_passenger_button)!!

        userManager = getSystemService(UserManager::class.java)!!
        activityManager = ActivityManager.getService()!!

        // Setup spinners and list
        setupDriverSpinner()
        setupDriverSelectForPassengerSpinner()
        setupPassengerSpinner()
        listDriversAndPassengers()

    createDriverButton.setOnClickListener {
        val name = driverNameInput.text.toString().trim()
        if (!TextUtils.isEmpty(name)) {
            createNewDriver(name)
            driverNameInput.setText("")
            setupDriverSpinner()
            setupDriverSelectForPassengerSpinner()
        } else {
            driverListTextView.text = "Please enter a driver name"
        }
    }

        deleteDriverButton.setOnClickListener {
            val selectedPosition = driverSpinner.selectedItemPosition
            if (selectedPosition != AdapterView.INVALID_POSITION) {
                val drivers = getDrivers()
                if (selectedPosition < drivers.size) {
                    val selectedDriver = drivers[selectedPosition]
                    deleteDriver(selectedDriver.id)
                    setupDriverSpinner()
                    setupDriverSelectForPassengerSpinner()
                    setupPassengerSpinner()
                }
            }
        }

    // Create passenger button listener
    createPassengerButton.setOnClickListener {
        val passengerName = passengerNameInput.text.toString().trim()
        val driverPosition = driverSelectForPassenger.selectedItemPosition
        if (driverPosition == AdapterView.INVALID_POSITION) {
            passengerListTextView.text = "Please select a driver"
            return@setOnClickListener
        }
        val drivers = getDrivers()
        if (driverPosition >= drivers.size) {
            passengerListTextView.text = "Invalid driver selection"
            return@setOnClickListener
        }
        val driverId = drivers[driverPosition].id
        if (!TextUtils.isEmpty(passengerName)) {
            createPassenger(driverId, passengerName)
            passengerNameInput.setText("")
            setupPassengerSpinner()
        } else {
            passengerListTextView.text = "Please enter a passenger name"
        }
    }


        deletePassengerButton.setOnClickListener {
            val driverPosition = driverSelectForPassenger.selectedItemPosition
            val passengerPosition = passengerSpinner.selectedItemPosition
            if (driverPosition == AdapterView.INVALID_POSITION) {
                passengerListTextView.text = "Please select a driver"
                return@setOnClickListener
            }
            if (passengerPosition == AdapterView.INVALID_POSITION) {
                passengerListTextView.text = "Please select a passenger"
                return@setOnClickListener
            }
            val drivers = getDrivers()
            if (driverPosition >= drivers.size) {
                passengerListTextView.text = "Invalid driver selection"
                return@setOnClickListener
            }
            val passengers = getPassengersForDriver(drivers[driverPosition].id)
            if (passengerPosition < passengers.size) {
                deletePassenger(passengers[passengerPosition].id)
                setupPassengerSpinner()
            }
        }
    }
private fun setupDriverSpinner() {
    val drivers = getDrivers()
    val driverNames = ArrayList<String>()
    val currentUserId = getCurrentUserId()
    var currentDriverPosition = 0

    for ((i, driver) in drivers.withIndex()) {
        driverNames.add("ID: ${driver.id}, Name: ${driver.name ?: "Unknown"}")
        if (driver.id == currentUserId) {
            currentDriverPosition = i
        }
    }

    driverAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, driverNames)
    driverAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
    driverSpinner.adapter = driverAdapter
    driverSpinner.setSelection(currentDriverPosition, false)
    isDriverSpinnerInitialized = false

    driverSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
        override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
            if (!isDriverSpinnerInitialized) {
                isDriverSpinnerInitialized = true
                Log.d(TAG, "Driver spinner initialized, skipping switch for position: $position")
                return
            }

            val selectedDriver = drivers[position]
            Log.d(TAG, "Driver spinner selected driver ID: ${selectedDriver.id}, Name: ${selectedDriver.name ?: "Unknown"}")
            if (selectedDriver.id != getCurrentUserId()) {
                switchUser(selectedDriver.id)
            }
        }

        override fun onNothingSelected(parent: AdapterView<*>?) {}
    }
}

private fun setupDriverSelectForPassengerSpinner() {
    val drivers = getDrivers()
    val driverNames = ArrayList<String>()
    for (driver in drivers) {
        driverNames.add("ID: ${driver.id}, Name: ${driver.name ?: "Unknown"}")
    }

    val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, driverNames)
    adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
    driverSelectForPassenger.adapter = adapter

    driverSelectForPassenger.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
        override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
            setupPassengerSpinner()
            listDriversAndPassengers()
        }

        override fun onNothingSelected(parent: AdapterView<*>?) {
            setupPassengerSpinner()
        }
    }
}

private fun setupPassengerSpinner() {
    val driverPosition = driverSelectForPassenger.selectedItemPosition
    val passengers = if (driverPosition != AdapterView.INVALID_POSITION) {
        val drivers = getDrivers()
        if (driverPosition < drivers.size) {
            getPassengersForDriver(drivers[driverPosition].id)
        } else {
            emptyList()
        }
    } else {
        emptyList()
    }

    val passengerNames = passengers.map { "ID: ${it.id}, Name: ${it.name ?: "Unknown"}" }
    passengerAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, passengerNames)
    passengerAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
    passengerSpinner.adapter = passengerAdapter
    isPassengerSpinnerInitialized = false

    passengerSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
        override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
            if (!isPassengerSpinnerInitialized) {
                isPassengerSpinnerInitialized = true
                Log.d(TAG, "Passenger spinner initialized, skipping for position: $position")
            }
        }

        override fun onNothingSelected(parent: AdapterView<*>?) {}
    }
}

private fun listDriversAndPassengers() {
    val drivers = getDrivers()
    // Only list drivers in driverListTextView
    val driverText = StringBuilder("Drivers:\n")
    for (driver in drivers) {
        driverText.append("ID: ${driver.id}, Name: ${driver.name ?: "Unknown"}\n")
    }
    driverListTextView.text = driverText.toString()

    // List passengers for the selected driver in passengerListTextView
    val driverPosition = driverSelectForPassenger.selectedItemPosition
    if (driverPosition != AdapterView.INVALID_POSITION && driverPosition < drivers.size) {
        val selectedDriverId = drivers[driverPosition].id
        val passengers = getPassengersForDriver(selectedDriverId)
        passengerListTextView.text = if (passengers.isEmpty()) {
            "No passengers for selected driver"
        } else {
            "Passengers: ${passengers.joinToString(", ") { it.name ?: "Unknown" }}"
        }
    } else {
        passengerListTextView.text = "Select a driver to view passengers"
    }
}

@RequiresPermission("android.permission.MANAGE_USERS")
private fun createNewDriver(name: String) {
    try {
        val newDriver: UserInfo? = userManager.createUser(name, UserManager.USER_TYPE_FULL_SECONDARY, 0)
        if (newDriver != null) {
            val userHandle: UserHandle = UserHandle.of(newDriver.id)
            Log.d(TAG, "Setting restriction for driver ID: ${newDriver.id}, PASSENGER_FLAG=false")
            try {
                userManager.setUserRestriction(PASSENGER_FLAG, false, userHandle)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to set PASSENGER_FLAG restriction: ${e.message}")
                driverListTextView.text = "Failed to set driver restriction: ${e.message}"
                return
            }
            Log.d(TAG, "Driver created: ${newDriver.name}")
            driverListTextView.text = "Driver created: ${newDriver.name ?: "Unknown"}"
            listDriversAndPassengers()
        } else {
            Log.e(TAG, "Failed to create driver: null result")
            driverListTextView.text = "Failed to create driver: null result"
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to create driver: ${e.message}")
        driverListTextView.text = "Failed to create driver: ${e.message}"
    }
}


@RequiresPermission("android.permission.MANAGE_USERS")
private fun createPassenger(driverId: Int, passengerName: String) {
    try {
        val newPassenger: UserInfo? = userManager.createUser(passengerName, UserManager.USER_TYPE_FULL_SECONDARY, 0)
        if (newPassenger != null) {
            val userHandle: UserHandle = UserHandle.of(newPassenger.id)
            Log.d(TAG, "Setting restriction for passenger ID: ${newPassenger.id}, PASSENGER_FLAG=true")
            try {
                userManager.setUserRestriction(PASSENGER_FLAG, true, userHandle)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to set PASSENGER_FLAG restriction: ${e.message}")
                passengerListTextView.text = "Failed to set passenger restriction: ${e.message}"
                return
            }
            Log.d(TAG, "Storing driver ID $driverId for passenger ID: ${newPassenger.id} in SharedPreferences")
            getSharedPreferences("user_${newPassenger.id}", MODE_PRIVATE).edit()
                .putInt(RESTRICTION_DRIVER_ID, driverId)
                .apply()
            Log.d(TAG, "Passenger created: ${newPassenger.name} for driver ID: $driverId")
            passengerListTextView.text = "Passenger created: ${newPassenger.name ?: "Unknown"}"
            
            // Automatically select the driver in driverSelectForPassenger spinner
            val drivers = getDrivers()
            val driverPosition = drivers.indexOfFirst { it.id == driverId }
            if (driverPosition != -1) {
                driverSelectForPassenger.setSelection(driverPosition)
            }
            
            listDriversAndPassengers()
            setupPassengerSpinner()
        } else {
            Log.e(TAG, "Failed to create passenger: null result")
            passengerListTextView.text = "Failed to create passenger: null result"
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to create passenger: ${e.message}")
        passengerListTextView.text = "Failed to create passenger: ${e.message}"
    }
}


private fun deleteDriver(driverId: Int) {
    if (driverId == getCurrentUserId()) {
        driverListTextView.text = "Cannot delete current driver"
        return
    }
    if (driverId == 0) {
        driverListTextView.text = "Cannot delete system driver"
        return
    }
    try {
        val passengers = getPassengersForDriver(driverId)
        for (passenger in passengers) {
            userManager.removeUser(passenger.id)
        }
        val success = userManager.removeUser(driverId)
        if (success) {
            Log.d(TAG, "Driver deleted: ID $driverId")
            driverListTextView.text = "Driver deleted: ID $driverId"
            listDriversAndPassengers()
        } else {
            Log.e(TAG, "Failed to delete driver: ID $driverId")
            driverListTextView.text = "Failed to delete driver: ID $driverId"
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to delete driver: ${e.message}")
        driverListTextView.text = "Failed to delete driver: ${e.message}"
    }
}

private fun deletePassenger(passengerId: Int) {
    try {
        val success = userManager.removeUser(passengerId)
        if (success) {
            Log.d(TAG, "Passenger deleted: ID $passengerId")
            passengerListTextView.text = "Passenger deleted: ID $passengerId"
            listDriversAndPassengers()
        } else {
            Log.e(TAG, "Failed to delete passenger: ID $passengerId")
            passengerListTextView.text = "Failed to delete passenger: ID $passengerId"
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to delete passenger: ${e.message}")
        passengerListTextView.text = "Failed to delete passenger: ${e.message}"
    }
}

private fun getDrivers(): List<UserInfo> {
    return userManager.users.filter {
        !userManager.getUserRestrictions(UserHandle.of(it.id)).getBoolean(PASSENGER_FLAG, false)
    }
}

private fun getPassengersForDriver(driverId: Int): List<UserInfo> {
    return userManager.users.filter {
        userManager.getUserRestrictions(UserHandle.of(it.id)).getBoolean(PASSENGER_FLAG, false) &&
                getSharedPreferences("user_${it.id}", MODE_PRIVATE).getInt(RESTRICTION_DRIVER_ID, -1) == driverId
    }
}

private fun switchUser(userId: Int) {
    try {
        Log.d(TAG, "Attempting to switch to driver ID: $userId")
        activityManager.switchUser(userId)
        Log.d(TAG, "Switched to driver ID: $userId")
        driverListTextView.text = "Switched to driver ID: $userId"
        listDriversAndPassengers()
    } catch (e: Exception) {
        Log.e(TAG, "Failed to switch driver: ${e.message}")
        driverListTextView.text = "Failed to switch driver: ${e.message}"
    }
}

private fun getCurrentUserId(): Int {
    return userManager.getUserInfo(android.os.Process.myUserHandle().identifier)?.id?.also {
        Log.d(TAG, "getCurrentUserId: ID: $it")
    } ?: run {
        Log.e(TAG, "getCurrentUserId: UserInfo is null")
        -1
    }
}
}


