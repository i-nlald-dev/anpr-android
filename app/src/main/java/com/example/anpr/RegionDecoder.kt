package com.example.anpr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.RectF

/**
 * Russian license plate region decoder
 * Decodes region code from plate number format
 */
object RegionDecoder {
    
    // Russian region codes (first 1-3 digits of plate)
    private val regionMap = mapOf(
        "1" to "Коми Republic",
        "2" to "Adygea", "7" to "Bashkortostan",
        "3" to "Buryatia", "4" to "Kalmykia", "8" to "Karelia", "9" to "Komi",
        "10" to "Mordovia", "11" to "Mari El", "12" to "Chuvashia",
        "13" to "Nizhny Novgorod Oblast", "14" to "Kostroma Oblast",
        "15" to "Vladimir Oblast", "16" to "Tatarstan", "17" to "Kaliningrad Oblast",
        "18" to "Udmurtia", "19" to "Krasnoyarsk Krai",
        "20" to "Chechnya", "21" to "Chuvashia", "22" to "Altai Krai",
        "23" to "Krasnodar Krai", "24" to "Krasnoyarsk Krai", "25" to "Primorsky Krai",
        "26" to "Stavropol Krai", "27" to "Khabarovsk Krai",
        "28" to "Amur Oblast", "29" to "Arkhangelsk Oblast",
        "30" to "Astrakhan Oblast", "31" to "Belgorod Oblast",
        "32" to "Bryansk Oblast", "33" to "Vladimir Oblast",
        "34" to "Volgograd Oblast", "35" to "Vologda Oblast",
        "36" to "Voronezh Oblast", "37" to "Ivanovo Oblast",
        "38" to "Irkutsk Oblast", "39" to "Kaliningrad Oblast",
        "40" to "Kaluga Oblast", "41" to "Kemerovo Oblast",
        "42" to "Kirov Oblast", "43" to "Kostroma Oblast",
        "44" to "Kurgan Oblast", "45" to "Kursk Oblast",
        "46" to "Lipetsk Oblast", "47" to "Leningrad Oblast",
        "48" to "Lipetsk Oblast", "49" to "Magadan Oblast",
        "50" to "Moscow Oblast", "51" to "Murmansk Oblast",
        "52" to "Nizhny Novgorod Oblast", "53" to "Novgorod Oblast",
        "54" to "Novosibirsk Oblast", "55" to "Omsk Oblast",
        "56" to "Orenburg Oblast", "57" to "Oryol Oblast",
        "58" to "Penza Oblast", "59" to "Perm Krai",
        "60" to "Pskov Oblast", "61" to "Rostov Oblast",
        "62" to "Ryazan Oblast", "63" to "Samara Oblast",
        "64" to "Saratov Oblast", "65" to "Sakhalin Oblast",
        "66" to "Sverdlovsk Oblast", "67" to "Smolensk Oblast",
        "68" to "Tambov Oblast", "69" to "Tver Oblast",
        "70" to "Tomsk Oblast", "71" to "Tula Oblast",
        "72" to "Tyumen Oblast", "73" to "Ulyanovsk Oblast",
        "74" to "Chelyabinsk Oblast", "75" to "Zabaykalsky Krai",
        "76" to "Yaroslavl Oblast", "77" to "Moscow",
        "78" to "Saint Petersburg", "79" to "Jewish Autonomous Oblast",
        "80" to "Nenets Autonomous District",
        "82" to "Republic of Crimea", "83" to "Nenets Autonomous District",
        "86" to "Khanty-Mansi Autonomous District",
        "87" to "Chukotka Autonomous District",
        "89" to "Yamalo-Nenets Autonomous District",
        "90" to "Moscow Oblast", "91" to "Crimean Federal City",
        "92" to "Sevastopol", "93" to "Krasnodar Krai",
        "94" to "Transnistrian Moldovan Republic",
        "95" to "Chechen Republic", "96" to "Sverdlovsk Oblast",
        "97" to "Moscow", "98" to "Saint Petersburg",
        "99" to "Moscow", "100" to "Saint Petersburg",
        "102" to "Bashkortostan", "103" to "Republic of Mari El",
        "104" to "Volgograd Oblast", "105" to "Moscow Oblast",
        "116" to "Tatarstan", "119" to "Perm Krai",
        "120" to "Permsky Krai", "121" to "Chelyabinsk Oblast",
        "123" to "Krasnodar Krai", "124" to "Krasnoyarsk Krai",
        "125" to "Primorsky Krai", "126" to "Stavropol Krai",
        "127" to "Belgorod Oblast", "128" to "Tambov Oblast",
        "129" to "Vladimir Oblast", "130" to "Astrakhan Oblast",
        "132" to "Karachay-Cherkessia", "133" to "Voronezh Oblast",
        "134" to "Volgograd Oblast", "135" to "Republic of Dagestan",
        "138" to "Republic of Kalmykia", "139" to "Nenets Autonomous District",
        "140" to "Republic of Kalmykia", "141" to "Republic of North Ossetia",
        "142" to "Volgograd Oblast", "143" to "Kemerovo Oblast",
        "144" to "Astrakhan Oblast", "145" to "Kalmykia",
        "146" to "Ingushetia", "147" to "Astrakhan Oblast",
        "148" to "Vitebsk Oblast", "149" to "Moscow",
        "150" to "Moscow Oblast", "151" to "Yaroslavl Oblast",
        "152" to "Nizhny Novgorod Oblast", "153" to "Bryansk Oblast",
        "154" to "Novosibirsk Oblast", "155" to "Omsk Oblast",
        "156" to "Orenburg Oblast", "157" to "Rostov Oblast",
        "158" to "Tyumen Oblast", "159" to "Perm Krai",
        "161" to "Rostov Oblast", "162" to "Samara Oblast",
        "163" to "Samara Oblast", "164" to "Saratov Oblast",
        "165" to "Yamalo-Nenets Autonomous District",
        "166" to "Bashkortostan", "167" to "Kurgan Oblast",
        "168" to "Tver Oblast", "169" to "Kaluga Oblast",
        "170" to "Tomsk Oblast", "171" to "Tyumen Oblast",
        "172" to "Academianok", "173" to "Ulyanovsk Oblast",
        "174" to "Chelyabinsk Oblast", "176" to "Yaroslavl Oblast",
        "177" to "Moscow", "178" to "Saint Petersburg",
        "186" to "Republic of North Ossetia",
        "190" to "Moscow Oblast", "193" to "Krasnodar Krai",
        "194" to "Krasnodar Krai", "196" to "Sverdlovsk Oblast",
        "197" to "Moscow", "198" to "Saint Petersburg",
        "199" to "Moscow"
    )
    
