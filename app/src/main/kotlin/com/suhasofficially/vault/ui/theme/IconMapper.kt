package com.suhasofficially.vault.ui.theme

import com.suhasofficially.vault.R
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.graphics.vector.ImageVector

data class IconOption(
    val id: String,
    private val fallback: () -> ImageVector,
    @androidx.annotation.StringRes val name: Int,
    @androidx.annotation.StringRes val group: Int
) {
    // Material icon getters cache the vector. Defer invoking them until this icon is visible.
    val icon: ImageVector get() = Services.art[id]?.vector ?: fallback()
}

data class CategoryColorOption(
    val hex: String,
    val name: String
)

object IconMapper {
    val icons = listOf(
        IconOption("recurring_plan", { Icons.Default.Autorenew }, R.string.recurring_appbar_title, R.string.catalogue_group_subscriptions),
        IconOption("primevideo", { Icons.Default.Subscriptions }, R.string.service_primevideo, R.string.plan_services),
        IconOption("youtubemusic", { Icons.Default.Subscriptions }, R.string.service_youtubemusic, R.string.plan_services),
        IconOption("jio", { Icons.Default.Subscriptions }, R.string.service_jio, R.string.plan_services),
        IconOption("uber", { Icons.Default.Subscriptions }, R.string.service_uber, R.string.plan_services),
        IconOption("zomato", { Icons.Default.Subscriptions }, R.string.service_zomato, R.string.plan_services),
        IconOption("swiggy", { Icons.Default.Subscriptions }, R.string.service_swiggy, R.string.plan_services),
        IconOption("github", { Icons.Default.Subscriptions }, R.string.service_github, R.string.plan_services),
        IconOption("dropbox", { Icons.Default.Subscriptions }, R.string.service_dropbox, R.string.plan_services),
        IconOption("crunchyroll", { Icons.Default.Subscriptions }, R.string.service_crunchyroll, R.string.plan_services),
        IconOption("hbo", { Icons.Default.Subscriptions }, R.string.service_hbo, R.string.plan_services),
        IconOption("paramountplus", { Icons.Default.Subscriptions }, R.string.service_paramountplus, R.string.plan_services),
        IconOption("adobecreativecloud", { Icons.Default.Subscriptions }, R.string.service_adobecreativecloud, R.string.plan_services),
        IconOption("steam", { Icons.Default.Subscriptions }, R.string.service_steam, R.string.plan_services),
        IconOption("playstation", { Icons.Default.Subscriptions }, R.string.service_playstation, R.string.plan_services),
        IconOption("zoom", { Icons.Default.Subscriptions }, R.string.service_zoom, R.string.plan_services),
        IconOption("notion", { Icons.Default.Subscriptions }, R.string.service_notion, R.string.plan_services),
        IconOption("slack", { Icons.Default.Subscriptions }, R.string.service_slack, R.string.plan_services),
        IconOption("canva", { Icons.Default.Subscriptions }, R.string.service_canva, R.string.plan_services),
        IconOption("grammarly", { Icons.Default.Subscriptions }, R.string.service_grammarly, R.string.plan_services),
        IconOption("duolingo", { Icons.Default.Subscriptions }, R.string.service_duolingo, R.string.plan_services),
        IconOption("telegram", { Icons.Default.Subscriptions }, R.string.service_telegram, R.string.plan_services),
        IconOption("extra_youtube_premium", { Icons.Default.SmartDisplay }, R.string.catalogue_icon_youtube_premium, R.string.catalogue_group_subscriptions),
        IconOption("extra_google_one", { Icons.Default.CloudQueue }, R.string.catalogue_icon_google_one, R.string.catalogue_group_subscriptions),
        IconOption("extra_icloud", { Icons.Default.Cloud }, R.string.catalogue_icon_icloud, R.string.catalogue_group_subscriptions),
        IconOption("extra_microsoft_365", { Icons.Default.Workspaces }, R.string.catalogue_icon_microsoft_365, R.string.catalogue_group_subscriptions),
        IconOption("extra_internet_subscription", { Icons.Default.Router }, R.string.catalogue_icon_internet_subscription, R.string.catalogue_group_subscriptions),
        IconOption("extra_mobile_recharge", { Icons.Default.PhoneAndroid }, R.string.catalogue_icon_mobile_recharge, R.string.catalogue_group_subscriptions),
        IconOption("extra_gym_membership", { Icons.Default.FitnessCenter }, R.string.catalogue_icon_gym_membership, R.string.catalogue_group_subscriptions),
        IconOption("extra_audible", { Icons.Default.Headphones }, R.string.catalogue_icon_audible, R.string.catalogue_group_subscriptions),
        IconOption("extra_apple_music", { Icons.Default.LibraryMusic }, R.string.catalogue_icon_apple_music, R.string.catalogue_group_subscriptions),
        IconOption("extra_cloud_storage", { Icons.Default.CloudUpload }, R.string.catalogue_icon_cloud_storage, R.string.catalogue_group_subscriptions),
        IconOption("extra_news_membership", { Icons.Default.Newspaper }, R.string.catalogue_icon_news_membership, R.string.catalogue_group_subscriptions),
        IconOption("extra_streaming_tv", { Icons.Default.CastConnected }, R.string.catalogue_icon_streaming_tv, R.string.catalogue_group_subscriptions),
        IconOption("extra_vpn_service", { Icons.Default.VpnLock }, R.string.catalogue_icon_vpn_service, R.string.catalogue_group_subscriptions),
        IconOption("extra_meal_delivery", { Icons.Default.DeliveryDining }, R.string.catalogue_icon_meal_delivery, R.string.catalogue_group_food_and_shopping),
        IconOption("extra_takeaway", { Icons.Default.TakeoutDining }, R.string.catalogue_icon_takeaway, R.string.catalogue_group_food_and_shopping),
        IconOption("extra_coffee_beans", { Icons.Default.Coffee }, R.string.catalogue_icon_coffee_beans, R.string.catalogue_group_food_and_shopping),
        IconOption("extra_fruit_and_groceries", { Icons.Default.LocalGroceryStore }, R.string.catalogue_icon_fruit_and_groceries, R.string.catalogue_group_food_and_shopping),
        IconOption("extra_market", { Icons.Default.Storefront }, R.string.catalogue_icon_market, R.string.catalogue_group_food_and_shopping),
        IconOption("extra_dinner", { Icons.Default.DinnerDining }, R.string.catalogue_icon_dinner, R.string.catalogue_group_food_and_shopping),
        IconOption("extra_baby_care", { Icons.Default.ChildCare }, R.string.catalogue_icon_baby_care, R.string.catalogue_group_food_and_shopping),
        IconOption("extra_clothing", { Icons.Default.Checkroom }, R.string.catalogue_icon_clothing, R.string.catalogue_group_food_and_shopping),
        IconOption("extra_jewellery", { Icons.Default.Diamond }, R.string.catalogue_icon_jewellery, R.string.catalogue_group_food_and_shopping),
        IconOption("extra_gift_cards", { Icons.Default.CardGiftcard }, R.string.catalogue_icon_gift_cards, R.string.catalogue_group_food_and_shopping),
        IconOption("extra_metro_pass", { Icons.Default.Subway }, R.string.catalogue_icon_metro_pass, R.string.catalogue_group_transport_and_travel),
        IconOption("extra_electric_charging", { Icons.Default.EvStation }, R.string.catalogue_icon_electric_charging, R.string.catalogue_group_transport_and_travel),
        IconOption("extra_scooter", { Icons.Default.ElectricScooter }, R.string.catalogue_icon_scooter, R.string.catalogue_group_transport_and_travel),
        IconOption("extra_car_hire", { Icons.Default.CarRental }, R.string.catalogue_icon_car_hire, R.string.catalogue_group_transport_and_travel),
        IconOption("extra_bike_rental", { Icons.Default.PedalBike }, R.string.catalogue_icon_bike_rental, R.string.catalogue_group_transport_and_travel),
        IconOption("extra_bus_pass", { Icons.Default.DepartureBoard }, R.string.catalogue_icon_bus_pass, R.string.catalogue_group_transport_and_travel),
        IconOption("extra_rail_tickets", { Icons.Default.ConfirmationNumber }, R.string.catalogue_icon_rail_tickets, R.string.catalogue_group_transport_and_travel),
        IconOption("extra_road_tolls", { Icons.Default.Toll }, R.string.catalogue_icon_road_tolls, R.string.catalogue_group_transport_and_travel),
        IconOption("extra_camping", { Icons.Default.Forest }, R.string.catalogue_icon_camping, R.string.catalogue_group_transport_and_travel),
        IconOption("extra_passport", { Icons.Default.Badge }, R.string.catalogue_icon_passport, R.string.catalogue_group_transport_and_travel),
        IconOption("extra_electricity_bill", { Icons.Default.Bolt }, R.string.catalogue_icon_electricity_bill, R.string.catalogue_group_home_and_utilities),
        IconOption("extra_water_bill", { Icons.Default.WaterDrop }, R.string.catalogue_icon_water_bill, R.string.catalogue_group_home_and_utilities),
        IconOption("extra_property_maintenance", { Icons.Default.HomeRepairService }, R.string.catalogue_icon_property_maintenance, R.string.catalogue_group_home_and_utilities),
        IconOption("extra_domestic_help", { Icons.Default.CleaningServices }, R.string.catalogue_icon_domestic_help, R.string.catalogue_group_home_and_utilities),
        IconOption("extra_internet_bill", { Icons.Default.Wifi }, R.string.catalogue_icon_internet_bill, R.string.catalogue_group_home_and_utilities),
        IconOption("extra_gas_supply", { Icons.Default.GasMeter }, R.string.catalogue_icon_gas_supply, R.string.catalogue_group_home_and_utilities),
        IconOption("extra_renovation", { Icons.Default.Construction }, R.string.catalogue_icon_renovation, R.string.catalogue_group_home_and_utilities),
        IconOption("extra_veterinary_care", { Icons.Default.Pets }, R.string.catalogue_icon_veterinary_care, R.string.catalogue_group_health_education_and_pets),
        IconOption("extra_dog_food", { Icons.Default.Pets }, R.string.catalogue_icon_dog_food, R.string.catalogue_group_health_education_and_pets),
        IconOption("extra_pet_grooming", { Icons.Default.ContentCut }, R.string.catalogue_icon_pet_grooming, R.string.catalogue_group_health_education_and_pets),
        IconOption("extra_dental_care", { Icons.Default.MedicalServices }, R.string.catalogue_icon_dental_care, R.string.catalogue_group_health_education_and_pets),
        IconOption("extra_lab_tests", { Icons.Default.Biotech }, R.string.catalogue_icon_lab_tests, R.string.catalogue_group_health_education_and_pets),
        IconOption("extra_mental_health", { Icons.Default.Psychology }, R.string.catalogue_icon_mental_health, R.string.catalogue_group_health_education_and_pets),
        IconOption("extra_first_aid", { Icons.Default.Healing }, R.string.catalogue_icon_first_aid, R.string.catalogue_group_health_education_and_pets),
        IconOption("extra_eye_care", { Icons.Default.Visibility }, R.string.catalogue_icon_eye_care, R.string.catalogue_group_health_education_and_pets),
        IconOption("extra_prescriptions", { Icons.Default.Medication }, R.string.catalogue_icon_prescriptions, R.string.catalogue_group_health_education_and_pets),
        IconOption("extra_school_fees", { Icons.Default.School }, R.string.catalogue_icon_school_fees, R.string.catalogue_group_health_education_and_pets),
        IconOption("extra_online_class", { Icons.Default.CastForEducation }, R.string.catalogue_icon_online_class, R.string.catalogue_group_health_education_and_pets),
        IconOption("extra_tuition", { Icons.Default.Class }, R.string.catalogue_icon_tuition, R.string.catalogue_group_health_education_and_pets),
        IconOption("extra_exams", { Icons.Default.Quiz }, R.string.catalogue_icon_exams, R.string.catalogue_group_health_education_and_pets),
        IconOption("extra_childcare", { Icons.Default.ChildFriendly }, R.string.catalogue_icon_childcare, R.string.catalogue_group_health_education_and_pets),
        IconOption("extra_dividend", { Icons.Default.AccountBalance }, R.string.catalogue_icon_dividend, R.string.catalogue_group_income_and_finance),
        IconOption("extra_freelance_work", { Icons.Default.Computer }, R.string.catalogue_icon_freelance_work, R.string.catalogue_group_income_and_finance),
        IconOption("extra_pension", { Icons.Default.Elderly }, R.string.catalogue_icon_pension, R.string.catalogue_group_income_and_finance),
        IconOption("extra_rental_income", { Icons.Default.RealEstateAgent }, R.string.catalogue_icon_rental_income, R.string.catalogue_group_income_and_finance),
        IconOption("extra_cashback", { Icons.Default.Redeem }, R.string.catalogue_icon_cashback, R.string.catalogue_group_income_and_finance),
        IconOption("extra_pay_rise", { Icons.Default.TrendingUp }, R.string.catalogue_icon_pay_rise, R.string.catalogue_group_income_and_finance),
        IconOption("extra_commission", { Icons.Default.Handshake }, R.string.catalogue_icon_commission, R.string.catalogue_group_income_and_finance),
        IconOption("extra_part_time_work", { Icons.Default.WorkHistory }, R.string.catalogue_icon_part_time_work, R.string.catalogue_group_income_and_finance),
        IconOption("extra_bonus_payment", { Icons.Default.WorkspacePremium }, R.string.catalogue_icon_bonus_payment, R.string.catalogue_group_income_and_finance),
        IconOption("extra_scholarship", { Icons.Default.School }, R.string.catalogue_icon_scholarship, R.string.catalogue_group_income_and_finance),
        IconOption("extra_royalty", { Icons.Default.MusicNote }, R.string.catalogue_icon_royalty, R.string.catalogue_group_income_and_finance),
        IconOption("extra_tax_refund", { Icons.Default.Receipt }, R.string.catalogue_icon_tax_refund, R.string.catalogue_group_income_and_finance),
        IconOption("extra_credit_card_payment", { Icons.Default.CreditCard }, R.string.catalogue_icon_credit_card_payment, R.string.catalogue_group_income_and_finance),
        IconOption("extra_bank_charges", { Icons.Default.PriceChange }, R.string.catalogue_icon_bank_charges, R.string.catalogue_group_income_and_finance),
        IconOption("extra_loan_instalment", { Icons.Default.Payments }, R.string.catalogue_icon_loan_instalment, R.string.catalogue_group_income_and_finance),
        IconOption("extra_reimbursement", { Icons.Default.RequestQuote }, R.string.catalogue_icon_reimbursement, R.string.catalogue_group_income_and_finance),
        IconOption("extra_board_games", { Icons.Default.Casino }, R.string.catalogue_icon_board_games, R.string.catalogue_group_entertainment),
        IconOption("extra_cinema_tickets", { Icons.Default.Theaters }, R.string.catalogue_icon_cinema_tickets, R.string.catalogue_group_entertainment),
        IconOption("extra_concerts", { Icons.Default.Festival }, R.string.catalogue_icon_concerts, R.string.catalogue_group_entertainment),
        IconOption("extra_art_supplies", { Icons.Default.Palette }, R.string.catalogue_icon_art_supplies, R.string.catalogue_group_entertainment),
        IconOption("extra_tennis", { Icons.Default.SportsTennis }, R.string.catalogue_icon_tennis, R.string.catalogue_group_entertainment),
        IconOption("extra_football", { Icons.Default.SportsSoccer }, R.string.catalogue_icon_football, R.string.catalogue_group_entertainment),
        IconOption("extra_video_games", { Icons.Default.SportsEsports }, R.string.catalogue_icon_video_games, R.string.catalogue_group_entertainment),
        // GROUP 1 — Subscriptions & Streaming
        IconOption("netflix", { Icons.Default.PlayCircle }, R.string.catalogue_icon_netflix, R.string.catalogue_group_subscriptions_streaming),
        IconOption("spotify", { Icons.Default.MusicNote }, R.string.catalogue_icon_spotify, R.string.catalogue_group_subscriptions_streaming),
        IconOption("youtube", { Icons.Default.OndemandVideo }, R.string.catalogue_icon_youtube, R.string.catalogue_group_subscriptions_streaming),
        IconOption("appletv", { Icons.Default.Subscriptions }, R.string.catalogue_icon_apple_tv, R.string.catalogue_group_subscriptions_streaming),
        IconOption("playstore", { Icons.Default.Cast }, R.string.catalogue_icon_play_store, R.string.catalogue_group_subscriptions_streaming),
        IconOption("twitch", { Icons.Default.Radio }, R.string.catalogue_icon_twitch, R.string.catalogue_group_subscriptions_streaming),
        IconOption("patreon", { Icons.Default.Favorite }, R.string.catalogue_icon_patreon, R.string.catalogue_group_subscriptions_streaming),
        IconOption("vimeo", { Icons.Default.VideoLibrary }, R.string.catalogue_icon_vimeo, R.string.catalogue_group_subscriptions_streaming),
        IconOption("soundcloud", { Icons.Default.AudioFile }, R.string.catalogue_icon_soundcloud, R.string.catalogue_group_subscriptions_streaming),
        IconOption("plex", { Icons.Default.Dvr }, R.string.catalogue_icon_plex, R.string.catalogue_group_subscriptions_streaming),
        IconOption("hulu", { Icons.Default.Tv }, R.string.catalogue_icon_hulu, R.string.catalogue_group_subscriptions_streaming),
        IconOption("disney", { Icons.Default.MovieFilter }, R.string.catalogue_icon_disney, R.string.catalogue_group_subscriptions_streaming),
        IconOption("amazon", { Icons.Default.ShoppingBag }, R.string.catalogue_icon_amazon_prime, R.string.catalogue_group_subscriptions_streaming),
        IconOption("news", { Icons.Default.Newspaper }, R.string.catalogue_icon_news, R.string.catalogue_group_subscriptions_streaming),
        IconOption("gaming_sub", { Icons.Default.Gamepad }, R.string.catalogue_icon_gaming, R.string.catalogue_group_subscriptions_streaming),
        IconOption("discord", { Icons.AutoMirrored.Filled.Chat }, R.string.catalogue_icon_discord, R.string.catalogue_group_subscriptions_streaming),
        IconOption("podcast", { Icons.Default.Podcasts }, R.string.catalogue_icon_podcast, R.string.catalogue_group_subscriptions_streaming),
        IconOption("medium", { Icons.AutoMirrored.Filled.Article }, R.string.catalogue_icon_medium, R.string.catalogue_group_subscriptions_streaming),
        IconOption("vpn", { Icons.Default.VpnLock }, R.string.catalogue_icon_vpn, R.string.catalogue_group_subscriptions_streaming),

        // GROUP 2 — Bills & Utilities
        IconOption("water", { Icons.Default.WaterDrop }, R.string.catalogue_icon_water, R.string.catalogue_group_bills_utilities),
        IconOption("electricity", { Icons.Default.ElectricBolt }, R.string.catalogue_icon_electricity, R.string.catalogue_group_bills_utilities),
        IconOption("gas", { Icons.Default.LocalFireDepartment }, R.string.catalogue_icon_gas, R.string.catalogue_group_bills_utilities),
        IconOption("lightbulb", { Icons.Default.Lightbulb }, R.string.catalogue_icon_light, R.string.catalogue_group_bills_utilities),
        IconOption("phone", { Icons.Default.Phone }, R.string.catalogue_icon_phone, R.string.catalogue_group_bills_utilities),
        IconOption("wifi", { Icons.Default.Wifi }, R.string.catalogue_icon_wifi, R.string.catalogue_group_bills_utilities),
        IconOption("creditcard", { Icons.Default.CreditCard }, R.string.catalogue_icon_credit_card, R.string.catalogue_group_bills_utilities),
        IconOption("camera", { Icons.Default.CameraAlt }, R.string.catalogue_icon_camera, R.string.catalogue_group_bills_utilities),
        IconOption("home", { Icons.Default.Home }, R.string.catalogue_icon_home, R.string.catalogue_group_bills_utilities),
        IconOption("internet", { Icons.Default.Router }, R.string.catalogue_icon_internet, R.string.catalogue_group_bills_utilities),
        IconOption("trash", { Icons.Default.Delete }, R.string.catalogue_icon_trash, R.string.catalogue_group_bills_utilities),
        IconOption("rent", { Icons.Default.Key }, R.string.catalogue_icon_rent, R.string.catalogue_group_bills_utilities),
        IconOption("maintenance", { Icons.Default.Handyman }, R.string.catalogue_icon_maintenance, R.string.catalogue_group_bills_utilities),
        IconOption("cleaning", { Icons.Default.CleaningServices }, R.string.catalogue_icon_cleaning, R.string.catalogue_group_bills_utilities),
        IconOption("security", { Icons.Default.Security }, R.string.catalogue_icon_security, R.string.catalogue_group_bills_utilities),
        IconOption("heating", { Icons.Default.Thermostat }, R.string.catalogue_icon_heating, R.string.catalogue_group_bills_utilities),
        IconOption("solar", { Icons.Default.SolarPower }, R.string.catalogue_icon_solar, R.string.catalogue_group_bills_utilities),
        IconOption("domain", { Icons.Default.Dns }, R.string.catalogue_icon_domain_hosting, R.string.catalogue_group_bills_utilities),
        IconOption("pest_control", { Icons.Default.PestControl }, R.string.catalogue_icon_pest_control, R.string.catalogue_group_bills_utilities),
        IconOption("fire", { Icons.Default.FireTruck }, R.string.catalogue_icon_fire_safety, R.string.catalogue_group_bills_utilities),

        // GROUP 3 — Groceries & Food
        IconOption("apple", { Icons.Default.LocalDining }, R.string.catalogue_icon_groceries, R.string.catalogue_group_groceries_food),
        IconOption("fastfood", { Icons.Default.Fastfood }, R.string.catalogue_icon_fast_food, R.string.catalogue_group_groceries_food),
        IconOption("cart", { Icons.Default.ShoppingCart }, R.string.catalogue_icon_supermarket, R.string.catalogue_group_groceries_food),
        IconOption("basket", { Icons.Default.ShoppingBasket }, R.string.catalogue_icon_groceries, R.string.catalogue_group_groceries_food),
        IconOption("store", { Icons.Default.Storefront }, R.string.catalogue_icon_store, R.string.catalogue_group_groceries_food),
        IconOption("coffee", { Icons.Default.Coffee }, R.string.catalogue_icon_coffee, R.string.catalogue_group_groceries_food),
        IconOption("tea", { Icons.Default.EmojiFoodBeverage }, R.string.catalogue_icon_tea, R.string.catalogue_group_groceries_food),
        IconOption("drinks", { Icons.Default.LocalDrink }, R.string.catalogue_icon_drinks, R.string.catalogue_group_groceries_food),
        IconOption("bottle", { Icons.Default.WineBar }, R.string.catalogue_icon_bar_wine, R.string.catalogue_group_groceries_food),
        IconOption("restaurant", { Icons.Default.Restaurant }, R.string.catalogue_icon_restaurant, R.string.catalogue_group_groceries_food),
        IconOption("dining", { Icons.Default.DinnerDining }, R.string.catalogue_icon_dining, R.string.catalogue_group_groceries_food),
        IconOption("pizza", { Icons.Default.LocalPizza }, R.string.catalogue_icon_pizza, R.string.catalogue_group_groceries_food),
        IconOption("bakery", { Icons.Default.BakeryDining }, R.string.catalogue_icon_bakery, R.string.catalogue_group_groceries_food),
        IconOption("egg", { Icons.Default.Egg }, R.string.catalogue_icon_eggs, R.string.catalogue_group_groceries_food),
        IconOption("icecream", { Icons.Default.Icecream }, R.string.catalogue_icon_ice_cream, R.string.catalogue_group_groceries_food),
        IconOption("liquor", { Icons.Default.Liquor }, R.string.catalogue_icon_liquor, R.string.catalogue_group_groceries_food),
        IconOption("takeout", { Icons.Default.TakeoutDining }, R.string.catalogue_icon_takeout, R.string.catalogue_group_groceries_food),
        IconOption("cake", { Icons.Default.Cake }, R.string.catalogue_icon_cake, R.string.catalogue_group_groceries_food),
        IconOption("breakfast", { Icons.Default.BreakfastDining }, R.string.catalogue_icon_breakfast, R.string.catalogue_group_groceries_food),
        IconOption("lunch", { Icons.Default.LunchDining }, R.string.catalogue_icon_lunch, R.string.catalogue_group_groceries_food),
        IconOption("kitchen", { Icons.Default.Kitchen }, R.string.catalogue_icon_kitchen, R.string.catalogue_group_groceries_food),
        IconOption("egg_alt", { Icons.Default.EggAlt }, R.string.catalogue_icon_dairy, R.string.catalogue_group_groceries_food),
        IconOption("delivery", { Icons.Default.DeliveryDining }, R.string.catalogue_icon_food_delivery, R.string.catalogue_group_groceries_food),

        // GROUP 4 — Shopping & Fashion
        IconOption("bag", { Icons.Default.ShoppingBag }, R.string.catalogue_icon_shopping_bag, R.string.catalogue_group_shopping_fashion),
        IconOption("discount", { Icons.Default.LocalOffer }, R.string.catalogue_icon_discount, R.string.catalogue_group_shopping_fashion),
        IconOption("tshirt", { Icons.Default.Checkroom }, R.string.catalogue_icon_t_shirt, R.string.catalogue_group_shopping_fashion),
        IconOption("shoes", { Icons.Default.DirectionsRun }, R.string.catalogue_icon_shoes, R.string.catalogue_group_shopping_fashion),
        IconOption("watch", { Icons.Default.Watch }, R.string.catalogue_icon_watch, R.string.catalogue_group_shopping_fashion),
        IconOption("wallet", { Icons.Default.AccountBalanceWallet }, R.string.catalogue_icon_wallet, R.string.catalogue_group_shopping_fashion),
        IconOption("medical", { Icons.Default.MedicalServices }, R.string.catalogue_icon_medical, R.string.catalogue_group_shopping_fashion),
        IconOption("giftbag", { Icons.Default.CardGiftcard }, R.string.catalogue_icon_gift_bag, R.string.catalogue_group_shopping_fashion),
        IconOption("gift", { Icons.Default.Redeem }, R.string.catalogue_icon_gift, R.string.catalogue_group_shopping_fashion),
        IconOption("furniture", { Icons.Default.Chair }, R.string.catalogue_icon_furniture, R.string.catalogue_group_shopping_fashion),
        IconOption("electronics", { Icons.Default.Devices }, R.string.catalogue_icon_electronics, R.string.catalogue_group_shopping_fashion),
        IconOption("beauty", { Icons.Default.Brush }, R.string.catalogue_icon_beauty, R.string.catalogue_group_shopping_fashion),
        IconOption("jewelry", { Icons.Default.Diamond }, R.string.catalogue_icon_jewelry, R.string.catalogue_group_shopping_fashion),
        IconOption("toys", { Icons.Default.Toys }, R.string.catalogue_icon_toys, R.string.catalogue_group_shopping_fashion),
        IconOption("perfume", { Icons.Default.Spa }, R.string.catalogue_icon_perfume, R.string.catalogue_group_shopping_fashion),
        IconOption("style", { Icons.Default.Style }, R.string.catalogue_icon_fashion, R.string.catalogue_group_shopping_fashion),

        // GROUP 5 — Transport & Travel
        IconOption("car", { Icons.Default.DirectionsCar }, R.string.catalogue_icon_car, R.string.catalogue_group_transport_travel),
        IconOption("bus", { Icons.Default.DirectionsBus }, R.string.catalogue_icon_bus, R.string.catalogue_group_transport_travel),
        IconOption("train", { Icons.Default.Train }, R.string.catalogue_icon_train, R.string.catalogue_group_transport_travel),
        IconOption("tram", { Icons.Default.Tram }, R.string.catalogue_icon_tram, R.string.catalogue_group_transport_travel),
        IconOption("flight", { Icons.Default.Flight }, R.string.catalogue_icon_flight, R.string.catalogue_group_transport_travel),
        IconOption("taxi", { Icons.Default.LocalTaxi }, R.string.catalogue_icon_taxi, R.string.catalogue_group_transport_travel),
        IconOption("bicycle", { Icons.Default.DirectionsBike }, R.string.catalogue_icon_bicycle, R.string.catalogue_group_transport_travel),
        IconOption("boat", { Icons.Default.DirectionsBoat }, R.string.catalogue_icon_boat, R.string.catalogue_group_transport_travel),
        IconOption("map", { Icons.Default.Map }, R.string.catalogue_icon_map, R.string.catalogue_group_transport_travel),
        IconOption("compass", { Icons.Default.Explore }, R.string.catalogue_icon_compass, R.string.catalogue_group_transport_travel),
        IconOption("beach", { Icons.Default.BeachAccess }, R.string.catalogue_icon_beach, R.string.catalogue_group_transport_travel),
        IconOption("umbrella", { Icons.Default.Umbrella }, R.string.catalogue_icon_umbrella, R.string.catalogue_group_transport_travel),
        IconOption("gas_station", { Icons.Default.LocalGasStation }, R.string.catalogue_icon_gas, R.string.catalogue_group_transport_travel),
        IconOption("parking", { Icons.Default.LocalParking }, R.string.catalogue_icon_parking, R.string.catalogue_group_transport_travel),
        IconOption("toll", { Icons.Default.Toll }, R.string.catalogue_icon_toll, R.string.catalogue_group_transport_travel),
        IconOption("car_repair", { Icons.Default.CarRepair }, R.string.catalogue_icon_car_repair, R.string.catalogue_group_transport_travel),
        IconOption("hotel", { Icons.Default.Hotel }, R.string.catalogue_icon_hotel, R.string.catalogue_group_transport_travel),
        IconOption("ev_station", { Icons.Default.EvStation }, R.string.catalogue_icon_ev_charging, R.string.catalogue_group_transport_travel),
        IconOption("commute", { Icons.Default.Commute }, R.string.catalogue_icon_commute, R.string.catalogue_group_transport_travel),
        IconOption("luggage", { Icons.Default.Luggage }, R.string.catalogue_icon_luggage, R.string.catalogue_group_transport_travel),

        // GROUP 6 — Health & Fitness
        IconOption("heart", { Icons.Default.Favorite }, R.string.catalogue_icon_heart, R.string.catalogue_group_health_fitness),
        IconOption("health_pulse", { Icons.Default.MonitorHeart }, R.string.catalogue_icon_health, R.string.catalogue_group_health_fitness),
        IconOption("fitness", { Icons.Default.FitnessCenter }, R.string.catalogue_icon_fitness, R.string.catalogue_group_health_fitness),
        IconOption("yoga", { Icons.Default.SelfImprovement }, R.string.catalogue_icon_yoga, R.string.catalogue_group_health_fitness),
        IconOption("sports", { Icons.Default.SportsSoccer }, R.string.catalogue_icon_sports, R.string.catalogue_group_health_fitness),
        IconOption("swimming", { Icons.Default.Pool }, R.string.catalogue_icon_swimming, R.string.catalogue_group_health_fitness),
        IconOption("hospital", { Icons.Default.LocalHospital }, R.string.catalogue_icon_hospital, R.string.catalogue_group_health_fitness),
        IconOption("medicine", { Icons.Default.Medication }, R.string.catalogue_icon_medicine, R.string.catalogue_group_health_fitness),
        IconOption("spa", { Icons.Default.Spa }, R.string.catalogue_icon_spa, R.string.catalogue_group_health_fitness),
        IconOption("pharmacy", { Icons.Default.LocalPharmacy }, R.string.catalogue_icon_pharmacy, R.string.catalogue_group_health_fitness),
        IconOption("dentist", { Icons.Default.MedicalInformation }, R.string.catalogue_icon_dentist, R.string.catalogue_group_health_fitness),
        IconOption("vision", { Icons.Default.Visibility }, R.string.catalogue_icon_vision, R.string.catalogue_group_health_fitness),
        IconOption("mental_health", { Icons.Default.Psychology }, R.string.catalogue_icon_mental_health_alt, R.string.catalogue_group_health_fitness),
        IconOption("blood", { Icons.Default.Bloodtype }, R.string.catalogue_icon_blood, R.string.catalogue_group_health_fitness),
        IconOption("running", { Icons.Default.DirectionsRun }, R.string.catalogue_icon_running, R.string.catalogue_group_health_fitness),
        IconOption("hiking", { Icons.Default.Hiking }, R.string.catalogue_icon_hiking, R.string.catalogue_group_health_fitness),
        IconOption("cycling", { Icons.Default.DirectionsBike }, R.string.catalogue_icon_cycling, R.string.catalogue_group_health_fitness),
        IconOption("therapy", { Icons.Default.Hearing }, R.string.catalogue_icon_therapy, R.string.catalogue_group_health_fitness),

        // GROUP 7 — Finance & Money
        IconOption("salary", { Icons.Default.Work }, R.string.catalogue_icon_salary, R.string.catalogue_group_finance_money),
        IconOption("savings", { Icons.Default.Savings }, R.string.catalogue_icon_savings, R.string.catalogue_group_finance_money),
        IconOption("investment", { Icons.Default.TrendingUp }, R.string.catalogue_icon_investment, R.string.catalogue_group_finance_money),
        IconOption("bank", { Icons.Default.AccountBalance }, R.string.catalogue_icon_bank, R.string.catalogue_group_finance_money),
        IconOption("piggybank", { Icons.Default.Savings }, R.string.catalogue_icon_piggy_bank, R.string.catalogue_group_finance_money),
        IconOption("money", { Icons.Default.AttachMoney }, R.string.catalogue_icon_money, R.string.catalogue_group_finance_money),
        IconOption("coins", { Icons.Default.MonetizationOn }, R.string.catalogue_icon_coins, R.string.catalogue_group_finance_money),
        IconOption("chart", { Icons.Default.BarChart }, R.string.catalogue_icon_chart, R.string.catalogue_group_finance_money),
        IconOption("tax", { Icons.Default.Receipt }, R.string.catalogue_icon_tax, R.string.catalogue_group_finance_money),
        IconOption("insurance", { Icons.Default.Security }, R.string.catalogue_icon_insurance, R.string.catalogue_group_finance_money),
        IconOption("transfer", { Icons.Default.SwapHoriz }, R.string.catalogue_icon_transfer, R.string.catalogue_group_finance_money),
        IconOption("crypto", { Icons.Default.CurrencyBitcoin }, R.string.catalogue_icon_crypto, R.string.catalogue_group_finance_money),
        IconOption("loan", { Icons.Default.RealEstateAgent }, R.string.catalogue_icon_loan, R.string.catalogue_group_finance_money),
        IconOption("stocks", { Icons.Default.ShowChart }, R.string.catalogue_icon_stocks, R.string.catalogue_group_finance_money),
        IconOption("wallet_alt", { Icons.Default.Wallet }, R.string.catalogue_icon_wallet, R.string.catalogue_group_finance_money),
        IconOption("receipt", { Icons.Default.ReceiptLong }, R.string.catalogue_icon_receipt, R.string.catalogue_group_finance_money),
        IconOption("price_check", { Icons.Default.PriceCheck }, R.string.catalogue_icon_price_check, R.string.catalogue_group_finance_money),
        IconOption("account_balance", { Icons.Default.AccountBalance }, R.string.catalogue_icon_account, R.string.catalogue_group_finance_money),
        IconOption("request_quote", { Icons.Default.RequestQuote }, R.string.catalogue_icon_quote, R.string.catalogue_group_finance_money),
        IconOption("calculate", { Icons.Default.Calculate }, R.string.catalogue_icon_calculate, R.string.catalogue_group_finance_money),

        // GROUP 8 — Entertainment
        IconOption("game", { Icons.Default.SportsEsports }, R.string.catalogue_icon_game, R.string.catalogue_group_entertainment),
        IconOption("movie", { Icons.Default.Movie }, R.string.catalogue_icon_movie, R.string.catalogue_group_entertainment),
        IconOption("music", { Icons.Default.MusicNote }, R.string.catalogue_icon_music, R.string.catalogue_group_entertainment),
        IconOption("book", { Icons.Default.MenuBook }, R.string.catalogue_icon_book, R.string.catalogue_group_entertainment),
        IconOption("art", { Icons.Default.Palette }, R.string.catalogue_icon_art, R.string.catalogue_group_entertainment),
        IconOption("sports_stadium", { Icons.Default.Stadium }, R.string.catalogue_icon_sports, R.string.catalogue_group_entertainment),
        IconOption("ticket", { Icons.Default.ConfirmationNumber }, R.string.catalogue_icon_ticket, R.string.catalogue_group_entertainment),
        IconOption("party", { Icons.Default.Celebration }, R.string.catalogue_icon_party, R.string.catalogue_group_entertainment),
        IconOption("theater", { Icons.Default.TheaterComedy }, R.string.catalogue_icon_theater, R.string.catalogue_group_entertainment),
        IconOption("museum", { Icons.Default.Museum }, R.string.catalogue_icon_museum, R.string.catalogue_group_entertainment),
        IconOption("casino", { Icons.Default.Casino }, R.string.catalogue_icon_casino, R.string.catalogue_group_entertainment),
        IconOption("piano", { Icons.Default.Piano }, R.string.catalogue_icon_piano, R.string.catalogue_group_entertainment),
        IconOption("brush", { Icons.Default.Brush }, R.string.catalogue_icon_painting, R.string.catalogue_group_entertainment),
        IconOption("camera_alt_ent", { Icons.Default.Camera }, R.string.catalogue_icon_photography, R.string.catalogue_group_entertainment),

        // GROUP 9 — Education
        IconOption("school", { Icons.Default.School }, R.string.catalogue_icon_school, R.string.catalogue_group_education),
        IconOption("graduation", { Icons.Default.EmojiEvents }, R.string.catalogue_icon_graduation, R.string.catalogue_group_education),
        IconOption("edu_book", { Icons.Default.Book }, R.string.catalogue_icon_book, R.string.catalogue_group_education),
        IconOption("pencil", { Icons.Default.Edit }, R.string.catalogue_icon_pencil, R.string.catalogue_group_education),
        IconOption("science", { Icons.Default.Science }, R.string.catalogue_icon_science, R.string.catalogue_group_education),
        IconOption("language", { Icons.Default.Language }, R.string.catalogue_icon_language, R.string.catalogue_group_education),
        IconOption("library", { Icons.Default.LocalLibrary }, R.string.catalogue_icon_library, R.string.catalogue_group_education),
        IconOption("online_course", { Icons.Default.Computer }, R.string.catalogue_icon_online_course, R.string.catalogue_group_education),
        IconOption("translate", { Icons.Default.Translate }, R.string.catalogue_icon_translate, R.string.catalogue_group_education),
        IconOption("calculator_edu", { Icons.Default.Calculate }, R.string.catalogue_icon_calculator, R.string.catalogue_group_education),
        IconOption("draw", { Icons.Default.Draw }, R.string.catalogue_icon_design, R.string.catalogue_group_education),

        // GROUP 10 — Personal Care
        IconOption("self_care", { Icons.Default.SelfImprovement }, R.string.catalogue_icon_self_care, R.string.catalogue_group_personal_care),
        IconOption("haircut", { Icons.Default.ContentCut }, R.string.catalogue_icon_haircut, R.string.catalogue_group_personal_care),
        IconOption("beauty_alt", { Icons.Default.Face }, R.string.catalogue_icon_beauty, R.string.catalogue_group_personal_care),
        IconOption("laundry", { Icons.Default.LocalLaundryService }, R.string.catalogue_icon_laundry, R.string.catalogue_group_personal_care),
        IconOption("tooth", { Icons.Default.MedicalInformation }, R.string.catalogue_icon_tooth, R.string.catalogue_group_personal_care),
        IconOption("shower", { Icons.Default.Shower }, R.string.catalogue_icon_shower, R.string.catalogue_group_personal_care),
        IconOption("hot_tub", { Icons.Default.HotTub }, R.string.catalogue_icon_relaxation, R.string.catalogue_group_personal_care),

        // GROUP 11 — Others
        IconOption("others_gift", { Icons.Default.CardGiftcard }, R.string.catalogue_icon_gift, R.string.catalogue_group_others),
        IconOption("family", { Icons.Default.FamilyRestroom }, R.string.catalogue_icon_family, R.string.catalogue_group_others),
        IconOption("pet", { Icons.Default.Pets }, R.string.catalogue_icon_pet, R.string.catalogue_group_others),
        IconOption("baby", { Icons.Default.ChildCare }, R.string.catalogue_icon_baby, R.string.catalogue_group_others),
        IconOption("repair", { Icons.Default.Build }, R.string.catalogue_icon_repair, R.string.catalogue_group_others),
        IconOption("charity", { Icons.Default.VolunteerActivism }, R.string.catalogue_icon_charity, R.string.catalogue_group_others),
        IconOption("person", { Icons.Default.Person }, R.string.catalogue_icon_person, R.string.catalogue_group_others),
        IconOption("handshake", { Icons.Default.Handshake }, R.string.catalogue_icon_handshake, R.string.catalogue_group_others),
        IconOption("miscellaneous", { Icons.Default.Category }, R.string.catalogue_icon_miscellaneous, R.string.catalogue_group_others),
        IconOption("target", { Icons.Default.TrackChanges }, R.string.catalogue_icon_target, R.string.catalogue_group_others),
        IconOption("laptop", { Icons.Default.Laptop }, R.string.catalogue_icon_laptop, R.string.catalogue_group_others),
        IconOption("phone_mobile", { Icons.Default.Smartphone }, R.string.catalogue_icon_mobile, R.string.catalogue_group_others),
        IconOption("ring", { Icons.Default.Diamond }, R.string.catalogue_icon_ring, R.string.catalogue_group_others),
        IconOption("travel", { Icons.Default.TravelExplore }, R.string.catalogue_icon_travel, R.string.catalogue_group_others),
        IconOption("globe", { Icons.Default.Public }, R.string.catalogue_icon_globe, R.string.catalogue_group_others),
        IconOption("camera_alt_others", { Icons.Default.PhotoCamera }, R.string.catalogue_icon_camera, R.string.catalogue_group_others),
        IconOption("videocam", { Icons.Default.Videocam }, R.string.catalogue_icon_video, R.string.catalogue_group_others),
        IconOption("mic", { Icons.Default.Mic }, R.string.catalogue_icon_mic, R.string.catalogue_group_others),
        IconOption("print", { Icons.Default.Print }, R.string.catalogue_icon_print, R.string.catalogue_group_others),
        IconOption("storage", { Icons.Default.Storage }, R.string.catalogue_icon_storage, R.string.catalogue_group_others),
        IconOption("cloud", { Icons.Default.Cloud }, R.string.catalogue_icon_cloud, R.string.catalogue_group_others),
        IconOption("key", { Icons.Default.Key }, R.string.catalogue_icon_key, R.string.catalogue_group_others),
        IconOption("mail", { Icons.Default.Mail }, R.string.catalogue_icon_mail, R.string.catalogue_group_others),
        IconOption("earth", { Icons.Default.Public }, R.string.catalogue_icon_earth, R.string.catalogue_group_others),
        IconOption("lock", { Icons.Default.Lock }, R.string.catalogue_icon_security, R.string.catalogue_group_others),
        IconOption("support", { Icons.Default.SupportAgent }, R.string.catalogue_icon_support, R.string.catalogue_group_others),
    )

