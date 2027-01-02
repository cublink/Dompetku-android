package com.cublink.dompetku.util

import java.util.Calendar

/** Rencana bulanan buatan pengguna. [fixedIncome] 0 berarti belum ada rencana. */
data class BudgetPlan(
    val fixedIncome: Long = 0L,
    val savingsPercent: Int = 20,
    /** 0 = dihitung otomatis dari pembayaran hutang yang tercatat. */
    val installment: Long = 0L,
    val emergencyPercent: Int = 40,
    val debtPercent: Int = 30,
    /** Kategori yang jatahnya disisihkan di awal periode, sebesar batas kategorinya. */
    val requiredCategories: Set<Long> = emptySet(),
    /** Kategori biaya usaha: dipotong dari pendapatan tidak tetap, bukan dari jatah belanja. */
    val businessCategories: Set<Long> = emptySet(),
    /** Tanggal gajian 1-31; bulan yang lebih pendek memakai hari terakhirnya. */
    val payday: Int = 25,
    /** Koreksi manual per periode: (awal hari, akhir eksklusif). Disimpan supaya riwayat tidak bergeser. */
    val corrections: List<Pair<Long, Long>> = emptyList()
)

object BudgetMath {
    const val SALARY_CATEGORY = "Gaji"
    private fun Record.inCategory(name: String) = category.trim().equals(name, ignoreCase = true)
    private const val DAY_MS = 24L * 60 * 60 * 1000

    enum class Kind { INCOME, EXPENSE, DEBT_PAYMENT }

    data class Record(
        val time: Long,
        val kind: Kind,
        val amount: Long,
        val category: String,
        val categoryId: Long? = null
    )

    data class Period(val start: Long, val end: Long, val totalDays: Int, val dayNumber: Int) {
        val daysLeft get() = totalDays - dayNumber + 1
        operator fun contains(time: Long) = time >= start && time < end
    }

    data class Status(
        val period: Period,
        val hasPlan: Boolean,
        val installment: Long,
        val savingsTarget: Long,
        /** Pendapatan tetap dikurangi cicilan dan tabungan. */
        val baseAllowance: Long,
        /** Cicilan + tabungan melebihi pendapatan tetap. */
        val shortfall: Long,
        val irregular: Long,
        val emergencyShare: Long,
        val debtShare: Long,
        val freeShare: Long,
        /** Jatah belanja satu periode, termasuk kebutuhan wajib. */
        val budget: Long,
        val spent: Long,
        /** Disisihkan untuk kategori wajib. */
        val required: Long,
        /** Jatah untuk belanja harian = budget - required. */
        val dailyBudget: Long,
        /** Belanja harian, termasuk kelebihan kategori wajib. */
        val dailySpent: Long,
        val todayShare: Long,
        val todaySpent: Long,
        val tomorrowShare: Long,
        val savingsSafe: Long,
        val salaryRecorded: Boolean,
        val cashLeft: Long
    ) {
        val todayLeft get() = todayShare - todaySpent
        val over get() = dailySpent > dailyBudget
        val tooFast
            get() = dailyBudget > 0L && dailySpent > dailyBudget * period.dayNumber / period.totalDays * 11 / 10
    }

    private fun startOfDay(time: Long): Calendar = Calendar.getInstance().apply {
        timeInMillis = time
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }

