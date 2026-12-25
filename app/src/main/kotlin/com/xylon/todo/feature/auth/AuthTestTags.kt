package com.xylon.todo.feature.auth

/** Stable handles for UI tests; text and semantics stay the primary way to query nodes. */
internal object AuthTestTags {
    const val LOGIN_EMAIL = "auth_login_email"
    const val LOGIN_PASSWORD = "auth_login_password"
    const val LOGIN_SUBMIT = "auth_login_submit"
    const val LOGIN_CREATE_ACCOUNT = "auth_login_create_account"

    const val REGISTER_EMAIL = "auth_register_email"
    const val REGISTER_PASSWORD = "auth_register_password"
    const val REGISTER_CONFIRM = "auth_register_confirm"
    const val REGISTER_DISPLAY_NAME = "auth_register_display_name"
    const val REGISTER_SUBMIT = "auth_register_submit"

    const val ACCOUNT_SIGN_OUT = "auth_account_sign_out"
    const val CATALOG_ENTRY = "debug_catalog_entry"
}
