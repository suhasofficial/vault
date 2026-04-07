package com.suhasofficially.vault.ui.theme

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.graphics.vector.ImageVector

data class IconOption(
    val id: String,
    val icon: ImageVector,
    val name: String,
    val group: String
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
        IconOption("patreon", Icons.Default.Cast, "Patreon", "Subscriptions & Streaming"),
        IconOption("vimeo", Icons.Default.OndemandVideo, "Vimeo", "Subscriptions & Streaming"),
        IconOption("soundcloud", Icons.Default.MusicNote, "SoundCloud", "Subscriptions & Streaming"),
        IconOption("plex", Icons.Default.Cast, "Plex", "Subscriptions & Streaming"),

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

        // GROUP 3 — Groceries & Food
        IconOption("apple", Icons.Default.LocalDining, "Groceries", "Groceries & Food"),
        IconOption("fastfood", Icons.Default.Fastfood, "Fast Food", "Groceries & Food"),
        IconOption("cart", Icons.Default.ShoppingCart, "Shopping Cart", "Groceries & Food"),
        IconOption("basket", Icons.Default.ShoppingBasket, "Basket", "Groceries & Food"),
        IconOption("store", Icons.Default.Store, "Store", "Groceries & Food"),
        IconOption("coffee", Icons.Default.Coffee, "Coffee", "Groceries & Food"),
        IconOption("bottle", Icons.Default.LocalBar, "Bar", "Groceries & Food"),
        IconOption("restaurant", Icons.Default.Restaurant, "Restaurant", "Groceries & Food"),
        IconOption("dining", Icons.Default.DinnerDining, "Dining", "Groceries & Food"),
        IconOption("pizza", Icons.Default.LocalPizza, "Pizza", "Groceries & Food"),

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

        // GROUP 6 — Health & Fitness
        IconOption("heart", Icons.Default.Favorite, "Heart", "Health & Fitness"),
        IconOption("fitness", Icons.Default.FitnessCenter, "Fitness", "Health & Fitness"),
        IconOption("yoga", Icons.Default.SelfImprovement, "Yoga", "Health & Fitness"),
        IconOption("sports", Icons.Default.SportsSoccer, "Sports", "Health & Fitness"),
        IconOption("swimming", Icons.Default.Pool, "Swimming", "Health & Fitness"),
        IconOption("hospital", Icons.Default.LocalHospital, "Hospital", "Health & Fitness"),
        IconOption("medicine", Icons.Default.Medication, "Medicine", "Health & Fitness"),
        IconOption("spa", Icons.Default.Spa, "Spa", "Health & Fitness"),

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

        // GROUP 8 — Entertainment
        IconOption("game", Icons.Default.SportsEsports, "Game", "Entertainment"),
        IconOption("movie", Icons.Default.Movie, "Movie", "Entertainment"),
        IconOption("music", Icons.Default.MusicNote, "Music", "Entertainment"),
        IconOption("book", Icons.Default.MenuBook, "Book", "Entertainment"),
        IconOption("art", Icons.Default.Palette, "Art", "Entertainment"),
        IconOption("sports_stadium", Icons.Default.Stadium, "Sports", "Entertainment"),
        IconOption("ticket", Icons.Default.ConfirmationNumber, "Ticket", "Entertainment"),
        IconOption("party", Icons.Default.Celebration, "Party", "Entertainment"),

        // GROUP 9 — Education
        IconOption("school", Icons.Default.School, "School", "Education"),
        IconOption("graduation", Icons.Default.EmojiEvents, "Graduation", "Education"),
        IconOption("edu_book", Icons.Default.Book, "Book", "Education"),
        IconOption("pencil", Icons.Default.Edit, "Pencil", "Education"),
        IconOption("science", Icons.Default.Science, "Science", "Education"),
        IconOption("language", Icons.Default.Language, "Language", "Education"),

        // GROUP 10 — Others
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
    )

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
