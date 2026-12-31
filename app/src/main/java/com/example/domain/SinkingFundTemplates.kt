package com.example.domain

import java.time.LocalDate

data class SinkingFundTemplate(
    val id: String,
    val name: String,
    val nameHi: String,
    val category: String,
    val targetPaise: Long,
    val monthsAhead: Long,
    val priority: String = "High",
    val note: String,
)

object SinkingFundTemplates {
    val ALL = listOf(
        SinkingFundTemplate("diwali", "Diwali & Festivals", "दिवाली और त्योहार", "Custom", Money.toPaise(30_000.0), 10, "High", "Gifts, clothes, sweets & decor"),
        SinkingFundTemplate("school", "Annual School Fees", "वार्षिक स्कूल फीस", "Education", Money.toPaise(60_000.0), 12, "High", "Tuition, books & uniforms"),
        SinkingFundTemplate("insurance", "Annual Insurance Renewal", "वार्षिक बीमा नवीनीकरण", "Emergency", Money.toPaise(25_000.0), 12, "High", "Health & term life premium"),
        SinkingFundTemplate("vehicle", "Car / Bike Service & Tax", "वाहन सर्विस और बीमा", "Vehicle", Money.toPaise(15_000.0), 12, "Medium", "Service, tyres & motor insurance"),
        SinkingFundTemplate("vacation", "Family Vacation Fund", "परिवार यात्रा फंड", "Vacation", Money.toPaise(1_00_000.0), 12, "Medium", "Flights, hotel & sightseeing"),
        SinkingFundTemplate("home_maint", "Home Maintenance", "घर मरम्मत फंड", "House", Money.toPaise(40_000.0), 12, "Medium", "Painting, plumbing & appliances"),
        SinkingFundTemplate("medical", "Medical Buffer", "मेडिकल इमरजेंसी फंड", "Emergency", Money.toPaise(50_000.0), 8, "High", "Unexpected health bills"),
        SinkingFundTemplate("wedding", "Wedding / Family Event", "शादी / परिवार समारोह", "Marriage", Money.toPaise(1_50_000.0), 18, "Medium", "Envelopes, travel & attire"),
    )

    fun suggestedTargetDate(monthsAhead: Long, today: LocalDate = LocalDate.now()): String =
        today.plusMonths(monthsAhead.coerceAtLeast(1L)).toString()

    fun monthlySaveNeededPaise(targetPaise: Long, monthsAhead: Long): Long {
        val m = monthsAhead.coerceAtLeast(1L)
        return (targetPaise + m - 1L) / m
    }
}

val QUICK_DEFAULT_TAGS = listOf("Family", "Office", "Trip", "Festival", "Reimbursable", "Urgent", "Health", "Online")
