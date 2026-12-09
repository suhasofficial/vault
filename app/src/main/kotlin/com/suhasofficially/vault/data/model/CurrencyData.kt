package com.suhasofficially.vault.data.model

data class Currency(
    val code: String,      // USD, INR, EUR
    val name: String,      // US Dollar, Indian Rupee
    val symbol: String,    // $, ₹, €
    val flag: String       // 🇺🇸, 🇮🇳, 🇪🇺
)

object CurrencyData {
    val allCurrencies = listOf(
        // Major Currencies
        Currency("USD", "US Dollar", "$", "🇺🇸"),
        Currency("EUR", "Euro", "€", "🇪🇺"),
        Currency("GBP", "British Pound", "£", "🇬🇧"),
        Currency("INR", "Indian Rupee", "₹", "🇮🇳"),
        Currency("JPY", "Japanese Yen", "¥", "🇯🇵"),
        Currency("CNY", "Chinese Yuan", "¥", "🇨🇳"),
        Currency("AUD", "Australian Dollar", "A$", "🇦🇺"),
        Currency("CAD", "Canadian Dollar", "C$", "🇨🇦"),
        Currency("CHF", "Swiss Franc", "Fr", "🇨🇭"),
        Currency("HKD", "Hong Kong Dollar", "HK$", "🇭🇰"),
        Currency("SGD", "Singapore Dollar", "S$", "🇸🇬"),
        Currency("NZD", "New Zealand Dollar", "NZ$", "🇳🇿"),

        // Asian Currencies
        Currency("AED", "UAE Dirham", "د.إ", "🇦🇪"),
        Currency("AFN", "Afghan Afghani", "؋", "🇦🇫"),
        Currency("BDT", "Bangladeshi Taka", "৳", "🇧🇩"),
        Currency("BHD", "Bahraini Dinar", "BD", "🇧🇭"),
        Currency("BND", "Brunei Dollar", "B$", "🇧🇳"),
        Currency("BTN", "Bhutanese Ngultrum", "Nu", "🇧🇹"),
        Currency("IDR", "Indonesian Rupiah", "Rp", "🇮🇩"),
        Currency("ILS", "Israeli Shekel", "₪", "🇮🇱"),
        Currency("IQD", "Iraqi Dinar", "ع.د", "🇮🇶"),
        Currency("IRR", "Iranian Rial", "﷼", "🇮🇷"),
        Currency("JOD", "Jordanian Dinar", "JD", "🇯🇴"),
        Currency("KHR", "Cambodian Riel", "៛", "🇰🇭"),
        Currency("KRW", "South Korean Won", "₩", "🇰🇷"),
        Currency("KWD", "Kuwaiti Dinar", "KD", "🇰🇼"),
        Currency("KZT", "Kazakhstani Tenge", "₸", "🇰🇿"),
        Currency("LAK", "Lao Kip", "₭", "🇱🇦"),
        Currency("LBP", "Lebanese Pound", "ل.ل", "🇱🇧"),
        Currency("LKR", "Sri Lankan Rupee", "Rs", "🇱🇰"),
        Currency("MMK", "Myanmar Kyat", "K", "🇲🇲"),
        Currency("MNT", "Mongolian Tugrik", "₮", "🇲🇳"),
        Currency("MOP", "Macanese Pataca", "P", "🇲🇴"),
        Currency("MVR", "Maldivian Rufiyaa", "Rf", "🇲🇻"),
        Currency("MYR", "Malaysian Ringgit", "RM", "🇲🇾"),
        Currency("NPR", "Nepalese Rupee", "Rs", "🇳🇵"),
        Currency("OMR", "Omani Rial", "﷼", "🇴🇲"),
        Currency("PHP", "Philippine Peso", "₱", "🇵🇭"),
        Currency("PKR", "Pakistani Rupee", "Rs", "🇵🇰"),
        Currency("QAR", "Qatari Riyal", "﷼", "🇶🇦"),
        Currency("SAR", "Saudi Riyal", "﷼", "🇸🇦"),
        Currency("THB", "Thai Baht", "฿", "🇹🇭"),
        Currency("TRY", "Turkish Lira", "₺", "🇹🇷"),
        Currency("TWD", "Taiwan Dollar", "NT$", "🇹🇼"),
        Currency("UZS", "Uzbekistani Som", "лв", "🇺🇿"),
        Currency("VND", "Vietnamese Dong", "₫", "🇻🇳"),
        Currency("YER", "Yemeni Rial", "﷼", "🇾🇪"),

        // European Currencies
        Currency("ALL", "Albanian Lek", "L", "🇦🇱"),
        Currency("AMD", "Armenian Dram", "֏", "🇦🇲"),
        Currency("AZN", "Azerbaijani Manat", "₼", "🇦🇿"),
        Currency("BAM", "Bosnia Mark", "KM", "🇧🇦"),
        Currency("BGN", "Bulgarian Lev", "лв", "🇧🇬"),
        Currency("BYN", "Belarusian Ruble", "Br", "🇧🇾"),
        Currency("CZK", "Czech Koruna", "Kč", "🇨🇿"),
        Currency("DKK", "Danish Krone", "kr", "🇩🇰"),
        Currency("GEL", "Georgian Lari", "₾", "🇬🇪"),
        Currency("HRK", "Croatian Kuna", "kn", "🇭🇷"),
        Currency("HUF", "Hungarian Forint", "Ft", "🇭🇺"),
        Currency("ISK", "Icelandic Krona", "kr", "🇮🇸"),
        Currency("MDL", "Moldovan Leu", "L", "🇲🇩"),
        Currency("MKD", "Macedonian Denar", "ден", "🇲🇰"),
        Currency("NOK", "Norwegian Krone", "kr", "🇳🇴"),
        Currency("PLN", "Polish Zloty", "zł", "🇵🇱"),
        Currency("RON", "Romanian Leu", "lei", "🇷🇴"),
        Currency("RSD", "Serbian Dinar", "din", "🇷🇸"),
        Currency("RUB", "Russian Ruble", "₽", "🇷🇺"),
        Currency("SEK", "Swedish Krone", "kr", "🇸🇪"),
        Currency("UAH", "Ukrainian Hryvnia", "₴", "🇺🇦"),

        // African Currencies
        Currency("DZD", "Algerian Dinar", "دج", "🇩🇿"),
        Currency("EGP", "Egyptian Pound", "£", "🇪🇬"),
        Currency("ETB", "Ethiopian Birr", "Br", "🇪🇹"),
        Currency("GHS", "Ghanaian Cedi", "₵", "🇬🇭"),
        Currency("KES", "Kenyan Shilling", "KSh", "🇰🇪"),
        Currency("MAD", "Moroccan Dirham", "MAD", "🇲🇦"),
        Currency("NGN", "Nigerian Naira", "₦", "🇳🇬"),
        Currency("TZS", "Tanzanian Shilling", "TSh", "🇹🇿"),
        Currency("UGX", "Ugandan Shilling", "USh", "🇺🇬"),
        Currency("XAF", "CFA Franc BEAC", "Fr", "🇨🇲"),
        Currency("ZAR", "South African Rand", "R", "🇿🇦"),
        Currency("ZMW", "Zambian Kwacha", "ZK", "🇿🇲"),

        // Americas Currencies
        Currency("ARS", "Argentine Peso", "$", "🇦🇷"),
        Currency("BOB", "Bolivian Boliviano", "Bs", "🇧🇴"),
        Currency("BRL", "Brazilian Real", "R$", "🇧🇷"),
        Currency("CLP", "Chilean Peso", "$", "🇨🇱"),
        Currency("COP", "Colombian Peso", "$", "🇨🇴"),
        Currency("CRC", "Costa Rican Colon", "₡", "🇨🇷"),
        Currency("CUP", "Cuban Peso", "$", "🇨🇺"),
        Currency("DOP", "Dominican Peso", "RD$", "🇩🇴"),
        Currency("GTQ", "Guatemalan Quetzal", "Q", "🇬🇹"),
        Currency("HNL", "Honduran Lempira", "L", "🇭🇳"),
        Currency("JMD", "Jamaican Dollar", "J$", "🇯🇲"),
        Currency("MXN", "Mexican Peso", "$", "🇲🇽"),
        Currency("NIO", "Nicaraguan Cordoba", "C$", "🇳🇮"),
        Currency("PAB", "Panamanian Balboa", "B/.", "🇵🇦"),
        Currency("PEN", "Peruvian Sol", "S/", "🇵🇪"),
        Currency("PYG", "Paraguayan Guarani", "₲", "🇵🇾"),
        Currency("TTD", "T&T Dollar", "TT$", "🇹🇹"),
        Currency("UYU", "Uruguayan Peso", "\$U", "🇺🇾"),
        Currency("VES", "Venezuelan Bolivar", "Bs.S", "🇻🇪"),

        // Crypto (bonus)
        Currency("BTC", "Bitcoin", "₿", "🪙"),
        Currency("ETH", "Ethereum", "Ξ", "🪙")
    )

    val popularCurrencies = listOf("USD", "INR", "EUR", "GBP", "JPY", "CNY", "AUD", "CAD")
}
