package service

object Validation {
    fun validatePassword(password: String): String? {
        if (password.length < 6) return "Password must be at least 6 characters"
        if (!password.any { it.isUpperCase() }) return "Password must contain at least one uppercase letter"
        if (!password.any { it.isLowerCase() }) return "Password must contain at least one lowercase letter"
        if (!password.any { it.isDigit() }) return "Password must contain at least one number"
        return null
    }

    fun validateEmail(email: String): Boolean {
        val at = email.indexOf('@')
        return at > 0 && email.indexOf('.', at) > at + 1 && email.last() != '.'
    }
}
