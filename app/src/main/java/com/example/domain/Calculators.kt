package com.example.domain

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToLong

const val TAX_RULE_VERSION = "FY 2025-26 / 2026-27"

data class TaxComparisonResult(
    val ruleVersion: String = TAX_RULE_VERSION,
    val grossIncomePaise: Long,
    val newRegimeTaxablePaise: Long,
    val newRegimeTaxPaise: Long,
    val oldRegimeDeductionsPaise: Long,
    val oldRegimeTaxablePaise: Long,
    val oldRegimeTaxPaise: Long,
    val recommendedRegime: String, // "New" or "Old"
    val annualSavingsPaise: Long,
)

data class EmiResult(
    val monthlyEmiPaise: Long,
    val totalPaymentPaise: Long,
    val totalInterestPaise: Long,
)

data class AmortizationRow(
    val month: Int,
    val emiPaise: Long,
    val principalPaise: Long,
    val interestPaise: Long,
    val balancePaise: Long,
)

data class StrategyComparison(
    val snowballMonths: Int,
    val snowballInterestPaise: Long,
    val avalancheMonths: Int,
    val avalancheInterestPaise: Long,
    val recommended: String,
    val savedInterestPaise: Long,
    val baselineMonths: Int = 0,
    val baselineInterestPaise: Long = 0L,
    val firstSmallestLoanName: String = "",
    val firstHighestRateLoanName: String = "",
    val samePayoffOrder: Boolean = false,
)

/**
 * All 13 Indian Financial Calculators + Loan Snowball/Avalanche simulator.
 * FY 2025-26 / 2026-27 rules:
 * - New Regime: Standard deduction ₹75,000, Section 87A rebate makes taxable <= ₹12,00,000 pay ₹0 tax + 4% cess.
 * - Old Regime: Standard deduction ₹50,000, 80C ₹1.5L, 80D ₹25k/₹50k/₹1L, 80CCD(1B) NPS ₹50k, HRA, + 4% cess.
 */
object Calculators {

    fun calculateHraExemptionPaise(
        basicAnnualPaise: Long,
        hraReceivedAnnualPaise: Long,
        rentPaidAnnualPaise: Long,
        isMetro: Boolean,
    ): Long {
        if (basicAnnualPaise <= 0L || rentPaidAnnualPaise <= 0L) return 0L
        val rentMinus10Pct = max(0L, rentPaidAnnualPaise - Money.pctOfPaise(basicAnnualPaise, 10.0))
        val metroPct = if (isMetro) 50.0 else 40.0
        val cityCap = Money.pctOfPaise(basicAnnualPaise, metroPct)
        return min(hraReceivedAnnualPaise, min(rentMinus10Pct, cityCap))
    }

    fun compareTaxRegimes(
        grossAnnualIncomePaise: Long,
        section80CPaise: Long = 0L,
        section80DPaise: Long = 0L,
        section80DParentsSenior: Boolean = false,
        section80CCD1BPaise: Long = 0L,
        hraExemptionPaise: Long = 0L,
        otherDeductionsPaise: Long = 0L,
    ): TaxComparisonResult {
        // New Regime FY 2025-26 / 2026-27
        val newStdDed = Money.toPaise(75_000.0)
        val newTaxable = max(0L, grossAnnualIncomePaise - newStdDed)
        val newTax = computeNewRegimeTaxPaise(newTaxable)

        // Old Regime
        val oldStdDed = Money.toPaise(50_000.0)
        val cap80C = min(section80CPaise, Money.toPaise(1_50_000.0))
        val max80D = if (section80DParentsSenior) Money.toPaise(1_00_000.0) else Money.toPaise(50_000.0)
        val cap80D = min(section80DPaise, max80D)
        val capNps = min(section80CCD1BPaise, Money.toPaise(50_000.0))
        val totalOldDed = oldStdDed + cap80C + cap80D + capNps + max(0L, hraExemptionPaise) + max(0L, otherDeductionsPaise)
        val oldTaxable = max(0L, grossAnnualIncomePaise - totalOldDed)
        val oldTax = computeOldRegimeTaxPaise(oldTaxable)

        val recommended = if (newTax <= oldTax) "New" else "Old"
        val savings = kotlin.math.abs(oldTax - newTax)

        return TaxComparisonResult(
            grossIncomePaise = grossAnnualIncomePaise,
            newRegimeTaxablePaise = newTaxable,
            newRegimeTaxPaise = newTax,
            oldRegimeDeductionsPaise = totalOldDed,
            oldRegimeTaxablePaise = oldTaxable,
            oldRegimeTaxPaise = oldTax,
            recommendedRegime = recommended,
            annualSavingsPaise = savings,
        )
    }

