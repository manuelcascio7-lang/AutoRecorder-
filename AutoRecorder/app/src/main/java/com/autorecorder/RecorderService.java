package com.autorecorder;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.ContentValues;
import android.content.Intent;
import android.media.MediaRecorder;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.MediaStore;
import android.util.Log;

import androidx.core.app.NotificationCompat;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class RecorderService extends Service {

    private static final String TAG = "RecorderService";
    public static final String ACTION_STATUS   = "com.autorecorder.STATUS";
    public static final String EXTRA_STATE     = "state";
    public static final String EXTRA_SESSION   = "session";
    public static final String EXTRA_FILENAME  = "filename";

    private static final String CHANNEL_ID       = "rec_channel";
    private static final int    NOTIF_ID         = 42;
    private static final long   RECORD_DURATION  = 2 * 60 * 60 * 1000L; // 2 ore in ms
    private static final int    TOTAL_SESSIONS   = 6;

    private MediaRecorder  mediaRecorder;
    private Handler        handler;
    private PowerManager.WakeLock wakeLock;

    private int     currentSession = 0;
    private boolean isRecording    = false;
    private String  currentFile    = "";

    // ─── LIFECYCLE ────────────────────────────────────────────
    @Override
    public void onCreate() {
        super.onCreate();
        handler = new Handler(Looper.getMainLooper());
        createNotificationChannel();
        acquireWakeLock();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        startForeground(NOTIF_ID, buildNotification("Avvio ciclo di registrazione...", 0));
        currentSession = 0;
        startSession();
        return START_STICKY;
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }

    @Override
    public void onDestroy() {
        super.onDestroy();
        handler.removeCallbacksAndMessages(null);
        stopRecorderSafe();
        releaseWakeLock();
    }

    // ─── SESSION MANAGEMENT ──────────────────────────────────
    private void startSession() {
        if (currentSession >= TOTAL_SESSIONS) {
            finishAll();
            return;
        }
        currentSession++;
        currentFile = buildFilename();

        try {
            mediaRecorder = new MediaRecorder();
            mediaRecorder.setAudioSource(MediaRecorder.AudioSource.MIC);
            mediaRecorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            mediaRecorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
            mediaRecorder.setAudioSamplingRate(44100);
            mediaRecorder.setAudioEncodingBitRate(128000);
            mediaRecorder.setOutputFile(getOutputPath(currentFile));
            mediaRecorder.prepare();
            mediaRecorder.start();
            isRecording = true;
        } catch (Exception e) {
            Log.e(TAG, "Errore avvio registrazione", e);
            broadcastStatus("error", currentSession, "");
            stopSelf();
            return;
        }

        String stopTime = getStopTime();
        updateNotification(
            "● Sessione " + currentSession + "/" + TOTAL_SESSIONS + " in corso",
            "Si ferma automaticamente alle " + stopTime
        );
        broadcastStatus("recording", currentSession, currentFile);
        Log.d(TAG, "Sessione " + currentSession + " avviata, file: " + currentFile);

        // Auto-stop dopo 2 ore
        handler.postDelayed(this::stopCurrentSession, RECORD_DURATION);
    }

    private void stopCurrentSession() {
        if (!isRecording) return;
        isRecording = false;
        handler.removeCallbacksAndMessages(null);

        stopRecorderSafe();
        broadcastStatus("saved", currentSession, currentFile);

        if (currentSession < TOTAL_SESSIONS) {
            updateNotification(
                "Sessione " + currentSession + " completata",
                "Avvio sessione " + (currentSession + 1) + "..."
            );
            handler.postDelayed(this::startSession, 800);
        } else {
            finishAll();
        }
    }

    private void finishAll() {
        updateNotification(
            "✓ Registrazione completata",
            "6 sessioni da 2 ore salvate nella memoria"
        );
        broadcastStatus("done", currentSession, "");
        handler.postDelayed(this::stopSelf, 4000);
    }

    // ─── MEDIA RECORDER ──────────────────────────────────────
    private void stopRecorderSafe() {
        if (mediaRecorder != null) {
            try {
                mediaRecorder.stop();
            } catch (Exception e) {
                Log.w(TAG, "Stop recorder warning: " + e.getMessage());
            }
            try {
                mediaRecorder.release();
            } catch (Exception e) {
                Log.w(TAG, "Release recorder warning: " + e.getMessage());
            }
            mediaRecorder = null;
        }
    }

    // ─── FILE PATH ───────────────────────────────────────────
    private String buildFilename() {
        String ts = new SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(new Date());
        return "registrazione_" + currentSession + "_" + ts + ".m4a";
    }

    private String getOutputPath(String filename) {
        // Salva in Android/data/com.autorecorder/files/
        // Accessibile dall'app Gestione File
        File dir = getExternalFilesDir(null);
        if (dir == null) dir = getFilesDir();
        if (!dir.exists()) dir.mkdirs();
        return new File(dir, filename).getAbsolutePath();
    }

    // ─── WAKE LOCK ───────────────────────────────────────────
    private void acquireWakeLock() {
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        wakeLock = pm.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "AutoRecorder::WakeLock"
        );
        wakeLock.acquire(); // tenuto per tutta la durata del servizio
    }

    private void releaseWakeLock() {
        if (wakeLock != null && wakeLock.isHeld()) {
            wakeLock.release();
            wakeLock = null;
        }
    }

    // ─── BROADCAST ───────────────────────────────────────────
    private void broadcastStatus(String state, int session, String filename) {
        Intent i = new Intent(ACTION_STATUS);
        i.putExtra(EXTRA_STATE,    state);
        i.putExtra(EXTRA_SESSION,  session);
        i.putExtra(EXTRA_FILENAME, filename);
        sendBroadcast(i);
    }

    // ─── NOTIFICATION ────────────────────────────────────────
    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ch = new NotificationChannel(
                CHANNEL_ID,
                "Registratore Audio",
                NotificationManager.IMPORTANCE_LOW
            );
            ch.setDescription("Registrazione audio in background");
            ch.setShowBadge(false);
            NotificationManager nm = getSystemService(NotificationManager.class);
            nm.createNotificationChannel(ch);
        }
    }

    private Notification buildNotification(String title, String text) {
        Intent intent = new Intent(this, MainActivity.class);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT |
                    (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
        PendingIntent pi = PendingIntent.getActivity(this, 0, intent, flags);

        return new NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentIntent(pi)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build();
    }

    private void updateNotification(String title, String text) {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        nm.notify(NOTIF_ID, buildNotification(title, text));
    }

    private String getStopTime() {
        long stop = System.currentTimeMillis() + RECORD_DURATION;
        return new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date(stop));
    }
}
