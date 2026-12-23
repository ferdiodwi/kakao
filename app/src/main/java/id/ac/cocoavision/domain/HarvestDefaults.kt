package id.ac.cocoavision.domain

import kotlinx.serialization.Serializable

@Serializable
data class ProductivityReference(
    val title: String,
    val url: String,
    val page: String,
    val podsPerPersonDay: Int,
    val assumedHoursPerDay: Double,
) {
    fun validate(): String? = when {
        title.isBlank() || url.isBlank() || page.isBlank() -> "Sumber acuan produktivitas belum lengkap."
        podsPerPersonDay <= 0 || !assumedHoursPerDay.isFinite() || assumedHoursPerDay <= 0 || assumedHoursPerDay > 24 -> "Konversi acuan produktivitas tidak valid."
        else -> null
    }
}

object HarvestDefaults {
    const val PODS_PER_PERSON_DAY = 1500
    const val ASSUMED_HOURS_PER_DAY = 8.0
    const val TARGET_DAYS = 1
    const val PRODUCTIVITY = PODS_PER_PERSON_DAY / ASSUMED_HOURS_PER_DAY
    const val SOURCE_TITLE = "Swisscontact (2017), Pelatihan Sektor Kakao untuk Lembaga Keuangan"
    const val SOURCE_URL = "https://www.swisscontact.org/_Resources/Persistent/e/a/2/6/ea26b3ba7eb0c60f0cca67a7e597eb637f7dd87f/Bank_Training_Manual_Part_1_-_Bahasa_-_web_rev.pdf#page=38"
    const val SOURCE_PAGE = "Bagian 8.5.13 Panen, halaman cetak 74–75 (PDF halaman 38)"

    fun parameters() = HarvestParameters(
        productivity = PRODUCTIVITY,
        hoursPerDay = ASSUMED_HOURS_PER_DAY,
        targetDays = TARGET_DAYS,
        productivityReference = ProductivityReference(SOURCE_TITLE, SOURCE_URL, SOURCE_PAGE,
            PODS_PER_PERSON_DAY, ASSUMED_HOURS_PER_DAY),
    )
}