    private val byId = icons.associateBy { it.id }

    fun has(id: String) = id in byId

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
            "coffee" to R.string.shortcut_coffee,
            "tea" to R.string.shortcut_tea,
            "fastfood" to R.string.shortcut_fastfood,
            "dining" to R.string.shortcut_dining,
            "drinks" to R.string.shortcut_drinks,
            "bottle" to R.string.shortcut_bottle,
            "basket" to R.string.shortcut_basket,
            "cart" to R.string.shortcut_cart,
            "bag" to R.string.shortcut_bag,
            "store" to R.string.shortcut_store,
            "pharmacy" to R.string.shortcut_pharmacy,
            "health_pulse" to R.string.shortcut_health_pulse,

            // Page 2: Transport, Travel, Home & Bills
            "car" to R.string.shortcut_car,
            "gas_station" to R.string.shortcut_gas_station,
            "bus" to R.string.shortcut_bus,
            "taxi" to R.string.shortcut_taxi,
            "flight" to R.string.shortcut_flight,
            "hotel" to R.string.shortcut_hotel,
            "home" to R.string.shortcut_home,
            "rent" to R.string.shortcut_rent,
            "electricity" to R.string.shortcut_electricity,
            "water" to R.string.shortcut_water,
            "wifi" to R.string.shortcut_wifi,
            "phone" to R.string.shortcut_phone,