    private fun computeNewRegimeTaxPaise(taxablePaise: Long): Long {
        if (taxablePaise <= Money.toPaise(12_00_000.0)) return 0L // Section 87A rebate
        val income = Money.fromPaise(taxablePaise)
        var tax = 0.0
        val slabs = listOf(
            0.0 to 4_00_000.0 to 0.0,
            4_00_000.0 to 8_00_000.0 to 0.05,
            8_00_000.0 to 12_00_000.0 to 0.10,
            12_00_000.0 to 16_00_000.0 to 0.15,
            16_00_000.0 to 20_00_000.0 to 0.20,
            20_00_000.0 to 24_00_000.0 to 0.25,
            24_00_000.0 to Double.MAX_VALUE to 0.30,
        )
        for ((range, rate) in slabs) {
            if (income > range.first) {
                tax += (min(income, range.second) - range.first) * rate
            }
        }
        // Marginal relief just above ₹12L
        val excessOver12L = income - 12_00_000.0
        if (excessOver12L > 0 && tax > excessOver12L) tax = excessOver12L
        val withCess = tax * 1.04
        return Money.toPaise(withCess)
    }

    private fun computeOldRegimeTaxPaise(taxablePaise: Long): Long {
        if (taxablePaise <= Money.toPaise(5_00_000.0)) return 0L // Old 87A rebate
        val income = Money.fromPaise(taxablePaise)
        var tax = 0.0
        if (income > 2_50_000.0) tax += (min(income, 5_00_000.0) - 2_50_000.0) * 0.05
        if (income > 5_00_000.0) tax += (min(income, 10_00_000.0) - 5_00_000.0) * 0.20
        if (income > 10_00_000.0) tax += (income - 10_00_000.0) * 0.30
        val withCess = tax * 1.04
        return Money.toPaise(withCess)
    }

    fun calculateSipFutureValuePaise(monthlyPaise: Long, annualRatePct: Double, years: Int, stepUpPct: Double = 0.0): Long {
        val monthlyRate = annualRatePct / 12.0 / 100.0
        var balance = 0.0
        var currentMonthly = Money.fromPaise(monthlyPaise)
        for (y in 1..years) {
            for (m in 1..12) {
                balance = (balance + currentMonthly) * (1.0 + monthlyRate)
            }
            currentMonthly *= (1.0 + stepUpPct / 100.0)
        }
        return Money.toPaise(balance)
    }

    fun calculateLumpsumPaise(principalPaise: Long, annualRatePct: Double, years: Int): Long {
        val fv = Money.fromPaise(principalPaise) * (1.0 + annualRatePct / 100.0).pow(years.toDouble())
        return Money.toPaise(fv)
    }

    fun calculateFdPaise(principalPaise: Long, annualRatePct: Double, years: Int, compoundsPerYear: Int = 4): Long {
        val fv = Money.fromPaise(principalPaise) * (1.0 + (annualRatePct / 100.0) / compoundsPerYear).pow((compoundsPerYear * years).toDouble())
        return Money.toPaise(fv)
    }

    fun calculateRdPaise(monthlyPaise: Long, annualRatePct: Double, years: Int): Long {
        val r = annualRatePct / 100.0
        val months = years * 12
        var total = 0.0
        for (i in 1..months) {
            val remainingYears = (months - i + 1) / 12.0
            total += Money.fromPaise(monthlyPaise) * (1.0 + r / 4.0).pow(4.0 * remainingYears)
        }
        return Money.toPaise(total)
    }

    fun calculatePpfPaise(annualContributionPaise: Long, annualRatePct: Double = 7.1, years: Int = 15): Long {
        var bal = 0.0
        val contrib = min(Money.fromPaise(annualContributionPaise), 1_50_000.0)
        for (y in 1..years) {
            bal = (bal + contrib) * (1.0 + annualRatePct / 100.0)
        }
        return Money.toPaise(bal)
    }

