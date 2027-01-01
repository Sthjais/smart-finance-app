package com.example.domain

enum class GlobalSearchKind {
    TRANSACTION,
    BILL,
    LOAN,
    GOAL,
    SPLIT_EXPENSE,
}

data class GlobalSearchHit(
    val id: String,
    val kind: GlobalSearchKind,
    val title: String,
    val subtitle: String,
    val amountPaise: Long,
    val dateOrMeta: String,
    val txRef: TxRecord? = null,
)

/**
 * Pure offline multi-entity search across Transactions, Bills, Loans, Savings Goals & Split Expenses.
 */
object GlobalSearchEngine {
    fun search(state: HouseholdState, rawQuery: String, limit: Int = 40): List<GlobalSearchHit> {
        val q = rawQuery.trim().lowercase()
        if (q.isEmpty()) return emptyList()

        val hits = mutableListOf<GlobalSearchHit>()

        state.transactions
            .asSequence()
            .filter { tx ->
                tx.description.lowercase().contains(q) ||
                    tx.category.lowercase().contains(q) ||
                    tx.paymentMethod.lowercase().contains(q) ||
                    tx.tags.lowercase().contains(q) ||
                    tx.date.contains(q) ||
                    DateDisplayFormat.toDisplay(tx.date).contains(q)
            }
            .sortedByDescending { it.date }
            .take(15)
            .forEach { tx ->
                hits.add(
                    GlobalSearchHit(
                        id = "tx_${tx.id}",
                        kind = GlobalSearchKind.TRANSACTION,
                        title = tx.description.ifBlank { tx.category },
                        subtitle = "${tx.category} • ${tx.paymentMethod}",
                        amountPaise = tx.amountPaise,
                        dateOrMeta = DateDisplayFormat.toDisplay(tx.date),
                        txRef = tx,
                    )
                )
            }

        state.billDeadlines
            .asSequence()
            .filter { b ->
                b.title.lowercase().contains(q) ||
                    b.category.lowercase().contains(q) ||
                    b.dueDate.contains(q) ||
                    DateDisplayFormat.toDisplay(b.dueDate).contains(q)
            }
            .sortedBy { it.dueDate }
            .take(8)
            .forEach { b ->
                hits.add(
                    GlobalSearchHit(
                        id = "bill_${b.id}",
                        kind = GlobalSearchKind.BILL,
                        title = b.title,
                        subtitle = "${b.category} • ${if (b.isPaid) "Paid" else "Due"}",
                        amountPaise = b.amountPaise,
                        dateOrMeta = DateDisplayFormat.toDisplay(b.dueDate),
                    )
                )
            }

        state.loans
            .asSequence()
            .filter { l ->
                l.name.lowercase().contains(q) ||
                    l.lender.lowercase().contains(q)
            }
            .take(8)
            .forEach { l ->
                hits.add(
                    GlobalSearchHit(
                        id = "loan_${l.id}",
                        kind = GlobalSearchKind.LOAN,
                        title = l.name,
                        subtitle = "${l.lender} • ${l.annualInterestPct}% p.a.",
                        amountPaise = l.remainingPaise,
                        dateOrMeta = "${l.tenureMonthsRemaining} mo left",
                    )
                )
            }

        state.goals
            .asSequence()
            .filter { g ->
                g.name.lowercase().contains(q) ||
                    g.category.lowercase().contains(q)
            }
            .take(8)
            .forEach { g ->
                hits.add(
                    GlobalSearchHit(
                        id = "goal_${g.id}",
                        kind = GlobalSearchKind.GOAL,
                        title = g.name,
                        subtitle = "${g.category} • Target ${DateDisplayFormat.toDisplay(g.targetDate)}",
                        amountPaise = g.targetPaise,
                        dateOrMeta = g.priority,
                    )
                )
            }

        state.splitExpenses
            .asSequence()
            .filter { se ->
                se.title.lowercase().contains(q) ||
                    se.paidBy.lowercase().contains(q) ||
                    se.category.lowercase().contains(q)
            }
            .sortedByDescending { it.date }
            .take(8)
            .forEach { se ->
                hits.add(
                    GlobalSearchHit(
                        id = "split_${se.id}",
                        kind = GlobalSearchKind.SPLIT_EXPENSE,
                        title = se.title,
                        subtitle = "Paid by ${se.paidBy} • ${se.category}",
                        amountPaise = se.amountPaise,
                        dateOrMeta = DateDisplayFormat.toDisplay(se.date),
                    )
                )
            }

        return hits.take(limit)
    }
}
