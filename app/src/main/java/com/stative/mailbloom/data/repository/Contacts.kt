package com.stative.mailbloom.data.repository

/** Someone mail has been exchanged with. */
data class Contact(val address: String, val name: String)

/** What the address book is built from: the address columns of one cached message. */
data class AddressRow(
    val fromName: String,
    val fromAddress: String,
    val toAddresses: String,
    val ccAddresses: String,
    val isOutgoing: Boolean,
)

/** Writing to someone says more about wanting to write again than hearing from them. */
private const val WRITTEN_TO_WEIGHT = 5

private val SEPARATORS = charArrayOf(',', ';')

/** Every correspondent in [rows] except [own] addresses, most likely recipient first. */
fun contactsFrom(rows: List<AddressRow>, own: Set<String>): List<Contact> {
    val mine = own.mapTo(HashSet()) { it.lowercase() }
    val scores = LinkedHashMap<String, Int>()
    val names = HashMap<String, String>()

    fun count(address: String, weight: Int) {
        val key = address.trim().lowercase()
        if ('@' !in key || key in mine) return
        scores[key] = (scores[key] ?: 0) + weight
    }

    rows.forEach { row ->
        if (!row.isOutgoing) {
            count(row.fromAddress, 1)
            if (row.fromName.isNotBlank()) names.putIfAbsent(row.fromAddress.trim().lowercase(), row.fromName)
        }
        val weight = if (row.isOutgoing) WRITTEN_TO_WEIGHT else 1
        row.toAddresses.split(*SEPARATORS).forEach { count(it, weight) }
        row.ccAddresses.split(*SEPARATORS).forEach { count(it, weight) }
    }
    // A stable sort: among equals the one seen first, i.e. most recently, stays ahead.
    return scores.entries.sortedByDescending { it.value }.map { Contact(it.key, names[it.key].orEmpty()) }
}

/** Contacts matching what is being typed after the last separator of [field]. */
fun suggestContacts(contacts: List<Contact>, field: String, limit: Int = 4): List<Contact> {
    val typed = field.substringAfterLast(',').substringAfterLast(';').trim().lowercase()
    if (typed.isEmpty()) return emptyList()
    val entered = field.split(*SEPARATORS).map { it.trim().lowercase() }.toSet()
    return contacts.asSequence()
        .filter { it.address !in entered }
        .filter { contact ->
            contact.address.startsWith(typed) ||
                contact.name.lowercase().let { name -> name.startsWith(typed) || name.split(' ').any { it.startsWith(typed) } }
        }
        .take(limit)
        .toList()
}

/** [field] with the unfinished entry replaced by [address], ready for the next one. */
fun completeRecipient(field: String, address: String): String {
    val cut = field.lastIndexOfAny(SEPARATORS)
    val before = if (cut < 0) "" else field.substring(0, cut + 1) + " "
    return "$before$address, "
}
