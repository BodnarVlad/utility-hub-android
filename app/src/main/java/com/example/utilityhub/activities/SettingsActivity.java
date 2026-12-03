package com.example.utilityhub.activities;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Toast;
import androidx.activity.result.contract.ActivityResultContracts;
import com.example.utilityhub.ThemedActivity;
import com.example.utilityhub.databinding.ActivitySettingsBinding;

public final class SettingsActivity extends ThemedActivity {
    private ActivitySettingsBinding binding;
    private final androidx.activity.result.ActivityResultLauncher<String[]> picker =
        registerForActivityResult(new ActivityResultContracts.OpenDocument(), this::savePhoto);

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        binding = ActivitySettingsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        binding.back.setOnClickListener(view -> finish());
        binding.darkTheme.setChecked(preferences.dark());
        binding.darkTheme.setOnCheckedChangeListener((view, enabled) -> {
            preferences.setDark(enabled);
            recreate();
        });
        binding.pickPhoto.setOnClickListener(view -> picker.launch(new String[]{"image/*"}));
        binding.clearPhoto.setOnClickListener(view -> {
            Uri previous = preferences.photo();
            preferences.setPhoto(null);
            releasePhoto(previous);
            preferences.showPhoto(binding.photoPreview);
        });
        preferences.showPhoto(binding.photoPreview);
    }

    private void savePhoto(Uri uri) {
        if (uri == null) return;
        try {
            getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            Uri previous = preferences.photo();
            preferences.setPhoto(uri);
            if (!uri.equals(previous)) releasePhoto(previous);
            preferences.showPhoto(binding.photoPreview);
        } catch (SecurityException denied) {
            Toast.makeText(this, "Не вдалося зберегти доступ до зображення.", Toast.LENGTH_LONG).show();
        }
    }

    private void releasePhoto(Uri uri) {
        if (uri == null) return;
        try {
            getContentResolver().releasePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (SecurityException ignored) { }
    }
}
