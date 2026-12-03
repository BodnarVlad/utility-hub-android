package com.example.utilityhub.activities;

import android.os.Bundle;
import android.widget.ArrayAdapter;
import com.example.utilityhub.ThemedActivity;
import com.example.utilityhub.databinding.ActivityCurrencyBinding;

public final class CurrencyActivity extends ThemedActivity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        var binding = ActivityCurrencyBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        var adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, CurrencyRates.values());
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        binding.pair.setAdapter(adapter);
        binding.back.setOnClickListener(view -> finish());
        binding.convert.setOnClickListener(view -> {
            String input = String.valueOf(binding.amount.getText());
            try {
                var currency = (CurrencyRates) binding.pair.getSelectedItem();
                binding.result.setText(currency.convert(input));
                binding.amountBox.setError(null);
            } catch (IllegalArgumentException error) {
                binding.amountBox.setError(error.getMessage());
                binding.result.setText("");
            }
        });
    }
}
