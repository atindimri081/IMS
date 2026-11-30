package com.ims.mobile.util

object IndianCurrencyWords {

    private val units = arrayOf(
        "", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine",
        "Ten", "Eleven", "Twelve", "Thirteen", "Fourteen", "Fifteen", "Sixteen",
        "Seventeen", "Eighteen", "Nineteen"
    )

    private val tens = arrayOf(
        "", "", "Twenty", "Thirty", "Forty", "Fifty", "Sixty", "Seventy", "Eighty", "Ninety"
    )

    fun convertPaise(paise: Long): String {
        val rupees = paise / 100
        val remainingPaise = paise % 100

        val rupeeWords = convertRupees(rupees)
        val text = buildString {
            append("INR ")
            if (rupees == 0L && remainingPaise == 0L) {
                append("Zero")
            } else if (rupees > 0L) {
                append(rupeeWords)
            }
            if (remainingPaise > 0L) {
                if (rupees > 0L) append(" and ")
                append(convertRupees(remainingPaise))
                append(" Paise")
            }
            append(" Only")
        }
        return text
    }

    private fun convertRupees(n: Long): String {
        if (n == 0L) return ""
        if (n < 20L) return units[n.toInt()]
        if (n < 100L) {
            val rem = n % 10L
            return tens[(n / 10L).toInt()] + (if (rem > 0L) " ${units[rem.toInt()]}" else "")
        }
        if (n < 1000L) {
            val rem = n % 100L
            return "${units[(n / 100L).toInt()]} Hundred" + (if (rem > 0L) " ${convertRupees(rem)}" else "")
        }
        if (n < 100000L) {
            val rem = n % 1000L
            return "${convertRupees(n / 1000L)} Thousand" + (if (rem > 0L) " ${convertRupees(rem)}" else "")
        }
        if (n < 10000000L) {
            val rem = n % 100000L
            return "${convertRupees(n / 100000L)} Lakh" + (if (rem > 0L) " ${convertRupees(rem)}" else "")
        }
        val rem = n % 10000000L
        return "${convertRupees(n / 10000000L)} Crore" + (if (rem > 0L) " ${convertRupees(rem)}" else "")
    }
}
