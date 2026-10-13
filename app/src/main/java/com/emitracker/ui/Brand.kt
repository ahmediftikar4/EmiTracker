package com.emitracker.ui

import androidx.compose.ui.graphics.Color

/**
 * Who makes the app: ifSite Consulting (https://ifsite.in). Wording and colours follow the company's
 * own site: the name is written "ifSite", the logo is slate text on a lime pill.
 */
object Brand {
    const val APP_NAME = "EMI Tracker"
    const val COMPANY = "ifSite"
    const val COMPANY_FULL = "ifSite Consulting"
    const val TAGLINE = "Web & App Development for Modern Businesses"
    const val ABOUT = "$APP_NAME is made by $COMPANY_FULL, a software development firm built for Indian " +
        "organizations and based in Assam, India. $COMPANY builds websites and apps that help organizations " +
        "attract customers, strengthen operations, and grow with confidence."
    /** The English site (the bare domain opens the Assamese version). */
    const val URL = "https://ifsite.in/en"
    const val DISPLAY_URL = "ifsite.in"
    const val EMAIL = "hello@ifsite.in"

    /** Logo pill colour (ifsite.in `--primary`). */
    val Lime = Color(0xFFCCFF00)

    /** Logo text colour. */
    val Slate = Color(0xFF364550)

    /** Site background (ifsite.in `--background`). */
    val Obsidian = Color(0xFF0C0C0C)
}
