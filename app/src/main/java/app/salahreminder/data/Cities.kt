package app.salahreminder.data

import app.salahreminder.domain.Location

class City(val en: String, val ar: String, val lat: Double, val lng: Double, val zone: String) {
    fun toLocation(arabic: Boolean) = Location(lat, lng, if (arabic) ar else en, zone)
}

/** Small bundled list (offline). A fuller GeoNames-based list is a post-MVP task (attribution required). */
object Cities {
    val all: List<City> = listOf(
        City("Cairo", "القاهرة", 30.0444, 31.2357, "Africa/Cairo"), City("Giza", "الجيزة", 30.0131, 31.2089, "Africa/Cairo"),
        City("Alexandria", "الإسكندرية", 31.2001, 29.9187, "Africa/Cairo"), City("Mecca", "مكة المكرمة", 21.3891, 39.8579, "Asia/Riyadh"),
        City("Medina", "المدينة المنورة", 24.5247, 39.5692, "Asia/Riyadh"), City("Riyadh", "الرياض", 24.7136, 46.6753, "Asia/Riyadh"),
        City("Jeddah", "جدة", 21.4858, 39.1925, "Asia/Riyadh"), City("Dubai", "دبي", 25.2048, 55.2708, "Asia/Dubai"),
        City("Abu Dhabi", "أبو ظبي", 24.4539, 54.3773, "Asia/Dubai"), City("Doha", "الدوحة", 25.2854, 51.5310, "Asia/Qatar"),
        City("Kuwait City", "مدينة الكويت", 29.3759, 47.9774, "Asia/Kuwait"), City("Manama", "المنامة", 26.2285, 50.5860, "Asia/Bahrain"),
        City("Muscat", "مسقط", 23.5880, 58.3829, "Asia/Muscat"), City("Baghdad", "بغداد", 33.3152, 44.3661, "Asia/Baghdad"),
        City("Amman", "عمّان", 31.9454, 35.9284, "Asia/Amman"), City("Damascus", "دمشق", 33.5138, 36.2765, "Asia/Damascus"),
        City("Beirut", "بيروت", 33.8938, 35.5018, "Asia/Beirut"), City("Jerusalem", "القدس", 31.7683, 35.2137, "Asia/Jerusalem"),
        City("Gaza", "غزة", 31.5017, 34.4668, "Asia/Gaza"), City("Sanaa", "صنعاء", 15.3694, 44.1910, "Asia/Aden"),
        City("Khartoum", "الخرطوم", 15.5007, 32.5599, "Africa/Khartoum"), City("Tripoli", "طرابلس", 32.8872, 13.1913, "Africa/Tripoli"),
        City("Tunis", "تونس", 36.8065, 10.1815, "Africa/Tunis"), City("Algiers", "الجزائر", 36.7538, 3.0588, "Africa/Algiers"),
        City("Rabat", "الرباط", 34.0209, -6.8416, "Africa/Casablanca"), City("Casablanca", "الدار البيضاء", 33.5731, -7.5898, "Africa/Casablanca"),
        City("Istanbul", "إسطنبول", 41.0082, 28.9784, "Europe/Istanbul"), City("Ankara", "أنقرة", 39.9334, 32.8597, "Europe/Istanbul"),
        City("Tehran", "طهران", 35.6892, 51.3890, "Asia/Tehran"), City("Karachi", "كراتشي", 24.8607, 67.0011, "Asia/Karachi"),
        City("Lahore", "لاهور", 31.5204, 74.3587, "Asia/Karachi"), City("Islamabad", "إسلام آباد", 33.6844, 73.0479, "Asia/Karachi"),
        City("Delhi", "دلهي", 28.6139, 77.2090, "Asia/Kolkata"), City("Mumbai", "مومباي", 19.0760, 72.8777, "Asia/Kolkata"),
        City("Dhaka", "دكا", 23.8103, 90.4125, "Asia/Dhaka"), City("Kuala Lumpur", "كوالالمبور", 3.1390, 101.6869, "Asia/Kuala_Lumpur"),
        City("Jakarta", "جاكرتا", -6.2088, 106.8456, "Asia/Jakarta"), City("Singapore", "سنغافورة", 1.3521, 103.8198, "Asia/Singapore"),
        City("Lagos", "لاغوس", 6.5244, 3.3792, "Africa/Lagos"), City("Kano", "كانو", 12.0022, 8.5920, "Africa/Lagos"),
        City("Nairobi", "نيروبي", -1.2921, 36.8219, "Africa/Nairobi"), City("Dar es Salaam", "دار السلام", -6.7924, 39.2083, "Africa/Dar_es_Salaam"),
        City("Mogadishu", "مقديشو", 2.0469, 45.3182, "Africa/Mogadishu"), City("London", "لندن", 51.5074, -0.1278, "Europe/London"),
        City("Paris", "باريس", 48.8566, 2.3522, "Europe/Paris"), City("Berlin", "برلين", 52.5200, 13.4050, "Europe/Berlin"),
        City("Moscow", "موسكو", 55.7558, 37.6173, "Europe/Moscow"), City("New York", "نيويورك", 40.7128, -74.0060, "America/New_York"),
        City("Toronto", "تورونتو", 43.6532, -79.3832, "America/Toronto"), City("Los Angeles", "لوس أنجلوس", 34.0522, -118.2437, "America/Los_Angeles"),
        City("Sydney", "سيدني", -33.8688, 151.2093, "Australia/Sydney"), City("Tashkent", "طشقند", 41.2995, 69.2401, "Asia/Tashkent"),
    )
}
