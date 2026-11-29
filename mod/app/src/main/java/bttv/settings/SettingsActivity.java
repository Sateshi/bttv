package bttv.settings;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.util.Log;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

import bttv.Credits;
import bttv.Data;
import bttv.Res;
import bttv.updater.Updater;
import bttv.ResUtil;
import bttv.highlight.Blacklist;
import bttv.highlight.Highlight;

/**
 * BTTV settings screen (Twitch 32.2.0 port).
 *
 * Up to Twitch 19.x the mod plugged a fragment into Twitch's own settings
 * framework (BaseSettingsFragment, menu models, Dagger). In 32.x that code is
 * obfuscated, partly Compose and partly Hilt, so the mod now ships a plain
 * framework Activity built from {@link Settings}: no Twitch class involved,
 * nothing to remap when Twitch updates. Twitch's settings list only needs a
 * "BTTV" entry that starts it ({@link #open(Context)}).
 */
public class SettingsActivity extends Activity {
    private static final String TAG = "LBTTVSettingsActivity";

    /** Called from the patched Twitch settings screen. Must never throw. */
    public static void open(Context context) {
        try {
            if (context == null) {
                context = Data.ctx;
            }
            Intent intent = new Intent(context, SettingsActivity.class);
            if (!(context instanceof Activity)) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            }
            context.startActivity(intent);
        } catch (Throwable t) {
            Log.e(TAG, "open: ", t);
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setTitle("BTTV");
        if (Data.ctx == null) {
            Data.ctx = getApplicationContext();
        }

        ScrollView scroll = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(16);
        list.setPadding(pad, pad, pad, pad);
        scroll.addView(list);

        TextView header = new TextView(this);
        header.setText("Fine tune your BTTV experience");
        header.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        header.setTypeface(Typeface.DEFAULT_BOLD);
        header.setPadding(0, 0, 0, dp(12));
        list.addView(header);

        for (Settings setting : Settings.values()) {
            UserPreferences.Entry entry = setting.entry;
            if (entry.primaryTextResource == null) {
                continue;
            }
            try {
                View row;
                if (entry instanceof UserPreferences.Entry.BoolEntry) {
                    row = boolRow((UserPreferences.Entry.BoolEntry) entry);
                } else if (entry instanceof UserPreferences.Entry.DropDownEntry) {
                    row = dropDownRow((UserPreferences.Entry.DropDownEntry) entry);
                } else if (entry instanceof UserPreferences.Entry.LinkEntry) {
                    row = linkRow((UserPreferences.Entry.LinkEntry) entry);
                } else {
                    continue;
                }
                list.addView(row);
            } catch (Throwable t) {
                Log.e(TAG, "cannot show " + setting, t);
            }
        }

        TextView version = new TextView(this);
        version.setText("BTTV " + Data.getBttvVersion(this));
        version.setPadding(0, dp(24), 0, 0);
        version.setAlpha(0.6f);
        list.addView(version);

        setContentView(scroll);
    }

    private View boolRow(final UserPreferences.Entry.BoolEntry entry) {
        Switch sw = new Switch(this);
        sw.setText(text(entry.primaryTextResource));
        sw.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        sw.setChecked(entry.get(this).get());
        sw.setOnCheckedChangeListener((button, checked) -> {
            entry.set(this, new UserPreferences.Entry.BoolValue(checked));
            if (entry == Settings.AnonChatEnabled.entry) {
                bttv.api.AnonChat.reconnect(checked); // switch the open chat right away
            }
        });
        return withSecondary(sw, entry.secondaryTextResource);
    }

    private View dropDownRow(final UserPreferences.Entry.DropDownEntry entry) {
        final UserPreferences.Entry.DropDownValue value = entry.get(this);
        final ArrayList<Res.strings> options = value.get();
        List<String> labels = new ArrayList<>();
        for (Res.strings option : options) {
            labels.add(text(option));
        }
        TextView title = new TextView(this);
        title.setText(text(entry.primaryTextResource));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);

        Spinner spinner = new Spinner(this);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, labels);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
        spinner.setSelection(Math.max(0, options.indexOf(value.getSelected())));
        spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                entry.set(SettingsActivity.this, entry.get(SettingsActivity.this).newWithSelected(options.get(position)));
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.addView(title);
        box.addView(spinner);
        return withSecondary(box, entry.secondaryTextResource);
    }

    private View linkRow(final UserPreferences.Entry.LinkEntry entry) {
        TextView link = new TextView(this);
        link.setText(text(entry.primaryTextResource) + "  ›");
        link.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        link.setPadding(0, dp(8), 0, dp(8));
        link.setOnClickListener(v -> navigate(entry.destination));
        return withSecondary(link, entry.secondaryTextResource);
    }

    private void navigate(Destination destination) {
        try {
            switch (destination) {
                case BTTV_HIGHLIGHTS:
                    Highlight.getInstance().openDialog(this);
                    break;
                case BTTV_BLACKLIST:
                    Blacklist.getInstance().openDialog(this);
                    break;
                case BTTV_CREDITS:
                    Credits.openDialog(this);
                    break;
                case BTTV_INVOKE_UPDATE_CHECK:
                    Updater.manuallyCheckForUpdates(this);
                    break;
                default:
                    break;
            }
        } catch (Throwable t) {
            Log.e(TAG, "navigate " + destination, t);
        }
    }

    private View withSecondary(View main, Res.strings secondary) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, dp(10), 0, dp(10));
        box.addView(main, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        if (secondary != null) {
            TextView sub = new TextView(this);
            sub.setText(text(secondary));
            sub.setAlpha(0.7f);
            sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            box.addView(sub);
        }
        return box;
    }

    private String text(Res.strings key) {
        if (key == null) {
            return "";
        }
        String s = ResUtil.getLocaleString(this, key);
        return s == null ? key.name() : s;
    }

    private int dp(int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }
}
