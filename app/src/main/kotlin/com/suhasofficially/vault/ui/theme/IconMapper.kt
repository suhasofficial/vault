package com.suhasofficially.vault.ui.theme

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.graphics.vector.ImageVector

data class IconOption(
    val id: String,
    val icon: ImageVector,
    val name: String,
    val group: String
)

data class CategoryColorOption(
    val hex: String,
    val name: String
)

object IconMapper {
    val icons = listOf(
        // GROUP 1 — Subscriptions & Streaming
        IconOption("netflix", Icons.Default.PlayCircle, "Netflix", "Subscriptions & Streaming"),
        IconOption("spotify", Icons.Default.MusicNote, "Spotify", "Subscriptions & Streaming"),
        IconOption("youtube", Icons.Default.OndemandVideo, "YouTube", "Subscriptions & Streaming"),
        IconOption("appletv", Icons.Default.Subscriptions, "Apple TV", "Subscriptions & Streaming"),
        IconOption("playstore", Icons.Default.Cast, "Play Store", "Subscriptions & Streaming"),
        IconOption("twitch", Icons.Default.Radio, "Twitch", "Subscriptions & Streaming"),
        IconOption("patreon", Icons.Default.Favorite, "Patreon", "Subscriptions & Streaming"),
        IconOption("vimeo", Icons.Default.VideoLibrary, "Vimeo", "Subscriptions & Streaming"),
        IconOption("soundcloud", Icons.Default.AudioFile, "SoundCloud", "Subscriptions & Streaming"),
        IconOption("plex", Icons.Default.Dvr, "Plex", "Subscriptions & Streaming"),
        IconOption("hulu", Icons.Default.Tv, "Hulu", "Subscriptions & Streaming"),
        IconOption("disney", Icons.Default.MovieFilter, "Disney+", "Subscriptions & Streaming"),
        IconOption("amazon", Icons.Default.ShoppingBag, "Amazon Prime", "Subscriptions & Streaming"),
        IconOption("news", Icons.Default.Newspaper, "News", "Subscriptions & Streaming"),
        IconOption("gaming_sub", Icons.Default.Gamepad, "Gaming", "Subscriptions & Streaming"),
        IconOption("discord", Icons.AutoMirrored.Filled.Chat, "Discord", "Subscriptions & Streaming"),
        IconOption("podcast", Icons.Default.Podcasts, "Podcast", "Subscriptions & Streaming"),
        IconOption("medium", Icons.AutoMirrored.Filled.Article, "Medium", "Subscriptions & Streaming"),
        IconOption("vpn", Icons.Default.VpnLock, "VPN", "Subscriptions & Streaming"),

        // GROUP 2 — Bills & Utilities
        IconOption("water", Icons.Default.WaterDrop, "Water", "Bills & Utilities"),
        IconOption("electricity", Icons.Default.ElectricBolt, "Electricity", "Bills & Utilities"),
        IconOption("gas", Icons.Default.LocalFireDepartment, "Gas", "Bills & Utilities"),
        IconOption("lightbulb", Icons.Default.Lightbulb, "Light", "Bills & Utilities"),
        IconOption("phone", Icons.Default.Phone, "Phone", "Bills & Utilities"),
        IconOption("wifi", Icons.Default.Wifi, "WiFi", "Bills & Utilities"),
        IconOption("creditcard", Icons.Default.CreditCard, "Credit Card", "Bills & Utilities"),
        IconOption("camera", Icons.Default.CameraAlt, "Camera", "Bills & Utilities"),
        IconOption("home", Icons.Default.Home, "Home", "Bills & Utilities"),
        IconOption("internet", Icons.Default.Router, "Internet", "Bills & Utilities"),
        IconOption("trash", Icons.Default.Delete, "Trash", "Bills & Utilities"),
        IconOption("rent", Icons.Default.Key, "Rent", "Bills & Utilities"),
        IconOption("maintenance", Icons.Default.Handyman, "Maintenance", "Bills & Utilities"),
        IconOption("cleaning", Icons.Default.CleaningServices, "Cleaning", "Bills & Utilities"),
        IconOption("security", Icons.Default.Security, "Security", "Bills & Utilities"),
        IconOption("heating", Icons.Default.Thermostat, "Heating", "Bills & Utilities"),
        IconOption("solar", Icons.Default.SolarPower, "Solar", "Bills & Utilities"),
        IconOption("domain", Icons.Default.Dns, "Domain/Hosting", "Bills & Utilities"),
        IconOption("pest_control", Icons.Default.PestControl, "Pest Control", "Bills & Utilities"),
        IconOption("fire", Icons.Default.FireTruck, "Fire Safety", "Bills & Utilities"),

        // GROUP 3 — Groceries & Food
        IconOption("apple", Icons.Default.LocalDining, "Groceries", "Groceries & Food"),
        IconOption("fastfood", Icons.Default.Fastfood, "Fast Food", "Groceries & Food"),
        IconOption("cart", Icons.Default.ShoppingCart, "Supermarket", "Groceries & Food"),
        IconOption("basket", Icons.Default.ShoppingBasket, "Groceries", "Groceries & Food"),
        IconOption("store", Icons.Default.Storefront, "Store", "Groceries & Food"),
        IconOption("coffee", Icons.Default.Coffee, "Coffee", "Groceries & Food"),
        IconOption("tea", Icons.Default.EmojiFoodBeverage, "Tea", "Groceries & Food"),
        IconOption("drinks", Icons.Default.LocalDrink, "Drinks", "Groceries & Food"),
        IconOption("bottle", Icons.Default.WineBar, "Bar & Wine", "Groceries & Food"),
        IconOption("restaurant", Icons.Default.Restaurant, "Restaurant", "Groceries & Food"),
        IconOption("dining", Icons.Default.DinnerDining, "Dining", "Groceries & Food"),
        IconOption("pizza", Icons.Default.LocalPizza, "Pizza", "Groceries & Food"),
        IconOption("bakery", Icons.Default.BakeryDining, "Bakery", "Groceries & Food"),
        IconOption("egg", Icons.Default.Egg, "Eggs", "Groceries & Food"),
        IconOption("icecream", Icons.Default.Icecream, "Ice Cream", "Groceries & Food"),
        IconOption("liquor", Icons.Default.Liquor, "Liquor", "Groceries & Food"),
        IconOption("takeout", Icons.Default.TakeoutDining, "Takeout", "Groceries & Food"),
        IconOption("cake", Icons.Default.Cake, "Cake", "Groceries & Food"),
        IconOption("breakfast", Icons.Default.BreakfastDining, "Breakfast", "Groceries & Food"),
        IconOption("lunch", Icons.Default.LunchDining, "Lunch", "Groceries & Food"),
        IconOption("kitchen", Icons.Default.Kitchen, "Kitchen", "Groceries & Food"),
        IconOption("egg_alt", Icons.Default.EggAlt, "Dairy", "Groceries & Food"),
        IconOption("delivery", Icons.Default.DeliveryDining, "Food Delivery", "Groceries & Food"),

        // GROUP 4 — Shopping & Fashion
        IconOption("bag", Icons.Default.ShoppingBag, "Shopping Bag", "Shopping & Fashion"),
        IconOption("discount", Icons.Default.LocalOffer, "Discount", "Shopping & Fashion"),
        IconOption("tshirt", Icons.Default.Checkroom, "T-Shirt", "Shopping & Fashion"),
        IconOption("shoes", Icons.Default.DirectionsRun, "Shoes", "Shopping & Fashion"),
        IconOption("watch", Icons.Default.Watch, "Watch", "Shopping & Fashion"),
        IconOption("wallet", Icons.Default.AccountBalanceWallet, "Wallet", "Shopping & Fashion"),
        IconOption("medical", Icons.Default.MedicalServices, "Medical", "Shopping & Fashion"),
        IconOption("giftbag", Icons.Default.CardGiftcard, "Gift Bag", "Shopping & Fashion"),
        IconOption("gift", Icons.Default.Redeem, "Gift", "Shopping & Fashion"),
        IconOption("furniture", Icons.Default.Chair, "Furniture", "Shopping & Fashion"),
        IconOption("electronics", Icons.Default.Devices, "Electronics", "Shopping & Fashion"),
        IconOption("beauty", Icons.Default.Brush, "Beauty", "Shopping & Fashion"),
        IconOption("jewelry", Icons.Default.Diamond, "Jewelry", "Shopping & Fashion"),
        IconOption("toys", Icons.Default.Toys, "Toys", "Shopping & Fashion"),
        IconOption("perfume", Icons.Default.Spa, "Perfume", "Shopping & Fashion"),
        IconOption("style", Icons.Default.Style, "Fashion", "Shopping & Fashion"),

        // GROUP 5 — Transport & Travel
        IconOption("car", Icons.Default.DirectionsCar, "Car", "Transport & Travel"),
        IconOption("bus", Icons.Default.DirectionsBus, "Bus", "Transport & Travel"),
        IconOption("train", Icons.Default.Train, "Train", "Transport & Travel"),
        IconOption("tram", Icons.Default.Tram, "Tram", "Transport & Travel"),
        IconOption("flight", Icons.Default.Flight, "Flight", "Transport & Travel"),
        IconOption("taxi", Icons.Default.LocalTaxi, "Taxi", "Transport & Travel"),
        IconOption("bicycle", Icons.Default.DirectionsBike, "Bicycle", "Transport & Travel"),
        IconOption("boat", Icons.Default.DirectionsBoat, "Boat", "Transport & Travel"),
        IconOption("map", Icons.Default.Map, "Map", "Transport & Travel"),
        IconOption("compass", Icons.Default.Explore, "Compass", "Transport & Travel"),
        IconOption("beach", Icons.Default.BeachAccess, "Beach", "Transport & Travel"),
        IconOption("umbrella", Icons.Default.Umbrella, "Umbrella", "Transport & Travel"),
        IconOption("gas_station", Icons.Default.LocalGasStation, "Gas", "Transport & Travel"),
        IconOption("parking", Icons.Default.LocalParking, "Parking", "Transport & Travel"),
        IconOption("toll", Icons.Default.Toll, "Toll", "Transport & Travel"),
        IconOption("car_repair", Icons.Default.CarRepair, "Car Repair", "Transport & Travel"),
        IconOption("hotel", Icons.Default.Hotel, "Hotel", "Transport & Travel"),
        IconOption("ev_station", Icons.Default.EvStation, "EV Charging", "Transport & Travel"),
        IconOption("commute", Icons.Default.Commute, "Commute", "Transport & Travel"),
        IconOption("luggage", Icons.Default.Luggage, "Luggage", "Transport & Travel"),

        // GROUP 6 — Health & Fitness
        IconOption("heart", Icons.Default.Favorite, "Heart", "Health & Fitness"),
        IconOption("health_pulse", Icons.Default.MonitorHeart, "Health", "Health & Fitness"),
        IconOption("fitness", Icons.Default.FitnessCenter, "Fitness", "Health & Fitness"),
        IconOption("yoga", Icons.Default.SelfImprovement, "Yoga", "Health & Fitness"),
        IconOption("sports", Icons.Default.SportsSoccer, "Sports", "Health & Fitness"),
        IconOption("swimming", Icons.Default.Pool, "Swimming", "Health & Fitness"),
        IconOption("hospital", Icons.Default.LocalHospital, "Hospital", "Health & Fitness"),
        IconOption("medicine", Icons.Default.Medication, "Medicine", "Health & Fitness"),
        IconOption("spa", Icons.Default.Spa, "Spa", "Health & Fitness"),
        IconOption("pharmacy", Icons.Default.LocalPharmacy, "Pharmacy", "Health & Fitness"),
        IconOption("dentist", Icons.Default.MedicalInformation, "Dentist", "Health & Fitness"),
        IconOption("vision", Icons.Default.Visibility, "Vision", "Health & Fitness"),
        IconOption("mental_health", Icons.Default.Psychology, "Mental Health", "Health & Fitness"),
        IconOption("blood", Icons.Default.Bloodtype, "Blood", "Health & Fitness"),
        IconOption("running", Icons.Default.DirectionsRun, "Running", "Health & Fitness"),
        IconOption("hiking", Icons.Default.Hiking, "Hiking", "Health & Fitness"),
        IconOption("cycling", Icons.Default.DirectionsBike, "Cycling", "Health & Fitness"),
        IconOption("therapy", Icons.Default.Hearing, "Therapy", "Health & Fitness"),

        // GROUP 7 — Finance & Money
        IconOption("salary", Icons.Default.Work, "Salary", "Finance & Money"),
        IconOption("savings", Icons.Default.Savings, "Savings", "Finance & Money"),
        IconOption("investment", Icons.Default.TrendingUp, "Investment", "Finance & Money"),
        IconOption("bank", Icons.Default.AccountBalance, "Bank", "Finance & Money"),
        IconOption("piggybank", Icons.Default.Savings, "Piggy Bank", "Finance & Money"),
        IconOption("money", Icons.Default.AttachMoney, "Money", "Finance & Money"),
        IconOption("coins", Icons.Default.MonetizationOn, "Coins", "Finance & Money"),
        IconOption("chart", Icons.Default.BarChart, "Chart", "Finance & Money"),
        IconOption("tax", Icons.Default.Receipt, "Tax", "Finance & Money"),
        IconOption("insurance", Icons.Default.Security, "Insurance", "Finance & Money"),
        IconOption("transfer", Icons.Default.SwapHoriz, "Transfer", "Finance & Money"),
        IconOption("crypto", Icons.Default.CurrencyBitcoin, "Crypto", "Finance & Money"),
        IconOption("loan", Icons.Default.RealEstateAgent, "Loan", "Finance & Money"),
        IconOption("stocks", Icons.Default.ShowChart, "Stocks", "Finance & Money"),
        IconOption("wallet_alt", Icons.Default.Wallet, "Wallet", "Finance & Money"),
        IconOption("receipt", Icons.Default.ReceiptLong, "Receipt", "Finance & Money"),
        IconOption("price_check", Icons.Default.PriceCheck, "Price Check", "Finance & Money"),
        IconOption("account_balance", Icons.Default.AccountBalance, "Account", "Finance & Money"),
        IconOption("request_quote", Icons.Default.RequestQuote, "Quote", "Finance & Money"),
        IconOption("calculate", Icons.Default.Calculate, "Calculate", "Finance & Money"),

        // GROUP 8 — Entertainment
        IconOption("game", Icons.Default.SportsEsports, "Game", "Entertainment"),
        IconOption("movie", Icons.Default.Movie, "Movie", "Entertainment"),
        IconOption("music", Icons.Default.MusicNote, "Music", "Entertainment"),
        IconOption("book", Icons.Default.MenuBook, "Book", "Entertainment"),
        IconOption("art", Icons.Default.Palette, "Art", "Entertainment"),
        IconOption("sports_stadium", Icons.Default.Stadium, "Sports", "Entertainment"),
        IconOption("ticket", Icons.Default.ConfirmationNumber, "Ticket", "Entertainment"),
        IconOption("party", Icons.Default.Celebration, "Party", "Entertainment"),
        IconOption("theater", Icons.Default.TheaterComedy, "Theater", "Entertainment"),
        IconOption("museum", Icons.Default.Museum, "Museum", "Entertainment"),
        IconOption("casino", Icons.Default.Casino, "Casino", "Entertainment"),
        IconOption("piano", Icons.Default.Piano, "Piano", "Entertainment"),
        IconOption("brush", Icons.Default.Brush, "Painting", "Entertainment"),
        IconOption("camera_alt_ent", Icons.Default.Camera, "Photography", "Entertainment"),

        // GROUP 9 — Education
        IconOption("school", Icons.Default.School, "School", "Education"),
        IconOption("graduation", Icons.Default.EmojiEvents, "Graduation", "Education"),
        IconOption("edu_book", Icons.Default.Book, "Book", "Education"),
        IconOption("pencil", Icons.Default.Edit, "Pencil", "Education"),
        IconOption("science", Icons.Default.Science, "Science", "Education"),
        IconOption("language", Icons.Default.Language, "Language", "Education"),
        IconOption("library", Icons.Default.LocalLibrary, "Library", "Education"),
        IconOption("online_course", Icons.Default.Computer, "Online Course", "Education"),
        IconOption("translate", Icons.Default.Translate, "Translate", "Education"),
        IconOption("calculator_edu", Icons.Default.Calculate, "Calculator", "Education"),
        IconOption("draw", Icons.Default.Draw, "Design", "Education"),

        // GROUP 10 — Personal Care
        IconOption("self_care", Icons.Default.SelfImprovement, "Self Care", "Personal Care"),
        IconOption("haircut", Icons.Default.ContentCut, "Haircut", "Personal Care"),
        IconOption("beauty_alt", Icons.Default.Face, "Beauty", "Personal Care"),
        IconOption("laundry", Icons.Default.LocalLaundryService, "Laundry", "Personal Care"),
        IconOption("tooth", Icons.Default.MedicalInformation, "Tooth", "Personal Care"),
        IconOption("shower", Icons.Default.Shower, "Shower", "Personal Care"),
        IconOption("hot_tub", Icons.Default.HotTub, "Relaxation", "Personal Care"),

        // GROUP 11 — Others
        IconOption("others_gift", Icons.Default.CardGiftcard, "Gift", "Others"),
        IconOption("family", Icons.Default.FamilyRestroom, "Family", "Others"),
        IconOption("pet", Icons.Default.Pets, "Pet", "Others"),
        IconOption("baby", Icons.Default.ChildCare, "Baby", "Others"),
        IconOption("repair", Icons.Default.Build, "Repair", "Others"),
        IconOption("charity", Icons.Default.VolunteerActivism, "Charity", "Others"),
        IconOption("person", Icons.Default.Person, "Person", "Others"),
        IconOption("handshake", Icons.Default.Handshake, "Handshake", "Others"),
        IconOption("miscellaneous", Icons.Default.Category, "Miscellaneous", "Others"),
        IconOption("target", Icons.Default.TrackChanges, "Target", "Others"),
        IconOption("laptop", Icons.Default.Laptop, "Laptop", "Others"),
        IconOption("phone_mobile", Icons.Default.Smartphone, "Mobile", "Others"),
        IconOption("ring", Icons.Default.Diamond, "Ring", "Others"),
        IconOption("travel", Icons.Default.TravelExplore, "Travel", "Others"),
        IconOption("globe", Icons.Default.Public, "Globe", "Others"),
        IconOption("camera_alt_others", Icons.Default.PhotoCamera, "Camera", "Others"),
        IconOption("videocam", Icons.Default.Videocam, "Video", "Others"),
        IconOption("mic", Icons.Default.Mic, "Mic", "Others"),
        IconOption("print", Icons.Default.Print, "Print", "Others"),
        IconOption("storage", Icons.Default.Storage, "Storage", "Others"),
        IconOption("cloud", Icons.Default.Cloud, "Cloud", "Others"),
        IconOption("key", Icons.Default.Key, "Key", "Others"),
        IconOption("mail", Icons.Default.Mail, "Mail", "Others"),
        IconOption("earth", Icons.Default.Public, "Earth", "Others"),
        IconOption("lock", Icons.Default.Lock, "Security", "Others"),
        IconOption("support", Icons.Default.SupportAgent, "Support", "Others"),
    )

