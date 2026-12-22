package com.ahmed.expensetracker.data

import java.time.LocalDate
import java.time.YearMonth

/**
 * دورة كشف حساب الكريديت (v2.7.0).
 *
 * الكشف بيصدر يوم [statementDay] من كل شهر وبيغطي من اليوم اللي بعد
 * إصدار الشهر اللي قبله لحد يوم الإصدار نفسه شاملًا — يعني كشف ديسمبر
 * (إصدار يوم 20) بيغطي 21 نوفمبر – 20 ديسمبر، ومصاريف 21 ديسمبر
 * بتبدأ عدّاد كشف يناير على طول من غير ما تستنى سداد كشف ديسمبر.
 * آخر ميعاد للدفع يوم [dueDay] من الشهر اللي بعد الإصدار، وتنبيه
 * التأكيد "دفعت الكشف؟" يوم [confirmDay] (يوم المرتب عند أحمد: 28)،
 * ولو لسه ما اتدفعش بيتكرر التنبيه يوم 10 ويوم 14 من شهر الاستحقاق.
 *
 * كل الأيام بتتظبط على آخر يوم في الشهر القصير (فبراير): يوم 28/29/30/31
 * في فبراير = 28 (أو 29 في السنة الكبيسة).
 */
data class StatementCycleConfig(
    val statementDay: Int = 20,
    val dueDay: Int = 15,
    val confirmDay: Int = 28
) {
    fun sanitized(): StatementCycleConfig = StatementCycleConfig(
        statementDay = statementDay.coerceIn(1, 31),
        dueDay = dueDay.coerceIn(1, 31),
        confirmDay = confirmDay.coerceIn(1, 31)
    )
}

/** فترة كشف واحد: شهر الإصدار وحدود الفترة ومواعيد الدفع والتنبيه. */
data class StatementPeriod(
    val statementMonth: YearMonth,
    val start: LocalDate,
    val end: LocalDate,          // = يوم الإصدار
    val dueDate: LocalDate,
    val confirmDate: LocalDate,
    val repeatDates: List<LocalDate>
) {
    /** مفتاح ثابت للكشف في قاعدة البيانات: yyyy-MM لشهر الإصدار. */
    val key: String get() = statementMonth.toString()
}

object StatementCycle {

    /** يوم [day] في شهر [ym] مع التظبيط على آخر يوم لو الشهر أقصر. */
    fun clampedDate(ym: YearMonth, day: Int): LocalDate =
        ym.atDay(day.coerceIn(1, ym.lengthOfMonth()))

    /** يوم إصدار كشف شهر [ym]. */
    fun issueDate(ym: YearMonth, config: StatementCycleConfig): LocalDate =
        clampedDate(ym, config.sanitized().statementDay)

    /** فترة كشف شهر الإصدار [ym] كاملة بمواعيدها. */
    fun periodFor(ym: YearMonth, config: StatementCycleConfig): StatementPeriod {
        val cfg = config.sanitized()
        val end = issueDate(ym, cfg)
        val start = issueDate(ym.minusMonths(1), cfg).plusDays(1)
        val dueMonth = ym.plusMonths(1)
        val due = clampedDate(dueMonth, cfg.dueDay)
        // تنبيه التأكيد: أول يوم confirmDay ييجي في/بعد يوم الإصدار
        // (كشف ديسمبر: 28 ديسمبر؛ ولو يوم التأكيد قبل يوم الإصدار بيبقى الشهر اللي بعده).
        var confirm = clampedDate(ym, cfg.confirmDay)
        if (confirm.isBefore(end)) confirm = clampedDate(dueMonth, cfg.confirmDay)
        // تكرارات قبل آخر ميعاد: يوم 10 و14 من شهر الاستحقاق،
        // بس اللي بعد تنبيه التأكيد وقبل ميعاد الاستحقاق نفسه.
        val repeats = listOf(10, 14)
            .map { clampedDate(dueMonth, it) }
            .filter { it.isAfter(confirm) && it.isBefore(due) }
            .distinct()
        return StatementPeriod(ym, start, end, due, confirm, repeats)
    }

    /**
     * شهر الكشف اللي عملية بتاريخ [date] بتتحسب فيه:
     * يوم الإصدار نفسه داخل كشف الشهر ده، واليوم اللي بعده بيبدأ كشف الشهر الجاي.
     */
    fun statementMonthForDate(date: LocalDate, config: StatementCycleConfig): YearMonth {
        val ym = YearMonth.from(date)
        return if (date.isAfter(issueDate(ym, config))) ym.plusMonths(1) else ym
    }

    /**
     * شهر الكشف اللي بيتراكم دلوقتي (لسه ما صدرش أو بيبدأ بعد إصدار النهاردة).
     * يوم الإصدار نفسه: الكشف صدر خلاص، فالعدّاد الجديد هو كشف الشهر الجاي.
     */
    fun accumulatingMonth(today: LocalDate, config: StatementCycleConfig): YearMonth {
        val ym = YearMonth.from(today)
        return if (today.isBefore(issueDate(ym, config))) ym else ym.plusMonths(1)
    }

    /** آخر كشف صدر ومستني الدفع (اللي قبل العدّاد المتراكم على طول). */
    fun issuedMonth(today: LocalDate, config: StatementCycleConfig): YearMonth =
        accumulatingMonth(today, config).minusMonths(1)

    /** كل مواعيد تنبيه كشف واحد مرتبة: التأكيد ثم التكرارات. */
    fun reminderDates(period: StatementPeriod): List<LocalDate> =
        (listOf(period.confirmDate) + period.repeatDates).sorted()

    /**
     * أقرب تنبيه جاي (تاريخه + شهر الكشف) لكشوفات مش مدفوعة،
     * من الكشف الصادر الحالي واللي قبله (لو متأخر) واللي جاي.
     * بيرجع null لو مفيش حاجة جاية في النافذة دي.
     */
    fun nextReminder(
        today: LocalDate,
        config: StatementCycleConfig,
        paidKeys: Set<String>
    ): Pair<LocalDate, StatementPeriod>? {
        val issued = issuedMonth(today, config)
        return (-1L..1L)
            .map { periodFor(issued.plusMonths(it), config) }
            .filter { it.key !in paidKeys }
            .flatMap { period -> reminderDates(period).map { it to period } }
            .filter { !it.first.isBefore(today) }
            .minByOrNull { it.first }
    }
}
