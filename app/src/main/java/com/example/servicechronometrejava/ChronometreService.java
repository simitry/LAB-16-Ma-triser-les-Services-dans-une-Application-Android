package com.example.servicechronometrejava; // Defines the Java package for this service.

import android.app.Notification; // Represents the foreground service notification.
import android.app.NotificationChannel; // Defines a notification channel on Android 8+.
import android.app.NotificationManager; // Creates channels and updates notifications.
import android.app.Service; // Base class for Android services.
import android.content.Context; // Provides access to system services.
import android.content.Intent; // Carries start commands such as STOP.
import android.os.Binder; // Base class for the local service binder.
import android.os.Build; // Lets the service check the Android version.
import android.os.IBinder; // Return type required for bound services.

import androidx.annotation.Nullable; // Marks that onBind can return null in general service APIs.
import androidx.core.app.NotificationCompat; // Builds notifications with AndroidX compatibility helpers.

import java.util.Locale; // Formats the timer using the device locale.
import java.util.concurrent.Executors; // Creates the scheduled executor.
import java.util.concurrent.ScheduledExecutorService; // Runs repeated timer work in the background.
import java.util.concurrent.TimeUnit; // Defines the one-second schedule interval.

public class ChronometreService extends Service { // Foreground and bound service that owns the stopwatch timer.

    private static final String CHANNEL_ID = "chrono_channel"; // Unique id for the notification channel.
    private static final int NOTIFICATION_ID = 1001; // Stable id used to update the same notification.

    private final IBinder binder = new LocalBinder(); // Binder returned to activities that bind to this service.

    private int secondes = 0; // Stores the elapsed time in seconds.
    private boolean isRunning = false; // Prevents starting more than one executor.

    private ScheduledExecutorService executor; // Background scheduler that increments the timer every second.
    private NotificationManager notificationManager; // System service used to show and update notifications.

    public class LocalBinder extends Binder { // Local binder used when the activity and service are in the same app.
        public ChronometreService getService() { // Gives MainActivity access to public service methods.
            return ChronometreService.this; // Returns this service instance.
        }
    }

    @Override
    public void onCreate() { // Called once when Android first creates the service.
        super.onCreate(); // Lets the Service base class initialize itself.

        notificationManager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE); // Gets the notification manager.

        createNotificationChannel(); // Creates the required notification channel on Android 8+.
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) { // Receives start requests and STOP commands.
        String action = intent != null ? intent.getAction() : null; // Reads the intent action safely.

        if ("STOP".equals(action)) { // Checks whether MainActivity requested a stop.
            stopSelf(); // Asks Android to stop this service.
            return START_NOT_STICKY; // Tells Android not to recreate the service for this stop request.
        }

        if (!isRunning) { // Starts the stopwatch only if it is not already running.
            isRunning = true; // Marks the timer as running.
            startForeground(NOTIFICATION_ID, createNotification()); // Promotes the service to foreground with a persistent notification.
            startChronometre(); // Starts the background timer.
        }

        return START_STICKY; // Requests restart if Android kills the service while it is running.
    }

    private void startChronometre() { // Starts the repeated one-second timer task.
        executor = Executors.newSingleThreadScheduledExecutor(); // Creates a single background thread for timer work.

        executor.scheduleAtFixedRate(new Runnable() { // Runs this task repeatedly at a fixed one-second rate.
            @Override
            public void run() { // Called by the executor each second.
                secondes++; // Adds one elapsed second.
                updateNotification(); // Refreshes the notification text with the new time.
            }
        }, 0, 1, TimeUnit.SECONDS); // Starts immediately, then repeats every one second.
    }

    private void createNotificationChannel() { // Creates the notification channel required by Android 8+.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) { // Notification channels exist only on Android 8 and newer.
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID, // Channel id used by NotificationCompat.Builder.
                    "Chronomètre Service", // User-visible channel name in system settings.
                    NotificationManager.IMPORTANCE_LOW // Low importance keeps the notification quiet but visible.
            );

            notificationManager.createNotificationChannel(channel); // Registers the channel with Android.
        }
    }

    private Notification createNotification() { // Builds the current foreground service notification.
        return new NotificationCompat.Builder(this, CHANNEL_ID) // Creates a notification builder for this channel.
                .setContentTitle("Chronomètre en cours") // Shows the notification title.
                .setContentText("Temps : " + getFormattedTime()) // Shows the current formatted elapsed time.
                .setSmallIcon(android.R.drawable.ic_media_play) // Uses a simple built-in notification icon.
                .setOngoing(true) // Makes the notification persistent while the service runs.
                .setPriority(NotificationCompat.PRIORITY_LOW) // Keeps notification behavior quiet on older Android versions.
                .build(); // Creates the final Notification object.
    }

    private void updateNotification() { // Updates the already visible notification.
        notificationManager.notify(NOTIFICATION_ID, createNotification()); // Reuses the same id so the notification text changes in place.
    }

    public int getSecondes() { // Public method used by bound clients to read raw seconds.
        return secondes; // Returns the elapsed seconds value.
    }

    public String getFormattedTime() { // Public method used by MainActivity and the notification.
        int minutes = secondes / 60; // Converts total seconds into minutes.
        int secondesRestantes = secondes % 60; // Keeps the remaining seconds after full minutes.

        return String.format(Locale.getDefault(), "%02d:%02d", minutes, secondesRestantes); // Formats the time as MM:SS.
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) { // Called when MainActivity binds to the service.
        return binder; // Returns the local binder so MainActivity can call service methods.
    }

    @Override
    public void onDestroy() { // Called when the service is stopping.
        isRunning = false; // Marks the stopwatch as stopped.

        if (executor != null) { // Checks whether the executor was created.
            executor.shutdownNow(); // Stops the scheduled timer task immediately.
            executor = null; // Clears the executor reference.
        }

        stopForeground(true); // Removes the foreground notification during cleanup.

        super.onDestroy(); // Lets the Service base class finish cleanup.
    }
}