    val categoryColorPalette: List<CategoryColorOption> = listOf(
        CategoryColorOption("#F44336", "Red"),
        CategoryColorOption("#E91E63", "Pink"),
        CategoryColorOption("#9C27B0", "Purple"),
        CategoryColorOption("#673AB7", "Deep Purple"),
        CategoryColorOption("#2196F3", "Blue"),
        CategoryColorOption("#03A9F4", "Light Blue"),
        CategoryColorOption("#00BCD4", "Cyan"),
        CategoryColorOption("#009688", "Teal"),
        CategoryColorOption("#4CAF50", "Green"),
        CategoryColorOption("#8BC34A", "Light Green"),
        CategoryColorOption("#CDDC39", "Lime"),
        CategoryColorOption("#FFEB3B", "Yellow"),
        CategoryColorOption("#FFC107", "Amber"),
        CategoryColorOption("#FF9800", "Orange"),
        CategoryColorOption("#FF5722", "Deep Orange"),
        CategoryColorOption("#795548", "Brown"),
        CategoryColorOption("#9E9E9E", "Grey"),
        CategoryColorOption("#607D8B", "Blue Grey"),
        CategoryColorOption("#C6FF00", "Vault Lime"),
        CategoryColorOption("#E0E0E0", "Silver")
    )

