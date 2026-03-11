package com.autorecorder;

import android.Manifest;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends AppCompatActivity {

    private static final int PERM_REQUEST = 100;

    private TextView tvStatus;
    private TextView tvSession;
    private TextView tvInfo;
    private Button  btnStart;
    private LinearLayout dotsLayout;
    private View[] dots = new View[6];

    private boolean serviceRunning = false;
    private int currentSession = 0;
    private String currentState = "idle";

    private final Handler timerHandler = new Handler(Looper.getMainLooper());
    private long sessionStartTime = 0;

    private final BroadcastReceiver statusReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context ctx, Intent intent) {
            String state    = intent.getStringExtra(RecorderService.EXTRA_STATE);
            int    session  = intent.getIntExtra(RecorderService.EXTRA_SESSION, 0);
            String filename = intent.getStringExtra(RecorderService.EXTRA_FILENAME);

            currentState   = state;
            currentSession = session;

            switch (state) {
                case "recording":
                    sessionStartTime = System.currentTimeMillis();
                    updateUI_Recording(session);
                    startTimerUpdate();
                    break;
                case "saved":
                    timerHandler.removeCallbacksAndMessages(null);
                    updateUI_Saved(session, filename);
                    break;
                case "done":
                    timerHandler.removeCallbacksAndMessages(null);
                    serviceRunning = false;
                    updateUI_Done(session);
                    break;
                case "error":
                    timerHandler.removeCallbacksAndMessages(null);
                    serviceRunning = false;
                    updateUI_Error();
                    break;
            }
        }
    };

    // ─── LIFECYCLE ───────────────────────────────────────────
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        buildUI();
        registerReceiver(statusReceiver, new IntentFilter(RecorderService.ACTION_STATUS));
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        unregisterReceiver(statusReceiver);
        timerHandler.removeCallbacksAndMessages(null);
    }

    // ─── BUILD UI PROGRAMMATICALLY ───────────────────────────
    private void buildUI() {
        // Root
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#0a0a0a"));
        root.setPadding(dp(24), dp(48), dp(24), dp(48));
        root.setGravity(android.view.Gravity.CENTER);

        // Title
        TextView title = new TextView(this);
        title.setText("● REC");
        title.setTextColor(Color.WHITE);
        title.setTextSize(36f);
        title.setTypeface(android.graphics.Typeface.MONOSPACE, android.graphics.Typeface.BOLD);
        title.setLetterSpacing(0.3f);
        title.setGravity(android.view.Gravity.CENTER);
        root.addView(title, matchWidth(dp(0)));

        space(root, dp(48));

        // Status circle
        LinearLayout circleWrap = new LinearLayout(this);
        circleWrap.setGravity(android.view.Gravity.CENTER);
        android.widget.FrameLayout circle = new android.widget.FrameLayout(this);
        circle.setBackgroundResource(0);
        int circleSize = dp(160);
        android.widget.FrameLayout.LayoutParams flp = new android.widget.FrameLayout.LayoutParams(circleSize, circleSize);
        // We'll use a simple colored circle via background
        circle.setBackground(makeCircle("#1a1a1a", "#222222"));
        
        tvStatus = new TextView(this);
        tvStatus.setText("IN ATTESA");
        tvStatus.setTextColor(Color.parseColor("#555555"));
        tvStatus.setTextSize(18f);
        tvStatus.setTypeface(android.graphics.Typeface.MONOSPACE, android.graphics.Typeface.BOLD);
        tvStatus.setGravity(android.view.Gravity.CENTER);
        android.widget.FrameLayout.LayoutParams centerLP = new android.widget.FrameLayout.LayoutParams(
            android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
            android.widget.FrameLayout.LayoutParams.MATCH_PARENT
        );
        centerLP.gravity = android.view.Gravity.CENTER;
        circle.addView(tvStatus, centerLP);
        circleWrap.addView(circle, flp);
        root.addView(circleWrap, matchWidth(dp(0)));

        space(root, dp(32));

        // Session info
        tvSession = new TextView(this);
        tvSession.setText("Sessione — / 6");
        tvSession.setTextColor(Color.parseColor("#444444"));
        tvSession.setTextSize(13f);
        tvSession.setTypeface(android.graphics.Typeface.MONOSPACE);
        tvSession.setGravity(android.view.Gravity.CENTER);
        root.addView(tvSession, matchWidth(dp(0)));

        space(root, dp(16));

        // Session dots
        dotsLayout = new LinearLayout(this);
        dotsLayout.setOrientation(LinearLayout.HORIZONTAL);
        dotsLayout.setGravity(android.view.Gravity.CENTER);
        for (int i = 0; i < 6; i++) {
            View dot = new View(this);
            dot.setBackgroundColor(Color.parseColor("#1e1e1e"));
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(dp(28), dp(4));
            dlp.setMargins(dp(3), 0, dp(3), 0);
            dots[i] = dot;
            dotsLayout.addView(dot, dlp);
        }
        root.addView(dotsLayout, matchWidth(dp(0)));

        space(root, dp(16));

        // Info text
        tvInfo = new TextView(this);
        tvInfo.setText("Premi il tasto per avviare il ciclo");
        tvInfo.setTextColor(Color.parseColor("#333333"));
        tvInfo.setTextSize(11f);
        tvInfo.setTypeface(android.graphics.Typeface.MONOSPACE);
        tvInfo.setGravity(android.view.Gravity.CENTER);
        root.addView(tvInfo, matchWidth(dp(0)));

        space(root, dp(48));

        // Start button
        btnStart = new Button(this);
        btnStart.setText("AVVIA REGISTRAZIONE");
        btnStart.setTextColor(Color.WHITE);
        btnStart.setTextSize(16f);
        btnStart.setTypeface(android.graphics.Typeface.MONOSPACE, android.graphics.Typeface.BOLD);
        btnStart.setLetterSpacing(0.15f);
        btnStart.setBackgroundColor(Color.parseColor("#ff2020"));
        btnStart.setPadding(dp(24), dp(20), dp(24), dp(20));
        btnStart.setOnClickListener(v -> handleStartButton());
        LinearLayout.LayoutParams btnLP = matchWidth(dp(0));
        btnLP.height = dp(64);
        root.addView(btnStart, btnLP);

        space(root, dp(24));

        // Files note
        TextView fileNote = new TextView(this);
        fileNote.setText("I file vengono salvati in:\nAndroid/data/com.autorecorder/files/");
        fileNote.setTextColor(Color.parseColor("#2a2a2a"));
        fileNote.setTextSize(10f);
        fileNote.setTypeface(android.graphics.Typeface.MONOSPACE);
        fileNote.setGravity(android.view.Gravity.CENTER);
        root.addView(fileNote, matchWidth(dp(0)));

        setContentView(root);
    }

    // ─── BUTTON HANDLER ──────────────────────────────────────
    private void handleStartButton() {
        if (serviceRunning) return;

        List<String> perms = new ArrayList<>();
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            perms.add(Manifest.permission.RECORD_AUDIO);
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                perms.add(Manifest.permission.POST_NOTIFICATIONS);
            }
        }

        if (!perms.isEmpty()) {
            ActivityCompat.requestPermissions(this,
                perms.toArray(new String[0]), PERM_REQUEST);
        } else {
            startRecordingService();
        }
    }

    @Override
    public void onRequestPermissionsResult(int req, String[] perms, int[] results) {
        super.onRequestPermissionsResult(req, perms, results);
        if (req == PERM_REQUEST) {
            boolean allGranted = true;
            for (int r : results) if (r != PackageManager.PERMISSION_GRANTED) allGranted = false;
            if (allGranted) {
                startRecordingService();
            } else {
                tvInfo.setText("Permesso microfono necessario!");
                tvInfo.setTextColor(Color.parseColor("#ff2020"));
            }
        }
    }

    private void startRecordingService() {
        serviceRunning = true;
        btnStart.setEnabled(false);
        btnStart.setText("IN ESECUZIONE...");
        btnStart.setBackgroundColor(Color.parseColor("#1a1a1a"));
        btnStart.setTextColor(Color.parseColor("#444444"));

        Intent serviceIntent = new Intent(this, RecorderService.class);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(serviceIntent);
        } else {
            startService(serviceIntent);
        }
    }

    // ─── UI STATE UPDATES ────────────────────────────────────
    private void updateUI_Recording(int session) {
        tvStatus.setText("REC");
        tvStatus.setTextColor(Color.parseColor("#ff2020"));
        tvSession.setText("Sessione " + session + " / 6");
        tvSession.setTextColor(Color.parseColor("#888888"));
        tvInfo.setTextColor(Color.parseColor("#444444"));
        updateDots(session, true);
    }

    private void updateUI_Saved(int session, String filename) {
        tvStatus.setText("SALVO...");
        tvStatus.setTextColor(Color.parseColor("#f59e0b"));
        tvInfo.setText("✓ " + filename);
        tvInfo.setTextColor(Color.parseColor("#333333"));
        updateDots(session, false);
    }

    private void updateUI_Done(int session) {
        tvStatus.setText("FATTO");
        tvStatus.setTextColor(Color.parseColor("#22c55e"));
        tvSession.setText("Sessione " + session + " / 6  ✓");
        tvSession.setTextColor(Color.parseColor("#22c55e"));
        tvInfo.setText("12 ore di audio salvate nella memoria");
        tvInfo.setTextColor(Color.parseColor("#22c55e"));
        btnStart.setText("✓ COMPLETATO");
        btnStart.setBackgroundColor(Color.parseColor("#001a08"));
        btnStart.setTextColor(Color.parseColor("#22c55e"));
        for (View dot : dots) dot.setBackgroundColor(Color.parseColor("#22c55e"));
    }

    private void updateUI_Error() {
        tvStatus.setText("ERRORE");
        tvStatus.setTextColor(Color.parseColor("#ff2020"));
        tvInfo.setText("Errore avvio registrazione. Riprova.");
        tvInfo.setTextColor(Color.parseColor("#ff2020"));
        btnStart.setEnabled(true);
        btnStart.setText("RIPROVA");
        btnStart.setBackgroundColor(Color.parseColor("#ff2020"));
        btnStart.setTextColor(Color.WHITE);
    }

    private void updateDots(int completedSession, boolean isRecording) {
        for (int i = 0; i < 6; i++) {
            if (i < completedSession - 1) {
                dots[i].setBackgroundColor(Color.parseColor("#333333"));
            } else if (i == completedSession - 1 && isRecording) {
                dots[i].setBackgroundColor(Color.parseColor("#ff2020"));
            } else {
                dots[i].setBackgroundColor(Color.parseColor("#1e1e1e"));
            }
        }
    }

    // ─── TIMER UPDATE ────────────────────────────────────────
    private void startTimerUpdate() {
        timerHandler.removeCallbacksAndMessages(null);
        timerHandler.post(new Runnable() {
            @Override
            public void run() {
                if (!"recording".equals(currentState)) return;
                long elapsed  = System.currentTimeMillis() - sessionStartTime;
                long remain   = (2 * 60 * 60 * 1000L) - elapsed;
                if (remain < 0) remain = 0;
                long h = remain / 3600000;
                long m = (remain % 3600000) / 60000;
                long s = (remain % 60000) / 1000;
                tvInfo.setText(String.format(java.util.Locale.getDefault(),
                    "Termina in %02d:%02d:%02d", h, m, s));
                timerHandler.postDelayed(this, 1000);
            }
        });
    }

    // ─── HELPERS ─────────────────────────────────────────────
    private int dp(int val) {
        return Math.round(val * getResources().getDisplayMetrics().density);
    }

    private LinearLayout.LayoutParams matchWidth(int height) {
        return new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, height);
    }

    private void space(LinearLayout parent, int height) {
        View v = new View(this);
        parent.addView(v, matchWidth(height));
    }

    private android.graphics.drawable.GradientDrawable makeCircle(String fill, String stroke) {
        android.graphics.drawable.GradientDrawable d = new android.graphics.drawable.GradientDrawable();
        d.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        d.setColor(Color.parseColor(fill));
        d.setStroke(dp(2), Color.parseColor(stroke));
        return d;
    }
}