    fun calculateCagrPct(initialPaise: Long, finalPaise: Long, years: Double): Double {
        if (initialPaise <= 0L || finalPaise <= 0L || years <= 0.0) return 0.0
        return ((finalPaise.toDouble() / initialPaise.toDouble()).pow(1.0 / years) - 1.0) * 100.0
    }

    fun calculateEmi(principalPaise: Long, annualRatePct: Double, tenureMonths: Int): EmiResult {
        if (principalPaise <= 0L || tenureMonths <= 0) return EmiResult(0L, 0L, 0L)
        val p = Money.fromPaise(principalPaise)
        val r = annualRatePct / 12.0 / 100.0
        val emi = if (r == 0.0) p / tenureMonths else (p * r * (1.0 + r).pow(tenureMonths)) / ((1.0 + r).pow(tenureMonths) - 1.0)
        val emiPaise = Money.toPaise(emi)
        val total = emiPaise * tenureMonths
        return EmiResult(emiPaise, total, max(0L, total - principalPaise))
    }

    fun calculatePrepaymentSavings(
        principalPaise: Long,
        annualRatePct: Double,
        tenureMonths: Int,
        extraMonthlyPaise: Long,
    ): Pair<Int, Long> {
        val base = calculateEmi(principalPaise, annualRatePct, tenureMonths)
        val r = annualRatePct / 12.0 / 100.0
        var bal = Money.fromPaise(principalPaise)
        val monthlyPay = Money.fromPaise(base.monthlyEmiPaise + extraMonthlyPaise)
        var months = 0
        var totalInterest = 0.0
        while (bal > 0.5 && months < 600) {
            val interest = bal * r
            val principalPart = min(bal, monthlyPay - interest)
            if (principalPart <= 0.0) break
            bal -= principalPart
            totalInterest += interest
            months++
        }
        val savedInterest = max(0L, base.totalInterestPaise - Money.toPaise(totalInterest))
        val monthsSaved = max(0, tenureMonths - months)
        return monthsSaved to savedInterest
    }

    data class PrepaymentImpact(
        val newBalancePaise: Long,
        val newTenureMonths: Int,
        val monthsSaved: Int,
        val interestSavedPaise: Long,
    )

    /** Computes exact balance, remaining EMI count, months saved, and interest saved after a one-time lump-sum prepayment. */
    fun calculateLumpSumPrepaymentImpact(loan: LoanRecord, prepayPaise: Long): PrepaymentImpact {
        val clamped = prepayPaise.coerceIn(0L, loan.remainingPaise)
        if (clamped <= 0L || loan.remainingPaise <= 0L) {
            return PrepaymentImpact(loan.remainingPaise, loan.tenureMonthsRemaining, 0, 0L)
        }
        val baseRows = buildAmortizationSchedule(loan, extraMonthlyPaise = 0L)
        val baseMonths = if (baseRows.isNotEmpty()) baseRows.size else loan.tenureMonthsRemaining
        val baseInterest = baseRows.sumOf { it.interestPaise }

        val newBal = (loan.remainingPaise - clamped).coerceAtLeast(0L)
        if (newBal == 0L) {
            return PrepaymentImpact(0L, 0, baseMonths, baseInterest)
        }
        val afterLoan = loan.copy(remainingPaise = newBal)
        val afterRows = buildAmortizationSchedule(afterLoan, extraMonthlyPaise = 0L)
        val newMonths = afterRows.size
        val afterInterest = afterRows.sumOf { it.interestPaise }
        return PrepaymentImpact(
            newBalancePaise = newBal,
            newTenureMonths = newMonths,
            monthsSaved = (baseMonths - newMonths).coerceAtLeast(0),
            interestSavedPaise = (baseInterest - afterInterest).coerceAtLeast(0L),
        )
    }

    fun buildAmortizationSchedule(loan: LoanRecord, extraMonthlyPaise: Long = 0L): List<AmortizationRow> {
        val rows = mutableListOf<AmortizationRow>()
        val r = loan.annualInterestPct / 12.0 / 100.0
        var bal = loan.remainingPaise.toDouble()
        val baseEmi = max(loan.emiPaise, calculateEmi(loan.remainingPaise, loan.annualInterestPct, max(1, loan.tenureMonthsRemaining)).monthlyEmiPaise)
        val targetPay = (baseEmi + extraMonthlyPaise).toDouble()
        var m = 1
        while (bal > 1.0 && m <= 360) {
            val interest = (bal * r).roundToLong()
            val principal = min(bal.roundToLong(), max(0L, targetPay.roundToLong() - interest))
            if (principal <= 0L) break
            bal = max(0.0, bal - principal)
            rows.add(AmortizationRow(m, principal + interest, principal, interest, bal.roundToLong()))
            m++
        }
        return rows
    }

