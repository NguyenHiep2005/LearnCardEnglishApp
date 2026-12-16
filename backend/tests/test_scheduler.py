from datetime import date, timedelta

import pytest

from app.scheduler import displayed_streak, schedule, updated_streak

D = date(2026, 12, 16)


def test_new_card_good_then_good_then_again():
    reps, interval, ease = schedule(0, 0, 2.5, "good")
    assert (reps, interval) == (1, 1)
    reps, interval, ease = schedule(reps, interval, ease, "good")
    assert (reps, interval) == (2, 3)
    reps, interval, ease = schedule(reps, interval, ease, "again")
    assert (reps, interval) == (0, 0)
    assert ease == pytest.approx(2.3)


def test_good_after_two_reps_uses_ease():
    assert schedule(2, 3, 2.5, "good") == (3, 8, 2.5)  # round(3 * 2.5) = 8


def test_easy_intervals():
    assert schedule(0, 0, 2.5, "easy")[:2] == (1, 4)
    assert schedule(1, 4, 2.5, "easy")[:2] == (2, 7)
    reps, interval, ease = schedule(2, 7, 2.5, "easy")
    assert ease == pytest.approx(2.65)
    assert interval == round(7 * 2.65 * 1.3)


def test_hard_interval_at_least_one_day():
    assert schedule(0, 0, 2.5, "hard")[:2] == (1, 1)
    assert schedule(3, 10, 2.5, "hard")[:2] == (4, 12)


def test_ease_never_below_minimum():
    ease = 1.35
    for _ in range(5):
        _, _, ease = schedule(0, 0, ease, "again")
    assert ease == pytest.approx(1.3)


def test_streak_same_day_unchanged():
    assert updated_streak(3, 5, D, D) == (3, 5, D)


def test_streak_next_day_increments_and_updates_longest():
    assert updated_streak(5, 5, D - timedelta(days=1), D) == (6, 6, D)


def test_streak_missed_day_resets():
    assert updated_streak(5, 7, D - timedelta(days=2), D) == (1, 7, D)
    assert updated_streak(0, 0, None, D) == (1, 1, D)


def test_displayed_streak():
    assert displayed_streak(4, D, D) == 4
    assert displayed_streak(4, D - timedelta(days=1), D) == 4  # hôm nay chưa học nhưng chưa mất chuỗi
    assert displayed_streak(4, D - timedelta(days=2), D) == 0
    assert displayed_streak(0, None, D) == 0
