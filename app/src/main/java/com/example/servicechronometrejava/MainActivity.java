package com.example.servicechronometrejava; // Defines the Java package for this activity.

import android.Manifest; // Gives access to the POST_NOTIFICATIONS permission constant.
import android.content.ComponentName; // Identifies the service component when the binding connects.
import android.content.Context; // Provides constants such as BIND_AUTO_CREATE.
import android.content.Intent; // Used to start, stop, and bind to the service.
import android.content.ServiceConnection; // Receives callbacks when the bound service connects or disconnects.
import android.content.pm.PackageManager; // Provides permission result constants.
import android.os.Build; // Lets the app check the Android version.
import android.os.Bundle; // Carries activity state data during creation.
import android.os.Handler; // Schedules UI updates on the main thread.
import android.os.IBinder; // Represents the binder returned by the service.
import android.os.Looper; // Gives access to the main thread message loop.
import android.view.View; // Base class used by button click listeners.
import android.widget.Button; // UI class for the start and stop buttons.
import android.widget.TextView; // UI class for the stopwatch display.

import androidx.appcompat.app.AppCompatActivity; // AppCompat activity base class for broad Android compatibility.
import androidx.core.app.ActivityCompat; // Helper used to request runtime permissions.
import androidx.core.content.ContextCompat; // Helper used to check runtime permissions.

public class MainActivity extends AppCompatActivity { // Main screen of the stopwatch application.

    private TextView tvTemps; // Displays the formatted elapsed time.
    private Button btnStart; // Starts and binds to the stopwatch service.
    private Button btnStop; // Stops and unbinds from the stopwatch service.

    private ChronometreService chronometreService; // Holds the connected service instance after binding.
    private boolean isBound = false; // Tracks whether MainActivity is currently bound to the service.

    private final Handler handler = new Handler(Looper.getMainLooper()); // Runs timer UI updates on the main thread.

    private final Runnable updateRunnable = new Runnable() { // Repeats UI updates while the service is bound.
        @Override
        public void run() { // Called each time the handler executes this task.
            if (isBound && chronometreService != null) { // Updates only when the service connection is valid.
                tvTemps.setText(chronometreService.getFormattedTime()); // Reads the live time from the service.
                handler.postDelayed(this, 1000); // Schedules the next UI refresh in one second.
            }
        }
    };

    private final ServiceConnection connection = new ServiceConnection() { // Handles bound service connection events.
        @Override
        public void onServiceConnected(ComponentName name, IBinder service) { // Called when Android connects the service.
            ChronometreService.LocalBinder binder = (ChronometreService.LocalBinder) service; // Converts the generic binder to the service binder.
            chronometreService = binder.getService(); // Gets the real service object for method calls.
            isBound = true; // Marks the activity as bound to the service.
            handler.post(updateRunnable); // Starts refreshing the TextView immediately.
        }

        @Override
        public void onServiceDisconnected(ComponentName name) { // Called if the service disconnects unexpectedly.
            isBound = false; // Marks the activity as no longer bound.
            chronometreService = null; // Clears the service reference to avoid using a dead service.
            handler.removeCallbacks(updateRunnable); // Stops scheduled UI updates.
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) { // Called when the activity is first created.
        super.onCreate(savedInstanceState); // Lets AppCompat initialize the activity.
        setContentView(R.layout.activity_main); // Loads the XML layout for this screen.

        tvTemps = findViewById(R.id.tvTemps); // Finds the timer TextView from the layout.
        btnStart = findViewById(R.id.btnStart); // Finds the start button from the layout.
        btnStop = findViewById(R.id.btnStop); // Finds the stop button from the layout.

        requestNotificationPermission(); // Requests notification permission on Android 13+.

        btnStart.setOnClickListener(new View.OnClickListener() { // Adds a click listener to the start button.
            @Override
            public void onClick(View v) { // Runs when the user taps the start button.
                startChronometreService(); // Starts the foreground service and binds to it.
            }
        });

        btnStop.setOnClickListener(new View.OnClickListener() { // Adds a click listener to the stop button.
            @Override
            public void onClick(View v) { // Runs when the user taps the stop button.
                stopChronometreService(); // Sends STOP to the service and unbinds safely.
            }
        });
    }

    private void requestNotificationPermission() { // Handles runtime notification permission for Android 13+.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) { // POST_NOTIFICATIONS exists on Android 13 and newer.
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) { // Checks whether the permission is not already granted.
                ActivityCompat.requestPermissions(
                        this, // Activity that shows the permission dialog.
                        new String[]{Manifest.permission.POST_NOTIFICATIONS}, // Permission requested from the user.
                        100 // Request code used to identify this permission request.
                );
            }
        }
    }

    private void startChronometreService() { // Starts the stopwatch service and binds to it.
        Intent intent = new Intent(this, ChronometreService.class); // Creates an explicit intent for ChronometreService.

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) { // Android 8+ requires startForegroundService for foreground services.
            startForegroundService(intent); // Starts the service with foreground-service rules.
        } else {
            startService(intent); // Starts the service normally on older Android versions.
        }

        bindService(intent, connection, Context.BIND_AUTO_CREATE); // Binds MainActivity so it can read the live time.
    }

    private void stopChronometreService() { // Stops the stopwatch service and cleans the UI connection.
        Intent intent = new Intent(this, ChronometreService.class); // Creates an explicit intent for ChronometreService.
        intent.setAction("STOP"); // Sets the action that onStartCommand reads to stop itself.
        startService(intent); // Delivers the STOP action to onStartCommand; stopService would not deliver the action.

        if (isBound) { // Unbinds only if a binding currently exists.
            unbindService(connection); // Releases the activity-service connection.
            isBound = false; // Updates the local bound-state flag.
        }

        handler.removeCallbacks(updateRunnable); // Stops pending UI update callbacks.
        tvTemps.setText("00:00"); // Resets the displayed time after stopping.
    }

    @Override
    protected void onDestroy() { // Called when the activity is being destroyed.
        if (isBound) { // Checks for an active binding before unbinding.
            unbindService(connection); // Prevents a leaked service connection.
            isBound = false; // Updates the local bound-state flag.
        }

        handler.removeCallbacks(updateRunnable); // Removes callbacks so the destroyed activity is not updated.

        super.onDestroy(); // Lets AppCompat finish destroying the activity.
    }
}
