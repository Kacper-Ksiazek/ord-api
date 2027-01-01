package com.ord.features.conversation.services

/**
 * Checks generated interlocutor names against recent ones (full name and surname).
 */
object AIInterlocutorNameValidator {
    private val titlePrefix = Regex("""^(?i)(dr|prof|mr|mrs|ms|miss)\.?\s+""")
    private val whitespace = Regex("""\s+""")

    fun isAcceptable(candidateName: String, recentNames: Collection<String>): Boolean {
        val normalizedCandidate = normalizeFullName(candidateName)
        if (normalizedCandidate.isBlank()) {
            return false
        }
        val candidateSurname = extractSurname(candidateName)

        recentNames.forEach { recent ->
            val normalizedRecent = normalizeFullName(recent)
            if (normalizedRecent.isNotBlank() && normalizedRecent == normalizedCandidate) {
                return false
            }
            val recentSurname = extractSurname(recent)
            if (
                candidateSurname != null &&
                recentSurname != null &&
                candidateSurname.equals(recentSurname, ignoreCase = true)
            ) {
                return false
            }
        }
        return true
    }

    fun normalizeFullName(name: String): String =
        name.trim()
            .replace(titlePrefix, "")
            .lowercase()
            .replace(whitespace, " ")

    fun extractSurname(name: String): String? {
        val withoutTitle = name.trim().replace(titlePrefix, "")
        val parts = withoutTitle.split(whitespace).filter { it.isNotBlank() }
        if (parts.size < 2) {
            return null
        }
        return parts.last()
    }
}