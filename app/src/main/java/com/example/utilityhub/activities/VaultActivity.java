package com.example.utilityhub.activities;

import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.SharedPreferences;
import android.hardware.biometrics.BiometricManager;
import android.hardware.biometrics.BiometricPrompt;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.PersistableBundle;
import android.os.SystemClock;
import android.text.InputType;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import com.example.utilityhub.ThemedActivity;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import org.json.JSONArray;
import org.json.JSONObject;

public final class VaultActivity extends ThemedActivity {
    private record Entry(String title, String username, String password, String note) {}

    private final ArrayList<Entry> entries = new ArrayList<>();
    private SharedPreferences store;
    private LinearLayout content;
    private AlertDialog openDialog;
    private CancellationSignal biometricSession;
    private boolean unlocked;
    private long retryAt;
    private int retries;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        store = getSharedPreferences("password_vault", MODE_PRIVATE);
        lockedScreen();
    }

    @Override protected void onStop() {
        if (biometricSession != null) biometricSession.cancel();
        biometricSession = null;
        if (openDialog != null) openDialog.dismiss();
        entries.clear();
        unlocked = false;
        lockedScreen();
        super.onStop();
    }

    private LinearLayout column() {
        var layout = new LinearLayout(this);
        int padding = (int) (18 * getResources().getDisplayMetrics().density);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(padding, padding, padding, padding);
        return layout;
    }

    private void screen(String title) {
        content = column();
        var scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.addView(content);
        setContentView(scroll);
        button(content, "Назад", this::finish);
        text(content, title, 25);
    }

    private Button button(LinearLayout parent, String title, Runnable action) {
        var button = new Button(this);
        button.setText(title);
        button.setOnClickListener(view -> action.run());
        parent.addView(button);
        return button;
    }

    private void text(LinearLayout parent, String value, int size) {
        var label = new TextView(this);
        label.setText(value);
        label.setTextSize(size);
        parent.addView(label);
    }

    private EditText field(LinearLayout parent, String title, String value, int type) {
        var input = new EditText(this);
        input.setHint(title);
        input.setInputType(type);
        input.setText(value);
        parent.addView(input);
        return input;
    }

    private void lockedScreen() {
        screen("Паролі");
        String method = store.getString("auth", "");
        if (method.isEmpty()) {
            text(content, "Обери спосіб захисту сховища.", 16);
            button(content, "Налаштувати PIN", () -> pinDialog(true));
            button(content, "Налаштувати біометрію", () -> biometric(true));
        } else if ("pin".equals(method)) button(content, "Розблокувати PIN", () -> pinDialog(false));
        else button(content, "Розблокувати біометрією", () -> biometric(false));
    }

    private void pinDialog(boolean setup) {
        var form = column();
        int pinType = InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD;
        var pin = field(form, "PIN (6–12 цифр)", "", pinType);
        var confirmation = setup ? field(form, "Повтори PIN", "", pinType) : null;
        openDialog = new AlertDialog.Builder(this).setTitle(setup ? "Новий PIN" : "Введи PIN")
            .setView(form).setNegativeButton("Скасувати", null).setPositiveButton("Далі", null).show();
        openDialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            String value = pin.getText().toString();
            if (!value.matches("[0-9]{6,12}")) { pin.setError("Потрібно 6–12 цифр"); return; }
            if (setup && !value.contentEquals(confirmation.getText())) { confirmation.setError("PIN відрізняється"); return; }
            if (SystemClock.elapsedRealtime() < retryAt) { pin.setError("Зачекай перед наступною спробою"); return; }
            char[] characters = value.toCharArray();
            try {
                byte[] salt = setup ? VaultCrypto.salt() : VaultCrypto.decode(store.getString("salt", ""));
                byte[] hash = VaultCrypto.pinHash(characters, salt);
                if (setup) {
                    if (!store.edit().putString("salt", VaultCrypto.encode(salt))
                        .putString("hash", VaultCrypto.encode(hash)).putString("auth", "pin").commit()) {
                        toast("Не вдалося зберегти спосіб захисту.");
                        return;
                    }
                } else if (!MessageDigest.isEqual(hash, VaultCrypto.decode(store.getString("hash", "")))) {
                    retries++;
                    if (retries % 5 == 0) retryAt = SystemClock.elapsedRealtime() + 30_000;
                    pin.setError("Неправильний PIN");
                    return;
                }
                retries = 0;
                openDialog.dismiss();
                unlock();
            } catch (Exception error) {
                toast("Не вдалося перевірити PIN.");
            } finally {
                Arrays.fill(characters, '\0');
            }
        });
    }

    @SuppressWarnings("deprecation")
    private void biometric(boolean setup) {
        var manager = getSystemService(BiometricManager.class);
        if (manager == null || manager.canAuthenticate() != BiometricManager.BIOMETRIC_SUCCESS) {
            toast("Біометрія недоступна або ще не налаштована.");
            return;
        }
        var prompt = new BiometricPrompt.Builder(this).setTitle("Сховище паролів")
            .setNegativeButton("Скасувати", getMainExecutor(), (dialog, button) -> {}).build();
        biometricSession = new CancellationSignal();
        prompt.authenticate(biometricSession, getMainExecutor(), new BiometricPrompt.AuthenticationCallback() {
            @Override public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult result) {
                biometricSession = null;
                if (setup && !store.edit().putString("auth", "biometric").commit()) {
                    toast("Не вдалося зберегти спосіб захисту.");
                    return;
                }
                unlock();
            }
        });
    }

    private void unlock() {
        try {
            String saved = store.getString("encrypted", "");
            var decoded = new JSONArray(saved.isEmpty() ? "[]" : VaultCrypto.decrypt(saved));
            var loaded = new ArrayList<Entry>();
            for (int i = 0; i < decoded.length(); i++) {
                var row = decoded.getJSONObject(i);
                loaded.add(new Entry(row.getString("title"), row.getString("username"),
                                     row.getString("password"), row.getString("note")));
            }
            entries.clear();
            entries.addAll(loaded);
            unlocked = true;
            vaultScreen();
        } catch (Exception error) {
            toast("Не вдалося прочитати сховище. Попередні дані збережені.");
        }
    }

    private void vaultScreen() {
        if (!unlocked) return;
        screen("Сховище паролів");
        button(content, "Додати запис", () -> edit(-1));
        if (entries.isEmpty()) text(content, "Записів ще немає.", 16);
        for (int i = 0; i < entries.size(); i++) {
            int index = i;
            var entry = entries.get(i);
            button(content, entry.title() + " · " + entry.username(), () -> show(index));
        }
    }

    private void show(int index) {
        if (!unlocked) return;
        var entry = entries.get(index);
        var panel = column();
        text(panel, entry.username(), 16);
        if (!entry.note().trim().isEmpty()) text(panel, entry.note(), 16);
        var secret = new TextView(this);
        secret.setTextSize(17);
        secret.setText("••••••••");
        panel.addView(secret);
        button(panel, "Показати або приховати", () -> {
            boolean hidden = "••••••••".contentEquals(secret.getText());
            secret.setText(hidden ? entry.password() : "••••••••");
        });
        button(panel, "Копіювати пароль", () -> copy(entry.password()));
        button(panel, "Редагувати", () -> { openDialog.dismiss(); edit(index); });
        button(panel, "Видалити", () -> {
            openDialog.dismiss();
            openDialog = new AlertDialog.Builder(this).setMessage("Видалити цей запис?")
                .setNegativeButton("Скасувати", null).setPositiveButton("Видалити", (d, w) -> {
                    if (!unlocked) return;
                    var updated = new ArrayList<>(entries);
                    updated.remove(index);
                    save(updated);
                }).show();
        });
        openDialog = new AlertDialog.Builder(this).setTitle(entry.title()).setView(panel)
            .setNegativeButton("Закрити", null).show();
    }

    private void edit(int index) {
        if (!unlocked) return;
        var entry = index < 0 ? new Entry("", "", "", "") : entries.get(index);
        var form = column();
        var title = field(form, "Сервіс", entry.title(), InputType.TYPE_CLASS_TEXT);
        var username = field(form, "Логін", entry.username(), InputType.TYPE_CLASS_TEXT);
        var password = field(form, "Пароль", entry.password(),
                             InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        var note = field(form, "Примітка", entry.note(), InputType.TYPE_CLASS_TEXT);
        var length = field(form, "Довжина генератора (8–32)", "16", InputType.TYPE_CLASS_NUMBER);
        button(form, "Згенерувати пароль", () -> {
            try { password.setText(VaultCrypto.generate(Integer.parseInt(length.getText().toString()))); }
            catch (IllegalArgumentException error) { length.setError("Вкажи число від 8 до 32"); }
        });
        var scroll = new ScrollView(this);
        scroll.addView(form);
        openDialog = new AlertDialog.Builder(this).setTitle(index < 0 ? "Новий запис" : "Редагування")
            .setView(scroll).setNegativeButton("Скасувати", null).setPositiveButton("Зберегти", null).show();
        openDialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            if (!unlocked) return;
            String name = title.getText().toString().trim();
            String secret = password.getText().toString();
            if (name.isEmpty()) { title.setError("Вкажи сервіс"); return; }
            if (secret.isEmpty()) { password.setError("Вкажи пароль"); return; }
            var edited = new Entry(name, username.getText().toString().trim(), secret, note.getText().toString());
            var updated = new ArrayList<>(entries);
            if (index < 0) updated.add(edited);
            else updated.set(index, edited);
            if (save(updated)) openDialog.dismiss();
        });
    }

    private boolean save(ArrayList<Entry> updated) {
        try {
            var encoded = new JSONArray();
            for (var entry : updated) {
                encoded.put(new JSONObject().put("title", entry.title()).put("username", entry.username())
                    .put("password", entry.password()).put("note", entry.note()));
            }
            if (!store.edit().putString("encrypted", VaultCrypto.encrypt(encoded.toString())).commit()) {
                throw new IllegalStateException("Write failed");
            }
            entries.clear();
            entries.addAll(updated);
            vaultScreen();
            return true;
        } catch (Exception error) {
            toast("Не вдалося зберегти зміни.");
            return false;
        }
    }

    private void copy(String value) {
        var clip = ClipData.newPlainText("Пароль", value);
        if (android.os.Build.VERSION.SDK_INT >= 24) {
            var metadata = new PersistableBundle();
            metadata.putBoolean("android.content.extra.IS_SENSITIVE", true);
            clip.getDescription().setExtras(metadata);
        }
        getSystemService(ClipboardManager.class).setPrimaryClip(clip);
        toast("Пароль скопійовано.");
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }
}