            // Page 3: Finance, Income & Work
            "salary" to R.string.shortcut_salary,
            "money" to R.string.shortcut_money,
            "bank" to R.string.shortcut_bank,
            "creditcard" to R.string.shortcut_creditcard,
            "savings" to R.string.shortcut_savings,
            "investment" to R.string.shortcut_investment,
            "laptop" to R.string.shortcut_laptop,
            "receipt" to R.string.shortcut_receipt,
            "tax" to R.string.shortcut_tax,
            "crypto" to R.string.shortcut_crypto,
            "transfer" to R.string.shortcut_transfer,
            "coins" to R.string.shortcut_coins,

            // Page 4: Lifestyle, Entertainment & Personal
            "fitness" to R.string.shortcut_fitness,
            "movie" to R.string.shortcut_movie,
            "music" to R.string.shortcut_music,
            "game" to R.string.shortcut_game,
            "school" to R.string.shortcut_school,
            "book" to R.string.shortcut_book,
            "gift" to R.string.shortcut_gift,
            "pet" to R.string.shortcut_pet,
            "family" to R.string.shortcut_family,
            "haircut" to R.string.shortcut_haircut,
            "repair" to R.string.shortcut_repair,
            "miscellaneous" to R.string.shortcut_miscellaneous
        )
        curatedIds.mapNotNull { (id, label) ->
            byId[id]?.copy(name = label)
        }
    }

    fun getCategoryColorName(hex: String): String {
        return categoryColorPalette.find { it.hex.equals(hex, ignoreCase = true) }?.name ?: "Custom"
    }

    fun getIconOptionById(id: String): IconOption? {
        return byId[id]
    }

    fun getIconById(id: String): ImageVector {
        return byId[id]?.icon ?: Icons.Default.Category
    }

    fun getAllIconGroups(): Map<Int, List<IconOption>> {
        return icons.groupBy { it.group }
    }

    fun getDefaultCategoryIcon(): ImageVector {
        return Icons.Default.Category
    }

    fun getDefaultAccountIcon(): ImageVector {
        return Icons.Default.AccountBalance
    }
}
