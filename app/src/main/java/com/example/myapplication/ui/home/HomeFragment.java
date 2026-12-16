package com.example.myapplication.ui.home;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.myapplication.MainActivity;
import com.example.myapplication.R;
import com.example.myapplication.data.model.Dtos.CardOut;
import com.example.myapplication.ui.common.UiUtils;
import com.example.myapplication.ui.deck.DeckAdapter;
import com.example.myapplication.ui.deck.DeckDetailActivity;
import com.example.myapplication.ui.study.StudyActivity;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.progressindicator.LinearProgressIndicator;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class HomeFragment extends Fragment {

    private HomeViewModel vm;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_home, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View v, @Nullable Bundle savedInstanceState) {
        vm = new ViewModelProvider(this).get(HomeViewModel.class);
        UiUtils.applyInsets(v.findViewById(R.id.header), true, false);
        v.findViewById(R.id.tvSeeAll).setOnClickListener(x ->
                ((MainActivity) requireActivity()).selectTab(R.id.nav_library));

        String name = vm.userName();
        ((TextView) v.findViewById(R.id.tvHello)).setText(getString(R.string.hello_user, name));
        ((TextView) v.findViewById(R.id.tvAvatar)).setText(name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase());
        String today = new SimpleDateFormat("EEEE, dd/MM", Locale.forLanguageTag("vi")).format(new Date());
        ((TextView) v.findViewById(R.id.tvDate)).setText(today.substring(0, 1).toUpperCase() + today.substring(1));

        RecyclerView rv = v.findViewById(R.id.rvRecent);
        rv.setLayoutManager(new LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false));
        DeckAdapter adapter = new DeckAdapter(R.layout.item_deck_carousel,
                deck -> DeckDetailActivity.open(requireContext(), deck.id));
        rv.setAdapter(adapter);

        vm.getDecks().observe(getViewLifecycleOwner(), decks -> {
            adapter.submit(decks);
            v.findViewById(R.id.tvNoDecks).setVisibility(decks.isEmpty() ? View.VISIBLE : View.GONE);
        });
        vm.getState().observe(getViewLifecycleOwner(), s -> render(v, s));
        vm.getWordOfDay().observe(getViewLifecycleOwner(), w -> renderWord(v, w));
        vm.getMessage().observe(getViewLifecycleOwner(), e -> {
            String m = e.consume();
            if (m != null) Toast.makeText(requireContext(), m, Toast.LENGTH_LONG).show();
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        vm.load();
    }

    private void render(View v, HomeViewModel.HomeState s) {
        ((TextView) v.findViewById(R.id.tvStreak)).setText(getString(R.string.streak_days, s.streak));
        ((TextView) v.findViewById(R.id.tvDueCount)).setText(String.valueOf(s.due));
        ((TextView) v.findViewById(R.id.tvTodayProgress)).setText(
                getString(R.string.today_progress, s.reviewedToday, s.goal()));
        LinearProgressIndicator pb = v.findViewById(R.id.pbToday);
        pb.setMax(Math.max(s.goal(), 1));
        pb.setProgress(s.reviewedToday);

        bindTile(v.findViewById(R.id.statNew), s.newCards, R.string.state_new, R.color.sun);
        bindTile(v.findViewById(R.id.statLearning), s.due, R.string.state_due, R.color.coral);
        bindTile(v.findViewById(R.id.statMastered), s.learned, R.string.state_learned, R.color.teal);

        MaterialButton btn = v.findViewById(R.id.btnStartReview);
        switch (s.action) {
            case REVIEW_ALL:
                btn.setEnabled(true);
                btn.setText(R.string.start_review);
                btn.setOnClickListener(x -> StudyActivity.openAllDue(requireContext()));
                break;
            case LEARN_NEW:
                btn.setEnabled(true);
                btn.setText(getString(R.string.learn_new_in, s.actionDeckTitle));
                btn.setOnClickListener(x -> StudyActivity.open(requireContext(), s.actionDeckId));
                break;
            default:
                btn.setEnabled(false);
                btn.setText(R.string.nothing_due);
        }
    }

    private void renderWord(View v, @Nullable CardOut w) {
        View card = v.findViewById(R.id.cardWod);
        if (w == null) { card.setVisibility(View.GONE); return; }
        ((TextView) v.findViewById(R.id.tvWodWord)).setText(w.word);
        ((TextView) v.findViewById(R.id.tvWodPhonetic)).setText(w.phonetic == null ? "" : w.phonetic);
        ((TextView) v.findViewById(R.id.tvWodMeaning)).setText(w.meaning);
        TextView ex = v.findViewById(R.id.tvWodExample);
        ex.setVisibility(w.example == null ? View.GONE : View.VISIBLE);
        ex.setText("“" + w.example + "”");
        card.setVisibility(View.VISIBLE);
    }

    /** Ô thống kê nhỏ dùng chung (layout view_stat_tile / view_legend_row). */
    public static void bindTile(View tile, int value, int labelRes, int colorRes) {
        ((TextView) tile.findViewById(R.id.tvValue)).setText(String.valueOf(value));
        ((TextView) tile.findViewById(R.id.tvLabel)).setText(labelRes);
        tile.findViewById(R.id.dot).setBackgroundTintList(
                ContextCompat.getColorStateList(tile.getContext(), colorRes));
    }
}