    val mostUsedCategoryIcons: List<IconOption> by lazy {
        val curatedIds = listOf(
            // Page 1: Food, Shopping & Health (matches reference layout)
            "coffee" to "Coffee",
            "tea" to "Tea",
            "fastfood" to "Fast Food",
            "dining" to "Dining",
            "drinks" to "Drinks",
            "bottle" to "Bar & Wine",
            "basket" to "Groceries",
            "cart" to "Supermarket",
            "bag" to "Shopping",
            "store" to "Store",
            "pharmacy" to "Pharmacy",
            "health_pulse" to "Health",

            // Page 2: Transport, Travel, Home & Bills
            "car" to "Car",
            "gas_station" to "Fuel",
            "bus" to "Transit",
            "taxi" to "Taxi",
            "flight" to "Flight",
            "hotel" to "Hotel",
            "home" to "Home",
            "rent" to "Rent",
            "electricity" to "Electric",
            "water" to "Water",
            "wifi" to "Internet",
            "phone" to "Phone",

            // Page 3: Finance, Income & Work
            "salary" to "Salary",
            "money" to "Cash",
            "bank" to "Bank",
            "creditcard" to "Card",
            "savings" to "Savings",
            "investment" to "Invest",
            "laptop" to "Freelance",
            "receipt" to "Bills",
            "tax" to "Tax",
            "crypto" to "Crypto",
            "transfer" to "Transfer",
            "coins" to "Bonus",

            // Page 4: Lifestyle, Entertainment & Personal
            "fitness" to "Gym",
            "movie" to "Movies",
            "music" to "Music",
            "game" to "Gaming",
            "school" to "Education",
            "book" to "Books",
            "gift" to "Gifts",
            "pet" to "Pets",
            "family" to "Family",
            "haircut" to "Personal",
            "repair" to "Repair",
            "miscellaneous" to "Other"
        )
        curatedIds.mapNotNull { (id, label) ->
            icons.find { it.id == id }?.copy(name = label)
        }
    }

    fun getCategoryColorName(hex: String): String {
        return categoryColorPalette.find { it.hex.equals(hex, ignoreCase = true) }?.name ?: "Custom"
    }

    fun getIconOptionById(id: String): IconOption? {
        return mostUsedCategoryIcons.find { it.id == id } ?: icons.find { it.id == id }
    }

    fun getIconById(id: String): ImageVector {
        return icons.find { it.id == id }?.icon ?: Icons.Default.Category
    }

    fun getAllIconGroups(): Map<String, List<IconOption>> {
        return icons.groupBy { it.group }
    }

    fun getDefaultCategoryIcon(): ImageVector {
        return Icons.Default.Category
    }

    fun getDefaultAccountIcon(): ImageVector {
        return Icons.Default.AccountBalance
    }
}
