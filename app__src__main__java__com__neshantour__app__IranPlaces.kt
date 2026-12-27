package com.neshantour.app

import org.osmdroid.util.GeoPoint

object IranPlaces {
    val defaultOrigin = GeoPoint(36.2972, 59.6067) // Mashhad, District 1

    val popularPlaces: List<PlaceItem> = listOf(
        PlaceItem("حرم مطهر امام رضا (ع)", "مشهد", GeoPoint(36.2880, 59.6157)),
        PlaceItem("پارک ملت", "مشهد - بلوار وکیل‌آباد", GeoPoint(36.3193, 59.5327)),
        PlaceItem("فرودگاه شهید هاشمی‌نژاد", "مشهد", GeoPoint(36.2352, 59.6410)),
        PlaceItem("کوهسنگی", "مشهد - بلوار کوهسنگی", GeoPoint(36.2804, 59.5665)),
        PlaceItem("برج آزادی", "تهران - میدان آزادی", GeoPoint(35.6997, 51.3380)),
        PlaceItem("برج میلاد", "تهران", GeoPoint(35.7448, 51.3753)),
        PlaceItem("میدان تجریش", "تهران - شمیرانات", GeoPoint(35.8065, 51.4285)),
        PlaceItem("فرودگاه مهرآباد", "تهران", GeoPoint(35.6892, 51.3134)),
        PlaceItem("میدان نقش جهان", "اصفهان", GeoPoint(32.6574, 51.6776)),
        PlaceItem("سی‌وسه‌پل", "اصفهان", GeoPoint(32.6444, 51.6675)),
        PlaceItem("تخت جمشید / حافظیه", "شیراز", GeoPoint(29.6257, 52.5585)),
        PlaceItem("ائل گلی", "تبریز", GeoPoint(38.0247, 46.3642)),
        PlaceItem("میدان آزادی کرج", "کرج", GeoPoint(35.8327, 50.9915)),
        PlaceItem("اسکله تفریحی کیش", "جزیره کیش", GeoPoint(26.5579, 54.0194))
    )
}
