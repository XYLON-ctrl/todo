package com.xylon.todo.core.auth.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CredentialsValidatorTest {

    @Test
    fun `accepts ordinary addresses`() {
        assertNull(CredentialsValidator.validateEmail("ada@example.com"))
        assertNull(CredentialsValidator.validateEmail("ada.lovelace+todo@mail.example.co.uk"))
        assertNull(CredentialsValidator.validateEmail("  ada@example.com  "))
    }

    @Test
    fun `rejects missing or malformed addresses`() {
        assertEquals(AuthErrorKeys.EMAIL_REQUIRED, CredentialsValidator.validateEmail("   "))
        assertEquals(AuthErrorKeys.EMAIL_INVALID, CredentialsValidator.validateEmail("ada"))
        assertEquals(AuthErrorKeys.EMAIL_INVALID, CredentialsValidator.validateEmail("ada@example"))
        assertEquals(AuthErrorKeys.EMAIL_INVALID, CredentialsValidator.validateEmail("ada@@example.com"))
        assertEquals(AuthErrorKeys.EMAIL_INVALID, CredentialsValidator.validateEmail("ada@example..com"))
        assertEquals(AuthErrorKeys.EMAIL_INVALID, CredentialsValidator.validateEmail("ada @example.com"))
        assertEquals(AuthErrorKeys.EMAIL_INVALID, CredentialsValidator.validateEmail("ada@-example.com"))
    }

    @Test
    fun `rejects an over-long local part`() {
        val localPart = "a".repeat(CredentialsValidator.MAX_EMAIL_LOCAL_PART_LENGTH + 1)

        assertEquals(AuthErrorKeys.EMAIL_INVALID, CredentialsValidator.validateEmail("$localPart@example.com"))
    }

    @Test
    fun `rejects an over-long address`() {
        val domain = "example.com"
        val localPart = "a".repeat(CredentialsValidator.MAX_EMAIL_LENGTH)

        assertEquals(AuthErrorKeys.EMAIL_INVALID, CredentialsValidator.validateEmail("$localPart@$domain"))
    }

    @Test
    fun `accepts a password at the minimum length`() {
        assertNull(CredentialsValidator.validatePassword("a".repeat(CredentialsValidator.MIN_PASSWORD_LENGTH)))
        assertNull(CredentialsValidator.validatePassword("correct horse battery staple"))
    }

    @Test
    fun `rejects blank and short passwords`() {
        assertEquals(AuthErrorKeys.PASSWORD_REQUIRED, CredentialsValidator.validatePassword(""))
        assertEquals(AuthErrorKeys.PASSWORD_REQUIRED, CredentialsValidator.validatePassword("          "))
        assertEquals(
            AuthErrorKeys.PASSWORD_TOO_SHORT,
            CredentialsValidator.validatePassword("a".repeat(CredentialsValidator.MIN_PASSWORD_LENGTH - 1)),
        )
    }

    @Test
    fun `enforces the bcrypt limit in bytes rather than characters`() {
        // "é" is two UTF-8 bytes, so 36 of them fill the 72-byte budget while staying short of
        // any character ceiling.
        val twoByteChars = "é".repeat(36)
        assertEquals(72, CredentialsValidator.utf8Length(twoByteChars))
        assertNull(CredentialsValidator.validatePassword(twoByteChars))

        val overLimit = "é".repeat(37)
        assertEquals(74, CredentialsValidator.utf8Length(overLimit))
        assertEquals(AuthErrorKeys.PASSWORD_TOO_LONG, CredentialsValidator.validatePassword(overLimit))
    }

    @Test
    fun `rejects passwords that exceed 72 bytes with astral characters`() {
        val emoji = "🔒" // four UTF-8 bytes
        assertEquals(72, CredentialsValidator.utf8Length(emoji.repeat(18)))
        assertNull(CredentialsValidator.validatePassword(emoji.repeat(18)))
        assertEquals(AuthErrorKeys.PASSWORD_TOO_LONG, CredentialsValidator.validatePassword(emoji.repeat(19)))
    }

    @Test
    fun `accepts a short password that is long in bytes`() {
        // 12 characters but 36 bytes: fine, the byte ceiling is the only upper bound.
        val mixed = "ñ".repeat(12)
        assertNull(CredentialsValidator.validatePassword(mixed))
        assertEquals(24, CredentialsValidator.utf8Length(mixed))
    }

    @Test
    fun `matches password confirmation`() {
        assertNull(CredentialsValidator.validatePasswordConfirmation("correct horse", "correct horse"))
        assertEquals(
            AuthErrorKeys.PASSWORD_MISMATCH,
            CredentialsValidator.validatePasswordConfirmation("correct horse", "correct horsE"),
        )
    }

    @Test
    fun `treats the display name as optional`() {
        assertNull(CredentialsValidator.validateDisplayName(null))
        assertNull(CredentialsValidator.validateDisplayName(""))
        assertNull(CredentialsValidator.validateDisplayName("   "))
        assertNull(CredentialsValidator.validateDisplayName("Ada"))
        assertEquals(
            AuthErrorKeys.DISPLAY_NAME_TOO_LONG,
            CredentialsValidator.validateDisplayName("a".repeat(CredentialsValidator.MAX_DISPLAY_NAME_LENGTH + 1)),
        )
        assertEquals(AuthErrorKeys.DISPLAY_NAME_INVALID, CredentialsValidator.validateDisplayName("Ada\u0000Lovelace"))
    }

    @Test
    fun `sign-in validation only reports what blocks the request`() {
        assertEquals(
            mapOf(AuthFields.EMAIL to AuthErrorKeys.EMAIL_INVALID),
            CredentialsValidator.validateSignIn("ada", "a-valid-password-1"),
        )
        assertEquals(
            emptyMap<String, String>(),
            CredentialsValidator.validateSignIn("ada@example.com", "a-valid-password-1"),
        )
        assertEquals(
            mapOf(AuthFields.PASSWORD to AuthErrorKeys.PASSWORD_REQUIRED),
            CredentialsValidator.validateSignIn("ada@example.com", ""),
        )
    }

    @Test
    fun `registration validation reports every failing field`() {
        val errors = CredentialsValidator.validateRegistration(
            email = "ada",
            password = "short",
            displayName = "a".repeat(CredentialsValidator.MAX_DISPLAY_NAME_LENGTH + 1),
        )

        assertEquals(
            mapOf(
                AuthFields.EMAIL to AuthErrorKeys.EMAIL_INVALID,
                AuthFields.PASSWORD to AuthErrorKeys.PASSWORD_TOO_SHORT,
                AuthFields.DISPLAY_NAME to AuthErrorKeys.DISPLAY_NAME_TOO_LONG,
            ),
            errors,
        )
    }
}
