package com.smartmanoj.phone;

import android.app.Activity;
import android.app.role.RoleManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Typeface;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.OpenableColumns;
import android.telecom.TelecomManager;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

/** Setup (become the default phone app), a dial pad (needed for the DIALER role), and the event log. */
public class MainActivity extends Activity {
    static final String PRIVACY_URL = "https://www.smartmanoj.com/smart-phone-privacy";
    private static final int REQ_PICK_SONG = 4;
    private TextView checks, log, songName;
    private Button makeDefault, clearSong;
    private Switch dialTune;
    private EditText number;
    private final Handler ui = new Handler(Looper.getMainLooper());

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);

        int pad = (int) (16 * getResources().getDisplayMetrics().density);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(pad, pad * 3, pad, pad);

        TextView about = new TextView(this);
        about.setTextSize(15);
        about.setText("When the other person puts you on hold, your side holds too, so you don't hear "
                + "their hold tune. When they come back, your side resumes automatically.\n\n"
                + "Android only lets the default phone app follow calls, so NallaCaller works as your "
                + "phone app (dial pad + call screen).\n");
        col.addView(about);

        makeDefault = new Button(this);
        makeDefault.setText("Set as default phone app");
        makeDefault.setOnClickListener(v -> startActivityForResult(
                getSystemService(RoleManager.class).createRequestRoleIntent(RoleManager.ROLE_DIALER), 2));
        col.addView(makeDefault);

        number = new EditText(this);
        number.setHint("Phone number");
        number.setInputType(InputType.TYPE_CLASS_PHONE);
        number.setTextSize(22);
        col.addView(number);
        Button call = new Button(this);
        call.setText("Call");
        call.setOnClickListener(v -> placeCall());
        col.addView(call);

        Switch autoHold = new Switch(this);
        autoHold.setText("Auto-hold me when they hold (skip their hold tune)");
        autoHold.setChecked(getSharedPreferences("p", MODE_PRIVATE).getBoolean("auto_hold", true));
        autoHold.setOnCheckedChangeListener((v, on) ->
                getSharedPreferences("p", MODE_PRIVATE).edit().putBoolean("auto_hold", on).apply());
        autoHold.setPadding(0, pad, 0, pad);
        col.addView(autoHold);

        dialTune = new Switch(this);
        dialTune.setText("Play song while dialing (lowers call volume)");
        dialTune.setChecked(getSharedPreferences("p", MODE_PRIVATE).getBoolean("dial_tune_enabled", false));
        dialTune.setOnCheckedChangeListener((v, on) ->
                getSharedPreferences("p", MODE_PRIVATE).edit().putBoolean("dial_tune_enabled", on).apply());
        col.addView(dialTune);

        songName = new TextView(this);
        songName.setTextSize(13);
        songName.setPadding(0, pad / 4, 0, pad / 4);
        col.addView(songName);

        LinearLayout songRow = new LinearLayout(this);
        songRow.setOrientation(LinearLayout.HORIZONTAL);
        Button pickSong = new Button(this);
        pickSong.setText("Choose song");
        pickSong.setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("audio/*")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
            startActivityForResult(i, REQ_PICK_SONG);
        });
        songRow.addView(pickSong, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        clearSong = new Button(this);
        clearSong.setText("Clear");
        clearSong.setOnClickListener(v -> {
            getSharedPreferences("p", MODE_PRIVATE).edit()
                    .remove("dial_tune_uri")
                    .remove("dial_tune_name")
                    .putBoolean("dial_tune_enabled", false)
                    .apply();
            dialTune.setChecked(false);
            updateSongLabel();
        });
        songRow.addView(clearSong);
        col.addView(songRow);
        updateSongLabel();

        checks = new TextView(this);
        checks.setTextSize(15);
        col.addView(checks);

        log = new TextView(this);
        log.setTypeface(Typeface.MONOSPACE);
        log.setTextSize(12);
        col.addView(log);

        TextView privacy = new TextView(this); // Play requires an in-app privacy policy link
        privacy.setText("Privacy policy");
        privacy.setTextColor(0xFF1E88E5);
        privacy.setPadding(0, pad, 0, pad);
        privacy.setOnClickListener(v -> startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_URL))));
        col.addView(privacy);

        ScrollView sv = new ScrollView(this);
        sv.addView(col);
        Insets.apply(sv);
        setContentView(sv);
        fillFromIntent(getIntent());
    }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        fillFromIntent(i);
    }

    /** ACTION_DIAL (tel:…) from other apps pre-fills the number, as a dialer must. */
    private void fillFromIntent(Intent i) {
        Uri data = i == null ? null : i.getData();
        if (data != null && "tel".equals(data.getScheme())) number.setText(data.getSchemeSpecificPart());
    }

    private void placeCall() {
        String n = number.getText().toString().trim();
        if (n.isEmpty()) return;
        if (checkSelfPermission("android.permission.CALL_PHONE") != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{"android.permission.CALL_PHONE"}, 3);
            return;
        }
        getSystemService(TelecomManager.class).placeCall(Uri.fromParts("tel", n, null), new Bundle());
    }

    @Override public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        if (code == 3 && results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) placeCall();
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_PICK_SONG && res == RESULT_OK && data != null && data.getData() != null) {
            Uri uri = data.getData();
            try {
                getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (Exception ignored) {
            }
            String name = displayName(uri);
            getSharedPreferences("p", MODE_PRIVATE).edit()
                    .putString("dial_tune_uri", uri.toString())
                    .putString("dial_tune_name", name)
                    .putBoolean("dial_tune_enabled", true)
                    .apply();
            dialTune.setChecked(true);
            updateSongLabel();
        }
    }

    private String displayName(Uri uri) {
        try (Cursor c = getContentResolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                String n = c.getString(0);
                if (n != null && !n.isEmpty()) return n;
            }
        } catch (Exception ignored) {
        }
        String last = uri.getLastPathSegment();
        return last != null ? last : uri.toString();
    }

    private void updateSongLabel() {
        SharedPreferences p = getSharedPreferences("p", MODE_PRIVATE);
        String name = p.getString("dial_tune_name", null);
        boolean has = p.getString("dial_tune_uri", null) != null;
        songName.setText(has ? "Dialing song: " + (name != null ? name : "selected") : "No dialing song chosen");
        clearSong.setVisibility(has ? View.VISIBLE : View.GONE);
    }

    @Override protected void onResume() {
        super.onResume();
        if (CallService.current == null) {
            SharedPreferences p = getSharedPreferences("p", MODE_PRIVATE);
            int saved = p.getInt("saved_call_vol", -1);
            if (saved >= 0) {
                p.edit().putInt("saved_call_vol", -1).apply();
                AudioManager am = getSystemService(AudioManager.class);
                if (am != null) {
                    try {
                        am.setStreamVolume(AudioManager.STREAM_VOICE_CALL, saved, 0);
                        CallService.log("call vol restored to " + saved);
                    } catch (Exception ignored) {
                    }
                }
            }
        }
        updateSongLabel();
        ui.post(refresh);
    }

    @Override protected void onPause() {
        ui.removeCallbacks(refresh);
        super.onPause();
    }

    private final Runnable refresh = new Runnable() {
        @Override public void run() {
            boolean isDefault = getSystemService(RoleManager.class).isRoleHeld(RoleManager.ROLE_DIALER);
            makeDefault.setVisibility(isDefault ? View.GONE : View.VISIBLE);
            checks.setText((isDefault ? "✅ Default phone app\n" : "❌ Not the default phone app yet\n")
                    + (CallService.bound
                    ? "✅ Receiving calls from Android\n"
                    : "⏳ Not seen a call yet (normal until your next call)\n"));
            StringBuilder sb = new StringBuilder();
            synchronized (CallService.LOG) { for (String s : CallService.LOG) sb.append(s).append('\n'); }
            log.setText(sb);
            ui.postDelayed(this, 1000);
        }
    };
}