    fun compareSnowballVsAvalanche(loans: List<LoanRecord>, extraMonthlyPaise: Long): StrategyComparison {
        val activeLoans = loans.filter { it.remainingPaise > 0L }
        if (activeLoans.isEmpty()) return StrategyComparison(0, 0L, 0, 0L, "Avalanche", 0L)
        val smallestOrder = activeLoans.sortedBy { it.remainingPaise }
        val highestRateOrder = activeLoans.sortedByDescending { it.annualInterestPct }
        val sameOrder = smallestOrder.map { it.id } == highestRateOrder.map { it.id }
        val base = simulatePayoff(highestRateOrder, 0L)
        val sb = simulatePayoff(smallestOrder, extraMonthlyPaise)
        val av = simulatePayoff(highestRateOrder, extraMonthlyPaise)
        val recommended = if (av.second <= sb.second) "Avalanche" else "Snowball"
        return StrategyComparison(
            snowballMonths = sb.first,
            snowballInterestPaise = sb.second,
            avalancheMonths = av.first,
            avalancheInterestPaise = av.second,
            recommended = recommended,
            savedInterestPaise = kotlin.math.abs(sb.second - av.second),
            baselineMonths = base.first,
            baselineInterestPaise = base.second,
            firstSmallestLoanName = smallestOrder.firstOrNull()?.name.orEmpty(),
            firstHighestRateLoanName = highestRateOrder.firstOrNull()?.name.orEmpty(),
            samePayoffOrder = sameOrder,
        )
    }

    private fun simulatePayoff(orderedLoans: List<LoanRecord>, extraMonthlyPaise: Long): Pair<Int, Long> {
        val balances = orderedLoans.map { it.remainingPaise.toDouble() }.toMutableList()
        val rates = orderedLoans.map { it.annualInterestPct / 12.0 / 100.0 }
        val emis = orderedLoans.map { it.emiPaise.toDouble() }
        var month = 0
        var totalInterest = 0.0
        while (balances.any { it > 1.0 } && month < 480) {
            var pool = extraMonthlyPaise.toDouble()
            for (i in balances.indices) {
                if (balances[i] <= 1.0) {
                    pool += emis[i]
                    continue
                }
                val interest = balances[i] * rates[i]
                totalInterest += interest
                balances[i] += interest
                val pay = min(balances[i], emis[i])
                balances[i] -= pay
            }
            for (i in balances.indices) {
                if (pool <= 0.0) break
                if (balances[i] > 1.0) {
                    val pay = min(balances[i], pool)
                    balances[i] -= pay
                    pool -= pay
                }
            }
            month++
        }
        return month to totalInterest.roundToLong()
    }

    fun calculateInflationAdjustedPaise(currentAmountPaise: Long, inflationPct: Double, years: Int): Long {
        return Money.toPaise(Money.fromPaise(currentAmountPaise) * (1.0 + inflationPct / 100.0).pow(years.toDouble()))
    }

    fun calculateGst(amountPaise: Long, gstRatePct: Double, isInclusive: Boolean): Triple<Long, Long, Long> {
        // returns base, gst, total
        return if (isInclusive) {
            val base = (amountPaise.toDouble() / (1.0 + gstRatePct / 100.0)).roundToLong()
            val gst = amountPaise - base
            Triple(base, gst, amountPaise)
        } else {
            val gst = (amountPaise.toDouble() * (gstRatePct / 100.0)).roundToLong()
            Triple(amountPaise, gst, amountPaise + gst)
        }
    }

    fun calculateTermInsuranceNeedPaise(
        annualIncomePaise: Long,
        existingLoansPaise: Long,
        existingSavingsPaise: Long,
        yearsCover: Int = 15,
    ): Long {
        val replacement = annualIncomePaise * yearsCover
        return max(Money.toPaise(50_00_000.0), replacement + existingLoansPaise - existingSavingsPaise)
    }

    fun calculateFireNumberPaise(monthlyExpensePaise: Long, multiplier: Int = 25): Long {
        return monthlyExpensePaise * 12L * multiplier
    }
}
