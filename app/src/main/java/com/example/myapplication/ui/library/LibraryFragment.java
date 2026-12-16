package com.example.myapplication.ui.library;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.myapplication.R;
import com.example.myapplication.data.Result;
import com.example.myapplication.data.model.Dtos.DeckOut;
import com.example.myapplication.ui.common.UiUtils;
import com.example.myapplication.ui.deck.DeckAdapter;
import com.example.myapplication.ui.deck.DeckDetailActivity;
import com.example.myapplication.ui.deck.DeckDialogs;
import com.google.android.material.chip.ChipGroup;

import java.util.List;

public class LibraryFragment extends Fragment {

    private LibraryViewModel vm;
    private DeckAdapter adapter;
    private TextView tvEmpty, tvSubtitle;
    private View progress;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_library, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View v, @Nullable Bundle savedInstanceState) {
        vm = new ViewModelProvider(this).get(LibraryViewModel.class);
        UiUtils.applyInsets(v.findViewById(R.id.top), true, false);
        EditText etSearch = v.findViewById(R.id.etSearch);
        ChipGroup chips = v.findViewById(R.id.chips);
        tvEmpty = v.findViewById(R.id.tvEmpty);
        tvSubtitle = v.findViewById(R.id.tvSubtitle);
        progress = v.findViewById(R.id.progress);

        RecyclerView rv = v.findViewById(R.id.rvDecks);
        rv.setLayoutManager(new GridLayoutManager(requireContext(),
                getResources().getInteger(R.integer.deck_grid_columns)));
        adapter = new DeckAdapter(R.layout.item_deck_grid,
                deck -> DeckDetailActivity.open(requireContext(), deck.id));
        rv.setAdapter(adapter);

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) { vm.setQuery(s.toString().trim()); }
        });
        chips.setOnCheckedStateChangeListener((g, ids) -> {
            int checked = g.getCheckedChipId();
            vm.setScope(checked == R.id.chipMine ? "mine" : checked == R.id.chipPublic ? "public" : "all");
        });
        v.findViewById(R.id.fabNewDeck).setOnClickListener(x ->
                DeckDialogs.showDeckForm(requireContext(), null, vm::createDeck));

        vm.getDecks().observe(getViewLifecycleOwner(), this::render);
        vm.getOpenDeck().observe(getViewLifecycleOwner(), e -> {
            Integer id = e.consume();
            if (id != null) DeckDetailActivity.open(requireContext(), id);
        });
        vm.getMessage().observe(getViewLifecycleOwner(), e -> {
            String m = e.consume();
            if (m != null) Toast.makeText(requireContext(), m, Toast.LENGTH_LONG).show();
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        vm.refresh();
    }

    private void render(Result<List<DeckOut>> r) {
        progress.setVisibility(r.isLoading() ? View.VISIBLE : View.GONE);
        if (r.isLoading()) return;
        if (r.isError()) {
            // Mất mạng / lỗi server: báo lỗi và cho chạm để tải lại
            adapter.submit(null);
            tvEmpty.setText(r.error + "\n" + getString(R.string.tap_to_retry));
            tvEmpty.setOnClickListener(x -> vm.refresh());
            tvEmpty.setVisibility(View.VISIBLE);
            return;
        }
        tvEmpty.setOnClickListener(null);
        tvEmpty.setClickable(false);
        adapter.submit(r.data);
        int words = 0;
        for (DeckOut d : r.data) words += d.cardCount;
        tvSubtitle.setText(getString(R.string.library_subtitle, r.data.size(), words));
        tvEmpty.setText(vm.hasQuery() ? R.string.empty_search
                : "public".equals(vm.scope()) ? R.string.empty_public : R.string.empty_library);
        tvEmpty.setVisibility(r.data.isEmpty() ? View.VISIBLE : View.GONE);
    }
}
