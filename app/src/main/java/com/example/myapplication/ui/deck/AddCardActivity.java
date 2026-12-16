package com.example.myapplication.ui.deck;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import com.example.myapplication.R;
import com.example.myapplication.data.model.Dtos.CardOut;
import com.example.myapplication.ui.common.FieldError;
import com.example.myapplication.ui.common.Speaker;
import com.example.myapplication.ui.common.UiUtils;
import com.google.android.material.textfield.TextInputLayout;

/** Thêm từ hoặc sửa từ, có thẻ xem trước cập nhật khi gõ. */
public class AddCardActivity extends AppCompatActivity {

    private static final String EXTRA_CARD_ID = "card_id";

    /** card = null để thêm mới. */
    public static void open(Context ctx, int deckId, @Nullable CardOut card) {
        Intent i = new Intent(ctx, AddCardActivity.class)
                .putExtra(DeckDetailActivity.EXTRA_DECK_ID, deckId);
        if (card != null) {
            i.putExtra(EXTRA_CARD_ID, card.id)
                    .putExtra("word", card.word)
                    .putExtra("phonetic", card.phonetic)
                    .putExtra("meaning", card.meaning)
                    .putExtra("example", card.example);
        }
        ctx.startActivity(i);
    }

    private AddCardViewModel vm;
    private TextInputLayout tilWord, tilPhonetic, tilMeaning, tilExample;
    private TextView pvWord, pvPhonetic, pvMeaning;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_add_card);
        UiUtils.applyInsets(findViewById(R.id.root), true, true);

        Intent in = getIntent();
        vm = new ViewModelProvider(this).get(AddCardViewModel.class);
        vm.init(in.getIntExtra(DeckDetailActivity.EXTRA_DECK_ID, -1),
                in.hasExtra(EXTRA_CARD_ID) ? in.getIntExtra(EXTRA_CARD_ID, 0) : null);

        tilWord = findViewById(R.id.tilWord);
        tilPhonetic = findViewById(R.id.tilPhonetic);
        Speaker speaker = new Speaker(this, this);
        tilPhonetic.setStartIconContentDescription(R.string.listen);
        tilPhonetic.setStartIconOnClickListener(v -> speaker.speak(val(tilWord)));
        tilMeaning = findViewById(R.id.tilMeaning);
        tilExample = findViewById(R.id.tilExample);
        pvWord = findViewById(R.id.pvWord);
        pvPhonetic = findViewById(R.id.pvPhonetic);
        pvMeaning = findViewById(R.id.pvMeaning);
        View btnSave = findViewById(R.id.btnSave);
        View btnSaveNext = findViewById(R.id.btnSaveNext);

        if (vm.isEdit()) {
            ((TextView) findViewById(R.id.tvScreenTitle)).setText(R.string.edit_card_title);
            btnSaveNext.setVisibility(View.GONE);
            if (savedInstanceState == null) { // xoay màn hình thì giữ nội dung đang sửa
                tilWord.getEditText().setText(in.getStringExtra("word"));
                tilPhonetic.getEditText().setText(in.getStringExtra("phonetic"));
                tilMeaning.getEditText().setText(in.getStringExtra("meaning"));
                tilExample.getEditText().setText(in.getStringExtra("example"));
            }
        }

        TextWatcher preview = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) { updatePreview(); }
        };
        tilWord.getEditText().addTextChangedListener(preview);
        tilPhonetic.getEditText().addTextChangedListener(preview);
        tilMeaning.getEditText().addTextChangedListener(preview);
        updatePreview();

        findViewById(R.id.btnClose).setOnClickListener(v -> finish());
        btnSave.setOnClickListener(v -> submit(true));
        btnSaveNext.setOnClickListener(v -> submit(false));

        vm.getDeckTitle().observe(this, t -> ((TextView) findViewById(R.id.tvDeckName)).setText(t));
        vm.getBusy().observe(this, busy -> {
            btnSave.setEnabled(!busy);
            btnSaveNext.setEnabled(!busy);
        });
        vm.getFieldError().observe(this, e -> {
            FieldError<AddCardViewModel.Field> err = e.consume();
            if (err != null) (err.field == AddCardViewModel.Field.WORD ? tilWord : tilMeaning).setError(err.message);
        });
        vm.getMessage().observe(this, e -> {
            String m = e.consume();
            if (m != null) Toast.makeText(this, m, Toast.LENGTH_LONG).show();
        });
        vm.getSaved().observe(this, e -> {
            AddCardViewModel.Saved s = e.consume();
            if (s == null) return;
            Toast.makeText(this, getString(R.string.saved_card, s.word), Toast.LENGTH_SHORT).show();
            if (s.close) {
                finish();
            } else {
                for (TextInputLayout t : new TextInputLayout[]{tilWord, tilPhonetic, tilMeaning, tilExample}) {
                    t.getEditText().setText("");
                }
                tilWord.requestFocus();
            }
        });
    }

    private void submit(boolean closeAfter) {
        tilWord.setError(null);
        tilMeaning.setError(null);
        vm.save(val(tilWord), val(tilPhonetic), val(tilMeaning), val(tilExample), closeAfter);
    }

    private void updatePreview() {
        String w = val(tilWord), p = val(tilPhonetic), m = val(tilMeaning);
        pvWord.setText(w.isEmpty() ? "word" : w);
        pvWord.setAlpha(w.isEmpty() ? 0.5f : 1f);
        pvPhonetic.setText(p.isEmpty() ? "/fəˈnetɪk/" : p);
        pvPhonetic.setAlpha(p.isEmpty() ? 0.5f : 1f);
        pvMeaning.setText(m.isEmpty() ? "nghĩa của từ" : m);
        pvMeaning.setAlpha(m.isEmpty() ? 0.5f : 1f);
    }

    private static String val(TextInputLayout t) {
        return t.getEditText().getText().toString().trim();
    }
}