    /**
     * Extract region from plate number
     * @param plateText Plate text like "А123ВС 77" or "123 ABC 77"
     * @return Region name or "Unknown region"
     */
    fun extractRegion(plateText: String): String {
        // Extract LAST 2-3 digits (region code is always at the end)
        val digits = plateText.filter { it.isDigit() }
        if (digits.isEmpty()) return "Unknown region"
        
        // Take last 2-3 digits as region code
        val regionCode = when {
            digits.length >= 3 -> digits.takeLast(3)
            digits.length == 2 -> digits
            else -> return "Unknown region"
        }
        
        return regionMap[regionCode] ?: "Unknown region ($regionCode)"
    }
    
    /**
     * Get all supported regions
     */
    fun getAllRegions(): Map<String, String> = regionMap
    
    /**
     * Check if plate format is valid for Russia
     */
    fun isValidRussianPlate(plateText: String): Boolean {
        // Russian plates: Letter + 3 digits + 2 letters + region code (2-3 digits)
        val pattern = Regex("^[АВЕКМНОРСТУХ]\\d{3}[АВЕКМНОРСТУХ]{2}\\s?\\d{2,3}$")
        return pattern.matches(plateText.replace(" ", ""))
    }
}

/**
 * Detection result with region info
 */
data class PlateDetection(
    val boundingBox: RectF,
    val plateText: String,
    val region: String,
    val confidence: Float
)
