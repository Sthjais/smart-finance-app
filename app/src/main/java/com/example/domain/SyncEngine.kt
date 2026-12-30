package com.example.domain

import org.json.JSONArray
import org.json.JSONObject

data class MergeReport(
    val mergedState: HouseholdState,
    val addedTransactions: Int,
    val skippedDuplicates: Int,
    val addedGoals: Int,
    val addedMembers: Int,
    val addedInvestments: Int,
    val addedLoans: Int,
    val addedDeadlines: Int,
)

/**
 * Conflict-free multi-device JSON Sync Bundle merge.
 * Compares content fingerprints (date|type|amountPaise|category|description|memberId)
 * before timestamps so identical records are counted as skippedDuplicates.
 */
object SyncEngine {

    fun exportStateToJson(state: HouseholdState): String {
        val root = JSONObject()
        root.put("version", 1)
        root.put("exportedAt", System.currentTimeMillis())

        val members = JSONArray()
        state.members.forEach { m ->
            members.put(JSONObject().apply {
                put("id", m.id); put("name", m.name); put("role", m.role)
                put("avatarColorHex", m.avatarColorHex); put("monthlyIncomePaise", m.monthlyIncomePaise)
                put("pinHash", m.pinHash)
            })
        }
        root.put("members", members)

        val txs = JSONArray()
        state.transactions.forEach { t ->
            txs.put(JSONObject().apply {
                put("id", t.id); put("date", t.date); put("type", t.type)
                put("amountPaise", t.amountPaise); put("category", t.category)
                put("description", t.description); put("memberId", t.memberId)
                put("toMemberId", t.toMemberId ?: JSONObject.NULL)
                put("paymentMethod", t.paymentMethod); put("tags", t.tags)
                put("gstPaise", t.gstPaise); put("taxSection", t.taxSection)
                put("updatedAt", t.updatedAt)
            })
        }
        root.put("transactions", txs)

        val goals = JSONArray()
        state.goals.forEach { g ->
            goals.put(JSONObject().apply {
                put("id", g.id); put("name", g.name); put("category", g.category)
                put("targetPaise", g.targetPaise); put("targetDate", g.targetDate)
                put("ownerMemberId", g.ownerMemberId ?: JSONObject.NULL)
                put("priority", g.priority); put("updatedAt", g.updatedAt)
            })
        }
        root.put("goals", goals)

        val contribs = JSONArray()
        state.contributions.forEach { c ->
            contribs.put(JSONObject().apply {
                put("id", c.id); put("goalId", c.goalId); put("memberId", c.memberId)
                put("amountPaise", c.amountPaise); put("date", c.date); put("note", c.note)
            })
        }
        root.put("contributions", contribs)

        val loans = JSONArray()
        state.loans.forEach { l ->
            loans.put(JSONObject().apply {
                put("id", l.id); put("name", l.name); put("lender", l.lender)
                put("memberId", l.memberId); put("principalPaise", l.principalPaise)
                put("remainingPaise", l.remainingPaise); put("annualInterestPct", l.annualInterestPct)
                put("emiPaise", l.emiPaise); put("dueDayOfMonth", l.dueDayOfMonth)
                put("tenureMonthsRemaining", l.tenureMonthsRemaining); put("updatedAt", l.updatedAt)
            })
        }
        root.put("loans", loans)

        val invs = JSONArray()
        state.investments.forEach { i ->
            invs.put(JSONObject().apply {
                put("id", i.id); put("name", i.name); put("assetType", i.assetType)
                put("memberId", i.memberId); put("investedPaise", i.investedPaise)
                put("currentValuePaise", i.currentValuePaise); put("units", i.units)
                put("symbol", i.symbol); put("latestPricePaise", i.latestPricePaise)
                put("annualReturnPct", i.annualReturnPct); put("taxSection", i.taxSection)
                put("lastUpdatedAt", i.lastUpdatedAt)
            })
        }
        root.put("investments", invs)

        val bills = JSONArray()
        state.billDeadlines.forEach { b ->
            bills.put(JSONObject().apply {
                put("id", b.id); put("title", b.title); put("category", b.category)
                put("amountPaise", b.amountPaise); put("dueDate", b.dueDate)
                put("recurrence", b.recurrence); put("memberId", b.memberId ?: JSONObject.NULL)
                put("isPaid", b.isPaid); put("paidDate", b.paidDate ?: JSONObject.NULL)
            })
        }
        root.put("billDeadlines", bills)

        return root.toString(2)
    }

