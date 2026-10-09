package fixture

/**
 * Clean fixture for gate 14: banned words appear only in comments, identifiers, and template expressions, never in
 * literal text, so it must pass. A threat, a virus, an attack: comments are not user-facing.
 */
object ThreatModel {
    // The phone is safe? Comments are not checked.
    private val threat = 1
    private val attacked = true
    private val separator = '-'

    fun attackSurface(hacker: Int): String = "Level: $threat, next ${threat + hacker}, flag $attacked$separator"

    fun key(rule: String) = "appsec_${rule.lowercase()}_summary"

    const val SAFE_TEXT = "Secure Folder is checked separately; your safety comes first; unprotected antivirus spyglass"
}
