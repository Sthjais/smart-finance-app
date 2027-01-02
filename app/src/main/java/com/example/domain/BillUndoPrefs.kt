package com.example.domain

import android.content.Context
import org.json.JSONObject

/**
 * Persists bill-payment undo snapshots in SharedPreferences so Undo / Mark Unpaid
 * can completely restore bill due date, paid state, ledger entry, and matched loan
 * EMI balance/tenure even after an app restart. Keeps Room safely at v6.
 */
data class BillUndoSnapshot(
    val previousBill: BillDeadline,
    val postedTxId: String?,
    val previousLoan: LoanRecord?,
    val savedAtMillis: Long = System.currentTimeMillis(),
)

object BillUndoPrefs {
    private const val PREFS_NAME = "sff_bill_undo"
    private const val KEY_LAST_BILL_ID = "_last_bill_id"
    private const val KEY_SNAPSHOT_PREFIX = "snap_"

    fun save(context: Context, snapshot: BillUndoSnapshot) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val json = encode(snapshot).toString()
        prefs.edit()
            .putString("$KEY_SNAPSHOT_PREFIX${snapshot.previousBill.id}", json)
            .putString(KEY_LAST_BILL_ID, snapshot.previousBill.id)
            .apply()
    }

    fun getLast(context: Context): BillUndoSnapshot? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val lastId = prefs.getString(KEY_LAST_BILL_ID, null)?.takeIf { it.isNotBlank() } ?: return null
        return getForBill(context, lastId)
    }

    fun getForBill(context: Context, billId: String): BillUndoSnapshot? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString("$KEY_SNAPSHOT_PREFIX$billId", null) ?: return null
        return runCatching { decode(JSONObject(raw)) }.getOrNull()
    }

    fun remove(context: Context, billId: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val editor = prefs.edit().remove("$KEY_SNAPSHOT_PREFIX$billId")
        if (prefs.getString(KEY_LAST_BILL_ID, null) == billId) {
            editor.remove(KEY_LAST_BILL_ID)
        }
        editor.apply()
    }

    fun clearAll(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().clear().apply()
    }

    internal fun encode(snapshot: BillUndoSnapshot): JSONObject = JSONObject().apply {
        put("savedAtMillis", snapshot.savedAtMillis)
        if (!snapshot.postedTxId.isNullOrBlank()) {
            put("postedTxId", snapshot.postedTxId)
        }
        put("bill", JSONObject().apply {
            val b = snapshot.previousBill
            put("id", b.id)
            put("title", b.title)
            put("category", b.category)
            put("amountPaise", b.amountPaise)
            put("dueDate", b.dueDate)
            put("recurrence", b.recurrence)
            if (b.memberId != null) put("memberId", b.memberId)
            put("isPaid", b.isPaid)
            if (b.paidDate != null) put("paidDate", b.paidDate)
        })
        snapshot.previousLoan?.let { l ->
            put("loan", JSONObject().apply {
                put("id", l.id)
                put("name", l.name)
                put("lender", l.lender)
                put("memberId", l.memberId)
                put("principalPaise", l.principalPaise)
                put("remainingPaise", l.remainingPaise)
                put("annualInterestPct", l.annualInterestPct)
                put("emiPaise", l.emiPaise)
                put("dueDayOfMonth", l.dueDayOfMonth)
                put("tenureMonthsRemaining", l.tenureMonthsRemaining)
                put("updatedAt", l.updatedAt)
            })
        }
    }

    internal fun decode(obj: JSONObject): BillUndoSnapshot? {
        val bObj = obj.optJSONObject("bill") ?: return null
        val bill = BillDeadline(
            id = bObj.optString("id"),
            title = bObj.optString("title"),
            category = bObj.optString("category"),
            amountPaise = bObj.optLong("amountPaise", 0L),
            dueDate = bObj.optString("dueDate"),
            recurrence = bObj.optString("recurrence", "monthly"),
            memberId = if (bObj.has("memberId") && !bObj.isNull("memberId")) bObj.optString("memberId") else null,
            isPaid = bObj.optBoolean("isPaid", false),
            paidDate = if (bObj.has("paidDate") && !bObj.isNull("paidDate")) bObj.optString("paidDate") else null,
        )
        if (bill.id.isBlank()) return null

        val lObj = obj.optJSONObject("loan")
        val loan = if (lObj != null && lObj.optString("id").isNotBlank()) {
            LoanRecord(
                id = lObj.optString("id"),
                name = lObj.optString("name"),
                lender = lObj.optString("lender"),
                memberId = lObj.optString("memberId"),
                principalPaise = lObj.optLong("principalPaise", 0L),
                remainingPaise = lObj.optLong("remainingPaise", 0L),
                annualInterestPct = lObj.optDouble("annualInterestPct", 0.0),
                emiPaise = lObj.optLong("emiPaise", 0L),
                dueDayOfMonth = lObj.optInt("dueDayOfMonth", 5),
                tenureMonthsRemaining = lObj.optInt("tenureMonthsRemaining", 0),
                updatedAt = lObj.optLong("updatedAt", System.currentTimeMillis()),
            )
        } else null

        val postedTxId = if (obj.has("postedTxId") && !obj.isNull("postedTxId")) obj.optString("postedTxId") else null
        return BillUndoSnapshot(
            previousBill = bill,
            postedTxId = postedTxId,
            previousLoan = loan,
            savedAtMillis = obj.optLong("savedAtMillis", 0L),
        )
    }
}
