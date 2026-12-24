package com.stative.mailbloom.data.repository

/** Anything that can take part in a conversation. */
interface Threadable {
    val accountId: String
    val messageIdHeader: String
    /** Space-separated ids of the messages this one answers, from `References`/`In-Reply-To`. */
    val referenceIds: String
}

/**
 * Groups messages into conversations by their `Message-ID`s and references — never by subject,
 * which would merge unrelated mail. The input order is kept: a conversation stands where its
 * first member stood, so a list sorted newest first stays that way.
 */
fun <T : Threadable> conversations(messages: List<T>): List<List<T>> {
    val parent = IntArray(messages.size) { it }
    fun root(index: Int): Int {
        var i = index
        while (parent[i] != i) {
            parent[i] = parent[parent[i]]
            i = parent[i]
        }
        return i
    }

    val owner = HashMap<String, Int>()
    messages.forEachIndexed { index, message ->
        val ids = message.referenceIds.split(' ') + message.messageIdHeader
        for (id in ids) {
            if (id.isBlank()) continue
            val other = owner.putIfAbsent("${message.accountId}\n$id", index) ?: continue
            val a = root(index)
            val b = root(other)
            // The earliest position leads, which keeps the order of the list.
            if (a != b) parent[maxOf(a, b)] = minOf(a, b)
        }
    }

    val groups = LinkedHashMap<Int, MutableList<T>>()
    messages.forEachIndexed { index, message -> groups.getOrPut(root(index)) { ArrayList(1) } += message }
    return groups.values.toList()
}
