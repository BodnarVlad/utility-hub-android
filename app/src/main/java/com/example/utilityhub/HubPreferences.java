package com.example.utilityhub;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.widget.ImageView;
import android.view.View;

public final class HubPreferences {
    private final SharedPreferences preferences;

    public HubPreferences(Context context) {
        preferences = context.getSharedPreferences("hub_settings", Context.MODE_PRIVATE);
    }

    public boolean dark() {
        return preferences.getBoolean("dark", false);
    }

    public void setDark(boolean value) {
        preferences.edit().putBoolean("dark", value).apply();
    }

    public Uri photo() {
        String value = preferences.getString("photo_uri", null);
        return value == null ? null : Uri.parse(value);
    }

    public void setPhoto(Uri value) {
        preferences.edit().putString("photo_uri", value == null ? null : value.toString()).apply();
    }

    public void showPhoto(ImageView view) {
        Uri uri = photo();
        view.setImageDrawable(null);
        if (uri != null) {
            try {
                view.setImageURI(uri);
            } catch (RuntimeException ignored) {
                view.setImageDrawable(null);
            }
        }
        view.setVisibility(view.getDrawable() == null ? View.GONE : View.VISIBLE);
    }
}