    /**
     * Awal periode untuk gajian di bulan (bulan [now] + [offset]). Mundur ke Jumat kalau jatuh di
     * akhir pekan. Kalau gaji dicatat lebih awal (libur nasional), pakai tanggal catatannya.
     */
    private fun periodStart(now: Long, offset: Int, payday: Int, salaryTimes: List<Long>): Long {
        val cal = startOfDay(now).apply {
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, offset)
            set(Calendar.DAY_OF_MONTH, payday.coerceIn(1, getActualMaximum(Calendar.DAY_OF_MONTH)))
        }
        when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.SATURDAY -> cal.add(Calendar.DAY_OF_MONTH, -1)
            Calendar.SUNDAY -> cal.add(Calendar.DAY_OF_MONTH, -2)
        }
        val planned = cal.timeInMillis
        val earliest = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, -7) }.timeInMillis
        val recorded = salaryTimes.filter { it >= earliest && it < planned }.minOrNull()
        return recorded?.let { startOfDay(it).timeInMillis } ?: planned
    }

    private fun shiftDays(time: Long, days: Int): Long =
        startOfDay(time).apply { add(Calendar.DAY_OF_MONTH, days) }.timeInMillis

    /** Periode ke-[offset] dihitung dari periode berjalan (0 = sekarang, -1 = sebelumnya). */
    fun period(
        now: Long,
        salaryTimes: List<Long>,
        payday: Int = 25,
        corrections: List<Pair<Long, Long>> = emptyList(),
        offset: Int = 0
    ): Period {
        val starts = (minOf(offset, 0) - 4..4).map { periodStart(now, it, payday, salaryTimes) }.toMutableList()
        // Koreksi manual menggantikan gajian otomatis di dekatnya, supaya tidak jadi periode mini
        corrections.forEach { (start, end) ->
            val from = shiftDays(start, -10)
            val until = shiftDays(end, 10)
            starts.removeAll { it in from..until }
        }
        corrections.forEach { (start, end) ->
            starts += start
            starts += end
        }
        val bounds = starts.distinct().sorted()
        val index = bounds.indexOfLast { it <= now } + offset
        val start = bounds[index]
        val end = bounds[index + 1]
        fun days(from: Long, to: Long) = Math.round((to - from).toDouble() / DAY_MS).toInt()
        return Period(start, end, days(start, end), days(start, startOfDay(now).timeInMillis) + 1)
    }

    /**
     * Perkiraan cicilan per bulan: nilai tengah pembayaran tiap hutang yang belum lunas, supaya
     * sekali bayar ekstra tidak menggeser angkanya. [debts] = (sisa hutang, riwayat pembayaran).
     */
    fun autoInstallment(debts: List<Pair<Long, List<Long>>>): Long = debts.sumOf { (remaining, payments) ->
        if (remaining <= 0L || payments.isEmpty()) 0L
        else minOf(remaining, payments.sorted()[(payments.size - 1) / 2])
    }

    /** [limits] = batas tiap kategori (id ke nominal), dipakai untuk kategori wajib. */
    fun status(
        plan: BudgetPlan,
        manualBudget: Long,
        records: List<Record>,
        autoInstallment: Long,
        now: Long,
        limits: Map<Long, Long> = emptyMap()
    ): Status {
        val period = period(
            now,
            records.filter { it.kind == Kind.INCOME && it.inCategory(SALARY_CATEGORY) }.map { it.time },
            plan.payday,
            plan.corrections
        )
        val current = records.filter { it.time in period }
        val incomes = current.filter { it.kind == Kind.INCOME }
        val expenses = current.filter { it.kind == Kind.EXPENSE }
        val debtPaid = current.filter { it.kind == Kind.DEBT_PAYMENT }.sumOf { it.amount }

        val (business, living) = expenses.partition { it.categoryId in plan.businessCategories }
        val otherIncome = incomes.filterNot { it.inCategory(SALARY_CATEGORY) }.sumOf { it.amount }
        val businessCost = business.sumOf { it.amount }
        val irregular = maxOf(0L, otherIncome - businessCost)
        // Biaya usaha dipotong dari hasil; hanya kelebihannya yang memakan jatah belanja
        val costOverflow = maxOf(0L, businessCost - otherIncome)

        val reserves = plan.requiredCategories.associateWith { limits[it] ?: 0L }.filterValues { it > 0L }
        val required = reserves.values.sum()
        fun dailyPart(list: List<Record>): Long {
            val (fixed, free) = list.partition { it.categoryId in reserves }
            val overflow = fixed.groupBy { it.categoryId }.entries.sumOf { (id, items) ->
                maxOf(0L, items.sumOf { it.amount } - (reserves[id] ?: 0L))
            }
            return free.sumOf { it.amount } + overflow
        }

        val today = startOfDay(now).timeInMillis
        val dailySpent = dailyPart(living) + costOverflow
        val todaySpent = dailyPart(living) - dailyPart(living.filter { it.time < today || it.time >= today + DAY_MS })

        val hasPlan = plan.fixedIncome > 0L
        val installment = if (plan.installment > 0L) plan.installment else autoInstallment
        val savings = if (hasPlan) plan.fixedIncome * plan.savingsPercent / 100 else 0L
        val afterFixed = plan.fixedIncome - installment - savings
        val base = if (hasPlan) maxOf(0L, afterFixed) else manualBudget
        val emergency = if (hasPlan) irregular * plan.emergencyPercent / 100 else 0L
        val debtExtra = if (hasPlan) irregular * plan.debtPercent / 100 else 0L
        val free = if (hasPlan) irregular - emergency - debtExtra else 0L
        val budget = base + free

        val dailyBudget = maxOf(0L, budget - required)
        val todayShare = maxOf(0L, dailyBudget - (dailySpent - todaySpent)) / maxOf(1, period.daysLeft)
        val tomorrowShare =
            if (period.daysLeft > 1) maxOf(0L, dailyBudget - dailySpent) / (period.daysLeft - 1) else 0L
        val over = maxOf(0L, dailySpent - dailyBudget)

        return Status(
            period = period,
            hasPlan = hasPlan,
            installment = installment,
            savingsTarget = savings,
            baseAllowance = base,
            shortfall = if (hasPlan) maxOf(0L, -afterFixed) else 0L,
            irregular = irregular,
            emergencyShare = emergency,
            debtShare = debtExtra,
            freeShare = free,
            budget = budget,
            spent = living.sumOf { it.amount } + costOverflow,
            required = required,
            dailyBudget = dailyBudget,
            dailySpent = dailySpent,
            todayShare = todayShare,
            todaySpent = todaySpent,
            tomorrowShare = tomorrowShare,
            savingsSafe = maxOf(0L, savings - over),
            salaryRecorded = incomes.any { it.inCategory(SALARY_CATEGORY) },
            cashLeft = incomes.sumOf { it.amount } - expenses.sumOf { it.amount } - debtPaid
        )
    }
}
