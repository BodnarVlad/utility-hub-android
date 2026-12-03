package com.example.utilityhub;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewpager2.widget.ViewPager2;
import com.example.utilityhub.activities.CurrencyActivity;
import com.example.utilityhub.activities.SettingsActivity;
import com.example.utilityhub.activities.ShakeActivity;
import com.example.utilityhub.activities.VaultActivity;
import com.example.utilityhub.databinding.ActivityMainBinding;
import com.example.utilityhub.databinding.ItemTileBinding;
import com.example.utilityhub.databinding.PageTilesBinding;
import java.util.List;
import java.util.Arrays;

public final class MainActivity extends ThemedActivity {
    private static final int PAGE_SIZE = 9;
    private ActivityMainBinding binding;

    private record Tile(String title, int icon, Class<?> screen) {}

    private final List<Tile> tools = Arrays.asList(
        new Tile("Конвертер валют", android.R.drawable.ic_menu_rotate, CurrencyActivity.class),
        new Tile("Паролі", android.R.drawable.ic_secure, VaultActivity.class),
        new Tile("Shake Reminder", android.R.drawable.ic_lock_idle_alarm, ShakeActivity.class),
        new Tile("Нотатки", android.R.drawable.ic_menu_edit, null),
        new Tile("Калькулятор", android.R.drawable.ic_menu_sort_by_size, null),
        new Tile("Календар", android.R.drawable.ic_menu_my_calendar, null),
        new Tile("Пошук", android.R.drawable.ic_menu_search, null),
        new Tile("Зображення", android.R.drawable.ic_menu_gallery, null),
        new Tile("Налаштування", android.R.drawable.ic_menu_manage, SettingsActivity.class),
        new Tile("Завантаження", android.R.drawable.stat_sys_download_done, null),
        new Tile("Годинник", android.R.drawable.ic_lock_idle_alarm, null),
        new Tile("Інформація", android.R.drawable.ic_menu_info_details, null));

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        binding.settings.setOnClickListener(view -> startActivity(new Intent(this, SettingsActivity.class)));
        var pages = new Pages();
        binding.pager.setAdapter(pages);
        binding.pager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override public void onPageSelected(int position) {
                binding.pageLabel.setText(getString(R.string.page_count, position + 1, pages.getItemCount()));
            }
        });
        binding.pageLabel.setText(getString(R.string.page_count, 1, pages.getItemCount()));
    }

    @Override
    protected void onResume() {
        super.onResume();
        preferences.showPhoto(binding.backgroundPhoto);
    }

    private static final class PageHolder extends RecyclerView.ViewHolder {
        final PageTilesBinding binding;
        PageHolder(PageTilesBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }

    private final class Pages extends RecyclerView.Adapter<PageHolder> {
        @NonNull @Override public PageHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            var layout = PageTilesBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false);
            layout.getRoot().setLayoutManager(new GridLayoutManager(parent.getContext(), 3));
            return new PageHolder(layout);
        }

        @Override public void onBindViewHolder(@NonNull PageHolder holder, int position) {
            int from = position * PAGE_SIZE;
            holder.binding.getRoot().setAdapter(new Tiles(tools.subList(from, Math.min(from + PAGE_SIZE, tools.size()))));
        }

        @Override public int getItemCount() {
            return (tools.size() + PAGE_SIZE - 1) / PAGE_SIZE;
        }
    }

    private static final class TileHolder extends RecyclerView.ViewHolder {
        final ItemTileBinding binding;
        TileHolder(ItemTileBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }

    private final class Tiles extends RecyclerView.Adapter<TileHolder> {
        private final List<Tile> tiles;
        Tiles(List<Tile> tiles) { this.tiles = tiles; }

        @NonNull @Override public TileHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new TileHolder(ItemTileBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override public void onBindViewHolder(@NonNull TileHolder holder, int index) {
            Tile tile = tiles.get(index);
            holder.binding.tileTitle.setText(tile.title());
            holder.binding.tileIcon.setImageResource(tile.icon());
            holder.itemView.setAlpha(tile.screen() == null ? 0.6f : 1f);
            holder.itemView.setOnClickListener(tile.screen() == null ? null : view -> {
                var intent = new Intent(MainActivity.this, tile.screen());
                intent.putExtra("tile_title", tile.title());
                startActivity(intent);
            });
            holder.itemView.setClickable(tile.screen() != null);
            holder.itemView.setFocusable(tile.screen() != null);
        }

        @Override public int getItemCount() { return tiles.size(); }
    }
}