    fun parseStateFromJson(jsonStr: String, fallbackSettings: AppSettings = AppSettings()): HouseholdState {
        val root = JSONObject(jsonStr)
        val members = mutableListOf<FamilyMember>()
        root.optJSONArray("members")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                members.add(
                    FamilyMember(
                        id = o.getString("id"),
                        name = o.getString("name"),
                        role = o.optString("role", "Member"),
                        avatarColorHex = o.optLong("avatarColorHex", 0xFF047857),
                        monthlyIncomePaise = o.optLong("monthlyIncomePaise", 0L),
                        pinHash = o.optString("pinHash", ""),
                    )
                )
            }
        }
        val txs = mutableListOf<TxRecord>()
        root.optJSONArray("transactions")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                txs.add(
                    TxRecord(
                        id = o.getString("id"),
                        date = o.getString("date"),
                        type = o.getString("type"),
                        amountPaise = o.getLong("amountPaise"),
                        category = o.optString("category", "Other"),
                        description = o.optString("description", ""),
                        memberId = o.optString("memberId", ""),
                        toMemberId = if (o.isNull("toMemberId")) null else o.optString("toMemberId"),
                        paymentMethod = o.optString("paymentMethod", "UPI"),
                        tags = o.optString("tags", ""),
                        gstPaise = o.optLong("gstPaise", 0L),
                        taxSection = o.optString("taxSection", ""),
                        updatedAt = o.optLong("updatedAt", System.currentTimeMillis()),
                    )
                )
            }
        }
        val goals = mutableListOf<SavingsGoal>()
        root.optJSONArray("goals")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                goals.add(
                    SavingsGoal(
                        id = o.getString("id"),
                        name = o.getString("name"),
                        category = o.optString("category", "Custom"),
                        targetPaise = o.getLong("targetPaise"),
                        targetDate = o.optString("targetDate", "2027-12-31"),
                        ownerMemberId = if (o.isNull("ownerMemberId")) null else o.optString("ownerMemberId"),
                        priority = o.optString("priority", "Medium"),
                        updatedAt = o.optLong("updatedAt", System.currentTimeMillis()),
                    )
                )
            }
        }
        val contribs = mutableListOf<GoalContribution>()
        root.optJSONArray("contributions")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                contribs.add(
                    GoalContribution(
                        id = o.getString("id"),
                        goalId = o.getString("goalId"),
                        memberId = o.getString("memberId"),
                        amountPaise = o.getLong("amountPaise"),
                        date = o.getString("date"),
                        note = o.optString("note", ""),
                    )
                )
            }
        }
        val loans = mutableListOf<LoanRecord>()
        root.optJSONArray("loans")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                loans.add(
                    LoanRecord(
                        id = o.getString("id"),
                        name = o.getString("name"),
                        lender = o.optString("lender", ""),
                        memberId = o.optString("memberId", ""),
                        principalPaise = o.getLong("principalPaise"),
                        remainingPaise = o.getLong("remainingPaise"),
                        annualInterestPct = o.optDouble("annualInterestPct", 9.0),
                        emiPaise = o.getLong("emiPaise"),
                        dueDayOfMonth = o.optInt("dueDayOfMonth", 5),
                        tenureMonthsRemaining = o.optInt("tenureMonthsRemaining", 12),
                        updatedAt = o.optLong("updatedAt", System.currentTimeMillis()),
                    )
                )
            }
        }
        val invs = mutableListOf<InvestmentRecord>()
        root.optJSONArray("investments")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                invs.add(
                    InvestmentRecord(
                        id = o.getString("id"),
                        name = o.getString("name"),
                        assetType = o.optString("assetType", "Other"),
                        memberId = o.optString("memberId", ""),
                        investedPaise = o.getLong("investedPaise"),
                        currentValuePaise = o.getLong("currentValuePaise"),
                        units = o.optDouble("units", 0.0),
                        symbol = o.optString("symbol", ""),
                        latestPricePaise = o.optLong("latestPricePaise", 0L),
                        annualReturnPct = o.optDouble("annualReturnPct", 0.0),
                        taxSection = o.optString("taxSection", ""),
                        lastUpdatedAt = o.optLong("lastUpdatedAt", System.currentTimeMillis()),
                    )
                )
            }
        }
        val bills = mutableListOf<BillDeadline>()
        root.optJSONArray("billDeadlines")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                bills.add(
                    BillDeadline(
                        id = o.getString("id"),
                        title = o.getString("title"),
                        category = o.optString("category", "Utility"),
                        amountPaise = o.getLong("amountPaise"),
                        dueDate = o.getString("dueDate"),
                        recurrence = o.optString("recurrence", "monthly"),
                        memberId = if (o.isNull("memberId")) null else o.optString("memberId"),
                        isPaid = o.optBoolean("isPaid", false),
                        paidDate = if (o.isNull("paidDate")) null else o.optString("paidDate"),
                    )
                )
            }
        }
        return HouseholdState(
            members = members,
            transactions = txs,
            goals = goals,
            contributions = contribs,
            loans = loans,
            investments = invs,
            billDeadlines = bills,
            settings = fallbackSettings,
        )
    }

    fun mergeStates(local: HouseholdState, incoming: HouseholdState): MergeReport {
        val localMembers = local.members.associateBy { it.id }.toMutableMap()
        var addedMembers = 0
        incoming.members.forEach { m ->
            if (!localMembers.containsKey(m.id)) {
                localMembers[m.id] = m
                addedMembers++
            }
        }

        val localFingerprints = local.transactions.map { it.fingerprint }.toMutableSet()
        val localTxById = local.transactions.associateBy { it.id }.toMutableMap()
        var addedTx = 0
        var skippedDupes = 0
        incoming.transactions.forEach { tx ->
            if (localFingerprints.contains(tx.fingerprint)) {
                skippedDupes++
            } else {
                val existing = localTxById[tx.id]
                if (existing == null || tx.updatedAt > existing.updatedAt) {
                    localTxById[tx.id] = tx
                    localFingerprints.add(tx.fingerprint)
                    addedTx++
                } else {
                    skippedDupes++
                }
            }
        }

        val localGoals = local.goals.associateBy { it.id }.toMutableMap()
        var addedGoals = 0
        incoming.goals.forEach { g ->
            if (!localGoals.containsKey(g.id)) {
                localGoals[g.id] = g
                addedGoals++
            }
        }

        val localContribs = local.contributions.associateBy { it.id }.toMutableMap()
        incoming.contributions.forEach { c -> if (!localContribs.containsKey(c.id)) localContribs[c.id] = c }

        val localLoans = local.loans.associateBy { it.id }.toMutableMap()
        var addedLoans = 0
        incoming.loans.forEach { l ->
            if (!localLoans.containsKey(l.id)) { localLoans[l.id] = l; addedLoans++ }
        }

        val localInvs = local.investments.associateBy { it.id }.toMutableMap()
        var addedInvs = 0
        incoming.investments.forEach { inv ->
            if (!localInvs.containsKey(inv.id)) { localInvs[inv.id] = inv; addedInvs++ }
        }

        val localBills = local.billDeadlines.associateBy { it.id }.toMutableMap()
        var addedBills = 0
        incoming.billDeadlines.forEach { b ->
            if (!localBills.containsKey(b.id)) { localBills[b.id] = b; addedBills++ }
        }

        return MergeReport(
            mergedState = local.copy(
                members = localMembers.values.toList(),
                transactions = localTxById.values.sortedByDescending { it.date },
                goals = localGoals.values.toList(),
                contributions = localContribs.values.toList(),
                loans = localLoans.values.toList(),
                investments = localInvs.values.toList(),
                billDeadlines = localBills.values.sortedBy { it.dueDate },
            ),
            addedTransactions = addedTx,
            skippedDuplicates = skippedDupes,
            addedGoals = addedGoals,
            addedMembers = addedMembers,
            addedInvestments = addedInvs,
            addedLoans = addedLoans,
            addedDeadlines = addedBills,
        )
    }
}
