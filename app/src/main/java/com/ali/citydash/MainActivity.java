package com.ali.citydash;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.location.Location;
import android.location.LocationManager;
import android.media.AudioManager;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.speech.tts.TextToSpeech;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import org.json.JSONObject;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Scanner;

public class MainActivity extends Activity {
    private static final int BG = Color.parseColor("#0E1119");
    private static final int CARD = Color.parseColor("#232838");
    private static final int ACCENT = Color.parseColor("#E5533D");
    private static final int GREY = Color.parseColor("#9AA0B4");
    private static final int PICK_PHOTO = 1;
    private static final long START = SystemClock.elapsedRealtime();
    private static boolean welcomed = false;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private SharedPreferences prefs;
    private TextToSpeech tts;
    private MediaController player;
    private TextView clock, welcome, drive, date, temp, song, artist, playButton;
    private ImageView carPhoto;
    private SeekBar progress, volume;
    private long lastWeather = 0;
    private boolean dragging = false;

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            update();
            handler.postDelayed(this, 1000);
        }
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("dash", MODE_PRIVATE);
        setContentView(buildScreen());
        loadPhoto();
        if (Build.VERSION.SDK_INT >= 23) {
            requestPermissions(new String[]{Manifest.permission.ACCESS_COARSE_LOCATION}, 2);
        }
        tts = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS && !welcomed) {
                welcomed = true;
                tts.setLanguage(Locale.US);
                tts.speak(greeting(), TextToSpeech.QUEUE_FLUSH, null, "welcome");
            }
        });
    }

    @Override protected void onResume() {
        super.onResume();
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                        | View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION);
        handler.post(tick);
    }

    @Override protected void onPause() {
        handler.removeCallbacks(tick);
        super.onPause();
    }

    @Override protected void onDestroy() {
        if (tts != null) tts.shutdown();
        super.onDestroy();
    }

    @Override public void onBackPressed() {
        // A home screen stays put.
    }

    // ---------- Screen ----------

    private View buildScreen() {
        LinearLayout root = box(LinearLayout.HORIZONTAL);
        root.setBackgroundColor(BG);
        root.setPadding(dp(8), dp(8), dp(8), dp(8));

        LinearLayout side = card();
        side.setGravity(Gravity.CENTER_HORIZONTAL);
        clock = text("", 20, Color.WHITE);
        clock.setGravity(Gravity.CENTER);
        side.addView(clock);
        side.addView(button("🧭\nMaps", v -> openMaps()), weighted());
        side.addView(button("🎵\nMusic", v -> openMusic()), weighted());
        side.addView(button("📞\nPhone", v -> open(new Intent(Intent.ACTION_DIAL))), weighted());
        side.addView(button("▦\nApps", v -> showApps()), weighted());
        side.addView(button("⚙\nSetup", v -> showSetup()), weighted());
        root.addView(side, new LinearLayout.LayoutParams(dp(80), -1));

        LinearLayout middle = box(LinearLayout.VERTICAL);
        middle.setPadding(dp(12), 0, dp(12), 0);
        welcome = text("", 16, GREY);
        welcome.setGravity(Gravity.CENTER);
        middle.addView(welcome);
        TextView title = text("HONDA CITY", 28, Color.WHITE);
        title.setGravity(Gravity.CENTER);
        middle.addView(title);
        TextView model = text("2012  •  AUTOMATIC", 12, GREY);
        model.setGravity(Gravity.CENTER);
        middle.addView(model);

        carPhoto = new ImageView(this);
        carPhoto.setScaleType(ImageView.ScaleType.FIT_CENTER);
        carPhoto.setOnClickListener(v -> chooseColour());
        middle.addView(carPhoto, weighted());

        LinearLayout info = box(LinearLayout.HORIZONTAL);
        drive = pill(info);
        date = pill(info);
        temp = pill(info);
        middle.addView(info);
        root.addView(middle, new LinearLayout.LayoutParams(0, -1, 3));

        LinearLayout right = box(LinearLayout.VERTICAL);
        LinearLayout maps = card();
        maps.setGravity(Gravity.CENTER);
        maps.addView(centered("🗺", 30, Color.WHITE));
        maps.addView(centered("Tap to open Maps", 16, Color.WHITE));
        maps.setOnClickListener(v -> openMaps());
        right.addView(maps, weighted());

        LinearLayout music = card();
        song = text("Nothing playing", 18, Color.WHITE);
        song.setSingleLine(true);
        artist = text("Tap Setup to allow music controls", 13, GREY);
        artist.setSingleLine(true);
        music.addView(song);
        music.addView(artist);

        progress = new SeekBar(this);
        progress.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int value, boolean user) { }
            @Override public void onStartTrackingTouch(SeekBar bar) { dragging = true; }
            @Override public void onStopTrackingTouch(SeekBar bar) {
                dragging = false;
                if (player != null) player.getTransportControls().seekTo(bar.getProgress() * 1000L);
            }
        });
        music.addView(progress);

        LinearLayout controls = box(LinearLayout.HORIZONTAL);
        controls.addView(button("⏮", v -> {
            if (player != null) player.getTransportControls().skipToPrevious();
        }), new LinearLayout.LayoutParams(0, dp(56), 1));
        playButton = button("▶", v -> togglePlay());
        controls.addView(playButton, new LinearLayout.LayoutParams(0, dp(56), 1));
        controls.addView(button("⏭", v -> {
            if (player != null) player.getTransportControls().skipToNext();
        }), new LinearLayout.LayoutParams(0, dp(56), 1));
        music.addView(controls);

        AudioManager audio = (AudioManager) getSystemService(AUDIO_SERVICE);
        volume = new SeekBar(this);
        volume.setMax(audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
        volume.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int value, boolean user) {
                if (user) audio.setStreamVolume(AudioManager.STREAM_MUSIC, value, 0);
            }
            @Override public void onStartTrackingTouch(SeekBar bar) { }
            @Override public void onStopTrackingTouch(SeekBar bar) { }
        });
        music.addView(centered("Volume", 11, GREY));
        music.addView(volume);
        right.addView(music, new LinearLayout.LayoutParams(-1, -2));
        root.addView(right, new LinearLayout.LayoutParams(0, -1, 2));
        return root;
    }

    // ---------- Live updates ----------

    private String driverName() {
        return prefs.getString("name", "Ali");
    }

    private String greeting() {
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        String part = hour < 12 ? "Good morning" : hour < 17 ? "Good afternoon" : "Good evening";
        return part + ", " + driverName();
    }

    private void update() {
        Date now = new Date();
        clock.setText(new SimpleDateFormat("HH:mm", Locale.US).format(now));
        date.setText(new SimpleDateFormat("EEE d MMM", Locale.US).format(now));
        drive.setText((SystemClock.elapsedRealtime() - START) / 60000 + " min drive");
        welcome.setText(greeting());
        AudioManager audio = (AudioManager) getSystemService(AUDIO_SERVICE);
        volume.setProgress(audio.getStreamVolume(AudioManager.STREAM_MUSIC));
        updateMusic();
        if (lastWeather == 0 || SystemClock.elapsedRealtime() - lastWeather > 15 * 60000) {
            updateWeather();
        }
    }

    private void updateMusic() {
        player = null;
        try {
            MediaSessionManager manager = (MediaSessionManager) getSystemService(MEDIA_SESSION_SERVICE);
            List<MediaController> list =
                    manager.getActiveSessions(new ComponentName(this, MediaListener.class));
            if (!list.isEmpty()) player = list.get(0);
        } catch (SecurityException e) {
            return; // Music access not allowed yet.
        }
        MediaMetadata data = player == null ? null : player.getMetadata();
        PlaybackState state = player == null ? null : player.getPlaybackState();
        song.setText(data == null ? "Nothing playing" : data.getString(MediaMetadata.METADATA_KEY_TITLE));
        artist.setText(data == null ? "" : data.getString(MediaMetadata.METADATA_KEY_ARTIST));
        boolean playing = state != null && state.getState() == PlaybackState.STATE_PLAYING;
        playButton.setText(playing ? "⏸" : "▶");
        if (!dragging && data != null && state != null) {
            long position = state.getPosition();
            if (playing) {
                position += (long) ((SystemClock.elapsedRealtime() - state.getLastPositionUpdateTime())
                        * state.getPlaybackSpeed());
            }
            progress.setMax((int) (data.getLong(MediaMetadata.METADATA_KEY_DURATION) / 1000));
            progress.setProgress((int) (position / 1000));
        }
    }

    private void togglePlay() {
        if (player == null) {
            openMusic();
            return;
        }
        PlaybackState state = player.getPlaybackState();
        if (state != null && state.getState() == PlaybackState.STATE_PLAYING) {
            player.getTransportControls().pause();
        } else {
            player.getTransportControls().play();
        }
    }

    private void updateWeather() {
        if (Build.VERSION.SDK_INT >= 23 && checkSelfPermission(
                Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            temp.setText("--°C");
            return;
        }
        LocationManager manager = (LocationManager) getSystemService(LOCATION_SERVICE);
        Location found = null;
        for (String provider : manager.getProviders(true)) {
            Location l = manager.getLastKnownLocation(provider);
            if (l != null && (found == null || l.getTime() > found.getTime())) found = l;
        }
        // Rawalpindi is used until the device has a location.
        final double lat = found == null ? 33.6 : found.getLatitude();
        final double lon = found == null ? 73.05 : found.getLongitude();
        lastWeather = SystemClock.elapsedRealtime();
        new Thread(() -> {
            try {
                HttpURLConnection c = (HttpURLConnection) new URL(
                        "https://api.open-meteo.com/v1/forecast?current=temperature_2m&latitude="
                                + lat + "&longitude=" + lon).openConnection();
                c.setConnectTimeout(8000);
                c.setReadTimeout(8000);
                try (InputStream in = c.getInputStream();
                     Scanner s = new Scanner(in, "UTF-8").useDelimiter("\\A")) {
                    double t = new JSONObject(s.next()).getJSONObject("current")
                            .getDouble("temperature_2m");
                    handler.post(() -> temp.setText(Math.round(t) + "°C"));
                }
            } catch (Exception e) {
                handler.post(() -> temp.setText("--°C"));
            }
        }).start();
    }

    // ---------- Actions ----------

    private void open(Intent intent) {
        try {
            startActivity(intent);
        } catch (Exception e) {
            new AlertDialog.Builder(this).setMessage("No app found for this.").show();
        }
    }

    private void openMaps() {
        Intent maps = getPackageManager().getLaunchIntentForPackage("com.google.android.apps.maps");
        open(maps != null ? maps : new Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0")));
    }

    private void openMusic() {
        open(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MUSIC));
    }

    private void showApps() {
        PackageManager pm = getPackageManager();
        Intent main = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> apps = pm.queryIntentActivities(main, 0);
        Collections.sort(apps, new ResolveInfo.DisplayNameComparator(pm));
        List<String> names = new ArrayList<>();
        for (ResolveInfo app : apps) names.add(app.loadLabel(pm).toString());
        new AlertDialog.Builder(this).setTitle("Apps")
                .setItems(names.toArray(new String[0]), (dialog, i) -> {
                    Intent launch = pm.getLaunchIntentForPackage(apps.get(i).activityInfo.packageName);
                    if (launch != null) open(launch);
                }).show();
    }

    private void showSetup() {
        String[] items = {"Change my name", "Car picture", "Use another photo (optional)", "Allow music controls",
                "Set as home screen", "Android settings"};
        new AlertDialog.Builder(this).setTitle("Setup").setItems(items, (dialog, i) -> {
            if (i == 0) changeName();
            if (i == 1) chooseColour();
            if (i == 2) pickPhoto();
            if (i == 3) open(new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"));
            if (i == 4) open(new Intent(Settings.ACTION_HOME_SETTINGS));
            if (i == 5) open(new Intent(Settings.ACTION_SETTINGS));
        }).show();
    }

    private void chooseColour() {
        List<String> choices = new ArrayList<>();
        choices.add("My City (front)");
        choices.add("My City (rear)");
        for (String name : CarPicture.NAMES) choices.add(name + " drawing");
        new AlertDialog.Builder(this).setTitle("Car picture")
                .setItems(choices.toArray(new String[0]), (dialog, i) -> {
                    prefs.edit().putInt("view", i).remove("photo").apply();
                    loadPhoto();
                }).show();
    }

    private void changeName() {
        EditText input = new EditText(this);
        input.setText(driverName());
        new AlertDialog.Builder(this).setTitle("Your name").setView(input)
                .setPositiveButton("Save", (dialog, i) ->
                        prefs.edit().putString("name", input.getText().toString().trim()).apply())
                .show();
    }

    private void pickPhoto() {
        Intent pick = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        pick.addCategory(Intent.CATEGORY_OPENABLE);
        pick.setType("image/*");
        try {
            startActivityForResult(pick, PICK_PHOTO);
        } catch (Exception e) {
            new AlertDialog.Builder(this).setMessage("No file picker on this device.").show();
        }
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        if (request != PICK_PHOTO || result != RESULT_OK || data == null) return;
        Uri uri = data.getData();
        getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        prefs.edit().putString("photo", uri.toString()).apply();
        loadPhoto();
    }

    private void loadPhoto() {
        String saved = prefs.getString("photo", null);
        if (saved != null) {
            try (InputStream in = getContentResolver().openInputStream(Uri.parse(saved))) {
                BitmapFactory.Options options = new BitmapFactory.Options();
                options.inSampleSize = 2;
                Bitmap bitmap = BitmapFactory.decodeStream(in, null, options);
                carPhoto.setImageBitmap(bitmap);
                return;
            } catch (Exception e) {
                prefs.edit().remove("photo").apply();
            }
        }
        int view = prefs.getInt("view", 0);
        if (view == 0) carPhoto.setImageResource(R.drawable.car_front);
        else if (view == 1) carPhoto.setImageResource(R.drawable.car_rear);
        else carPhoto.setImageBitmap(CarPicture.draw(view - 2));
    }

    // ---------- Small helpers ----------

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private LinearLayout box(int orientation) {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(orientation);
        return layout;
    }

    private GradientDrawable rounded() {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(CARD);
        shape.setCornerRadius(dp(16));
        return shape;
    }

    private LinearLayout card() {
        LinearLayout layout = box(LinearLayout.VERTICAL);
        layout.setBackground(rounded());
        layout.setPadding(dp(10), dp(8), dp(10), dp(8));
        return layout;
    }

    private LinearLayout.LayoutParams weighted() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, 0, 1);
        params.bottomMargin = dp(6);
        return params;
    }

    private TextView text(String value, int size, int color) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        return view;
    }

    private TextView centered(String value, int size, int color) {
        TextView view = text(value, size, color);
        view.setGravity(Gravity.CENTER);
        return view;
    }

    private TextView button(String label, View.OnClickListener action) {
        TextView view = centered(label, label.length() > 2 ? 13 : 26, Color.WHITE);
        view.setOnClickListener(action);
        return view;
    }

    private TextView pill(LinearLayout parent) {
        TextView view = centered("", 15, Color.WHITE);
        view.setBackground(rounded());
        view.setPadding(dp(6), dp(12), dp(6), dp(12));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, -2, 1);
        params.setMargins(dp(3), 0, dp(3), 0);
        parent.addView(view, params);
        return view;
    }
}
