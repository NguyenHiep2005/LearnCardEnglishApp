package com.example.myapplication.ui.common;

import com.example.myapplication.R;

// backend không lưu màu nên lấy màu theo id của bộ thẻ
public final class DeckColors {
    private DeckColors() {}

    private static final int[][] PALETTE = {
            {R.color.violet, R.color.violet_soft},
            {R.color.coral, R.color.coral_soft},
            {R.color.teal, R.color.teal_soft},
            {R.color.sun, R.color.sun_soft},
            {R.color.rose, R.color.rose_soft},
    };

    public static int color(int deckId) { return PALETTE[Math.floorMod(deckId, PALETTE.length)][0]; }
    public static int soft(int deckId) { return PALETTE[Math.floorMod(deckId, PALETTE.length)][1]; }
}
