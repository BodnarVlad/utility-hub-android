package com.example.utilityhub;

import android.os.Bundle;
import androidx.appcompat.app.AppCompatActivity;

public abstract class ThemedActivity extends AppCompatActivity {
    protected HubPreferences preferences;
    private boolean themeAtCreation;

    @Override
    protected void onCreate(Bundle state) {
        preferences = new HubPreferences(this);
        themeAtCreation = preferences.dark();
        if (themeAtCreation) setTheme(R.style.Theme_UtilityHub_Custom);
        super.onCreate(state);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (themeAtCreation != preferences.dark()) recreate();
    }
}
