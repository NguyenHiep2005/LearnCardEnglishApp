package com.example.myapplication.ui.deck;

import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.example.myapplication.R;
import com.example.myapplication.data.model.CardStatus;
import com.example.myapplication.data.model.Dtos.CardOut;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Danh sách từ trong một bộ thẻ. Chủ bộ thẻ: chạm để sửa, nhấn giữ để xóa. */
public class CardAdapter extends RecyclerView.Adapter<CardAdapter.VH> {

    public interface Listener {
        void onClick(CardOut card);
        void onLongClick(CardOut card);
    }

    private List<CardOut> items = new ArrayList<>();
    private Map<Integer, CardStatus> status = new HashMap<>();
    private final Listener listener;

    public CardAdapter(Listener listener) { this.listener = listener; }

    public void submit(List<CardOut> cards, Map<Integer, CardStatus> status) {
        this.items = cards;
        this.status = status;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new VH(LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_card_row, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        CardOut c = items.get(position);
        var ctx = h.itemView.getContext();
        h.word.setText(c.word);
        h.phonetic.setText(c.phonetic == null ? "" : c.phonetic);
        h.meaning.setText(c.meaning);

        CardStatus s = status.get(c.id);
        if (s == null) {
            h.level.setVisibility(View.INVISIBLE);
            h.bar.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.line)));
        } else {
            int label, color, soft;
            switch (s) {
                case LEARNED:
                    label = R.string.state_learned; color = R.color.teal; soft = R.color.teal_soft; break;
                case DUE:
                    label = R.string.state_due; color = R.color.coral_dark; soft = R.color.coral_soft; break;
                default:
                    label = R.string.state_new; color = R.color.violet; soft = R.color.violet_soft;
            }
            h.level.setVisibility(View.VISIBLE);
            h.level.setText(label);
            h.level.setTextColor(ContextCompat.getColor(ctx, color));
            h.level.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(ctx, soft)));
            h.bar.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(ctx, color)));
        }
        h.itemView.setOnClickListener(v -> listener.onClick(c));
        h.itemView.setOnLongClickListener(v -> {
            listener.onLongClick(c);
            return true;
        });
    }

    @Override
    public int getItemCount() { return items.size(); }

    static class VH extends RecyclerView.ViewHolder {
        final TextView word, phonetic, meaning, level;
        final View bar;

        VH(View v) {
            super(v);
            word = v.findViewById(R.id.tvWord);
            phonetic = v.findViewById(R.id.tvPhonetic);
            meaning = v.findViewById(R.id.tvMeaning);
            level = v.findViewById(R.id.tvLevel);
            bar = v.findViewById(R.id.bar);
        }
    }
}
