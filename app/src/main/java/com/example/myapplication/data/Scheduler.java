package com.example.myapplication.data;

// viết lại hàm schedule() bên backend bằng java
// dùng Math.rint để làm tròn cho giống python
// chỉ dùng để hiện số ngày lên nút, còn tính thật là ở backend
public final class Scheduler {
    private Scheduler() {}

    public static int nextInterval(int repetitions, int intervalDays, double ease, String rating) {
        double delta;
        switch (rating) {
            case "again": return 0;
            case "hard": delta = -0.15; break;
            case "easy": delta = 0.15; break;
            default: delta = 0.0;
        }
        ease = Math.max(1.3, ease + delta);
        if (rating.equals("hard")) return Math.max(1, (int) Math.rint(intervalDays * 1.2));
        if (rating.equals("good")) {
            if (repetitions == 0) return 1;
            if (repetitions == 1) return 3;
            return Math.max(1, (int) Math.rint(intervalDays * ease));
        }
        if (repetitions == 0) return 4;
        if (repetitions == 1) return 7;
        return Math.max(1, (int) Math.rint(intervalDays * ease * 1.3));
    }
}
