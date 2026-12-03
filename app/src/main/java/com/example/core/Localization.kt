package com.example.core

import java.text.NumberFormat
import java.util.Locale

data class RfStrings(
    val languageCode: String,
    val appTitle: String,
    val welcomeHeadline: String,
    val welcomeSubhead: String,
    val signInWithGoogle: String,
    val navExplore: String,
    val navOrders: String,
    val navAiHelp: String,
    val navProfile: String,
    val navDashboard: String,
    val navMenu: String,
    val navOps: String,
    val navPos: String,
    val navAdmin: String,
    val workspaceCustomer: String,
    val workspaceOwner: String,
    val workspacePos: String,
    val workspaceAdmin: String,
    val searchDishesHint: String,
    val checkout: String,
    val placeOrder: String,
    val askAiSupport: String,
    val send: String,
    val languageLabel: String,
    val darkModeLabel: String,
    val signOut: String
)

fun stringsFor(languageCode: String): RfStrings {
    return if (languageCode == "ur") {
        RfStrings(
            languageCode = "ur",
            appTitle = "ریسٹورنٹ فلو",
            welcomeHeadline = "ہر ذائقہ، ایک جدید پلیٹ فارم",
            welcomeSubhead = "آرڈرنگ، لائیو پی او ایس، اور اے آئی کسٹمر سپورٹ ایک ساتھ۔",
            signInWithGoogle = "گوگل کے ساتھ سائن ان کریں",
            navExplore = "تلاش",
            navOrders = "آرڈرز",
            navAiHelp = "اے آئی مدد",
            navProfile = "پروفائل",
            navDashboard = "ڈیش بورڈ",
            navMenu = "مینو",
            navOps = "آپریشنز",
            navPos = "پی او ایس",
            navAdmin = "ایڈمن",
            workspaceCustomer = "کسٹمر",
            workspaceOwner = "مالک",
            workspacePos = "پی او ایس",
            workspaceAdmin = "سپرایڈمن",
            searchDishesHint = "ریسٹورنٹ یا پکوان تلاش کریں...",
            checkout = "چیک آؤٹ",
            placeOrder = "آرڈر دیں",
            askAiSupport = "سوال پوچھیں یا رائے دیں...",
            send = "بھیجیں",
            languageLabel = "زبان (EN / اردو)",
            darkModeLabel = "ڈارک تھیم",
            signOut = "سائن آؤٹ"
        )
    } else {
        RfStrings(
            languageCode = "en",
            appTitle = "RestaurantFlow",
            welcomeHeadline = "Culinary Commerce, Unified.",
            welcomeSubhead = "Multi-tenant dining, live POS billing, and Gemini AI guest care.",
            signInWithGoogle = "Sign in with Google",
            navExplore = "Explore",
            navOrders = "Orders",
            navAiHelp = "AI Help",
            navProfile = "Profile",
            navDashboard = "Dashboard",
            navMenu = "Menu",
            navOps = "Ops",
            navPos = "POS",
            navAdmin = "Admin",
            workspaceCustomer = "Customer",
            workspaceOwner = "Owner",
            workspacePos = "POS",
            workspaceAdmin = "Super Admin",
            searchDishesHint = "Search restaurants or signature dishes...",
            checkout = "Checkout",
            placeOrder = "Place Order",
            askAiSupport = "Ask AI support or share dining feedback...",
            send = "Send",
            languageLabel = "Language (EN / اردو)",
            darkModeLabel = "Dark Theme",
            signOut = "Sign Out"
        )
    }
}

fun formatPkr(amount: Double): String {
    val formatter = NumberFormat.getNumberInstance(Locale.US).apply {
        maximumFractionDigits = 0
    }
    return "Rs. ${formatter.format(amount.toLong())}"
}

fun formatPkrLong(amount: Long): String {
    val formatter = NumberFormat.getNumberInstance(Locale.US)
    return "Rs. ${formatter.format(amount)}"
}
