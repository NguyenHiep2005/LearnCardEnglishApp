package com.example.myapplication.ui.deck;

import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.myapplication.R;
import com.example.myapplication.data.model.Dtos.CardOut;
import com.example.myapplication.data.model.Dtos.DeckOut;
import com.example.myapplication.ui.common.DeckColors;
import com.example.myapplication.ui.common.UiUtils;
import com.example.myapplication.ui.quiz.QuizActivity;
import com.example.myapplication.ui.quiz.QuizGenerator;
import com.example.myapplication.ui.study.StudyActivity;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.CircularProgressIndicator;

public class DeckDetailActivity extends AppCompatActivity implements CardAdapter.Listener {

    public static final String EXTRA_DECK_ID = "deck_id";

    public static void open(Context ctx, int deckId) {
        ctx.startActivity(new Intent(ctx, DeckDetailActivity.class).putExtra(EXTRA_DECK_ID, deckId));
    }

    private DeckDetailViewModel vm;
    private CardAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_deck_detail);
        UiUtils.lightStatusBar(this, false);
        vm = new ViewModelProvider(this).get(DeckDetailViewModel.class);
        vm.init(getIntent().getIntExtra(EXTRA_DECK_ID, -1));
        int deckId = vm.deckId();

        View header = findViewById(R.id.header);
        UiUtils.applyInsets(header, true, false);
        // Nền màu của header chạy sát mép màn hình; chỉ nội dung mới tránh phần khuyết camera
        UiUtils.applyInsets(findViewById(R.id.body), false, false);
        UiUtils.applyInsets(findViewById(R.id.root), false, true, false);
        header.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(this, DeckColors.color(deckId))));

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnStudy).setOnClickListener(v -> StudyActivity.open(this, deckId));
        findViewById(R.id.btnDelete).setOnClickListener(v -> confirmDeleteDeck());
        findViewById(R.id.btnQuiz).setOnClickListener(v -> openQuiz());
        findViewById(R.id.btnCopy).setOnClickListener(v -> vm.copyDeck());
        findViewById(R.id.btnEdit).setOnClickListener(v -> {
            DeckOut deck = vm.getDeck().getValue();
            if (deck != null) DeckDialogs.showDeckForm(this, deck, vm::updateDeck);
        });
        findViewById(R.id.fabAdd).setOnClickListener(v -> AddCardActivity.open(this, deckId, null));

        RecyclerView rv = findViewById(R.id.rvCards);
        rv.setLayoutManager(new GridLayoutManager(this,
                getResources().getInteger(R.integer.card_list_columns)));
        adapter = new CardAdapter(this);
        rv.setAdapter(adapter);

        vm.getDeck().observe(this, this::renderDeck);
        vm.getCards().observe(this, s -> {
            adapter.submit(s.cards, s.status);
            ((TextView) findViewById(R.id.tvListTitle)).setText(getString(R.string.word_list) + " · " + s.cards.size());
            TextView empty = findViewById(R.id.tvEmpty);
            empty.setText(R.string.empty_deck);
            empty.setOnClickListener(null);
            empty.setClickable(false);
            empty.setVisibility(s.cards.isEmpty() ? View.VISIBLE : View.GONE);
        });
        vm.getCardsError().observe(this, err -> {
            if (err == null) return;
            // Chưa tải được danh sách từ (mất mạng): báo ngay tại chỗ, chạm để thử lại
            TextView empty = findViewById(R.id.tvEmpty);
            empty.setText(err + "\n" + getString(R.string.tap_to_retry));
            empty.setOnClickListener(x -> vm.load());
            empty.setVisibility(View.VISIBLE);
        });
        vm.getClose().observe(this, e -> { if (e.consume() != null) finish(); });
        vm.getOpenDeck().observe(this, e -> {
            Integer id = e.consume();
            if (id == null) return;
            open(this, id);
            finish();
        });
        vm.getMessage().observe(this, e -> {
            String m = e.consume();
            if (m != null) Toast.makeText(this, m, Toast.LENGTH_LONG).show();
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        vm.load();
    }

    private void renderDeck(DeckOut deck) {
        ((TextView) findViewById(R.id.tvTitle)).setText(deck.title);
        TextView desc = findViewById(R.id.tvDesc);
        String d = deck.description == null ? "" : deck.description;
        if (!deck.isOwner) d = getString(R.string.deck_by, deck.ownerName) + (d.isEmpty() ? "" : " · " + d);
        desc.setText(d);
        desc.setVisibility(d.isEmpty() ? View.GONE : View.VISIBLE);

        CircularProgressIndicator ring = findViewById(R.id.ring);
        ring.setProgress(deck.progress());
        ((TextView) findViewById(R.id.tvPercent)).setText(deck.progress() + "%");
        ((TextView) findViewById(R.id.tvNew)).setText(String.valueOf(deck.newCount));
        ((TextView) findViewById(R.id.tvLearning)).setText(String.valueOf(deck.dueCount));
        ((TextView) findViewById(R.id.tvMastered)).setText(String.valueOf(deck.learned()));

        findViewById(R.id.btnStudy).setEnabled(deck.cardCount > 0);
        findViewById(R.id.btnQuiz).setEnabled(deck.cardCount > 0);
        // Chủ bộ: sửa / xóa; người khác: sao chép về bộ của mình
        findViewById(R.id.btnEdit).setVisibility(deck.isOwner ? View.VISIBLE : View.GONE);
        findViewById(R.id.btnDelete).setVisibility(deck.isOwner ? View.VISIBLE : View.GONE);
        findViewById(R.id.btnCopy).setVisibility(deck.isOwner ? View.GONE : View.VISIBLE);
        findViewById(R.id.fabAdd).setVisibility(deck.isOwner ? View.VISIBLE : View.GONE);
    }

    /** Trắc nghiệm cần đủ từ khác nghĩa nhau để có 4 lựa chọn; thiếu thì báo luôn. */
    private void openQuiz() {
        DeckDetailViewModel.CardsState s = vm.getCards().getValue();
        if (s != null && !QuizGenerator.canQuiz(s.cards)) {
            Toast.makeText(this, getString(R.string.quiz_need_cards, QuizGenerator.MIN_CARDS),
                    Toast.LENGTH_LONG).show();
            return;
        }
        QuizActivity.open(this, vm.deckId());
    }

    @Override
    public void onClick(CardOut card) {
        if (vm.isOwner()) AddCardActivity.open(this, vm.deckId(), card);
    }

    @Override
    public void onLongClick(CardOut card) {
        if (!vm.isOwner()) return;
        new MaterialAlertDialogBuilder(this)
                .setTitle(getString(R.string.delete_card_q, card.word))
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.delete, (d, w) -> vm.deleteCard(card))
                .show();
    }

    private void confirmDeleteDeck() {
        DeckOut deck = vm.getDeck().getValue();
        if (deck == null) return;
        new MaterialAlertDialogBuilder(this)
                .setTitle(getString(R.string.delete_deck_q, deck.title))
                .setMessage(getString(R.string.delete_deck_msg, deck.cardCount))
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.delete, (d, w) -> vm.deleteDeck())
                .show();
    }
}
